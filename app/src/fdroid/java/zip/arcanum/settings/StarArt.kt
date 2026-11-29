package zip.arcanum.settings

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The picture at the head of Donations: a star on the circle the first screens' pictures stand
 * on, breathing and swaying a little, with sparks lighting round it in turn. Drawn here, in the
 * theme's colours, like every other picture in the app.
 */
@Composable
internal fun StarArt(modifier: Modifier = Modifier) {
    val phase by rememberInfiniteTransition(label = "star").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(STAR_CYCLE, easing = LinearEasing)),
        label = "star phase",
    )
    val circle = MaterialTheme.colorScheme.primaryContainer
    val star = MaterialTheme.colorScheme.tertiary
    val spark = MaterialTheme.colorScheme.onPrimaryContainer
    Canvas(modifier) {
        val s = size.minDimension
        val turn = (phase * 2 * PI).toFloat()
        drawCircle(circle, radius = s / 2, center = center)

        // Sparks on their own beats, each a quarter of the cycle after the last.
        for ((i, at) in SPARKS.withIndex()) {
            val glow = max(0f, sin(turn - i * (PI / 2).toFloat()))
            if (glow <= 0f) continue
            val c = Offset(center.x + (at.x - 0.5f) * s, center.y + (at.y - 0.5f) * s)
            val r = s * 0.06f * glow * glow
            drawPath(sparkPath(c, r), spark.copy(alpha = glow))
        }

        // The star breathes twice and sways once in each cycle.
        val breath = 1f + 0.04f * sin(turn * 2)
        rotate(degrees = 5f * sin(turn), pivot = center) {
            scale(breath, pivot = center) {
                val path = starPath(center, outer = s * 0.25f, inner = s * 0.11f)
                drawPath(path, star)
                // Stroked in its own colour with round joins: that rounds its points.
                drawPath(path, star, style = Stroke(width = s * 0.05f, join = StrokeJoin.Round))
            }
        }
    }
}

private fun starPath(c: Offset, outer: Float, inner: Float) = Path().apply {
    for (k in 0 until 10) {
        val r = if (k % 2 == 0) outer else inner
        val a = (k * PI / 5 - PI / 2).toFloat()
        val p = Offset(c.x + cos(a) * r, c.y + sin(a) * r)
        if (k == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y)
    }
    close()
}

/** A four-pointed spark with its sides drawn in, as light is drawn. */
private fun sparkPath(c: Offset, r: Float) = Path().apply {
    val w = r * 0.22f
    moveTo(c.x, c.y - r)
    quadraticTo(c.x + w, c.y - w, c.x + r, c.y)
    quadraticTo(c.x + w, c.y + w, c.x, c.y + r)
    quadraticTo(c.x - w, c.y + w, c.x - r, c.y)
    quadraticTo(c.x - w, c.y - w, c.x, c.y - r)
    close()
}

private const val STAR_CYCLE = 4_000

// Where the sparks light, as shares of the circle.
private val SPARKS = listOf(Offset(0.24f, 0.26f), Offset(0.78f, 0.30f), Offset(0.76f, 0.76f), Offset(0.26f, 0.72f))
