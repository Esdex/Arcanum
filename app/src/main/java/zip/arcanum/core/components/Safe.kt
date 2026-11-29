package zip.arcanum.core.components

import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import zip.arcanum.core.theme.Motion
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * A safe in the theme's colours, square, filling its box: a body with its door, the hinges on the
 * left, and a wheel handle in the middle inside a ring of marks. [turn] is the handle's angle in
 * degrees.
 */
@Composable
fun Safe(
    turn: Float,
    modifier: Modifier = Modifier,
    body: Color = MaterialTheme.colorScheme.primary,
    lines: Color = MaterialTheme.colorScheme.onPrimary,
) {
    Canvas(modifier) {
        val s = size.minDimension
        val origin = Offset((size.width - s) / 2, (size.height - s) / 2)
        fun at(x: Float, y: Float) = Offset(origin.x + x * s, origin.y + y * s)

        // The feet, then the body standing on them.
        for (x in listOf(0.24f, 0.68f)) {
            drawRoundRect(body, at(x, 0.80f), Size(s * 0.08f, s * 0.08f), CornerRadius(s * 0.02f))
        }
        drawRoundRect(body, at(0.14f, 0.12f), Size(s * 0.72f, s * 0.70f), CornerRadius(s * 0.09f))

        // The door, a line inside the body, and its two hinges on the left.
        drawRoundRect(
            lines.copy(alpha = 0.45f),
            at(0.21f, 0.19f),
            Size(s * 0.58f, s * 0.56f),
            CornerRadius(s * 0.05f),
            style = Stroke(width = s * 0.022f),
        )
        for (y in listOf(0.28f, 0.58f)) {
            drawRoundRect(lines.copy(alpha = 0.7f), at(0.165f, y), Size(s * 0.035f, s * 0.10f), CornerRadius(s * 0.015f))
        }

        // The marks round the handle stay put; only the handle turns.
        val centre = at(0.50f, 0.47f)
        val ring = s * 0.19f
        for (i in 0 until MARKS) {
            val a = (i * 2 * PI / MARKS).toFloat()
            val long = i % 4 == 0
            val inner = ring * if (long) 0.80f else 0.87f
            drawLine(
                lines.copy(alpha = if (long) 0.9f else 0.5f),
                Offset(centre.x + cos(a) * inner, centre.y + sin(a) * inner),
                Offset(centre.x + cos(a) * ring, centre.y + sin(a) * ring),
                strokeWidth = s * 0.014f,
                cap = StrokeCap.Round,
            )
        }

        // The wheel: a rim, three spokes with knobs past it, and the hub.
        rotate(turn, pivot = centre) {
            val rim = s * 0.11f
            drawCircle(lines, radius = rim, center = centre, style = Stroke(width = s * 0.03f))
            for (k in 0 until 3) {
                val a = (k * 2 * PI / 3 - PI / 2).toFloat()
                val end = Offset(centre.x + cos(a) * rim * 1.42f, centre.y + sin(a) * rim * 1.42f)
                drawLine(lines, centre, end, strokeWidth = s * 0.03f, cap = StrokeCap.Round)
                drawCircle(lines, radius = s * 0.028f, center = end)
            }
            drawCircle(lines, radius = s * 0.04f, center = centre)
        }
    }
}

/**
 * A vault being opened: the safe's handle is worked as a combination is dialled, three quarters
 * one way, half back, then on round to where it started, with a pause at each stop. The cycle
 * ends where it began, so it repeats without a jump.
 */
@Composable
fun UnlockingSafe(
    modifier: Modifier = Modifier,
    body: Color = MaterialTheme.colorScheme.primary,
    lines: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val turn by rememberInfiniteTransition(label = "unlocking").animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = DIAL_CYCLE
                0f at 0 using Motion.Easing
                270f at 800
                270f at 1_100 using Motion.Easing
                90f at 1_700
                90f at 2_000 using Motion.Easing
                360f at 2_800
                360f at DIAL_CYCLE
            },
        ),
        label = "unlocking handle",
    )
    // 360 and 0 are the same place: the next cycle picks up without a jump.
    Safe(turn = turn % 360f, modifier = modifier, body = body, lines = lines)
}

private const val MARKS = 24
private const val DIAL_CYCLE = 3_100
