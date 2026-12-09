package com.oddoneout.brainpuzzle.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.oddoneout.brainpuzzle.content.ShapeKind
import com.oddoneout.brainpuzzle.content.TileSpec
import com.oddoneout.brainpuzzle.ui.theme.Fredoka
import com.oddoneout.brainpuzzle.ui.theme.Palette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Renders the *content* of a tile (not the card around it), applying any
 * style modifiers (rotation, mirroring, scale, alpha, background).
 */
@Composable
fun TileArt(spec: TileSpec, modifier: Modifier = Modifier) {
    val style = spec.style
    BoxWithConstraints(
        modifier
            .fillMaxSize()
            .graphicsLayer {
                rotationZ = style.rotation
                scaleX = style.scale * if (style.flipX) -1f else 1f
                scaleY = style.scale * if (style.flipY) -1f else 1f
                alpha = style.alpha
            },
        contentAlignment = Alignment.Center,
    ) {
        val side = min(maxWidth.value, maxHeight.value)
        val density = LocalDensity.current
        style.background?.let { bg ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding((side * 0.08f).dp)
                    .background(Color(bg), RoundedCornerShape((side * 0.18f).dp)),
            )
        }
        when (spec) {
            is TileSpec.Emoji -> Text(
                text = spec.glyph,
                fontSize = with(density) { (side * 0.56f).dp.toSp() },
                fontFamily = FontFamily.Default,
                textAlign = TextAlign.Center,
                maxLines = 1,
            )
            is TileSpec.Text -> {
                val factor = when (spec.text.length) {
                    1, 2 -> 0.50f
                    3 -> 0.36f
                    4 -> 0.28f
                    5, 6 -> 0.22f
                    else -> 0.17f
                }
                Text(
                    text = spec.text,
                    fontSize = with(density) { (side * factor).dp.toSp() },
                    fontFamily = Fredoka,
                    fontWeight = FontWeight.Bold,
                    color = spec.color?.let { Color(it) } ?: Palette.Ink,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
            is TileSpec.Shape -> Canvas(Modifier.fillMaxSize().padding((side * 0.12f).dp)) {
                drawShapeGroup(spec.shape, Color(spec.color), spec.count)
            }
            is TileSpec.Image -> AssetImage(spec.path)
        }
    }
}

@Composable
private fun AssetImage(path: String) {
    val context = LocalContext.current
    val bitmap: ImageBitmap? = remember(path) {
        runCatching {
            context.assets.open("content/$path").use { BitmapFactory.decodeStream(it)?.asImageBitmap() }
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize().padding(10.dp),
        )
    } else {
        Text("?", fontFamily = Fredoka, color = Palette.InkSoft)
    }
}

/** Lays out [count] copies of a shape inside the canvas (dice-style patterns). */
fun DrawScope.drawShapeGroup(kind: ShapeKind, color: Color, count: Int) {
    val w = size.width
    val h = size.height
    val positions: List<Offset> = when (count) {
        1 -> listOf(Offset(0.5f, 0.5f))
        2 -> listOf(Offset(0.27f, 0.5f), Offset(0.73f, 0.5f))
        3 -> listOf(Offset(0.5f, 0.27f), Offset(0.27f, 0.73f), Offset(0.73f, 0.73f))
        4 -> listOf(Offset(0.27f, 0.27f), Offset(0.73f, 0.27f), Offset(0.27f, 0.73f), Offset(0.73f, 0.73f))
        5 -> listOf(
            Offset(0.2f, 0.2f), Offset(0.8f, 0.2f), Offset(0.5f, 0.5f), Offset(0.2f, 0.8f), Offset(0.8f, 0.8f),
        )
        6 -> listOf(
            Offset(0.27f, 0.18f), Offset(0.73f, 0.18f), Offset(0.27f, 0.5f),
            Offset(0.73f, 0.5f), Offset(0.27f, 0.82f), Offset(0.73f, 0.82f),
        )
        else -> (0 until count).map { i -> Offset(0.18f + (i % 3) * 0.32f, 0.18f + (i / 3) * 0.32f) }
    }
    val radius = min(w, h) * when (count) {
        1 -> 0.44f
        2 -> 0.21f
        3, 4 -> 0.2f
        5, 6 -> 0.15f
        else -> 0.13f
    }
    positions.forEach { p -> drawShape(kind, color, Offset(p.x * w, p.y * h), radius) }
}

fun DrawScope.drawShape(kind: ShapeKind, color: Color, c: Offset, r: Float) {
    when (kind) {
        ShapeKind.CIRCLE -> drawCircle(color, r, c)
        ShapeKind.RING -> drawCircle(color, r * 0.84f, c, style = Stroke(width = r * 0.32f))
        ShapeKind.SQUARE -> drawRoundRect(
            color,
            topLeft = Offset(c.x - r * 0.86f, c.y - r * 0.86f),
            size = Size(r * 1.72f, r * 1.72f),
            cornerRadius = CornerRadius(r * 0.18f),
        )
        ShapeKind.TRIANGLE -> drawPath(polygon(c.copy(y = c.y + r * 0.12f), r * 1.05f, 3), color)
        ShapeKind.PENTAGON -> drawPath(polygon(c.copy(y = c.y + r * 0.05f), r, 5), color)
        ShapeKind.HEXAGON -> drawPath(polygon(c, r, 6), color)
        ShapeKind.STAR -> drawPath(star(c.copy(y = c.y + r * 0.06f), r * 1.05f, r * 0.45f), color)
        ShapeKind.DIAMOND -> drawPath(
            Path().apply {
                moveTo(c.x, c.y - r)
                lineTo(c.x + r * 0.72f, c.y)
                lineTo(c.x, c.y + r)
                lineTo(c.x - r * 0.72f, c.y)
                close()
            },
            color,
        )
        ShapeKind.HEART -> drawPath(
            Path().apply {
                moveTo(c.x, c.y + r * 0.9f)
                cubicTo(c.x - r * 1.3f, c.y + r * 0.05f, c.x - r * 0.8f, c.y - r * 1.05f, c.x, c.y - r * 0.45f)
                cubicTo(c.x + r * 0.8f, c.y - r * 1.05f, c.x + r * 1.3f, c.y + r * 0.05f, c.x, c.y + r * 0.9f)
                close()
            },
            color,
        )
        ShapeKind.ARROW -> drawPath(
            Path().apply {
                moveTo(c.x, c.y - r) // tip, pointing up
                lineTo(c.x + r * 0.75f, c.y - r * 0.15f)
                lineTo(c.x + r * 0.28f, c.y - r * 0.15f)
                lineTo(c.x + r * 0.28f, c.y + r)
                lineTo(c.x - r * 0.28f, c.y + r)
                lineTo(c.x - r * 0.28f, c.y - r * 0.15f)
                lineTo(c.x - r * 0.75f, c.y - r * 0.15f)
                close()
            },
            color,
        )
        ShapeKind.CROSS -> {
            val t = r * 0.32f
            drawRoundRect(color, Offset(c.x - t, c.y - r * 0.9f), Size(t * 2, r * 1.8f), CornerRadius(t * 0.4f))
            drawRoundRect(color, Offset(c.x - r * 0.9f, c.y - t), Size(r * 1.8f, t * 2), CornerRadius(t * 0.4f))
        }
        ShapeKind.MOON -> {
            val outer = Path().apply { addOval(androidx.compose.ui.geometry.Rect(c, r)) }
            val bite = Path().apply {
                addOval(androidx.compose.ui.geometry.Rect(Offset(c.x + r * 0.45f, c.y - r * 0.25f), r * 0.85f))
            }
            drawPath(Path.combine(PathOperation.Difference, outer, bite), color)
        }
    }
}

private fun polygon(c: Offset, r: Float, sides: Int): Path = Path().apply {
    for (i in 0 until sides) {
        val a = -PI / 2 + i * 2 * PI / sides
        val x = c.x + r * cos(a).toFloat()
        val y = c.y + r * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}

private fun star(c: Offset, outer: Float, inner: Float): Path = Path().apply {
    for (i in 0 until 10) {
        val r = if (i % 2 == 0) outer else inner
        val a = -PI / 2 + i * PI / 5
        val x = c.x + r * cos(a).toFloat()
        val y = c.y + r * sin(a).toFloat()
        if (i == 0) moveTo(x, y) else lineTo(x, y)
    }
    close()
}
