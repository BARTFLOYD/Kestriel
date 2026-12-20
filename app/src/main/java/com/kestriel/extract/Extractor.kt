package com.kestriel.extract

/**
 * On-device media extraction (replaces remote Cobalt).
 * Implementations must:
 * - run off the main thread
 * - gate every returned media URL with [com.kestriel.net.UrlSafety.checkMediaUrl]
 * - never store credentials; cookies are caller-supplied per request
 */
interface Extractor {
    /**
     * Resolve a page / post URL to one or more direct media targets.
     * @param pageUrl public https page (X, IG, TikTok, YouTube, …)
     * @param cookies optional Cookie header value from a WebView jar
     */
    suspend fun extract(pageUrl: String, cookies: String? = null): ExtractResult

    /** User-triggered yt-dlp binary update. Never auto-run. */
    suspend fun updateEngine(): UpdateResult
}

sealed class ExtractResult {
    data class Direct(
        val url: String,
        val filename: String?,
        val title: String? = null,
    ) : ExtractResult()

    data class Choices(val items: List<ExtractChoice>) : ExtractResult()

    data class Error(val message: String) : ExtractResult()
}

data class ExtractChoice(
    val label: String,
    val url: String,
    val ext: String? = null,
)

sealed class UpdateResult {
    data object Ok : UpdateResult()
    data class Failed(val message: String) : UpdateResult()
}
