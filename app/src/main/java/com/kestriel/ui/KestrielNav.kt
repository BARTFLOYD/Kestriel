package com.kestriel.ui

import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import kotlinx.serialization.Serializable

/**
 * Type-safe Navigation Compose routes (Kotlin Serialization).
 * Bottom bar: [Library], [Browser], [Downloads], [Vault].
 * More sheet: [Playlists], [Settings].
 */
object KestrielRoutes {
    @Serializable
    data object Library

    @Serializable
    data object Browser

    @Serializable
    data object Downloads

    @Serializable
    data object Vault

    @Serializable
    data object Playlists

    @Serializable
    data object Settings

    /** Primary bottom destinations (order = bar order). */
    val primary = listOf(Library, Browser, Downloads, Vault)

    fun isMore(destination: NavDestination?): Boolean {
        if (destination == null) return false
        return destination.hasRoute<Playlists>() || destination.hasRoute<Settings>()
    }

    fun matches(destination: NavDestination?, route: Any): Boolean {
        if (destination == null) return false
        return when (route) {
            is Library -> destination.hasRoute<Library>()
            is Browser -> destination.hasRoute<Browser>()
            is Downloads -> destination.hasRoute<Downloads>()
            is Vault -> destination.hasRoute<Vault>()
            is Playlists -> destination.hasRoute<Playlists>()
            is Settings -> destination.hasRoute<Settings>()
            else -> false
        }
    }
}
