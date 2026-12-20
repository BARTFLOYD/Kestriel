package com.kestriel.extract

import android.content.Context
import com.kestriel.net.UrlSafety
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * yt-dlp via youtubedl-android. Init is lazy and guarded; call [ensureInit] from
 * Application on a background dispatcher before first extract.
 */
class YtDlpExtractor(
    private val appContext: Context,
) : Extractor {

    private val initMutex = Mutex()
    @Volatile private var initialized = false

    suspend fun ensureInit(): Boolean = withContext(Dispatchers.IO) {
        if (initialized) return@withContext true
        initMutex.withLock {
            if (initialized) return@withLock true
            try {
                YoutubeDL.getInstance().init(appContext)
                // FFmpeg is optional for many sites but required for muxed formats.
                runCatching {
                    com.yausername.ffmpeg.FFmpeg.getInstance().init(appContext)
                }
                initialized = true
                true
            } catch (e: Exception) {
                false
            }
        }
    }

    override suspend fun extract(pageUrl: String, cookies: String?): ExtractResult =
        withContext(Dispatchers.IO) {
            if (!ensureInit()) {
                return@withContext ExtractResult.Error("yt-dlp engine failed to initialize")
            }
            val trimmed = pageUrl.trim()
            if (trimmed.isEmpty()) {
                return@withContext ExtractResult.Error("Empty URL")
            }
            try {
                val request = YoutubeDLRequest(trimmed)
                // Prefer a single progressive mp4 when available.
                request.addOption("-f", "b[ext=mp4]/b")
                request.addOption("--no-playlist")
                if (!cookies.isNullOrBlank()) {
                    request.addOption("--add-header", "Cookie: $cookies")
                }
                val info = YoutubeDL.getInstance().getInfo(request)
                val direct = info.url?.trim().orEmpty()
                if (direct.isEmpty()) {
                    return@withContext ExtractResult.Error("No media URL returned")
                }
                when (val gate = UrlSafety.checkMediaUrl(direct)) {
                    is UrlSafety.Check.Reject ->
                        ExtractResult.Error("Media URL blocked: ${gate.reason}")
                    UrlSafety.Check.Ok -> {
                        // VideoInfo field set varies by library version; prefer title only.
                        val title = runCatching { info.title }.getOrNull()?.takeIf { it.isNotBlank() }
                        val name = title?.let { sanitizeFilename(it) + ".mp4" } ?: "media.mp4"
                        ExtractResult.Direct(
                            url = direct,
                            filename = name,
                            title = title,
                        )
                    }
                }
            } catch (e: Exception) {
                ExtractResult.Error(e.message ?: "Extraction failed")
            }
        }

    override suspend fun updateEngine(): UpdateResult = withContext(Dispatchers.IO) {
        if (!ensureInit()) {
            return@withContext UpdateResult.Failed("Engine not initialized")
        }
        try {
            // Update yt-dlp binary only; never silent in production path.
            YoutubeDL.getInstance().updateYoutubeDL(appContext)
            UpdateResult.Ok
        } catch (e: Exception) {
            UpdateResult.Failed(e.message ?: "Update failed")
        }
    }

    private fun sanitizeFilename(raw: String): String {
        val cleaned = raw.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim().take(80)
        return cleaned.ifBlank { "media" }
    }
}
