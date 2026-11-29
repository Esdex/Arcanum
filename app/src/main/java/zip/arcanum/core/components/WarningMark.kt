package zip.arcanum.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import kotlinx.coroutines.launch
import zip.arcanum.core.theme.Motion

/**
 * "Read this before you go on", played once: a triangle with rounded corners springs up, the
 * exclamation mark is drawn into it from the top down, and its dot drops in last. [danger] is
 * for the warnings about something that cannot be taken back, and takes the error colours.
 */
@Composable
fun WarningMark(modifier: Modifier = Modifier, danger: Boolean = false) {
    val pop  = remember { Animatable(0f) }
    val draw = remember { Animatable(0f) }
    val dot  = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        launch { pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
        draw.animateTo(1f, tween(Motion.STANDARD, delayMillis = Motion.QUICK, easing = Motion.Easing))
        dot.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
    }
    val fill = if (danger) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.tertiaryContainer
    val mark = if (danger) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onTertiaryContainer
    Canvas(modifier) {
        val s = size.minDimension
        val origin = Offset((size.width - s) / 2, (size.height - s) / 2)
        fun at(x: Float, y: Float) = Offset(origin.x + x * s, origin.y + y * s)

        // Filled and stroked in the same colour with round joins: that is what rounds the corners.
        val triangle = Path().apply {
            moveTo(at(0.50f, 0.18f).x, at(0.50f, 0.18f).y)
            lineTo(at(0.86f, 0.80f).x, at(0.86f, 0.80f).y)
            lineTo(at(0.14f, 0.80f).x, at(0.14f, 0.80f).y)
            close()
        }
        scale(pop.value, pivot = at(0.50f, 0.60f)) {
            drawPath(triangle, fill)
            drawPath(triangle, fill, style = Stroke(width = s * 0.10f, join = StrokeJoin.Round))

            val stroke = s * 0.075f
            val top = at(0.50f, 0.38f)
            val bottom = at(0.50f, 0.60f)
            if (draw.value > 0f) drawLine(mark, top, top + (bottom - top) * draw.value, stroke, StrokeCap.Round)
            if (dot.value > 0f) {
                // Falls from where the stroke ends to its place under it.
                val y = 0.60f + (0.71f - 0.60f) * dot.value
                drawCircle(mark, radius = stroke * 0.62f, center = at(0.50f, y))
            }
        }
    }
}
