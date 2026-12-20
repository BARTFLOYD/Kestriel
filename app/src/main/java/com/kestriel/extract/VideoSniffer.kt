package com.kestriel.extract

import android.webkit.WebResourceRequest
import java.util.concurrent.ConcurrentHashMap

/**
 * Collects candidate media URLs seen by a Browser WebView via shouldInterceptRequest.
 * Browser-tab only; does not download — caller confirms then enqueues.
 */
class VideoSniffer {
    private val seen = ConcurrentHashMap.newKeySet<String>()

    fun onRequest(request: WebResourceRequest?): String? {
        val url = request?.url?.toString() ?: return null
        if (!looksLikeMedia(url)) return null
        if (!seen.add(url)) return null
        return url
    }

    fun snapshot(): List<String> = seen.toList().sorted()

    fun clear() {
        seen.clear()
    }

    companion object {
        private val MEDIA_HINT = Regex(
            pattern = """(?i)\.(mp4|m3u8|m4a|webm|mkv|mov|mp3|aac)(\?|#|$)""",
        )
        private val MIME_HINT = Regex(
            pattern = """(?i)(video/|audio/|application/vnd\.apple\.mpegurl|application/x-mpegURL)""",
        )

        fun looksLikeMedia(url: String): Boolean {
            val u = url.trim()
            if (!u.startsWith("https://", ignoreCase = true)) return false
            if (MEDIA_HINT.containsMatchIn(u)) return true
            // Common CDN patterns without extension in path
            if (u.contains("googlevideo.com", ignoreCase = true)) return true
            if (u.contains("video.twimg.com", ignoreCase = true)) return true
            if (u.contains("cdninstagram.com", ignoreCase = true) && u.contains("video", ignoreCase = true)) return true
            return false
        }
    }
}
