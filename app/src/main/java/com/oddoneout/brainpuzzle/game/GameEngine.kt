package com.oddoneout.brainpuzzle.game

import com.oddoneout.brainpuzzle.content.Level
import com.oddoneout.brainpuzzle.content.TileSpec
import kotlin.random.Random

/** One tile on the board. [id] is stable for the life of a round. */
data class BoardTile(val id: Int, val spec: TileSpec, val isOdd: Boolean)

enum class Phase { PLAYING, SOLVED, TIME_UP }

/**
 * Immutable state of one round of one level. All transitions go through
 * [GameEngine], which makes the rules easy to test and reason about.
 */
data class GameState(
    val level: Level,
    val tiles: List<BoardTile>,
    val phase: Phase = Phase.PLAYING,
    /** Tiles ruled out by a wrong tap or a hint; they can't be tapped again. */
    val eliminated: Set<Int> = emptySet(),
    /** Subset of [eliminated] that came from hints (drawn differently). */
    val hinted: Set<Int> = emptySet(),
    val mistakes: Int = 0,
    val hintsUsed: Int = 0,
    val elapsedMs: Long = 0,
    val timeLimitMs: Long = 0,
    val outcome: Scoring.Outcome? = null,
    /** Increments on every wrong tap so the UI can replay a shake animation. */
    val lastWrongTileId: Int? = null,
    val wrongTapSerial: Int = 0,
) {
    val oddTileId: Int get() = tiles.first { it.isOdd }.id
    val isTimed: Boolean get() = timeLimitMs > 0
    val remainingMs: Long get() = if (isTimed) (timeLimitMs - elapsedMs).coerceAtLeast(0) else 0

    /** A hint is possible while at least two non-odd tiles are still in play. */
    val canHint: Boolean
        get() = phase == Phase.PLAYING && tiles.count { !it.isOdd && it.id !in eliminated } >= 2
}

sealed interface TapResult {
    data object Ignored : TapResult
    data object Wrong : TapResult
    data class Correct(val outcome: Scoring.Outcome) : TapResult
}

object GameEngine {

    /** Starts a fresh round with the tiles shuffled. */
    fun start(level: Level, random: Random = Random.Default, timeLimitMs: Long = Scoring.timeLimitMs(level)): GameState {
        val specs = level.common.map { it to false } + (level.odd to true)
        val tiles = specs.shuffled(random).mapIndexed { i, (spec, odd) -> BoardTile(i, spec, odd) }
        return GameState(level = level, tiles = tiles, timeLimitMs = timeLimitMs)
    }

    fun tap(state: GameState, tileId: Int): Pair<GameState, TapResult> {
        if (state.phase != Phase.PLAYING || tileId in state.eliminated) return state to TapResult.Ignored
        val tile = state.tiles.firstOrNull { it.id == tileId } ?: return state to TapResult.Ignored
        return if (tile.isOdd) {
            val outcome = Scoring.evaluate(state.level.difficulty, state.elapsedMs, state.mistakes, state.hintsUsed)
            state.copy(phase = Phase.SOLVED, outcome = outcome) to TapResult.Correct(outcome)
        } else {
            state.copy(
                mistakes = state.mistakes + 1,
                eliminated = state.eliminated + tileId,
                lastWrongTileId = tileId,
                wrongTapSerial = state.wrongTapSerial + 1,
            ) to TapResult.Wrong
        }
    }

    /** Rules out one random wrong tile. Returns the same state if no hint is possible. */
    fun hint(state: GameState, random: Random = Random.Default): GameState {
        if (!state.canHint) return state
        val candidates = state.tiles.filter { !it.isOdd && it.id !in state.eliminated }
        val pick = candidates.random(random).id
        return state.copy(
            hintsUsed = state.hintsUsed + 1,
            eliminated = state.eliminated + pick,
            hinted = state.hinted + pick,
        )
    }

    /** Advances the clock. Moves to [Phase.TIME_UP] when a timed level runs out. */
    fun tick(state: GameState, elapsedMs: Long): GameState {
        if (state.phase != Phase.PLAYING) return state
        val next = state.copy(elapsedMs = elapsedMs)
        return if (next.isTimed && elapsedMs >= next.timeLimitMs) next.copy(phase = Phase.TIME_UP) else next
    }
}
