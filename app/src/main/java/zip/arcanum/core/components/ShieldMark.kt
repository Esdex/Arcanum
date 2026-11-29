package zip.arcanum.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import zip.arcanum.core.theme.Motion

/**
 * "This is protected", played once: a shield is drawn in outline, fills, and a check is drawn
 * into it, as [ResultMark] draws its own. For the disguise and for an outer volume mounted with
 * its hidden one protected.
 */
@Composable
fun ShieldMark(modifier: Modifier = Modifier) {
    val outline = remember { Animatable(0f) }
    val fill    = remember { Animatable(0f) }
    val check   = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        outline.animateTo(1f, tween(Motion.SCREEN, easing = Motion.Easing))
        fill.animateTo(1f, tween(Motion.STANDARD, easing = Motion.Easing))
        check.animateTo(1f, tween(Motion.SCREEN, easing = Motion.Easing))
    }
    val edge  = MaterialTheme.colorScheme.primary
    val body  = MaterialTheme.colorScheme.primaryContainer
    val mark  = MaterialTheme.colorScheme.onPrimaryContainer
    Canvas(modifier) {
        val s = size.minDimension
        val origin = Offset((size.width - s) / 2, (size.height - s) / 2)
        fun at(x: Float, y: Float) = Offset(origin.x + x * s, origin.y + y * s)

        val shield = Path().apply {
            moveTo(at(0.50f, 0.12f).x, at(0.50f, 0.12f).y)
            lineTo(at(0.80f, 0.23f).x, at(0.80f, 0.23f).y)
            lineTo(at(0.80f, 0.46f).x, at(0.80f, 0.46f).y)
            cubicTo(at(0.80f, 0.68f).x, at(0.80f, 0.68f).y, at(0.66f, 0.82f).x, at(0.66f, 0.82f).y, at(0.50f, 0.90f).x, at(0.50f, 0.90f).y)
            cubicTo(at(0.34f, 0.82f).x, at(0.34f, 0.82f).y, at(0.20f, 0.68f).x, at(0.20f, 0.68f).y, at(0.20f, 0.46f).x, at(0.20f, 0.46f).y)
            lineTo(at(0.20f, 0.23f).x, at(0.20f, 0.23f).y)
            close()
        }
        if (fill.value > 0f) drawPath(shield, body.copy(alpha = body.alpha * fill.value))

        val measure = PathMeasure().apply { setPath(shield, false) }
        val drawn = Path()
        measure.getSegment(0f, measure.length * outline.value, drawn, true)
        drawPath(drawn, edge, style = Stroke(width = s * 0.055f, cap = StrokeCap.Round, join = StrokeJoin.Round))

        if (check.value > 0f) {
            val tick = Path().apply {
                moveTo(at(0.37f, 0.50f).x, at(0.37f, 0.50f).y)
                lineTo(at(0.47f, 0.60f).x, at(0.47f, 0.60f).y)
                lineTo(at(0.64f, 0.40f).x, at(0.64f, 0.40f).y)
            }
            val tickMeasure = PathMeasure().apply { setPath(tick, false) }
            val tickDrawn = Path()
            tickMeasure.getSegment(0f, tickMeasure.length * check.value, tickDrawn, true)
            drawPath(tickDrawn, mark, style = Stroke(width = s * 0.065f, cap = StrokeCap.Round, join = StrokeJoin.Round))
        }
    }
}
