package com.oddoneout.brainpuzzle.ui.play

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.Crossfade
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.withInfiniteAnimationFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oddoneout.brainpuzzle.ui.appViewModel
import com.oddoneout.brainpuzzle.OddOneOutApp
import com.oddoneout.brainpuzzle.R
import com.oddoneout.brainpuzzle.game.BoardTile
import com.oddoneout.brainpuzzle.game.GameState
import com.oddoneout.brainpuzzle.game.Phase
import com.oddoneout.brainpuzzle.game.TapResult
import com.oddoneout.brainpuzzle.ui.components.AnimatedStars
import com.oddoneout.brainpuzzle.ui.components.BigButton
import com.oddoneout.brainpuzzle.ui.components.Confetti
import com.oddoneout.brainpuzzle.ui.components.DifficultyPill
import com.oddoneout.brainpuzzle.ui.components.GameBoard
import com.oddoneout.brainpuzzle.ui.components.blockTouches
import com.oddoneout.brainpuzzle.ui.components.Panel
import com.oddoneout.brainpuzzle.ui.components.Pill
import com.oddoneout.brainpuzzle.ui.components.RoundIconButton
import com.oddoneout.brainpuzzle.ui.components.TileArt
import com.oddoneout.brainpuzzle.ui.components.TileLook
import com.oddoneout.brainpuzzle.ui.components.TimerBar
import com.oddoneout.brainpuzzle.ui.components.TopBar
import com.oddoneout.brainpuzzle.ui.HowToPlayDialog
import com.oddoneout.brainpuzzle.ui.theme.Palette
import java.util.Locale

@Composable
fun PlayScreen(
    levelId: String,
    onBack: () -> Unit,
    onOpenLevel: (String) -> Unit,
    onLevels: () -> Unit,
    onHome: () -> Unit,
    vm: PlayViewModel = appViewModel("play") { PlayViewModel(it) },
) {
    val app = LocalContext.current.applicationContext as OddOneOutApp
    LaunchedEffect(levelId) { vm.open(levelId) }
    val ui by vm.ui.collectAsState()
    val progress by app.progressStore.progress.collectAsState()
    val settings by app.settingsStore.settings.collectAsState()
    val state = ui?.takeIf { it.game.level.id == levelId } ?: return
    val game = state.game
    val catalog = app.catalog
    val language = Locale.getDefault().language
    val view = LocalView.current

    var showHelp by remember { mutableStateOf(false) }
    val tutorialPending = !settings.seenTutorial
    val paused = showHelp || tutorialPending

    // Game clock: driven by display frames, so it naturally pauses when the
    // app is in the background. Deltas are clamped to avoid jumps on resume.
    LaunchedEffect(state.roundSerial, paused, game.phase) {
        if (paused || game.phase != Phase.PLAYING) return@LaunchedEffect
        var last = withInfiniteAnimationFrameMillis { it }
        while (true) {
            val now = withInfiniteAnimationFrameMillis { it }
            vm.onFrame((now - last).coerceIn(0L, 100L))
            last = now
        }
    }

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                title = stringResource(R.string.level_number, catalog.displayNumber(levelId)),
                subtitle = catalog.pack(game.level.packId)?.title?.resolve(language),
                onBack = onBack,
            ) {
                RoundIconButton(
                    R.drawable.ic_hint,
                    stringResource(R.string.hint),
                    onClick = { vm.hint() },
                    badge = progress.hints.toString(),
                    tint = Color(0xFFE0A100),
                    enabled = game.canHint,
                    modifier = Modifier.testTag("hint"),
                )
                RoundIconButton(
                    R.drawable.ic_refresh,
                    stringResource(R.string.restart),
                    onClick = { vm.restart() },
                    modifier = Modifier.testTag("restart"),
                )
            }

            Hud(game)

            PromptCard(
                prompt = game.level.prompt?.resolve(language) ?: stringResource(R.string.default_prompt),
                game = game,
                noHintsSerial = state.noHintsSerial,
            )

            GameBoard(
                tiles = game.tiles,
                lookOf = { tile -> lookFor(game, tile) },
                onTap = { tile ->
                    when (vm.tap(tile.id)) {
                        is TapResult.Correct -> app.sounds.haptic(view, positive = true)
                        TapResult.Wrong -> app.sounds.haptic(view, positive = false)
                        TapResult.Ignored -> Unit
                    }
                },
                roundKey = state.roundSerial,
                shakeTileId = game.lastWrongTileId,
                shakeSerial = game.wrongTapSerial,
                enabled = game.phase == Phase.PLAYING && !paused,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    // Generous bottom gap keeps tiles well away from the ad slot.
                    .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 28.dp),
            )
        }

        AnimatedVisibility(game.phase == Phase.SOLVED, enter = fadeIn(), exit = fadeOut()) {
            val next = catalog.next(levelId)
            ResultOverlay(
                game = game,
                state = state,
                language = language,
                hasNext = next != null,
                onNext = { next?.let { onOpenLevel(it.id) } },
                onReplay = { vm.restart() },
                onLevels = onLevels,
                onHome = onHome,
            )
        }
        AnimatedVisibility(game.phase == Phase.TIME_UP, enter = fadeIn(), exit = fadeOut()) {
            TimeUpOverlay(onRetry = { vm.restart() }, onLevels = onLevels)
        }
        if (game.phase == Phase.SOLVED) Confetti(key = state.roundSerial)
    }

    if (tutorialPending || showHelp) {
        HowToPlayDialog(onDismiss = {
            showHelp = false
            if (tutorialPending) app.settingsStore.update { it.copy(seenTutorial = true) }
        })
    }
}

private fun lookFor(game: GameState, tile: BoardTile): TileLook = when {
    game.phase == Phase.SOLVED && tile.isOdd -> TileLook.CORRECT
    game.phase == Phase.SOLVED -> TileLook.FADED
    tile.id in game.hinted -> TileLook.HINTED
    tile.id in game.eliminated -> TileLook.WRONG
    else -> TileLook.NORMAL
}

@Composable
private fun Hud(game: GameState) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DifficultyPill(game.level.difficulty)
            Spacer(Modifier.width(8.dp))
            if (game.mistakes > 0) {
                Pill(
                    stringResource(R.string.mistakes_count, game.mistakes),
                    Palette.Wrong.copy(alpha = 0.15f),
                    contentColor = Palette.Wrong,
                )
            }
            Spacer(Modifier.weight(1f))
            Icon(painterResource(R.drawable.ic_timer), null, tint = Palette.InkSoft, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(4.dp))
            val shownMs = if (game.isTimed) game.remainingMs else game.elapsedMs
            val seconds = if (game.isTimed) (shownMs + 999) / 1000 else shownMs / 1000
            Text(
                "%d:%02d".format(seconds / 60, seconds % 60),
                style = MaterialTheme.typography.titleMedium,
                color = if (game.isTimed && game.remainingMs <= 5_000) Palette.Wrong else Palette.Ink,
                modifier = Modifier.testTag("clock"),
            )
        }
        Spacer(Modifier.height(8.dp))
        if (game.isTimed) {
            TimerBar(game.remainingMs / game.timeLimitMs.toFloat(), Modifier.fillMaxWidth().height(10.dp))
        } else {
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun PromptCard(prompt: String, game: GameState, noHintsSerial: Int) {
    var transient by remember { mutableStateOf<String?>(null) }
    val wrongText = stringResource(R.string.wrong_feedback)
    val noHintsText = stringResource(R.string.no_hints_left)
    LaunchedEffect(game.wrongTapSerial) {
        if (game.wrongTapSerial > 0) {
            transient = wrongText
            kotlinx.coroutines.delay(1600)
            transient = null
        } else {
            // A restart resets the counter and cancels the timer above; clear the message too.
            transient = null
        }
    }
    LaunchedEffect(noHintsSerial) {
        if (noHintsSerial > 0) {
            transient = noHintsText
            kotlinx.coroutines.delay(2600)
            transient = null
        }
    }
    Box(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Color.White.copy(alpha = 0.75f))
            .heightIn(min = 56.dp)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Crossfade(transient, label = "prompt") { message ->
            Text(
                text = message ?: prompt,
                style = MaterialTheme.typography.titleMedium,
                color = if (message != null) Palette.Wrong else Palette.Ink,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().testTag("prompt"),
            )
        }
    }
}

/** Blocks touches to the board underneath an overlay. */
@Composable
private fun Scrim(content: @Composable () -> Unit) {
    Box(
        Modifier
            .fillMaxSize()
            .background(Color(0x992B2450))
            .blockTouches(),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun ResultOverlay(
    game: GameState,
    state: PlayUi,
    language: String,
    hasNext: Boolean,
    onNext: () -> Unit,
    onReplay: () -> Unit,
    onLevels: () -> Unit,
    onHome: () -> Unit,
) {
    val outcome = game.outcome ?: return
    val reward = state.reward
    Scrim {
        val appear = remember { MutableTransitionState(false).apply { targetState = true } }
        AnimatedVisibility(appear, enter = scaleIn(initialScale = 0.85f) + fadeIn()) {
            Panel(
                Modifier
                    .padding(20.dp)
                    .widthIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("result"),
            ) {
                Text(
                    stringResource(
                        when (outcome.stars) {
                            3 -> R.string.result_3
                            2 -> R.string.result_2
                            else -> R.string.result_1
                        },
                    ),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Palette.Violet,
                )
                Spacer(Modifier.height(8.dp))
                AnimatedStars(outcome.stars, 44.dp)
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.points_plus, outcome.points),
                    style = MaterialTheme.typography.displaySmall,
                    color = Palette.Ink,
                    modifier = Modifier.testTag("points"),
                )
                Text(
                    buildBreakdown(outcome.basePoints, outcome.speedBonus, outcome.penalty),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.InkSoft,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                    if (reward?.earnedHint == true) Pill(stringResource(R.string.earned_hint), Palette.Sun, contentColor = Palette.Ink)
                    if (reward?.isNewBest == true && reward.firstClear.not()) Pill(stringResource(R.string.new_best), Palette.Mint)
                }
                Spacer(Modifier.height(14.dp))
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(Palette.VioletSoft.copy(alpha = 0.6f))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(
                        Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White),
                    ) { TileArt(game.level.odd, Modifier.padding(4.dp)) }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        game.level.explanation.resolve(language),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.Ink,
                        modifier = Modifier.weight(1f).testTag("explanation"),
                    )
                }
                Spacer(Modifier.height(18.dp))
                if (hasNext) {
                    BigButton(
                        stringResource(R.string.next_level),
                        onNext,
                        icon = R.drawable.ic_play,
                        modifier = Modifier.fillMaxWidth().testTag("next"),
                    )
                } else {
                    Text(
                        stringResource(R.string.all_done),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Palette.InkSoft,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(10.dp))
                    BigButton(stringResource(R.string.home), onHome, icon = R.drawable.ic_home, modifier = Modifier.fillMaxWidth())
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BigButton(
                        stringResource(R.string.replay),
                        onReplay,
                        color = Palette.VioletSoft,
                        contentColor = Palette.VioletDark,
                        icon = R.drawable.ic_refresh,
                        modifier = Modifier.weight(1f).testTag("replay"),
                    )
                    BigButton(
                        stringResource(R.string.levels),
                        onLevels,
                        color = Palette.VioletSoft,
                        contentColor = Palette.VioletDark,
                        icon = R.drawable.ic_grid,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
private fun buildBreakdown(base: Int, speed: Int, penalty: Int): String {
    val parts = mutableListOf(stringResource(R.string.breakdown_base, base))
    if (speed > 0) parts += stringResource(R.string.breakdown_speed, speed)
    if (penalty > 0) parts += stringResource(R.string.breakdown_penalty, penalty)
    return parts.joinToString("  ·  ")
}

@Composable
private fun TimeUpOverlay(onRetry: () -> Unit, onLevels: () -> Unit) {
    Scrim {
        Panel(Modifier.padding(24.dp).widthIn(max = 400.dp).testTag("timeup")) {
            Text("⏰", style = MaterialTheme.typography.displayMedium)
            Spacer(Modifier.height(4.dp))
            Text(stringResource(R.string.time_up), style = MaterialTheme.typography.headlineMedium, color = Palette.Wrong)
            Spacer(Modifier.height(6.dp))
            Text(
                stringResource(R.string.time_up_body),
                style = MaterialTheme.typography.bodyMedium,
                color = Palette.InkSoft,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(18.dp))
            BigButton(
                stringResource(R.string.try_again),
                onRetry,
                icon = R.drawable.ic_refresh,
                modifier = Modifier.fillMaxWidth().testTag("retry"),
            )
            Spacer(Modifier.height(10.dp))
            BigButton(
                stringResource(R.string.levels),
                onLevels,
                color = Palette.VioletSoft,
                contentColor = Palette.VioletDark,
                icon = R.drawable.ic_grid,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}
