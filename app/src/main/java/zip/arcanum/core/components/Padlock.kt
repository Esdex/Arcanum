package zip.arcanum.core.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate

/**
 * A padlock in the theme's colours, square, filling its box. [closed] runs from 0, the shackle raised
 * and swung open, to 1, shut into the body.
 */
@Composable
fun Padlock(closed: Float, modifier: Modifier = Modifier) {
    val body = MaterialTheme.colorScheme.primary
    val shackle = MaterialTheme.colorScheme.onSurfaceVariant
    val keyhole = MaterialTheme.colorScheme.onPrimary
    Canvas(modifier) {
        val w = size.minDimension
        val cx = size.width / 2
        val top = (size.height - w) / 2
        val bodyTop = top + w * 0.44f
        val bodyWidth = w * 0.66f
        val bodyHeight = w * 0.48f
        val radius = w * 0.20f
        val arcCentre = top + w * 0.30f
        val open = 1f - closed.coerceIn(0f, 1f)

        // The shackle: raised and swung about its right leg as it opens.
        translate(top = -w * 0.14f * open) {
            rotate(degrees = -28f * open, pivot = Offset(cx + radius, bodyTop)) {
                val path = Path().apply {
                    moveTo(cx - radius, bodyTop + w * 0.04f)
                    lineTo(cx - radius, arcCentre)
                    arcTo(Rect(cx - radius, arcCentre - radius, cx + radius, arcCentre + radius), 180f, 180f, false)
                    lineTo(cx + radius, bodyTop + w * 0.04f)
                }
                drawPath(path, shackle, style = Stroke(width = w * 0.09f, cap = StrokeCap.Round))
            }
        }
        drawRoundRect(body, Offset(cx - bodyWidth / 2, bodyTop), Size(bodyWidth, bodyHeight), CornerRadius(w * 0.10f))
        drawCircle(keyhole, radius = w * 0.055f, center = Offset(cx, bodyTop + bodyHeight * 0.42f))
        drawRoundRect(
            keyhole,
            Offset(cx - w * 0.022f, bodyTop + bodyHeight * 0.42f),
            Size(w * 0.044f, bodyHeight * 0.30f),
            CornerRadius(w * 0.02f),
        )
    }
}
