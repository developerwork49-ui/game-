package com.oddoneout.brainpuzzle.game

import com.oddoneout.brainpuzzle.TestFixtures.level
import com.oddoneout.brainpuzzle.TestFixtures.pack
import com.oddoneout.brainpuzzle.content.ContentCatalog
import com.oddoneout.brainpuzzle.content.Difficulty
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ScoringTest {

    @Test
    fun `instant perfect answer gets base plus full bonus and three stars`() {
        val o = Scoring.evaluate(Difficulty.EASY, elapsedMs = 0, mistakes = 0, hintsUsed = 0)
        assertEquals(150, o.points)
        assertEquals(3, o.stars)
        assertEquals(50, o.speedBonus)
    }

    @Test
    fun `speed bonus shrinks to zero at twice par time`() {
        val par = Scoring.rules(Difficulty.MEDIUM).parSeconds * 1000L
        assertEquals(50, Scoring.evaluate(Difficulty.MEDIUM, par, 0, 0).speedBonus)
        assertEquals(0, Scoring.evaluate(Difficulty.MEDIUM, par * 2, 0, 0).speedBonus)
        assertEquals(200, Scoring.evaluate(Difficulty.MEDIUM, par * 5, 0, 0).points)
    }

    @Test
    fun `slow but flawless gets two stars`() {
        val par = Scoring.rules(Difficulty.HARD).parSeconds * 1000L
        assertEquals(3, Scoring.evaluate(Difficulty.HARD, par * 2, 0, 0).stars)
        assertEquals(2, Scoring.evaluate(Difficulty.HARD, par * 2 + 1, 0, 0).stars)
    }

    @Test
    fun `mistakes and hints cost points and stars but never below the floor`() {
        val one = Scoring.evaluate(Difficulty.HARD, 0, mistakes = 1, hintsUsed = 0)
        assertEquals(300 + 150 - 75, one.points)
        assertEquals(2, one.stars)
        val hint = Scoring.evaluate(Difficulty.HARD, 0, mistakes = 0, hintsUsed = 1)
        assertEquals(2, hint.stars)
        assertEquals(300 + 150 - 60, hint.points)
        val many = Scoring.evaluate(Difficulty.HARD, 999_999, mistakes = 8, hintsUsed = 3)
        assertEquals(30, many.points)
        assertEquals(1, many.stars)
    }

    @Test
    fun `points are always multiples of five`() {
        for (d in Difficulty.entries) for (t in 0L..40_000L step 777) for (m in 0..3) {
            assertEquals(0, Scoring.evaluate(d, t, m, 0).points % 5)
        }
    }

    @Test
    fun `easy levels are untimed, others timed, overridable per level`() {
        assertEquals(0L, Scoring.timeLimitMs(level("e", Difficulty.EASY)))
        assertEquals(30_000L, Scoring.timeLimitMs(level("m", Difficulty.MEDIUM, commonCount = 5)))
        assertEquals(45_000L, Scoring.timeLimitMs(level("h", Difficulty.HARD, commonCount = 8)))
        assertEquals(60_000L, Scoring.timeLimitMs(level("h2", Difficulty.HARD, commonCount = 11, timeLimit = 60)))
        assertEquals(0L, Scoring.timeLimitMs(level("m0", Difficulty.MEDIUM, commonCount = 5, timeLimit = 0)))
    }
}

class GameEngineTest {
    private val lvl = level("l1", Difficulty.MEDIUM, commonCount = 5)

    @Test
    fun `start shuffles tiles and has exactly one odd tile`() {
        val s = GameEngine.start(lvl, Random(1))
        assertEquals(6, s.tiles.size)
        assertEquals(1, s.tiles.count { it.isOdd })
        assertEquals((0 until 6).toList(), s.tiles.map { it.id })
        val positions = (1..20).map { seed -> GameEngine.start(lvl, Random(seed)).tiles.indexOfFirst { it.isOdd } }.toSet()
        assertTrue("odd tile should move around between rounds", positions.size > 1)
    }

    @Test
    fun `wrong tap eliminates tile, counts a mistake and allows another attempt`() {
        val s = GameEngine.start(lvl, Random(2))
        val wrong = s.tiles.first { !it.isOdd }.id
        val (after, result) = GameEngine.tap(s, wrong)
        assertEquals(TapResult.Wrong, result)
        assertEquals(1, after.mistakes)
        assertTrue(wrong in after.eliminated)
        assertEquals(Phase.PLAYING, after.phase)
        assertEquals(1, after.wrongTapSerial)
        // tapping the same tile again does nothing
        val (again, r2) = GameEngine.tap(after, wrong)
        assertEquals(TapResult.Ignored, r2)
        assertSame(after, again)
    }

    @Test
    fun `correct tap solves with scored outcome`() {
        var s = GameEngine.start(lvl, Random(3))
        s = GameEngine.tick(s, 5_000)
        s = GameEngine.tap(s, s.tiles.first { !it.isOdd }.id).first
        val (solved, result) = GameEngine.tap(s, s.oddTileId)
        assertTrue(result is TapResult.Correct)
        assertEquals(Phase.SOLVED, solved.phase)
        assertEquals(Scoring.evaluate(Difficulty.MEDIUM, 5_000, 1, 0), solved.outcome)
        // no further interaction after solving
        assertEquals(TapResult.Ignored, GameEngine.tap(solved, solved.tiles.first().id).second)
        assertSame(solved, GameEngine.tick(solved, 99_000))
    }

    @Test
    fun `timer runs out on timed levels only`() {
        val timed = GameEngine.start(lvl, Random(4))
        assertEquals(Phase.PLAYING, GameEngine.tick(timed, 29_999).phase)
        val up = GameEngine.tick(timed, 30_000)
        assertEquals(Phase.TIME_UP, up.phase)
        assertEquals(0L, up.remainingMs)
        assertEquals(TapResult.Ignored, GameEngine.tap(up, up.oddTileId).second)

        val untimed = GameEngine.start(level("e1"), Random(4))
        assertEquals(Phase.PLAYING, GameEngine.tick(untimed, 10_000_000).phase)
    }

    @Test
    fun `hints remove wrong tiles but always leave at least one decoy`() {
        var s = GameEngine.start(lvl, Random(5))
        var used = 0
        while (s.canHint) {
            s = GameEngine.hint(s, Random(used))
            used++
        }
        assertEquals(4, used) // 5 decoys -> 4 removed, 1 left
        assertEquals(4, s.hintsUsed)
        assertFalse(s.oddTileId in s.eliminated)
        assertEquals(s.hinted, s.eliminated)
        assertSame(s, GameEngine.hint(s))
    }
}

class TimeAttackTest {
    private val levels = listOf(
        level("e1"), level("e2"), level("e3"),
        level("m1", Difficulty.MEDIUM, commonCount = 5),
        level("h1", Difficulty.HARD, commonCount = 8),
    )

    @Test
    fun `correct answers add time and advance, wrong answers cost time`() {
        val start = TimeAttack.start(levels, Random(1))!!
        assertEquals(0L, start.round.timeLimitMs)
        val correct = TimeAttack.tap(start, start.round.oddTileId, levels, Random(2))
        assertEquals(1, correct.solved)
        assertEquals(TimeAttack.START_MS + TimeAttack.CORRECT_BONUS_MS, correct.remainingMs)
        assertEquals(1, correct.streak)

        val wrongId = correct.round.tiles.first { !it.isOdd }.id
        val wrong = TimeAttack.tap(correct, wrongId, levels)
        assertEquals(correct.remainingMs - TimeAttack.WRONG_PENALTY_MS, wrong.remainingMs)
        assertEquals(0, wrong.streak)
        assertEquals(1, wrong.bestStreak)
    }

    @Test
    fun `run finishes when time runs out`() {
        val s = TimeAttack.start(levels, Random(1))!!
        val done = TimeAttack.tick(s, TimeAttack.START_MS + 5)
        assertTrue(done.finished)
        assertEquals(0L, done.remainingMs)
        assertSame(done, TimeAttack.tap(done, done.round.oddTileId, levels))
    }

    @Test
    fun `difficulty ramps with progress`() {
        assertEquals(Difficulty.EASY, TimeAttack.targetDifficulty(0))
        assertEquals(Difficulty.MEDIUM, TimeAttack.targetDifficulty(TimeAttack.MEDIUM_AFTER))
        assertEquals(Difficulty.HARD, TimeAttack.targetDifficulty(TimeAttack.HARD_AFTER))
        val pick = TimeAttack.pickLevel(levels, TimeAttack.HARD_AFTER, emptySet(), Random(0))
        assertEquals("h1", pick?.id)
    }

    @Test
    fun `never gets stuck when every level has been used`() {
        var s = TimeAttack.start(levels, Random(9))!!
        repeat(30) { i -> s = TimeAttack.tap(s, s.round.oddTileId, levels, Random(i)) }
        assertEquals(30, s.solved)
        assertNull(TimeAttack.start(emptyList()))
    }
}

class ProgressTest {
    private val catalog = ContentCatalog.build(
        listOf(
            pack("a", order = 10, levelIds = listOf("a-1", "a-2", "a-3")),
            pack("b", order = 20, levelIds = listOf("b-1", "b-2")),
        ),
    )
    private fun outcome(points: Int, stars: Int) = Scoring.Outcome(points, stars, 100, 0, 0)

    @Test
    fun `levels unlock one after another`() {
        var p = Progress()
        assertTrue(ProgressRules.isUnlocked(catalog, p, "a-1"))
        assertFalse(ProgressRules.isUnlocked(catalog, p, "a-2"))
        assertEquals("a-1", ProgressRules.continueLevel(catalog, p)?.id)
        p = ProgressRules.applyResult(p, "a-1", outcome(100, 2)).progress
        assertTrue(ProgressRules.isUnlocked(catalog, p, "a-2"))
        assertFalse(ProgressRules.isUnlocked(catalog, p, "a-3"))
        assertEquals("a-2", ProgressRules.continueLevel(catalog, p)?.id)
        assertFalse(ProgressRules.isUnlocked(catalog, p, "unknown"))
    }

    @Test
    fun `best results are kept and totals do not grow by replaying`() {
        var p = Progress()
        p = ProgressRules.applyResult(p, "a-1", outcome(120, 2)).progress
        val replay = ProgressRules.applyResult(p, "a-1", outcome(90, 1))
        assertFalse(replay.isNewBest)
        assertFalse(replay.firstClear)
        assertEquals(LevelRecord(120, 2), replay.progress.records["a-1"])
        val better = ProgressRules.applyResult(replay.progress, "a-1", outcome(150, 3))
        assertTrue(better.isNewBest)
        assertEquals(150, ProgressRules.totalScore(catalog, better.progress))
        assertEquals(3, ProgressRules.totalStars(catalog, better.progress))
    }

    @Test
    fun `first three-star clear earns a hint, capped at the maximum`() {
        var p = Progress(hints = 1)
        val first = ProgressRules.applyResult(p, "a-1", outcome(150, 3))
        assertTrue(first.earnedHint)
        assertEquals(2, first.progress.hints)
        val again = ProgressRules.applyResult(first.progress, "a-1", outcome(150, 3))
        assertFalse("no repeat reward", again.earnedHint)
        p = Progress(hints = Progress.MAX_HINTS)
        assertFalse(ProgressRules.applyResult(p, "a-2", outcome(150, 3)).earnedHint)
    }

    @Test
    fun `spending hints`() {
        assertEquals(2, ProgressRules.spendHint(Progress(hints = 3))?.hints)
        assertNull(ProgressRules.spendHint(Progress(hints = 0)))
    }

    @Test
    fun `a pack added in an update unlocks for returning players`() {
        var p = Progress()
        listOf("a-1", "a-2", "a-3", "b-1", "b-2").forEach { p = ProgressRules.applyResult(p, it, outcome(100, 3)).progress }
        assertNull(ProgressRules.continueLevel(catalog, p))
        val updated = ContentCatalog.build(
            catalog.packs + pack("c", order = 30, levelIds = listOf("c-1", "c-2")),
        )
        assertEquals("c-1", ProgressRules.continueLevel(updated, p)?.id)
        // A pack inserted in the middle is also immediately playable, and later packs stay unlocked.
        val inserted = ContentCatalog.build(catalog.packs + pack("mid", order = 15, levelIds = listOf("mid-1", "mid-2")))
        assertTrue(ProgressRules.isUnlocked(inserted, p, "mid-1"))
        assertFalse(ProgressRules.isUnlocked(inserted, p, "mid-2"))
        assertTrue(ProgressRules.isUnlocked(inserted, p, "b-2"))
    }

    @Test
    fun `time attack best only goes up`() {
        val p = ProgressRules.recordTimeAttack(Progress(), 7)
        assertEquals(7, p.timeAttackBest)
        assertEquals(7, ProgressRules.recordTimeAttack(p, 3).timeAttackBest)
    }

    @Test
    fun `codec round-trips and tolerates garbage`() {
        val p = Progress(
            records = mapOf("a-1" to LevelRecord(150, 3), "b-2" to LevelRecord(40, 1)),
            hints = 4,
            timeAttackBest = 12,
        )
        assertEquals(p, ProgressCodec.decode(ProgressCodec.encode(p)))
        assertEquals(Progress(), ProgressCodec.decode(null))
        assertEquals(Progress(), ProgressCodec.decode("{{{"))
        val tampered = """{"v":1,"hints":99,"levels":{"x":{"score":-5,"stars":7},"y":"bad"},"future":true}"""
        val decoded = ProgressCodec.decode(tampered)
        assertEquals(Progress.MAX_HINTS, decoded.hints)
        assertEquals(LevelRecord(0, 3), decoded.records["x"])
        assertFalse("y" in decoded.records)
    }
}
