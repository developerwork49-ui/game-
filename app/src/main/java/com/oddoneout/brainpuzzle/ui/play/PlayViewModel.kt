package com.oddoneout.brainpuzzle.ui.play

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.oddoneout.brainpuzzle.OddOneOutApp
import com.oddoneout.brainpuzzle.audio.Sfx
import com.oddoneout.brainpuzzle.game.GameEngine
import com.oddoneout.brainpuzzle.game.GameState
import com.oddoneout.brainpuzzle.game.LevelReward
import com.oddoneout.brainpuzzle.game.Phase
import com.oddoneout.brainpuzzle.game.ProgressRules
import com.oddoneout.brainpuzzle.game.TapResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PlayUi(
    val game: GameState,
    /** Bumped on every (re)start so the board replays its entrance animation. */
    val roundSerial: Int,
    val reward: LevelReward? = null,
    /** Set briefly when the player has no hints left and taps the hint button. */
    val noHintsSerial: Int = 0,
)

class PlayViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as OddOneOutApp
    private val catalog get() = app.catalog
    private val _ui = MutableStateFlow<PlayUi?>(null)
    val ui: StateFlow<PlayUi?> = _ui.asStateFlow()

    private var lastTickSecond = -1L

    /** Opens [levelId]; a no-op if that level is already loaded (e.g. after rotation). */
    fun open(levelId: String) {
        if (_ui.value?.game?.level?.id == levelId) return
        val level = catalog.level(levelId) ?: return
        _ui.value = PlayUi(GameEngine.start(level), roundSerial = (_ui.value?.roundSerial ?: 0) + 1)
        lastTickSecond = -1
    }

    fun restart() {
        val current = _ui.value ?: return
        _ui.value = PlayUi(GameEngine.start(current.game.level), roundSerial = current.roundSerial + 1)
        lastTickSecond = -1
        app.sounds.play(Sfx.TAP, 0.5f)
    }

    /** Advances the clock; called every frame while the screen is visible. */
    fun onFrame(deltaMs: Long) {
        val current = _ui.value ?: return
        if (current.game.phase != Phase.PLAYING) return
        val next = GameEngine.tick(current.game, current.game.elapsedMs + deltaMs)
        if (next.isTimed && next.phase == Phase.PLAYING) {
            val second = next.remainingMs / 1000
            if (next.remainingMs <= 5_000 && second != lastTickSecond) {
                lastTickSecond = second
                app.sounds.play(Sfx.TICK, 0.5f)
            }
        }
        if (next.phase == Phase.TIME_UP) app.sounds.play(Sfx.WRONG)
        _ui.value = current.copy(game = next)
    }

    fun tap(tileId: Int): TapResult {
        val current = _ui.value ?: return TapResult.Ignored
        val (game, result) = GameEngine.tap(current.game, tileId)
        when (result) {
            TapResult.Ignored -> return result
            TapResult.Wrong -> {
                app.sounds.play(Sfx.WRONG)
                _ui.value = current.copy(game = game)
            }
            is TapResult.Correct -> {
                var reward: LevelReward? = null
                app.progressStore.update { progress ->
                    ProgressRules.applyResult(progress, game.level.id, result.outcome).also { reward = it }.progress
                }
                app.sounds.play(Sfx.CORRECT)
                app.sounds.play(Sfx.WIN, 0.6f)
                _ui.value = current.copy(game = game, reward = reward)
            }
        }
        return result
    }

    /** Uses a hint if the player has one. Returns true if a tile was ruled out. */
    fun hint(): Boolean {
        val current = _ui.value ?: return false
        if (!current.game.canHint) return false
        var spent = false
        app.progressStore.update { progress ->
            ProgressRules.spendHint(progress)?.also { spent = true } ?: progress
        }
        if (!spent) {
            _ui.value = current.copy(noHintsSerial = current.noHintsSerial + 1)
            return false
        }
        app.sounds.play(Sfx.HINT)
        _ui.value = current.copy(game = GameEngine.hint(current.game))
        return true
    }
}
