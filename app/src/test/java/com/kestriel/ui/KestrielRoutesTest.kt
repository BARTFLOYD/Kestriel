package com.kestriel.ui

import com.google.common.truth.Truth.assertThat
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import kotlinx.serialization.decodeFromString
import org.junit.Test

class KestrielRoutesTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun libraryRoundTrip() {
        val encoded = json.encodeToString(KestrielRoutes.Library)
        val decoded = json.decodeFromString<KestrielRoutes.Library>(encoded)
        assertThat(decoded).isEqualTo(KestrielRoutes.Library)
    }

    @Test
    fun browserRoundTrip() {
        val encoded = json.encodeToString(KestrielRoutes.Browser)
        assertThat(json.decodeFromString<KestrielRoutes.Browser>(encoded))
            .isEqualTo(KestrielRoutes.Browser)
    }

    @Test
    fun primaryOrderStable() {
        assertThat(KestrielRoutes.primary).containsExactly(
            KestrielRoutes.Library,
            KestrielRoutes.Browser,
            KestrielRoutes.Downloads,
            KestrielRoutes.Vault,
        ).inOrder()
    }
}
