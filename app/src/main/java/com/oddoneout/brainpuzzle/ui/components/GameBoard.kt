package com.oddoneout.brainpuzzle.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.oddoneout.brainpuzzle.R
import com.oddoneout.brainpuzzle.content.TileSpec
import com.oddoneout.brainpuzzle.game.BoardTile
import com.oddoneout.brainpuzzle.ui.theme.Palette
import kotlin.math.ceil

enum class TileLook { NORMAL, WRONG, HINTED, CORRECT, FADED }

/** Picks a grid for [count] tiles that best fits the available aspect ratio. */
fun boardColumns(count: Int, wide: Boolean): Int = when (count) {
    4 -> 2
    6 -> if (wide) 3 else 2
    9 -> 3
    12 -> if (wide) 4 else 3
    else -> if (count <= 4) 2 else 3
}

/**
 * The tile grid. [roundKey] changes whenever a new round starts so tiles
 * replay their entrance animation.
 */
@Composable
fun GameBoard(
    tiles: List<BoardTile>,
    lookOf: (BoardTile) -> TileLook,
    onTap: (BoardTile) -> Unit,
    roundKey: Any,
    shakeTileId: Int?,
    shakeSerial: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val wide = maxWidth > maxHeight * 1.15f
        val cols = boardColumns(tiles.size, wide)
        val rows = ceil(tiles.size / cols.toFloat()).toInt()
        val gap = 12.dp
        val byWidth = (maxWidth - gap * (cols - 1)) / cols
        val byHeight = (maxHeight - gap * (rows - 1)) / rows
        val tileSize = min(min(byWidth, byHeight), 180.dp)

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            tiles.chunked(cols).forEachIndexed { rowIndex, row ->
                Row(horizontalArrangement = Arrangement.spacedBy(gap)) {
                    row.forEachIndexed { colIndex, tile ->
                        GameTile(
                            tile = tile,
                            look = lookOf(tile),
                            size = tileSize,
                            entranceDelayMs = (rowIndex * cols + colIndex) * 45,
                            roundKey = roundKey,
                            shake = tile.id == shakeTileId,
                            shakeSerial = shakeSerial,
                            enabled = enabled,
                            onTap = { onTap(tile) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GameTile(
    tile: BoardTile,
    look: TileLook,
    size: Dp,
    entranceDelayMs: Int,
    roundKey: Any,
    shake: Boolean,
    shakeSerial: Int,
    enabled: Boolean,
    onTap: () -> Unit,
) {
    val entrance = remember(roundKey) { Animatable(0f) }
    LaunchedEffect(roundKey) {
        kotlinx.coroutines.delay(entranceDelayMs.toLong())
        entrance.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 500f))
    }

    val shakeAnim = remember { Animatable(0f) }
    LaunchedEffect(shakeSerial) {
        if (shake && shakeSerial > 0) {
            for (target in listOf(-14f, 12f, -9f, 6f, -3f, 0f)) shakeAnim.animateTo(target, tween(45))
        }
    }

    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressScale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(stiffness = 800f), label = "press")
    val correctScale by animateFloatAsState(
        if (look == TileLook.CORRECT) 1.08f else 1f,
        spring(dampingRatio = 0.35f, stiffness = 400f),
        label = "correct",
    )
    val contentAlpha by animateFloatAsState(
        when (look) {
            TileLook.WRONG -> 0.4f
            TileLook.HINTED -> 0.22f
            TileLook.FADED -> 0.35f
            else -> 1f
        },
        tween(250),
        label = "alpha",
    )

    val corner = RoundedCornerShape(size * 0.2f)
    val cardColor = when (look) {
        TileLook.WRONG -> Color(0xFFFFE3E8)
        TileLook.HINTED -> Color(0xFFF0EDF6)
        TileLook.CORRECT -> Color(0xFFE2FAF1)
        else -> Color.White
    }
    val tappable = enabled && (look == TileLook.NORMAL)
    val description = when (val s = tile.spec) {
        is TileSpec.Emoji -> s.glyph
        is TileSpec.Text -> s.text
        else -> null
    }
    val tileLabel = stringResource(R.string.tile_description, tile.id + 1)

    Box(
        Modifier
            .size(size)
            .offset { IntOffset(shakeAnim.value.dp.roundToPx(), 0) }
            .scale(entrance.value * pressScale * correctScale)
            .shadow(if (look == TileLook.NORMAL || look == TileLook.CORRECT) 6.dp else 1.dp, corner)
            .clip(corner)
            .background(cardColor)
            .then(if (look == TileLook.CORRECT) Modifier.border(4.dp, Palette.Right, corner) else Modifier)
            .clickable(interaction, indication = null, enabled = tappable, role = Role.Button, onClick = onTap)
            .semantics { contentDescription = listOfNotNull(tileLabel, description).joinToString(", ") }
            .testTag("tile-${tile.id}" + if (tile.isOdd) "-odd" else ""),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().alpha(contentAlpha).padding(size * 0.06f)) {
            TileArt(tile.spec)
        }
        if (look == TileLook.WRONG || look == TileLook.CORRECT) {
            val badgeColor = if (look == TileLook.WRONG) Palette.Wrong else Palette.Right
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .padding(size * 0.06f)
                    .size(size * 0.24f)
                    .clip(CircleShape)
                    .background(badgeColor),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(if (look == TileLook.WRONG) R.drawable.ic_close else R.drawable.ic_check),
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(size * 0.16f),
                )
            }
        }
    }
}

/** Horizontal countdown bar: green → orange → red as time runs low. */
@Composable
fun TimerBar(fraction: Float, modifier: Modifier = Modifier) {
    val color = when {
        fraction > 0.5f -> Palette.Mint
        fraction > 0.2f -> Color(0xFFFF9F1C)
        else -> Palette.Wrong
    }
    val animated by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(120), label = "timer")
    Box(
        modifier
            .clip(RoundedCornerShape(50))
            .background(Color(0x1A2B2450)),
    ) {
        Box(
            Modifier
                .fillMaxHeight()
                .fillMaxWidth(animated.coerceIn(0.001f, 1f))
                .clip(RoundedCornerShape(50))
                .background(color),
        )
    }
}
