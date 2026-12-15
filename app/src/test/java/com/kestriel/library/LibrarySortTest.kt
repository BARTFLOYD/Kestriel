
package com.kestriel.library

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LibrarySortTest {
    data class Item(val name: String, val addedAt: Long, val favorite: Boolean)

    @Test
    fun sortNameAscDesc() {
        val list = listOf(
            Item("b", 2, false),
            Item("a", 3, true),
            Item("c", 1, false),
        )
        val byName = list.sortedBy { it.name }
        assertThat(byName.map { it.name }).containsExactly("a", "b", "c").inOrder()
        assertThat(byName.reversed().map { it.name }).containsExactly("c", "b", "a").inOrder()
    }

    @Test
    fun filterFavoritesAndQuery() {
        val list = listOf(
            Item("Song One", 1, true),
            Item("Song Two", 2, false),
            Item("Clip", 3, true),
        )
        val q = "song"
        val out = list.filter {
            it.name.contains(q, true) && it.favorite
        }
        assertThat(out.map { it.name }).containsExactly("Song One")
    }
}
