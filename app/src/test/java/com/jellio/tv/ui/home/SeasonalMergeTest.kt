package com.jellio.tv.ui.home

import org.junit.Assert.assertEquals
import org.junit.Test

class SeasonalMergeTest {
    private data class Item(val id: String, val tmdb: String? = null, val played: Boolean = false)

    private fun merge(
        library: List<Item>,
        virtual: List<Item>,
        exclude: Set<String> = emptySet(),
        limit: Int = 24,
    ) = mergeSeasonalItems(library, virtual, exclude, limit, { it.id }, { it.tmdb }, { it.played }).map { it.id }

    @Test fun libraryFirstThenVirtual() {
        assertEquals(listOf("a", "b", "v1", "v2"), merge(listOf(Item("a"), Item("b")), listOf(Item("v1"), Item("v2"))))
    }

    @Test fun dedupesById() {
        assertEquals(listOf("a", "v1"), merge(listOf(Item("a")), listOf(Item("a"), Item("v1"))))
    }

    @Test fun dedupesByTmdbId() {
        assertEquals(listOf("a"), merge(listOf(Item("a", "100")), listOf(Item("v1", "100"))))
    }

    @Test fun playedAndExcludedAreDropped() {
        assertEquals(listOf("c"), merge(listOf(Item("a", played = true), Item("b")), listOf(Item("c")), exclude = setOf("b")))
    }

    @Test fun capsResult() {
        val lib = (1..20).map { Item("l$it") }
        val virt = (1..20).map { Item("v$it") }
        val result = merge(lib, virt, limit = 24)
        assertEquals(24, result.size)
        assertEquals("v4", result.last())
    }

    @Test fun oneSourceEmpty() {
        assertEquals(listOf("a"), merge(listOf(Item("a")), emptyList()))
        assertEquals(listOf("v"), merge(emptyList(), listOf(Item("v"))))
        assertEquals(emptyList<String>(), merge(emptyList(), emptyList()))
    }
}
