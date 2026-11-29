package zip.arcanum.onboarding

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import zip.arcanum.core.components.UnlockingSafe
import zip.arcanum.core.theme.Motion

/**
 * The pictures of the first screens, one per page, all drawn here in the theme's colours. Each
 * after the first stands on the same circle, so the four read as one set.
 */
internal enum class OnboardingArt { WELCOME, VAULT, GALLERY, CALCULATOR }

/** [shown] is whether this page is the one on screen: the icon springs up when it becomes so. */
@Composable
internal fun OnboardingArtView(art: OnboardingArt, shown: Boolean, modifier: Modifier = Modifier) {
    when (art) {
        OnboardingArt.WELCOME    -> AppIconArt(shown, modifier)
        OnboardingArt.VAULT      -> OnCircle(modifier) { UnlockingSafe(Modifier.fillMaxSize(0.62f)) }
        OnboardingArt.GALLERY    -> GalleryArt(modifier)
        OnboardingArt.CALCULATOR -> CalculatorArt(modifier)
    }
}

/** The circle the pictures stand on, as wide as the icon on the first page. */
@Composable
private fun OnCircle(modifier: Modifier, content: @Composable () -> Unit) {
    val circle = MaterialTheme.colorScheme.primaryContainer
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(CIRCLE)) { drawCircle(circle) }
        Box(Modifier.size(CIRCLE), contentAlignment = Alignment.Center) { content() }
    }
}

/**
 * Arcanum's own icon, as the launcher shows it, in the phone's own icon shape. It springs up
 * once when [shown], and now and then light runs across it.
 */
@Composable
private fun AppIconArt(shown: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val px = with(LocalDensity.current) { CIRCLE.roundToPx() }
    val icon = remember(px) { context.packageManager.getApplicationIcon(context.applicationInfo).toBitmap(px, px).asImageBitmap() }
    val pop = remember { Animatable(START_SCALE) }
    LaunchedEffect(shown) {
        if (shown) pop.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow))
    }
    // Where the light is, from before the icon's left edge to past its right, then a rest.
    val sweep by rememberInfiniteTransition(label = "shine").animateFloat(
        initialValue = -SHINE_WIDTH,
        targetValue = -SHINE_WIDTH,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = SHINE_CYCLE
                -SHINE_WIDTH at 0
                -SHINE_WIDTH at SHINE_REST using Motion.Easing
                1f + SHINE_WIDTH at SHINE_CYCLE
            },
        ),
        label = "shine sweep",
    )
    Box(modifier, contentAlignment = Alignment.Center) {
        Image(
            icon,
            contentDescription = null,
            modifier = Modifier
                .size(CIRCLE)
                .graphicsLayer {
                    scaleX = pop.value
                    scaleY = pop.value
                    // Its own layer, so the light lands only where the icon is.
                    compositingStrategy = CompositingStrategy.Offscreen
                }
                .drawWithContent {
                    drawContent()
                    val x = size.width * sweep
                    val band = size.width * SHINE_WIDTH
                    drawRect(
                        Brush.linearGradient(
                            0f to Color.Transparent,
                            0.5f to Color.White.copy(alpha = 0.35f),
                            1f to Color.Transparent,
                            start = Offset(x - band, 0f),
                            end = Offset(x + band, size.height * 0.6f),
                        ),
                        blendMode = BlendMode.SrcAtop,
                    )
                },
        )
    }
}

/** Three photographs in a pile fan out, stay a moment, and gather again. */
@Composable
private fun GalleryArt(modifier: Modifier) {
    val fan by rememberInfiniteTransition(label = "gallery").animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = FAN_CYCLE
                0f at 0
                0f at 500 using Motion.Easing
                1f at 1_200
                1f at 2_700 using Motion.Easing
                0f at 3_400
            },
        ),
        label = "gallery fan",
    )
    val card = MaterialTheme.colorScheme.surface
    val edge = MaterialTheme.colorScheme.outlineVariant
    val sky = MaterialTheme.colorScheme.secondaryContainer
    val hill = MaterialTheme.colorScheme.primary
    val sun = MaterialTheme.colorScheme.tertiary
    OnCircle(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.minDimension
            val w = s * 0.36f
            val h = s * 0.44f
            val pivot = Offset(center.x, center.y + h * 0.55f)
            // Back to front: left, right, then the middle one on top.
            for (side in listOf(-1, 1, 0)) {
                rotate(side * 16f * fan, pivot = pivot) {
                    translate(left = side * s * 0.05f * fan) {
                        val topLeft = Offset(center.x - w / 2, center.y - h / 2)
                        drawRoundRect(card, topLeft, Size(w, h), CornerRadius(s * 0.03f))
                        drawRoundRect(edge, topLeft, Size(w, h), CornerRadius(s * 0.03f), style = Stroke(s * 0.008f))
                        val inset = s * 0.025f
                        val pic = Rect(topLeft.x + inset, topLeft.y + inset, topLeft.x + w - inset, topLeft.y + h * 0.72f)
                        drawRoundRect(sky, pic.topLeft, pic.size, CornerRadius(s * 0.015f))
                        drawCircle(sun, radius = s * 0.035f, center = Offset(pic.left + pic.width * 0.72f, pic.top + pic.height * 0.30f))
                        val hills = Path().apply {
                            moveTo(pic.left, pic.bottom)
                            lineTo(pic.left + pic.width * 0.35f, pic.top + pic.height * 0.45f)
                            lineTo(pic.left + pic.width * 0.58f, pic.top + pic.height * 0.75f)
                            lineTo(pic.left + pic.width * 0.75f, pic.top + pic.height * 0.58f)
                            lineTo(pic.right, pic.bottom)
                            close()
                        }
                        drawPath(hills, hill)
                    }
                }
            }
        }
    }
}

/**
 * A calculator taking a PIN: four keys light in turn, a dot for each appears on its screen, and
 * then the screen shows a padlock, as Arcanum opens behind the calculator it pretends to be.
 */
@Composable
private fun CalculatorArt(modifier: Modifier) {
    val phase by rememberInfiniteTransition(label = "calculator").animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(CALC_CYCLE, easing = LinearEasing)),
        label = "calculator phase",
    )
    val body = MaterialTheme.colorScheme.primary
    val key = MaterialTheme.colorScheme.onPrimary
    val screen = MaterialTheme.colorScheme.onPrimary
    val ink = MaterialTheme.colorScheme.primary
    OnCircle(modifier) {
        Canvas(Modifier.fillMaxSize()) {
            val s = size.minDimension
            val w = s * 0.44f
            val h = s * 0.60f
            val left = center.x - w / 2
            val top = center.y - h / 2
            drawRoundRect(body, Offset(left, top), Size(w, h), CornerRadius(s * 0.05f))

            val pad = s * 0.035f
            val screenRect = Rect(left + pad, top + pad, left + w - pad, top + pad + h * 0.22f)
            drawRoundRect(screen.copy(alpha = 0.9f), screenRect.topLeft, screenRect.size, CornerRadius(s * 0.02f))

            // Which keys are pressed and when, as parts of the cycle.
            val pressed = PRESSES.indexOfLast { phase >= it.first }
            val lit = PRESSES.firstOrNull { phase >= it.first && phase < it.first + PRESS_LENGTH }?.second
            val cols = 3
            val rows = 4
            val gap = s * 0.018f
            val gridTop = screenRect.bottom + pad * 0.8f
            val keyW = (w - 2 * pad - (cols - 1) * gap) / cols
            val keyH = (top + h - pad - gridTop - (rows - 1) * gap) / rows
            for (r in 0 until rows) for (c in 0 until cols) {
                val index = r * cols + c
                drawRoundRect(
                    key.copy(alpha = if (index == lit) 1f else 0.35f),
                    Offset(left + pad + c * (keyW + gap), gridTop + r * (keyH + gap)),
                    Size(keyW, keyH),
                    CornerRadius(s * 0.012f),
                )
            }

            if (phase < LOCK_FROM) {
                // A dot on the screen for each key pressed so far.
                val dots = pressed + 1
                for (i in 0 until dots) {
                    drawCircle(
                        ink,
                        radius = s * 0.014f,
                        center = Offset(screenRect.left + screenRect.width * (0.30f + i * 0.13f), screenRect.center.y),
                    )
                }
            } else {
                // The screen gives way to a padlock.
                val a = ((phase - LOCK_FROM) / 0.06f).coerceIn(0f, 1f) * ((1f - phase) / 0.06f).coerceIn(0f, 1f)
                val lockW = screenRect.height * 0.55f
                val lockH = screenRect.height * 0.42f
                val lockTop = screenRect.center.y - lockH * 0.25f
                val shackleR = lockW * 0.30f
                drawArc(
                    ink.copy(alpha = a),
                    startAngle = 180f,
                    sweepAngle = 180f,
                    useCenter = false,
                    topLeft = Offset(screenRect.center.x - shackleR, lockTop - shackleR * 1.2f),
                    size = Size(shackleR * 2, shackleR * 2),
                    style = Stroke(width = s * 0.012f),
                )
                drawRoundRect(
                    ink.copy(alpha = a),
                    Offset(screenRect.center.x - lockW / 2, lockTop),
                    Size(lockW, lockH),
                    CornerRadius(s * 0.008f),
                )
            }
        }
    }
}

/** The icon and the circles under the other pictures are this wide. */
private val CIRCLE = 168.dp
private const val START_SCALE = 0.6f

// The light's width as a share of the icon; a rest, then one pass as long as the shimmer's.
private const val SHINE_WIDTH = 0.35f
private const val SHINE_REST = 2_400
private const val SHINE_CYCLE = SHINE_REST + Motion.SHIMMER

private const val FAN_CYCLE = 4_000

// The calculator: when each of four keys is pressed (as a share of the cycle) and which key it is,
// numbered from the top left; how long a key stays lit; and when the screen turns into the lock.
private const val CALC_CYCLE = 4_400
private val PRESSES = listOf(0.08f to 3, 0.20f to 1, 0.32f to 8, 0.44f to 5)
private const val PRESS_LENGTH = 0.07f
private const val LOCK_FROM = 0.60f
