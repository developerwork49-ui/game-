package com.oddoneout.brainpuzzle.game

import com.oddoneout.brainpuzzle.content.Difficulty
import com.oddoneout.brainpuzzle.content.Level
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * All tuning numbers for scoring and timing in one place.
 *
 *  - Base points grow with difficulty.
 *  - Speed bonus: up to +50% of base, shrinking linearly to 0 at 2x par time.
 *  - Each wrong tap costs 25% of base; each hint costs 20% of base.
 *    A solved level is always worth at least 10% of base.
 *  - Stars: 3 = no mistakes, no hints, within 2x par. 2 = at most one slip
 *    (a hint counts as a slip). 1 = solved.
 *  - Easy levels have no countdown; medium and hard do (overridable per level).
 */
object Scoring {

    data class Rules(val basePoints: Int, val parSeconds: Int, val defaultTimeLimitSeconds: Int)

    fun rules(difficulty: Difficulty): Rules = when (difficulty) {
        Difficulty.EASY -> Rules(basePoints = 100, parSeconds = 8, defaultTimeLimitSeconds = 0)
        Difficulty.MEDIUM -> Rules(basePoints = 200, parSeconds = 12, defaultTimeLimitSeconds = 30)
        Difficulty.HARD -> Rules(basePoints = 300, parSeconds = 18, defaultTimeLimitSeconds = 45)
    }

    /** Time limit in milliseconds, or 0 when the level is untimed. */
    fun timeLimitMs(level: Level): Long =
        (level.timeLimitSeconds ?: rules(level.difficulty).defaultTimeLimitSeconds) * 1000L

    data class Outcome(
        val points: Int,
        val stars: Int,
        val basePoints: Int,
        val speedBonus: Int,
        val penalty: Int,
    )

    fun evaluate(difficulty: Difficulty, elapsedMs: Long, mistakes: Int, hintsUsed: Int): Outcome {
        val r = rules(difficulty)
        val parMs = r.parSeconds * 1000.0
        val speedFraction = (1.0 - elapsedMs / (parMs * 2)).coerceIn(0.0, 1.0)
        val speedBonus = roundTo5(r.basePoints * 0.5 * speedFraction)
        val penalty = roundTo5(r.basePoints * (0.25 * mistakes + 0.20 * hintsUsed))
        val floor = roundTo5(r.basePoints * 0.10)
        val points = max(floor, r.basePoints + speedBonus - penalty)

        val slips = mistakes + hintsUsed
        val stars = when {
            slips == 0 && elapsedMs <= parMs * 2 -> 3
            slips <= 1 -> 2
            else -> 1
        }
        return Outcome(points, stars, r.basePoints, speedBonus, penalty)
    }

    private fun roundTo5(value: Double): Int = ((value / 5.0).roundToInt() * 5)
}
