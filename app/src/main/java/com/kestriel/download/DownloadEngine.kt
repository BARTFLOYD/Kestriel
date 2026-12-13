package com.kestriel.download

import com.kestriel.data.db.TaskEntity
import com.kestriel.net.UnsafeUrlException
import com.kestriel.net.UrlSafety
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.File
import java.io.RandomAccessFile

/**
 * HTTP download with Range pause/resume.
 * Uses [resumePlan] for 206 vs 200 handling.
 * Media URLs are SSRF-checked before each hop; redirects are not followed automatically.
 */
class DownloadEngine(
    private val http: OkHttpClient,
    private val onProgress: suspend (TaskEntity) -> Unit,
) {
    suspend fun run(
        task: TaskEntity,
        partialFile: File,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean,
    ): Result = withContext(Dispatchers.IO) {
        partialFile.parentFile?.mkdirs()
        var bytesDone = if (partialFile.exists()) partialFile.length() else 0L
        var url = task.resolvedUrl?.takeIf { it.isNotBlank() } ?: task.url

        try {
            UrlSafety.requireMediaUrl(url)
        } catch (e: UnsafeUrlException) {
            return@withContext Result.Failed(e.message ?: "Unsafe URL")
        }

        var redirects = 0
        while (true) {
            if (isCancelled()) return@withContext Result.Cancelled

            val requestBuilder = Request.Builder().url(url).get()
            if (bytesDone > 0) {
                requestBuilder.header("Range", "bytes=$bytesDone-")
            }

            val response = try {
                http.newCall(requestBuilder.build()).execute()
            } catch (e: UnsafeUrlException) {
                return@withContext Result.Failed(e.message ?: "Unsafe connection")
            } catch (e: Exception) {
                return@withContext Result.Failed(e.message ?: "Network error")
            }

            if (response.isRedirect) {
                val next = response.header("Location")
                response.close()
                if (next.isNullOrBlank()) {
                    return@withContext Result.Failed("Redirect without Location")
                }
                redirects++
                if (redirects > MAX_REDIRECTS) {
                    return@withContext Result.Failed("Too many redirects")
                }
                val absolute = resolveRedirect(url, next)
                try {
                    UrlSafety.requireMediaUrl(absolute)
                } catch (e: UnsafeUrlException) {
                    return@withContext Result.Failed(e.message ?: "Unsafe redirect")
                }
                url = absolute
                continue
            }

            return@withContext response.use { handleBody(it, task, partialFile, bytesDone, isCancelled, isPaused) }
        }
        @Suppress("UNREACHABLE_CODE")
        Result.Failed("Unreachable")
    }

    private suspend fun handleBody(
        response: Response,
        task: TaskEntity,
        partialFile: File,
        initialBytesDone: Long,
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

        val totalFromHeader = response.header("Content-Range")?.let { parseContentRangeTotal(it) }
            ?: response.header("Content-Length")?.toLongOrNull()?.let { len ->
                if (response.code == 206) bytesDone + len else len
            }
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

    private fun resolveRedirect(current: String, location: String): String {
        return try {
            val base = java.net.URI(current)
            base.resolve(location).toString()
        } catch (_: Exception) {
            location
        }
    }

    private fun parseContentRangeTotal(header: String): Long? {
        val slash = header.lastIndexOf('/')
        if (slash < 0) return null
        val total = header.substring(slash + 1).trim()
        return total.toLongOrNull()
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
