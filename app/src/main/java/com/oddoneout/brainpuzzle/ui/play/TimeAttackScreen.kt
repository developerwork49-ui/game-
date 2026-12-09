package com.oddoneout.brainpuzzle.ui.play

import android.app.Application
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.AndroidViewModel
import com.oddoneout.brainpuzzle.ui.appViewModel
import com.oddoneout.brainpuzzle.OddOneOutApp
import com.oddoneout.brainpuzzle.R
import com.oddoneout.brainpuzzle.audio.Sfx
import com.oddoneout.brainpuzzle.game.ProgressRules
import com.oddoneout.brainpuzzle.game.TimeAttack
import com.oddoneout.brainpuzzle.ui.components.BigButton
import com.oddoneout.brainpuzzle.ui.components.GameBoard
import com.oddoneout.brainpuzzle.ui.components.blockTouches
import com.oddoneout.brainpuzzle.ui.components.Panel
import com.oddoneout.brainpuzzle.ui.components.Pill
import com.oddoneout.brainpuzzle.ui.components.TileLook
import com.oddoneout.brainpuzzle.ui.components.TimerBar
import com.oddoneout.brainpuzzle.ui.components.TopBar
import com.oddoneout.brainpuzzle.ui.theme.Palette
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class TimeAttackUi(
    val run: TimeAttack.State?,
    val runSerial: Int = 0,
    val roundSerial: Int = 0,
    val newRecord: Boolean = false,
    val previousBest: Int = 0,
)

class TimeAttackViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as OddOneOutApp
    private val levels get() = app.catalog.levels
    private val _ui = MutableStateFlow(TimeAttackUi(run = null))
    val ui: StateFlow<TimeAttackUi> = _ui.asStateFlow()
    private var lastTickSecond = -1L

    init { startRun() }

    fun startRun() {
        val serial = _ui.value.runSerial + 1
        _ui.value = TimeAttackUi(
            run = TimeAttack.start(levels),
            runSerial = serial,
            roundSerial = _ui.value.roundSerial + 1,
            previousBest = app.progressStore.current.timeAttackBest,
        )
        lastTickSecond = -1
    }

    fun onFrame(deltaMs: Long) {
        val ui = _ui.value
        val run = ui.run ?: return
        if (run.finished) return
        val next = TimeAttack.tick(run, deltaMs)
        val second = next.remainingMs / 1000
        if (next.remainingMs in 1..5_000 && second != lastTickSecond) {
            lastTickSecond = second
            app.sounds.play(Sfx.TICK, 0.5f)
        }
        _ui.value = ui.copy(run = next)
        if (next.finished) finish(next)
    }

    /** Returns true for a correct tap, false for a wrong one, null if ignored. */
    fun tap(tileId: Int): Boolean? {
        val ui = _ui.value
        val run = ui.run ?: return null
        if (run.finished) return null
        val next = TimeAttack.tap(run, tileId, levels)
        val correct = when {
            next.solved > run.solved -> true
            next.wrongTapSerial > run.wrongTapSerial -> false
            else -> return null
        }
        app.sounds.play(if (correct) Sfx.CORRECT else Sfx.WRONG)
        _ui.value = ui.copy(run = next, roundSerial = if (correct) ui.roundSerial + 1 else ui.roundSerial)
        if (next.finished) finish(next)
        return correct
    }

    private fun finish(run: TimeAttack.State) {
        val before = app.progressStore.current.timeAttackBest
        app.progressStore.update { ProgressRules.recordTimeAttack(it, run.solved) }
        app.sounds.play(Sfx.WIN, 0.7f)
        _ui.value = _ui.value.copy(newRecord = run.solved > before && run.solved > 0, previousBest = before)
    }
}

@Composable
fun TimeAttackScreen(onBack: () -> Unit, vm: TimeAttackViewModel = appViewModel("timeattack") { TimeAttackViewModel(it) }) {
    val app = LocalContext.current.applicationContext as OddOneOutApp
    val view = LocalView.current
    val ui by vm.ui.collectAsState()
    val run = ui.run

    if (run == null) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.time_attack), onBack)
            Text(stringResource(R.string.no_content), Modifier.padding(24.dp))
        }
        return
    }

    LaunchedEffect(ui.runSerial, run.finished) {
        if (run.finished) return@LaunchedEffect
        var last = withInfiniteAnimationFrameMillis { it }
        while (true) {
            val now = withInfiniteAnimationFrameMillis { it }
            vm.onFrame((now - last).coerceIn(0L, 100L))
            last = now
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(stringResource(R.string.time_attack), onBack, subtitle = stringResource(R.string.time_attack_tagline))
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.solved_count, run.solved),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.Ink,
                        modifier = Modifier.testTag("ta-solved"),
                    )
                    Spacer(Modifier.weight(1f))
                    if (run.streak >= 3) Pill(stringResource(R.string.streak, run.streak), Palette.Coral)
                    Spacer(Modifier.padding(4.dp))
                    val seconds = (run.remainingMs + 999) / 1000
                    Text(
                        "%d:%02d".format(seconds / 60, seconds % 60),
                        style = MaterialTheme.typography.titleLarge,
                        color = if (run.remainingMs <= 5_000) Palette.Wrong else Palette.Ink,
                    )
                }
                Spacer(Modifier.height(8.dp))
                TimerBar(
                    (run.remainingMs / TimeAttack.START_MS.toFloat()).coerceAtMost(1f),
                    Modifier.fillMaxWidth().height(10.dp),
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.time_attack_rules),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.InkSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            GameBoard(
                tiles = run.round.tiles,
                lookOf = { tile -> if (tile.id in run.round.eliminated) TileLook.WRONG else TileLook.NORMAL },
                onTap = { tile ->
                    when (vm.tap(tile.id)) {
                        true -> app.sounds.haptic(view, positive = true)
                        false -> app.sounds.haptic(view, positive = false)
                        null -> Unit
                    }
                },
                roundKey = ui.roundSerial,
                shakeTileId = run.round.lastWrongTileId,
                shakeSerial = run.wrongTapSerial,
                enabled = !run.finished,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            )
        }

        AnimatedVisibility(run.finished, enter = fadeIn()) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x992B2450))
                    .blockTouches(),
                contentAlignment = Alignment.Center,
            ) {
                Panel(Modifier.padding(24.dp).widthIn(max = 400.dp).testTag("ta-result")) {
                    Text(if (ui.newRecord) "🏆" else "⏱️", style = MaterialTheme.typography.displayMedium)
                    Text(
                        stringResource(if (ui.newRecord) R.string.new_record else R.string.times_up_short),
                        style = MaterialTheme.typography.headlineMedium,
                        color = Palette.Violet,
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        stringResource(R.string.time_attack_result, run.solved),
                        style = MaterialTheme.typography.titleLarge,
                        color = Palette.Ink,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(top = 8.dp)) {
                        Pill(stringResource(R.string.best_streak, run.bestStreak), Palette.Coral)
                        Pill(
                            stringResource(R.string.best_score, maxOf(ui.previousBest, run.solved)),
                            Palette.VioletSoft,
                            contentColor = Palette.VioletDark,
                        )
                    }
                    Spacer(Modifier.height(18.dp))
                    BigButton(
                        stringResource(R.string.play_again),
                        { vm.startRun() },
                        icon = R.drawable.ic_refresh,
                        modifier = Modifier.fillMaxWidth().testTag("ta-again"),
                    )
                    Spacer(Modifier.height(10.dp))
                    BigButton(
                        stringResource(R.string.home),
                        onBack,
                        color = Palette.VioletSoft,
                        contentColor = Palette.VioletDark,
                        icon = R.drawable.ic_home,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
