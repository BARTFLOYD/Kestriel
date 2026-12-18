package com.kestriel.download

import android.content.Context
import android.content.Intent
import com.kestriel.data.db.MediaEntity
import com.kestriel.data.db.TaskEntity
import com.kestriel.library.LibraryRepository
import com.kestriel.vault.VaultRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/**
 * Single I/O owner for downloads.
 * Queue decisions live in DownloadMachine; this class owns partial files,
 * library/vault handoff, and the foreground service shell.
 */
class DownloadCoordinator(
    private val context: Context,
    private val http: OkHttpClient,
    private val downloads: DownloadRepository,
    private val library: LibraryRepository,
    private val vault: VaultRepository,
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val jobs = ConcurrentHashMap<String, Job>()
    private val paused = ConcurrentHashMap.newKeySet<String>()
    private val cancelled = ConcurrentHashMap.newKeySet<String>()
    private val gate = Mutex()

    fun startServiceIfNeeded() {
        val intent = Intent(context, DownloadForegroundService::class.java)
        context.startForegroundService(intent)
    }

    /** Entry for WorkManager after process death — resume non-terminal tasks. */
    suspend fun pumpFromWorker() {
        startServiceIfNeeded()
        pump()
    }

    fun scheduleResumeWork() {
        DownloadResumeWorker.schedule(context)
    }

    fun enqueueAndPump(
        url: String,
        filename: String,
        destination: String,
        source: String = "direct",
        resolvedUrl: String? = null,
    ) {
        scope.launch {
            val media = resolvedUrl?.takeIf { it.isNotBlank() } ?: url
            when (com.kestriel.net.UrlSafety.checkMediaUrl(media)) {
                is com.kestriel.net.UrlSafety.Check.Reject -> return@launch
                com.kestriel.net.UrlSafety.Check.Ok -> Unit
            }
            downloads.enqueue(url, filename, destination, source, resolvedUrl)
            scheduleResumeWork()
            pump()
        }
    }

    fun pause(id: String) {
        paused.add(id)
        scope.launch {
            applyQueue { tasks, now -> pauseTask(tasks, id, now) }
        }
    }

    fun resume(id: String) {
        paused.remove(id)
        cancelled.remove(id)
        scope.launch {
            applyQueue { tasks, now -> resumeTask(tasks, id, now) }
        }
    }

    fun cancel(id: String) {
        cancelled.add(id)
        paused.remove(id)
        jobs[id]?.cancel()
        scope.launch {
            applyQueue { tasks, now -> cancelTask(tasks, id, now) }
        }
    }

    fun pump() {
        scope.launch {
            applyQueue { tasks, now -> promote(tasks, now) }
        }
    }

    /**
     * Single gate for all queue transitions. Persists only status changes
     * from the pure machine, then starts jobs for newly PROCESSING rows.
     */
    private suspend fun applyQueue(
        transform: (List<TaskSnapshot>, Long) -> List<TaskSnapshot>,
    ) {
        gate.withLock {
            val before = downloads.observe().first()
            val now = System.currentTimeMillis()
            val after = transform(before.map { it.toSnapshot() }, now)
            val beforeStatus = before.associate { it.id to it.toSnapshot().status }
            for (snap in after) {
                if (beforeStatus[snap.id] == snap.status) continue
                val fresh = downloads.get(snap.id) ?: continue
                downloads.upsert(fresh.withMachineStatus(snap))
            }
            val starting = after.filter { snap ->
                snap.status == TaskStatus.PROCESSING &&
                    beforeStatus[snap.id] != TaskStatus.PROCESSING &&
                    !jobs.containsKey(snap.id)
            }
            if (starting.isEmpty()) return@withLock
            startServiceIfNeeded()
            for (snap in starting) {
                val job = scope.launch {
                    val entity = downloads.get(snap.id) ?: return@launch
                    execute(entity)
                }
                jobs[snap.id] = job
                job.invokeOnCompletion { jobs.remove(snap.id) }
            }
        }
    }

    private suspend fun execute(task: TaskEntity) {
        val partialDir = File(context.filesDir, "partials").also { it.mkdirs() }
        val partial = File(partialDir, task.id)
        val engine = DownloadEngine(
            http = http,
            onProgress = { updated -> downloads.upsert(updated) },
            onConnections = { rows ->
                if (rows.isEmpty()) downloads.clearConnections(task.id)
                else downloads.saveConnections(rows)
            },
            loadConnections = { id -> downloads.connections(id) },
        )

        // promote already persisted PROCESSING; load fresh row and run.
        when (
            val result = engine.run(
                task = task,
                partialFile = partial,
                isCancelled = { cancelled.contains(task.id) },
                isPaused = { paused.contains(task.id) },
            )
        ) {
            is DownloadEngine.Result.Completed -> {
                downloads.clearConnections(task.id)
                finalizeDestination(result.task, result.file)
                cancelled.remove(task.id)
                paused.remove(task.id)
                pump()
            }
            is DownloadEngine.Result.Paused -> {
                downloads.upsert(result.task)
            }
            is DownloadEngine.Result.Cancelled -> {
                downloads.upsert(
                    task.copy(
                        status = TaskStatus.CANCELLED.stored(),
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
            }
            is DownloadEngine.Result.Failed -> {
                downloads.upsert(
                    task.copy(
                        status = TaskStatus.FAILED.stored(),
                        error = result.message,
                        updatedAt = System.currentTimeMillis(),
                    ),
                )
                pump()
            }
        }
    }

    private suspend fun finalizeDestination(task: TaskEntity, file: File) {
        when (task.destination) {
            "vault" -> {
                if (!vault.isUnlocked) {
                    downloads.upsert(
                        task.copy(
                            status = TaskStatus.FAILED.stored(),
                            error = "Vault locked — unlock then re-enqueue",
                            updatedAt = System.currentTimeMillis(),
                        ),
                    )
                    return
                }
                val bytes = file.readBytes()
                vault.sealBytes(
                    name = task.filename,
                    mime = guessMime(task.filename),
                    kind = guessKind(task.filename),
                    plain = bytes,
                )
                file.delete()
            }
            else -> {
                val mediaDir = File(context.filesDir, "library").also { it.mkdirs() }
                val safeName = safeFileName(task.filename)
                val dest = File(mediaDir, safeName.ifBlank { "${task.id}.bin" })
                if (dest.exists()) dest.delete()
                file.copyTo(dest, overwrite = true)
                file.delete()
                val mediaId = UUID.randomUUID().toString()
                val media = MediaEntity(
                    id = mediaId,
                    name = dest.name,
                    kind = guessKind(dest.name),
                    mime = guessMime(dest.name),
                    size = dest.length(),
                    durationMs = 0,
                    uri = dest.toURI().toString(),
                    addedAt = System.currentTimeMillis(),
                    lastPlayedAt = 0,
                    positionMs = 0,
                    favorite = false,
                    source = task.source,
                    thumbnailPath = null,
                    extras = null,
                )
                library.upsertMedia(media)
                // Enrich duration + thumbnail off the hot path.
                try { library.probeAndUpdate(context, mediaId) } catch (_: Exception) { }
            }
        }
    }

    private fun safeFileName(name: String): String {
        val base = name.substringAfterLast('/').substringAfterLast('\\')
        val cleaned = base.map { c ->
            if (c.isLetterOrDigit() || c in "._ -") c else '_'
        }.joinToString("")
        return when {
            cleaned.isBlank() || cleaned == "." || cleaned == ".." -> ""
            else -> cleaned
        }
    }

    private fun guessMime(name: String): String = when {
        name.endsWith(".mp4", true) || name.endsWith(".m4v", true) -> "video/mp4"
        name.endsWith(".webm", true) -> "video/webm"
        name.endsWith(".mkv", true) -> "video/x-matroska"
        name.endsWith(".mp3", true) -> "audio/mpeg"
        name.endsWith(".m4a", true) -> "audio/mp4"
        name.endsWith(".wav", true) -> "audio/wav"
        name.endsWith(".ogg", true) -> "audio/ogg"
        else -> "application/octet-stream"
    }

    private fun guessKind(name: String): String {
        val mime = guessMime(name)
        return if (mime.startsWith("audio/")) "audio"
        else if (mime.startsWith("video/")) "video"
        else "other"
    }
}
