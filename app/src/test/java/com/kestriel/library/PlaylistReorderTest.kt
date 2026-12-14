package com.kestriel.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

/**
 * Pure index math for playlist reorder (mirrors LibraryRepository.reorderPlaylist).
 */
class PlaylistReorderTest {
    @Test
    fun movesItemUpAndDown() {
        val list = mutableListOf("a", "b", "c", "d")
        fun move(from: Int, to: Int) {
            val item = list.removeAt(from)
            list.add(to, item)
        }
        move(2, 0)
        assertThat(list).containsExactly("c", "a", "b", "d").inOrder()
        move(0, 3)
        assertThat(list).containsExactly("a", "b", "d", "c").inOrder()
    }
}
