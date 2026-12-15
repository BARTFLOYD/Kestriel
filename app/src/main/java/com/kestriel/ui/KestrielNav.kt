package com.kestriel.ui

/**
 * Type-safe-ish route constants for Navigation Compose.
 * Bottom bar: [Library], [Browser], [Downloads], [Vault].
 * More sheet: [Playlists], [Settings].
 */
object KestrielRoutes {
    const val Library = "library"
    const val Browser = "browser"
    const val Downloads = "downloads"
    const val Vault = "vault"
    const val Playlists = "playlists"
    const val Settings = "settings"

    val primary = listOf(Library, Browser, Downloads, Vault)
    val more = listOf(Playlists, Settings)

    fun isMore(route: String?): Boolean = route in more
}
