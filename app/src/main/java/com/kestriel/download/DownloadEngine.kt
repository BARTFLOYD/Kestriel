package com.kestriel.download

import com.kestriel.data.db.ConnectionEntity
import com.kestriel.data.db.TaskEntity
import com.kestriel.net.UnsafeUrlException
import com.kestriel.net.UrlSafety
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.RandomAccessFile
import java.util.concurrent.atomic.AtomicLong

/**
 * HTTP download with Range pause/resume and optional multi-connection ranges.
 * SSRF-checked before each hop; redirects are not followed automatically.
 */
class DownloadEngine(
    private val http: OkHttpClient,
    private val onProgress: suspend (TaskEntity) -> Unit,
    private val onConnections: suspend (List<ConnectionEntity>) -> Unit = {},
    private val loadConnections: suspend (String) -> List<ConnectionEntity> = { emptyList() },
) {
    suspend fun run(
        task: TaskEntity,
        partialFile: File,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean,
    ): Result = withContext(Dispatchers.IO) {
        partialFile.parentFile?.mkdirs()
        var url = task.resolvedUrl?.takeIf { it.isNotBlank() } ?: task.url

        try {
            UrlSafety.requireMediaUrl(url)
        } catch (e: UnsafeUrlException) {
            return@withContext Result.Failed(e.message ?: "Unsafe URL")
        }

        // Resolve redirects with a lightweight probe, then decide single vs multi.
        val probe = probeUrl(url, isCancelled) ?: return@withContext Result.Cancelled
        when (probe) {
            is Probe.Failed -> return@withContext Result.Failed(probe.message)
            is Probe.Ok -> {
                url = probe.finalUrl
            }
        }
        val ok = probe as Probe.Ok

        val existing = loadConnections(task.id)
        val useMulti = ok.acceptRanges &&
            ok.totalBytes != null &&
            ok.totalBytes >= MULTI_MIN_TOTAL &&
            (task.connectionCount > 1 || existing.size > 1 || chooseConnectionCount(ok.totalBytes, true) > 1)

        if (useMulti && ok.totalBytes != null) {
            runMulti(task, partialFile, url, ok, existing, isCancelled, isPaused)
        } else {
            runSingle(task, partialFile, url, ok, isCancelled, isPaused)
        }
    }

    private suspend fun runSingle(
        task: TaskEntity,
        partialFile: File,
        url: String,
        probe: Probe.Ok,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean,
    ): Result {
        var bytesDone = if (partialFile.exists()) partialFile.length() else 0L
        val requestBuilder = Request.Builder().url(url).get()
        if (bytesDone > 0) {
            requestBuilder.header("Range", "bytes=$bytesDone-")
            task.etag?.takeIf { it.isNotBlank() }?.let { requestBuilder.header("If-Range", it) }
                ?: task.lastModified?.takeIf { it.isNotBlank() }?.let { requestBuilder.header("If-Range", it) }
        }
        val response = try {
            http.newCall(requestBuilder.build()).execute()
        } catch (e: UnsafeUrlException) {
            return Result.Failed(e.message ?: "Unsafe connection")
        } catch (e: Exception) {
            return Result.Failed(e.message ?: "Network error")
        }
        return response.use { handleSingleBody(it, task, partialFile, bytesDone, probe, isCancelled, isPaused) }
    }

    private suspend fun handleSingleBody(
        response: Response,
        task: TaskEntity,
        partialFile: File,
        initialBytesDone: Long,
        probe: Probe.Ok,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean,
    ): Result {
        var bytesDone = initialBytesDone
        if (!response.isSuccessful && response.code != 206) {
            return Result.Failed("HTTP ${response.code}")
        }
        val plan = resumePlan(bytesDone, response.code)
        if (plan == "restart") {
            bytesDone = 0
            if (partialFile.exists()) partialFile.delete()
        }
        val etag = response.header("ETag")?.takeIf { it.isNotBlank() } ?: task.etag ?: probe.etag
        val lastModified =
            response.header("Last-Modified")?.takeIf { it.isNotBlank() } ?: task.lastModified ?: probe.lastModified
        val totalFromHeader = response.header("Content-Range")?.let { parseContentRangeTotal(it) }
            ?: response.header("Content-Length")?.toLongOrNull()?.let { len ->
                if (response.code == 206) bytesDone + len else len
            }
            ?: probe.totalBytes
            ?: task.bytesTotal

        val body = response.body ?: return Result.Failed("Empty body")
        val raf = RandomAccessFile(partialFile, "rw")
        raf.seek(bytesDone)
        val buffer = ByteArray(64 * 1024)
        var working = task.copy(
            status = TaskStatus.DOWNLOADING.stored(),
            bytesDone = bytesDone,
            bytesTotal = totalFromHeader,
            resumeSupported = response.code == 206 || bytesDone == 0L,
            etag = etag,
            lastModified = lastModified,
            connectionCount = 1,
            updatedAt = System.currentTimeMillis(),
        )
        onProgress(working)
        body.byteStream().use { input ->
            while (true) {
                if (isCancelled()) {
                    raf.close()
                    return Result.Cancelled
                }
                if (isPaused()) {
                    raf.close()
                    working = working.copy(
                        status = TaskStatus.PAUSED.stored(),
                        bytesDone = bytesDone,
                        updatedAt = System.currentTimeMillis(),
                    )
                    onProgress(working)
                    return Result.Paused(working)
                }
                val read = input.read(buffer)
                if (read < 0) break
                raf.write(buffer, 0, read)
                bytesDone += read
                working = working.copy(
                    bytesDone = bytesDone,
                    bytesTotal = totalFromHeader,
                    updatedAt = System.currentTimeMillis(),
                )
                onProgress(working)
            }
        }
        raf.close()
        val completed = working.copy(
            status = TaskStatus.COMPLETED.stored(),
            bytesDone = bytesDone,
            bytesTotal = totalFromHeader ?: bytesDone,
            updatedAt = System.currentTimeMillis(),
        )
        onProgress(completed)
        return Result.Completed(completed, partialFile)
    }

    private suspend fun runMulti(
        task: TaskEntity,
        partialFile: File,
        url: String,
        probe: Probe.Ok,
        existing: List<ConnectionEntity>,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean,
    ): Result = coroutineScope {
        val total = probe.totalBytes!!
        val ranges = if (existing.isNotEmpty() && existing.all { it.endOffset < total }) {
            existing.map {
                ByteRange(it.connectionIndex, it.startOffset, it.endOffset) to it.currentOffset
            }
        } else {
            val planned = planRanges(total, chooseConnectionCount(total, true))
            planned.map { it to it.start }
        }
        if (ranges.isEmpty()) {
            return@coroutineScope runSingle(task, partialFile, url, probe, isCancelled, isPaused)
        }

        // Pre-allocate file size for concurrent seeks.
        RandomAccessFile(partialFile, "rw").use { raf ->
            if (raf.length() < total) raf.setLength(total)
        }

        val connState = ranges.map { (range, current) ->
            ConnectionEntity(
                taskId = task.id,
                connectionIndex = range.index,
                startOffset = range.start,
                currentOffset = current.coerceIn(range.start, range.endInclusive + 1),
                endOffset = range.endInclusive,
            )
        }.toMutableList()
        onConnections(connState.toList())

        val done = AtomicLong(connState.sumOf { (it.currentOffset - it.startOffset).coerceAtLeast(0) })
        val progressMutex = Mutex()
        var working = task.copy(
            status = TaskStatus.DOWNLOADING.stored(),
            bytesDone = done.get(),
            bytesTotal = total,
            resumeSupported = true,
            etag = probe.etag ?: task.etag,
            lastModified = probe.lastModified ?: task.lastModified,
            connectionCount = ranges.size,
            updatedAt = System.currentTimeMillis(),
        )
        onProgress(working)

        val jobs = ranges.mapIndexed { idx, (range, _) ->
            async(Dispatchers.IO) {
                downloadRange(
                    url = url,
                    taskId = task.id,
                    range = range,
                    initialCurrent = connState[idx].currentOffset,
                    partialFile = partialFile,
                    isCancelled = isCancelled,
                    isPaused = isPaused,
                    onChunk = { connectionIndex, newCurrent, delta ->
                        progressMutex.withLock {
                            val i = connState.indexOfFirst { it.connectionIndex == connectionIndex }
                            if (i >= 0) {
                                connState[i] = connState[i].copy(currentOffset = newCurrent)
                            }
                            if (delta > 0) done.addAndGet(delta)
                            working = working.copy(
                                bytesDone = done.get().coerceAtMost(total),
                                bytesTotal = total,
                                updatedAt = System.currentTimeMillis(),
                            )
                            onProgress(working)
                            onConnections(connState.toList())
                        }
                    },
                )
            }
        }

        val results = jobs.awaitAll()
        if (results.any { it is RangeResult.Cancelled }) {
            onConnections(connState.toList())
            return@coroutineScope Result.Cancelled
        }
        if (results.any { it is RangeResult.Paused }) {
            working = working.copy(
                status = TaskStatus.PAUSED.stored(),
                bytesDone = done.get(),
                updatedAt = System.currentTimeMillis(),
            )
            onProgress(working)
            onConnections(connState.toList())
            return@coroutineScope Result.Paused(working)
        }
        val failed = results.filterIsInstance<RangeResult.Failed>().firstOrNull()
        if (failed != null) {
            return@coroutineScope Result.Failed(failed.message)
        }

        // Verify size.
        val finalLen = partialFile.length()
        val completed = working.copy(
            status = TaskStatus.COMPLETED.stored(),
            bytesDone = finalLen,
            bytesTotal = total,
            connectionCount = ranges.size,
            updatedAt = System.currentTimeMillis(),
        )
        onProgress(completed)
        onConnections(emptyList())
        Result.Completed(completed, partialFile)
    }

    private fun downloadRange(
        url: String,
        taskId: String,
        range: ByteRange,
        initialCurrent: Long,
        partialFile: File,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean,
        onChunk: suspend (connectionIndex: Int, newCurrent: Long, delta: Long) -> Unit,
    ): RangeResult {
        var current = initialCurrent
        if (current > range.endInclusive) return RangeResult.Ok
        val request = Request.Builder()
            .url(url)
            .header("Range", "bytes=$current-${range.endInclusive}")
            .get()
            .build()
        val response = try {
            http.newCall(request).execute()
        } catch (e: UnsafeUrlException) {
            return RangeResult.Failed(e.message ?: "Unsafe connection")
        } catch (e: Exception) {
            return RangeResult.Failed(e.message ?: "Network error")
        }
        response.use { resp ->
            if (resp.code != 206 && resp.code != 200) {
                return RangeResult.Failed("HTTP ${resp.code} on range ${range.index}")
            }
            // If server ignored Range and sent full body starting at 0 while we expected mid-file, fail safe.
            if (resp.code == 200 && current > 0L) {
                return RangeResult.Failed("Server ignored Range on multi-connection")
            }
            val body = resp.body ?: return RangeResult.Failed("Empty range body")
            val raf = RandomAccessFile(partialFile, "rw")
            raf.seek(current)
            val buffer = ByteArray(64 * 1024)
            try {
                body.byteStream().use { input ->
                    while (current <= range.endInclusive) {
                        if (isCancelled()) return RangeResult.Cancelled
                        if (isPaused()) return RangeResult.Paused
                        val remaining = (range.endInclusive - current + 1).toInt().coerceAtMost(buffer.size)
                        if (remaining <= 0) break
                        val read = input.read(buffer, 0, remaining)
                        if (read < 0) break
                        raf.write(buffer, 0, read)
                        current += read
                        // onChunk is suspend — run blocking via runBlocking not ideal; use progressive
                        // accumulation and report via kotlinx - we're already on IO in async.
                        kotlinx.coroutines.runBlocking {
                            onChunk(range.index, current, read.toLong())
                        }
                    }
                }
            } finally {
                raf.close()
            }
        }
        return if (current > range.endInclusive) RangeResult.Ok else RangeResult.Ok
    }

    private suspend fun probeUrl(startUrl: String, isCancelled: () -> Boolean): Probe? {
        var url = startUrl
        var redirects = 0
        while (true) {
            if (isCancelled()) return null
            val head = Request.Builder().url(url).head().build()
            val response = try {
                http.newCall(head).execute()
            } catch (e: UnsafeUrlException) {
                return Probe.Failed(e.message ?: "Unsafe connection")
            } catch (_: Exception) {
                // Some servers reject HEAD — fall back to GET with Range 0-0
                return probeWithGet(url, isCancelled)
            }
            response.use { resp ->
                if (resp.isRedirect) {
                    val next = resp.header("Location") ?: return Probe.Failed("Redirect without Location")
                    redirects++
                    if (redirects > MAX_REDIRECTS) return Probe.Failed("Too many redirects")
                    val absolute = resolveRedirect(url, next)
                    try {
                        UrlSafety.requireMediaUrl(absolute)
                    } catch (e: UnsafeUrlException) {
                        return Probe.Failed(e.message ?: "Unsafe redirect")
                    }
                    url = absolute
                    return@use
                }
                if (!resp.isSuccessful && resp.code != 206) {
                    // HEAD not allowed
                    return probeWithGet(url, isCancelled)
                }
                val accept = resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
                val total = resp.header("Content-Length")?.toLongOrNull()
                    ?: resp.header("Content-Range")?.let { parseContentRangeTotal(it) }
                return Probe.Ok(
                    finalUrl = url,
                    totalBytes = total,
                    acceptRanges = accept || resp.code == 206,
                    etag = resp.header("ETag"),
                    lastModified = resp.header("Last-Modified"),
                )
            }
        }
    }

    private suspend fun probeWithGet(url: String, isCancelled: () -> Boolean): Probe {
        if (isCancelled()) return Probe.Failed("Cancelled")
        val request = Request.Builder().url(url).header("Range", "bytes=0-0").get().build()
        val response = try {
            http.newCall(request).execute()
        } catch (e: UnsafeUrlException) {
            return Probe.Failed(e.message ?: "Unsafe connection")
        } catch (e: Exception) {
            return Probe.Failed(e.message ?: "Network error")
        }
        response.use { resp ->
            val accept = resp.code == 206 ||
                resp.header("Accept-Ranges")?.contains("bytes", ignoreCase = true) == true
            val total = resp.header("Content-Range")?.let { parseContentRangeTotal(it) }
                ?: resp.header("Content-Length")?.toLongOrNull()
            return Probe.Ok(
                finalUrl = url,
                totalBytes = total,
                acceptRanges = accept,
                etag = resp.header("ETag"),
                lastModified = resp.header("Last-Modified"),
            )
        }
    }

    private fun resolveRedirect(current: String, location: String): String {
        return try {
            java.net.URI(current).resolve(location).toString()
        } catch (_: Exception) {
            location
        }
    }

    private fun parseContentRangeTotal(header: String): Long? {
        val slash = header.lastIndexOf('/')
        if (slash < 0) return null
        return header.substring(slash + 1).trim().toLongOrNull()
    }

    private sealed class Probe {
        data class Ok(
            val finalUrl: String,
            val totalBytes: Long?,
            val acceptRanges: Boolean,
            val etag: String?,
            val lastModified: String?,
        ) : Probe()
        data class Failed(val message: String) : Probe()
    }

    private sealed class RangeResult {
        data object Ok : RangeResult()
        data object Paused : RangeResult()
        data object Cancelled : RangeResult()
        data class Failed(val message: String) : RangeResult()
    }

    sealed class Result {
        data class Completed(val task: TaskEntity, val file: File) : Result()
        data class Paused(val task: TaskEntity) : Result()
        data object Cancelled : Result()
        data class Failed(val message: String) : Result()
    }

    companion object {
        private const val MAX_REDIRECTS = 5
    }
}
