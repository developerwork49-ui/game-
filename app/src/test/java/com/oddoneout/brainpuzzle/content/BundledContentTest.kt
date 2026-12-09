package com.oddoneout.brainpuzzle.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Validates every content pack shipped in `src/main/assets/content/packs`.
 * This runs as part of `./gradlew test` (and therefore before every release
 * build in docs/RELEASE.md), so a typo in a level can never reach players.
 */
class BundledContentTest {

    private val packDir = listOf(
        File("src/main/assets/content/packs"),
        File("app/src/main/assets/content/packs"),
    ).first { it.isDirectory }

    private val files = packDir.listFiles { f -> f.extension == "json" }!!.sortedBy { it.name }
    private val results = files.map { it to ContentParser.parse(it.readText(), it.name) }
    private val catalog = ContentCatalog.build(results.mapNotNull { it.second.pack })

    @Test
    fun `every bundled pack parses without any issue`() {
        assertTrue("no packs found in $packDir", files.isNotEmpty())
        val problems = results.flatMap { it.second.issues }
        if (problems.isNotEmpty()) fail("Content problems:\n" + problems.joinToString("\n"))
        assertTrue(catalog.issues.toString(), catalog.issues.isEmpty())
    }

    @Test
    fun `pack ids match file names and orders are unique`() {
        results.forEach { (file, result) ->
            val pack = result.pack!!
            assertTrue("${file.name} should end with '-${pack.id}.json'", file.name.endsWith("${pack.id}.json"))
        }
        val orders = catalog.packs.map { it.order }
        assertEquals("pack orders must be unique", orders.size, orders.toSet().size)
    }

    @Test
    fun `level ids are prefixed with their pack id and globally unique`() {
        val ids = catalog.levels.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        catalog.levels.forEach { assertTrue("${it.id} should start with ${it.packId}-", it.id.startsWith(it.packId + "-")) }
    }

    @Test
    fun `there is enough content across all difficulties`() {
        assertTrue("expected at least 60 levels, got ${catalog.levels.size}", catalog.levels.size >= 60)
        Difficulty.entries.forEach { d ->
            assertTrue("need at least 10 $d levels", catalog.levels.count { it.difficulty == d } >= 10)
        }
        assertEquals("first level should be easy", Difficulty.EASY, catalog.levels.first().difficulty)
    }

    @Test
    fun `board size matches difficulty`() {
        catalog.levels.forEach { level ->
            val allowed = when (level.difficulty) {
                Difficulty.EASY -> setOf(4)
                Difficulty.MEDIUM -> setOf(6)
                Difficulty.HARD -> setOf(9, 12)
            }
            assertTrue("${level.id}: ${level.tileCount} tiles for ${level.difficulty}", level.tileCount in allowed)
        }
    }

    @Test
    fun `category levels do not repeat an item`() {
        catalog.levels.filter { level -> level.common.toSet().size > 1 }.forEach { level ->
            assertEquals("${level.id} repeats a common tile", level.common.size, level.common.toSet().size)
        }
    }

    @Test
    fun `explanations are written for players`() {
        catalog.levels.forEach { level ->
            val text = level.explanation.resolve("en")
            assertTrue("${level.id}: explanation too short", text.length >= 12)
            assertTrue("${level.id}: explanation should end with punctuation", text.last() in ".!?")
        }
    }

    @Test
    fun `emoji are old enough to render on every supported device`() {
        // minSdk 26 (Android 8.0) ships Emoji 5.0. Block ranges added in Emoji 11+.
        val blocked = listOf(
            0x1F94D..0x1F94F, 0x1F96C..0x1F97F, 0x1F998..0x1F9BF, 0x1F9C1..0x1F9CF,
            0x1F9E7..0x1F9FF, 0x1FA00..0x1FAFF, 0x1F6D5..0x1F6DF, 0x1F6F9..0x1F6FF,
            0x1F7E0..0x1F7EB, 0x1F90C..0x1F90F, 0x1F93F..0x1F93F, 0x265F..0x265F, 0x267E..0x267E,
        )
        catalog.levels.forEach { level ->
            (level.common + level.odd).filterIsInstance<TileSpec.Emoji>().forEach { tile ->
                tile.glyph.codePoints().forEach { cp ->
                    assertTrue(
                        "${level.id}: emoji U+%X is too new for older devices".format(cp),
                        blocked.none { cp in it },
                    )
                }
            }
        }
    }
}
