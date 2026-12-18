package com.kestriel.download

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class MultiRangePlanTest {
    @Test
    fun singleWhenSmall() {
        assertThat(chooseConnectionCount(1_000_000, true)).isEqualTo(1)
        assertThat(chooseConnectionCount(10_000_000, false)).isEqualTo(1)
    }

    @Test
    fun multiWhenLargeAndAcceptRanges() {
        val n = chooseConnectionCount(20L * 1024 * 1024, true)
        assertThat(n).isGreaterThan(1)
        assertThat(n).isAtMost(MAX_CONNECTIONS)
    }

    @Test
    fun rangesCoverWholeFile() {
        val total = 10_000_000L
        val ranges = planRanges(total, 4)
        assertThat(ranges).hasSize(4)
        assertThat(ranges.first().start).isEqualTo(0)
        assertThat(ranges.last().endInclusive).isEqualTo(total - 1)
        // contiguous
        for (i in 0 until ranges.lastIndex) {
            assertThat(ranges[i].endInclusive + 1).isEqualTo(ranges[i + 1].start)
        }
        assertThat(ranges.sumOf { it.length }).isEqualTo(total)
    }
}
