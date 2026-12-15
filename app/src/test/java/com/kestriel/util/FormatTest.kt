package com.kestriel.util

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class FormatTest {
    @Test
    fun bytesScales() {
        assertThat(Format.bytes(500)).isEqualTo("500 B")
        assertThat(Format.bytes(2048)).contains("KB")
        assertThat(Format.bytes(5L * 1024 * 1024)).contains("MB")
    }

    @Test
    fun durationFormats() {
        assertThat(Format.durationMs(0)).isEqualTo("0:00")
        assertThat(Format.durationMs(65_000)).isEqualTo("1:05")
        assertThat(Format.durationMs(3_661_000)).isEqualTo("1:01:01")
    }
}
