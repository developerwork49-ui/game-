package com.oddoneout.brainpuzzle.game

import com.oddoneout.brainpuzzle.content.Difficulty
import com.oddoneout.brainpuzzle.content.Level
import kotlin.random.Random

/**
 * "Time Attack" challenge: solve as many puzzles as possible before the clock
 * runs out. Correct answers add time, wrong taps take time away, and puzzles
 * get harder as the run goes on. Draws from the whole level catalog, so new
 * content packs automatically make this mode richer.
 */
object TimeAttack {
    const val START_MS = 60_000L
    const val CORRECT_BONUS_MS = 2_000L
    const val WRONG_PENALTY_MS = 3_000L
    const val MEDIUM_AFTER = 5
    const val HARD_AFTER = 12

    data class State(
        val round: GameState,
        val remainingMs: Long = START_MS,
        val solved: Int = 0,
        val streak: Int = 0,
        val bestStreak: Int = 0,
        val used: Set<String> = emptySet(),
        val finished: Boolean = false,
        val wrongTapSerial: Int = 0,
    )

    fun start(levels: List<Level>, random: Random = Random.Default): State? {
        val first = pickLevel(levels, solved = 0, used = emptySet(), random) ?: return null
        return State(round = GameEngine.start(first, random, timeLimitMs = 0), used = setOf(first.id))
    }

    /** Difficulty ramps up with the number of puzzles solved in this run. */
    fun targetDifficulty(solved: Int): Difficulty = when {
        solved >= HARD_AFTER -> Difficulty.HARD
        solved >= MEDIUM_AFTER -> Difficulty.MEDIUM
        else -> Difficulty.EASY
    }

    fun pickLevel(levels: List<Level>, solved: Int, used: Set<String>, random: Random): Level? {
        if (levels.isEmpty()) return null
        val target = targetDifficulty(solved)
        val fresh = levels.filter { it.id !in used }.ifEmpty { levels }
        val preferred = fresh.filter { it.difficulty == target }
        return (preferred.ifEmpty { fresh }).random(random)
    }

    fun tap(state: State, tileId: Int, levels: List<Level>, random: Random = Random.Default): State {
        if (state.finished) return state
        val (round, result) = GameEngine.tap(state.round, tileId)
        return when (result) {
            TapResult.Ignored -> state
            TapResult.Wrong -> {
                val remaining = (state.remainingMs - WRONG_PENALTY_MS).coerceAtLeast(0)
                state.copy(
                    round = round,
                    remainingMs = remaining,
                    streak = 0,
                    finished = remaining == 0L,
                    wrongTapSerial = state.wrongTapSerial + 1,
                )
            }
            is TapResult.Correct -> {
                val solved = state.solved + 1
                val streak = state.streak + 1
                val used = if (state.used.size >= levels.size) emptySet() else state.used
                val next = pickLevel(levels, solved, used, random) ?: round.level
                state.copy(
                    round = GameEngine.start(next, random, timeLimitMs = 0),
                    remainingMs = state.remainingMs + CORRECT_BONUS_MS,
                    solved = solved,
                    streak = streak,
                    bestStreak = maxOf(state.bestStreak, streak),
                    used = used + next.id,
                )
            }
        }
    }

    fun tick(state: State, deltaMs: Long): State {
        if (state.finished) return state
        val remaining = (state.remainingMs - deltaMs).coerceAtLeast(0)
        return state.copy(remainingMs = remaining, finished = remaining == 0L)
    }
}
