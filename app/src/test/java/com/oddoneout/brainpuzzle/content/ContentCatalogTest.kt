package com.oddoneout.brainpuzzle.content

import com.oddoneout.brainpuzzle.TestFixtures.pack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentCatalogTest {

    @Test
    fun `packs are ordered by order then id and levels flattened`() {
        val catalog = ContentCatalog.build(
            listOf(
                pack("b", order = 20, levelIds = listOf("b-1", "b-2")),
                pack("a", order = 10, levelIds = listOf("a-1")),
                pack("c", order = 20, levelIds = listOf("c-1")),
            ),
        )
        assertEquals(listOf("a", "b", "c"), catalog.packs.map { it.id })
        assertEquals(listOf("a-1", "b-1", "b-2", "c-1"), catalog.levels.map { it.id })
        assertEquals(3, catalog.displayNumber("b-2"))
        assertEquals("c-1", catalog.next("b-2")?.id)
        assertNull(catalog.next("c-1"))
        assertEquals("a-1", catalog.previous("b-1")?.id)
    }

    @Test
    fun `newest version of a pack wins (downloaded update replaces bundled pack)`() {
        val catalog = ContentCatalog.build(
            listOf(
                pack("a", order = 10, version = 1, levelIds = listOf("a-1")),
                pack("a", order = 10, version = 2, levelIds = listOf("a-1", "a-2")),
            ),
        )
        assertEquals(1, catalog.packs.size)
        assertEquals(2, catalog.pack("a")!!.version)
        assertEquals(listOf("a-1", "a-2"), catalog.levels.map { it.id })
    }

    @Test
    fun `a new pack can be inserted between existing ones`() {
        val catalog = ContentCatalog.build(
            listOf(
                pack("first", order = 10, levelIds = listOf("first-1")),
                pack("last", order = 20, levelIds = listOf("last-1")),
                pack("middle", order = 15, levelIds = listOf("middle-1")),
            ),
        )
        assertEquals(listOf("first-1", "middle-1", "last-1"), catalog.levels.map { it.id })
    }

    @Test
    fun `duplicate level ids across packs are dropped with an issue`() {
        val catalog = ContentCatalog.build(
            listOf(
                pack("a", order = 10, levelIds = listOf("x-1")),
                pack("b", order = 20, levelIds = listOf("x-1", "b-1")),
            ),
        )
        assertEquals(listOf("x-1", "b-1"), catalog.levels.map { it.id })
        assertEquals("a", catalog.level("x-1")!!.packId)
        assertTrue(catalog.issues.single().contains("already used"))
    }
}
