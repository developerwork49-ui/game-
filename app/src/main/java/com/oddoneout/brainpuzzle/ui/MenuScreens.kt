package com.oddoneout.brainpuzzle.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oddoneout.brainpuzzle.OddOneOutApp
import com.oddoneout.brainpuzzle.R
import com.oddoneout.brainpuzzle.content.ContentPack
import com.oddoneout.brainpuzzle.content.ShapeKind
import com.oddoneout.brainpuzzle.game.ProgressRules
import com.oddoneout.brainpuzzle.ui.components.BigButton
import com.oddoneout.brainpuzzle.ui.components.RoundIconButton
import com.oddoneout.brainpuzzle.ui.components.StarRow
import com.oddoneout.brainpuzzle.ui.components.TopBar
import com.oddoneout.brainpuzzle.ui.components.drawShape
import com.oddoneout.brainpuzzle.ui.theme.Palette
import java.text.NumberFormat
import java.util.Locale

// ---------------------------------------------------------------------------
// Home
// ---------------------------------------------------------------------------

@Composable
fun HomeScreen(
    onPlay: (String) -> Unit,
    onChapters: () -> Unit,
    onTimeAttack: () -> Unit,
    onSettings: () -> Unit,
    onHelp: () -> Unit,
) {
    val app = LocalContext.current.applicationContext as OddOneOutApp
    val catalog = app.catalog
    val progress by app.progressStore.progress.collectAsState()
    val language = Locale.getDefault().language
    val next = ProgressRules.continueLevel(catalog, progress)
    val totalStars = ProgressRules.totalStars(catalog, progress)
    val maxStars = catalog.levels.size * 3
    val score = ProgressRules.totalScore(catalog, progress)

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(12.dp)) {
            RoundIconButton(R.drawable.ic_help, stringResource(R.string.how_to_play), onHelp)
            Spacer(Modifier.weight(1f))
            RoundIconButton(R.drawable.ic_settings, stringResource(R.string.settings), onSettings, modifier = Modifier.testTag("settings"))
        }
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(4.dp))
            LogoBoard(Modifier.size(150.dp))
            Spacer(Modifier.height(16.dp))
            Text(
                stringResource(R.string.app_title),
                style = MaterialTheme.typography.displaySmall,
                color = Palette.Violet,
                textAlign = TextAlign.Center,
            )
            Text(
                stringResource(R.string.app_subtitle),
                style = MaterialTheme.typography.titleMedium,
                color = Palette.InkSoft,
            )
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatChip(R.drawable.ic_star, Palette.Sun, "$totalStars / $maxStars", stringResource(R.string.stars))
                StatChip(R.drawable.ic_trophy, Palette.Coral, NumberFormat.getIntegerInstance().format(score), stringResource(R.string.score))
            }
            Spacer(Modifier.height(28.dp))
            Column(Modifier.widthIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                BigButton(
                    text = stringResource(if (next != null) R.string.play else R.string.play_again),
                    subtitle = next?.let {
                        stringResource(
                            R.string.continue_subtitle,
                            catalog.displayNumber(it.id),
                            catalog.pack(it.packId)?.title?.resolve(language).orEmpty(),
                        )
                    } ?: stringResource(R.string.all_levels_done),
                    onClick = { onPlay((next ?: catalog.levels.firstOrNull())?.id ?: return@BigButton) },
                    icon = R.drawable.ic_play,
                    modifier = Modifier.fillMaxWidth().testTag("play"),
                    enabled = catalog.levels.isNotEmpty(),
                )
                BigButton(
                    text = stringResource(R.string.chapters),
                    subtitle = stringResource(R.string.chapters_subtitle, catalog.packs.size, catalog.levels.size),
                    onClick = onChapters,
                    icon = R.drawable.ic_grid,
                    color = Palette.Mint,
                    modifier = Modifier.fillMaxWidth().testTag("chapters"),
                )
                BigButton(
                    text = stringResource(R.string.time_attack),
                    subtitle = stringResource(R.string.best_score, progress.timeAttackBest),
                    onClick = onTimeAttack,
                    icon = R.drawable.ic_bolt,
                    color = Palette.Coral,
                    modifier = Modifier.fillMaxWidth().testTag("timeattack"),
                    enabled = catalog.levels.isNotEmpty(),
                )
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun StatChip(icon: Int, tint: Color, value: String, label: String) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = 0.85f))
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$label $value" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(value, style = MaterialTheme.typography.titleMedium, color = Palette.Ink)
    }
}

/** Animated logo: three matching tiles and one odd tile that wiggles. */
@Composable
fun LogoBoard(modifier: Modifier = Modifier) {
    val wiggle by rememberInfiniteTransition(label = "logo").animateFloat(
        initialValue = -8f,
        targetValue = 8f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "wiggle",
    )
    Column(modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        for (row in 0..1) {
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                for (col in 0..1) {
                    val odd = row == 1 && col == 0
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .rotate(if (odd) wiggle else 0f)
                            .shadow(6.dp, RoundedCornerShape(18.dp))
                            .clip(RoundedCornerShape(18.dp))
                            .background(if (odd) Palette.Sun else Color.White),
                    ) {
                        Canvas(Modifier.fillMaxSize().padding(14.dp)) {
                            val c = Offset(size.width / 2, size.height / 2)
                            if (odd) drawShape(ShapeKind.STAR, Palette.Coral, c, size.minDimension / 2)
                            else drawShape(ShapeKind.CIRCLE, Palette.Violet, c, size.minDimension / 2.2f)
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Chapters (one per content pack)
// ---------------------------------------------------------------------------

@Composable
fun ChaptersScreen(onBack: () -> Unit, onChapter: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as OddOneOutApp
    val catalog = app.catalog
    val progress by app.progressStore.progress.collectAsState()
    val language = Locale.getDefault().language

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.chapters), onBack)
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(catalog.packs, key = { it.id }) { pack ->
                val unlocked = pack.levels.firstOrNull()?.let { ProgressRules.isUnlocked(catalog, progress, it.id) } == true
                ChapterCard(
                    pack = pack,
                    language = language,
                    completed = ProgressRules.completedCount(pack, progress),
                    stars = pack.levels.sumOf { progress.stars(it.id) },
                    unlocked = unlocked,
                    onClick = { onChapter(pack.id) },
                )
            }
            item {
                Text(
                    stringResource(R.string.more_coming),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Palette.InkSoft,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun ChapterCard(
    pack: ContentPack,
    language: String,
    completed: Int,
    stars: Int,
    unlocked: Boolean,
    onClick: () -> Unit,
) {
    val accent = Color(pack.accent)
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(6.dp, RoundedCornerShape(24.dp))
            .clip(RoundedCornerShape(24.dp))
            .background(Color.White)
            .clickable(enabled = unlocked, onClick = onClick)
            .padding(16.dp)
            .testTag("chapter-${pack.id}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(64.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(accent.copy(alpha = if (unlocked) 0.18f else 0.08f)),
            contentAlignment = Alignment.Center,
        ) {
            if (unlocked) {
                Text(pack.icon, style = MaterialTheme.typography.headlineMedium)
            } else {
                Icon(painterResource(R.drawable.ic_lock), stringResource(R.string.locked), tint = Palette.InkSoft)
            }
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(pack.title.resolve(language), style = MaterialTheme.typography.titleLarge, color = Palette.Ink)
            pack.subtitle?.let {
                Text(it.resolve(language), style = MaterialTheme.typography.bodyMedium, color = Palette.InkSoft, maxLines = 2)
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { completed / pack.levels.size.toFloat() },
                color = accent,
                trackColor = accent.copy(alpha = 0.15f),
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                drawStopIndicator = {},
                gapSize = 0.dp,
            )
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.levels_progress, completed, pack.levels.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = Palette.InkSoft,
                )
                Spacer(Modifier.weight(1f))
                Icon(painterResource(R.drawable.ic_star), null, tint = Palette.Sun, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(2.dp))
                Text("$stars/${pack.levels.size * 3}", style = MaterialTheme.typography.labelMedium, color = Palette.InkSoft)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Levels inside a chapter
// ---------------------------------------------------------------------------

@Composable
fun ChapterLevelsScreen(packId: String, onBack: () -> Unit, onLevel: (String) -> Unit) {
    val app = LocalContext.current.applicationContext as OddOneOutApp
    val catalog = app.catalog
    val pack = catalog.pack(packId) ?: return
    val progress by app.progressStore.progress.collectAsState()
    val language = Locale.getDefault().language
    val accent = Color(pack.accent)

    Column(Modifier.fillMaxSize()) {
        TopBar(
            pack.title.resolve(language),
            onBack,
            subtitle = stringResource(R.string.levels_progress, ProgressRules.completedCount(pack, progress), pack.levels.size),
        )
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 68.dp),
            contentPadding = PaddingValues(20.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            items(pack.levels, key = { it.id }) { level ->
                val unlocked = ProgressRules.isUnlocked(catalog, progress, level.id)
                val stars = progress.stars(level.id)
                val number = catalog.displayNumber(level.id)
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .shadow(if (unlocked) 5.dp else 0.dp, CircleShape)
                            .clip(CircleShape)
                            .background(
                                when {
                                    !unlocked -> Color(0xFFE4DFEE)
                                    progress.isCompleted(level.id) -> accent
                                    else -> Color.White
                                },
                            )
                            .clickable(enabled = unlocked) { onLevel(level.id) }
                            .testTag("level-${level.id}"),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (unlocked) {
                            Text(
                                number.toString(),
                                style = MaterialTheme.typography.titleLarge,
                                color = if (progress.isCompleted(level.id)) Color.White else Palette.Ink,
                            )
                        } else {
                            Icon(
                                painterResource(R.drawable.ic_lock),
                                stringResource(R.string.locked),
                                tint = Palette.InkSoft.copy(alpha = 0.6f),
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(Palette.difficulty(level.difficulty)),
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    StarRow(stars, 14.dp)
                }
            }
        }
    }
}
