package com.oddoneout.brainpuzzle.content

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentParserTest {

    private fun pack(levels: String, header: String = "") = """
        { "schema": 1, "id": "demo", "title": "Demo" $header, "levels": [ $levels ] }
    """.trimIndent()

    private val validLevel = """
        { "id": "demo-1", "difficulty": "easy", "common": ["🍎","🍌","🍇"], "odd": "🥕", "explain": "Vegetable." }
    """

    @Test
    fun `parses a minimal pack with defaults`() {
        val result = ContentParser.parse(pack(validLevel))
        assertTrue(result.issues.toString(), result.isClean)
        val p = result.pack!!
        assertEquals("demo", p.id)
        assertEquals(1, p.version)
        assertEquals(1, p.levels.size)
        val level = p.levels.single()
        assertEquals(Difficulty.EASY, level.difficulty)
        assertEquals(4, level.tileCount)
        assertEquals(TileSpec.Emoji("🥕"), level.odd)
        assertNull(level.prompt)
        assertEquals("demo", level.packId)
    }

    @Test
    fun `repeat shorthand expands to identical tiles`() {
        val level = """
            { "id": "r-1", "difficulty": "hard",
              "repeat": { "tile": { "shape": "star", "color": "#FFC845", "count": 2 }, "count": 8 },
              "odd": { "shape": "star", "color": "#FFC845", "count": 2, "rotate": 180 },
              "explain": "Upside down." }
        """
        val p = ContentParser.parse(pack(level)).pack!!
        val l = p.levels.single()
        assertEquals(9, l.tileCount)
        val common = l.common.first() as TileSpec.Shape
        assertEquals(ShapeKind.STAR, common.shape)
        assertEquals(0xFFFFC845, common.color)
        assertEquals(2, common.count)
        assertEquals(180f, (l.odd as TileSpec.Shape).style.rotation)
    }

    @Test
    fun `text and image tiles and style fields parse`() {
        val level = """
            { "id": "t-1", "difficulty": "medium",
              "common": [{ "text": "b", "color": "#112233" }, { "text": "b" }, { "image": "images/a.webp" },
                         { "emoji": "🐟", "flipX": true, "scale": 0.8, "alpha": 0.5, "bg": "#80FFFFFF" }, "🐟"],
              "odd": { "text": "d" },
              "explain": { "en": "A d.", "es": "Una d." },
              "prompt": "Look!",
              "timeLimit": 20 }
        """
        val result = ContentParser.parse(pack(level))
        assertTrue(result.issues.toString(), result.isClean)
        val l = result.pack!!.levels.single()
        assertEquals(TileSpec.Text("b", 0xFF112233), l.common[0])
        assertEquals(TileSpec.Image("images/a.webp"), l.common[2])
        val fish = l.common[3] as TileSpec.Emoji
        assertTrue(fish.style.flipX)
        assertEquals(0.8f, fish.style.scale)
        assertEquals(0x80FFFFFF, fish.style.background)
        assertEquals("Una d.", l.explanation.resolve("es"))
        assertEquals("A d.", l.explanation.resolve("fr")) // falls back to English
        assertEquals(20, l.timeLimitSeconds)
        assertEquals("Look!", l.prompt?.resolve("en"))
    }

    @Test
    fun `newer schema is rejected so old apps ignore content they cannot show`() {
        val result = ContentParser.parse("""{ "schema": 99, "id": "x", "title": "X", "levels": [] }""")
        assertNull(result.pack)
        assertTrue(result.issues.single().contains("newer app"))
    }

    @Test
    fun `invalid json is reported not thrown`() {
        val result = ContentParser.parse("{ not json")
        assertNull(result.pack)
        assertEquals(1, result.issues.size)
    }

    @Test
    fun `bad level is skipped but the rest of the pack survives`() {
        val bad = """{ "id": "demo-2", "difficulty": "easy", "common": ["🍎","🍌"], "odd": "🥕", "explain": "x" }"""
        val result = ContentParser.parse(pack("$validLevel, $bad"))
        assertNotNull(result.pack)
        assertEquals(listOf("demo-1"), result.pack!!.levels.map { it.id })
        assertTrue(result.issues.single().contains("3 tiles"))
        assertFalse(result.isClean)
    }

    @Test
    fun `odd identical to common is rejected`() {
        val lvl = """{ "id": "same", "difficulty": "easy", "repeat": { "tile": "🍎", "count": 3 }, "odd": "🍎", "explain": "x" }"""
        assertTrue(ContentParser.parse(pack("$validLevel, $lvl")).issues.single().contains("identical"))
    }

    @Test
    fun `unknown shape, bad colour, unknown difficulty, duplicates and missing explain are rejected`() {
        val cases = listOf(
            """{ "id": "a", "difficulty": "easy", "repeat": { "tile": { "shape": "blob", "color": "#fff000" }, "count": 3 }, "odd": "🍎", "explain": "x" }""" to "unknown shape",
            """{ "id": "b", "difficulty": "easy", "repeat": { "tile": { "shape": "star", "color": "red" }, "count": 3 }, "odd": "🍎", "explain": "x" }""" to "bad colour",
            """{ "id": "c", "difficulty": "insane", "common": ["1","2","3"], "odd": "4", "explain": "x" }""" to "unknown difficulty",
            """{ "id": "d", "difficulty": "easy", "common": ["1","2","3"], "odd": "4" }""" to "missing \"explain\"",
            """{ "id": "e", "difficulty": "easy", "common": ["1","2","3"], "odd": { "image": "../secret" }, "explain": "x" }""" to "invalid image path",
            """{ "id": "Bad Id", "difficulty": "easy", "common": ["1","2","3"], "odd": "4", "explain": "x" }""" to "must match",
        )
        for ((json, expected) in cases) {
            val issues = ContentParser.parse(pack("$validLevel, $json")).issues
            assertTrue("expected '$expected' in $issues", issues.any { it.contains(expected) })
        }
        val dup = ContentParser.parse(pack("$validLevel, $validLevel")).issues
        assertTrue(dup.single().contains("duplicate"))
    }

    @Test
    fun `colour parsing`() {
        assertEquals(0xFF6C4DF6, ContentParser.parseColor("#6C4DF6"))
        assertEquals(0x806C4DF6, ContentParser.parseColor("#806C4DF6"))
        assertNull(ContentParser.parseColor("#12345"))
        assertNull(ContentParser.parseColor("#GGGGGG"))
    }
}
