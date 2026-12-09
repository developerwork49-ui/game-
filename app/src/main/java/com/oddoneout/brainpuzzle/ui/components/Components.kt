package com.oddoneout.brainpuzzle.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.oddoneout.brainpuzzle.R
import com.oddoneout.brainpuzzle.content.Difficulty
import com.oddoneout.brainpuzzle.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Soft gradient backdrop with a few faint decorative circles. */
@Composable
fun GameBackground(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(modifier.fillMaxSize().background(Palette.background)) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(Palette.Violet.copy(alpha = 0.06f), size.width * 0.55f, Offset(size.width * 1.0f, 0f))
            drawCircle(Palette.Sun.copy(alpha = 0.10f), size.width * 0.35f, Offset(0f, size.height * 0.62f))
            drawCircle(Palette.Mint.copy(alpha = 0.06f), size.width * 0.28f, Offset(size.width * 0.9f, size.height * 0.95f))
        }
        content()
    }
}

/** Chunky "3D" pill button. */
@Composable
fun BigButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color = Palette.Violet,
    contentColor: Color = Color.White,
    @DrawableRes icon: Int? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val depth by animateFloatAsState(if (pressed) 1f else 5f, spring(), label = "depth")
    val base = if (enabled) color else Color(0xFFBDB6D3)
    val shadowColor = lerp(base, Color.Black, 0.25f)
    Box(
        modifier
            .heightIn(min = 60.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(shadowColor)
            .clickable(interaction, indication = null, enabled = enabled, role = Role.Button, onClick = onClick),
    ) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(bottom = depth.dp)
                .padding(top = (5f - depth).dp)
                .clip(RoundedCornerShape(22.dp))
                .background(base)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            if (icon != null) {
                Icon(painterResource(icon), null, tint = contentColor, modifier = Modifier.size(26.dp))
                Spacer(Modifier.width(10.dp))
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(text, style = MaterialTheme.typography.titleLarge, color = contentColor, maxLines = 1)
                if (subtitle != null) {
                    Text(
                        subtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = contentColor.copy(alpha = 0.85f),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun RoundIconButton(
    @DrawableRes icon: Int,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = Palette.Violet,
    background: Color = Color.White,
    size: Dp = 48.dp,
    badge: String? = null,
    enabled: Boolean = true,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, spring(), label = "btn")
    Box(modifier.size(size + 6.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(size)
                .scale(scale)
                .shadow(4.dp, CircleShape)
                .clip(CircleShape)
                .background(background)
                .clickable(
                    interaction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                    onClickLabel = contentDescription,
                    onClick = onClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painterResource(icon),
                contentDescription = contentDescription,
                tint = if (enabled) tint else tint.copy(alpha = 0.35f),
                modifier = Modifier.size(size * 0.5f),
            )
        }
        if (badge != null) {
            Box(
                Modifier
                    .align(Alignment.TopEnd)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(Palette.Coral)
                    .border(2.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(badge, style = MaterialTheme.typography.labelSmall, color = Color.White)
            }
        }
    }
}

@Composable
fun TopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    actions: @Composable () -> Unit = {},
) {
    Row(
        modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onBack != null) {
            RoundIconButton(R.drawable.ic_back, stringResource(R.string.back), onBack)
            Spacer(Modifier.width(8.dp))
        }
        Column(Modifier.weight(1f)) {
            Text(
                title,
                style = MaterialTheme.typography.headlineSmall,
                color = Palette.Ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (subtitle != null) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = Palette.InkSoft, maxLines = 1)
            }
        }
        actions()
    }
}

@Composable
fun StarRow(stars: Int, size: Dp, modifier: Modifier = Modifier, max: Int = 3, emptyColor: Color = Color(0x33000000)) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(size * 0.08f)) {
        repeat(max) { i ->
            Icon(
                painterResource(R.drawable.ic_star),
                contentDescription = null,
                tint = if (i < stars) Palette.Sun else emptyColor,
                modifier = Modifier.size(size),
            )
        }
    }
}

/** Stars that pop in one after another, used on the results card. */
@Composable
fun AnimatedStars(stars: Int, size: Dp, modifier: Modifier = Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(size * 0.12f), verticalAlignment = Alignment.Bottom) {
        repeat(3) { i ->
            val anim = remember { Animatable(0f) }
            LaunchedEffect(stars) {
                anim.snapTo(0f)
                kotlinx.coroutines.delay(250L + i * 220L)
                anim.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 300f))
            }
            val big = if (i == 1) 1.2f else 1f
            Icon(
                painterResource(R.drawable.ic_star),
                contentDescription = null,
                tint = if (i < stars) Palette.Sun else Color(0x22000000),
                modifier = Modifier
                    .size(size * big)
                    .scale(if (i < stars) anim.value else 1f),
            )
        }
    }
}

@Composable
fun Pill(text: String, color: Color, modifier: Modifier = Modifier, contentColor: Color = Color.White) {
    Text(
        text,
        style = MaterialTheme.typography.labelMedium,
        color = contentColor,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(color)
            .padding(horizontal = 10.dp, vertical = 3.dp),
        maxLines = 1,
    )
}

@Composable
fun DifficultyPill(difficulty: Difficulty, modifier: Modifier = Modifier) {
    val label = when (difficulty) {
        Difficulty.EASY -> stringResource(R.string.difficulty_easy)
        Difficulty.MEDIUM -> stringResource(R.string.difficulty_medium)
        Difficulty.HARD -> stringResource(R.string.difficulty_hard)
    }
    Pill(label, Palette.difficulty(difficulty), modifier)
}

/** White rounded card used for panels and dialogs. */
@Composable
fun Panel(modifier: Modifier = Modifier, padding: Dp = 20.dp, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier
            .shadow(10.dp, RoundedCornerShape(28.dp), ambientColor = Palette.Violet, spotColor = Palette.Violet)
            .clip(RoundedCornerShape(28.dp))
            .background(Color.White)
            .padding(padding),
        horizontalAlignment = Alignment.CenterHorizontally,
        content = content,
    )
}

/** Celebratory confetti burst. Restarts whenever [key] changes. */
@Composable
fun Confetti(key: Any, modifier: Modifier = Modifier) {
    val progress = remember(key) { Animatable(0f) }
    LaunchedEffect(key) { progress.animateTo(1f, tween(2200, easing = LinearEasing)) }
    val pieces = remember(key) {
        val rnd = Random(key.hashCode())
        val colors = listOf(Palette.Violet, Palette.Coral, Palette.Mint, Palette.Sun, Palette.Sky)
        List(70) {
            ConfettiPiece(
                x = rnd.nextFloat(),
                delay = rnd.nextFloat() * 0.25f,
                speed = 0.7f + rnd.nextFloat() * 0.6f,
                drift = (rnd.nextFloat() - 0.5f) * 0.25f,
                spin = rnd.nextFloat() * 720f,
                color = colors[rnd.nextInt(colors.size)],
                w = 6f + rnd.nextFloat() * 6f,
                h = 10f + rnd.nextFloat() * 8f,
            )
        }
    }
    Canvas(modifier.fillMaxSize()) {
        val t = progress.value
        if (t <= 0f || t >= 1f) return@Canvas
        pieces.forEach { p ->
            val local = ((t - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (local <= 0f) return@forEach
            val y = -0.05f + local * p.speed * 1.15f
            val x = p.x + p.drift * local + 0.02f * sin(local * 6 * PI).toFloat()
            val alpha = if (local > 0.8f) (1f - local) / 0.2f else 1f
            val center = Offset(x * size.width, y * size.height)
            rotate(p.spin * local, pivot = center) {
                drawRect(
                    p.color.copy(alpha = alpha),
                    topLeft = Offset(center.x - p.w / 2 * density, center.y - p.h / 2 * density),
                    size = Size(p.w * density, p.h * density),
                )
            }
        }
    }
}

private data class ConfettiPiece(
    val x: Float, val delay: Float, val speed: Float, val drift: Float,
    val spin: Float, val color: Color, val w: Float, val h: Float,
)

/**
 * Simple parental gate shown before anything leaves the app (e.g. opening
 * the privacy policy in a browser), as recommended for family apps.
 */
@Composable
fun ParentalGate(onPassed: () -> Unit, onDismiss: () -> Unit) {
    val (a, b) = remember { Random.nextInt(6, 10) to Random.nextInt(3, 10) }
    val answer = a * b
    val options = remember {
        (setOf(answer) + generateSequence { answer + Random.nextInt(-12, 13) }
            .filter { it > 0 && it != answer }.take(3)).shuffled()
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.parental_gate_title)) },
        text = {
            Column {
                Text(stringResource(R.string.parental_gate_question, a, b), style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    options.forEach { option ->
                        Box(
                            Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Palette.VioletSoft)
                                .clickable { if (option == answer) onPassed() else onDismiss() }
                                .padding(vertical = 12.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                option.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Palette.VioletDark,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}

/**
 * Stops touches from reaching whatever is drawn underneath (e.g. the board
 * behind a result overlay). Unlike an empty `clickable`, it adds no
 * accessibility semantics, so screen readers still see the overlay's own
 * text and buttons as separate items.
 */
fun Modifier.blockTouches(): Modifier = pointerInput(Unit) { detectTapGestures { } }
