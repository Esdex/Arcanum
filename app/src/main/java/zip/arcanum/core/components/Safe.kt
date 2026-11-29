package zip.arcanum.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import zip.arcanum.core.theme.Motion
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * A safe in the theme's colours, square, filling its box: a body on feet with its door, the
 * hinges on the left, and a wheel handle on the door inside a ring of marks. [turn] is the
 * handle's angle in degrees, [door] runs from 0, shut, to 1, swung open on its hinges, and each
 * of [papers] from 0, inside, to 1, fallen out in front of it.
 */
@Composable
fun Safe(
    turn: Float,
    modifier: Modifier = Modifier,
    door: Float = 0f,
    papers: List<Float> = emptyList(),
    body: Color = MaterialTheme.colorScheme.primary,
    lines: Color = MaterialTheme.colorScheme.onPrimary,
    paper: Color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ink: Color = MaterialTheme.colorScheme.primary,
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

        val doorTopLeft = at(DOOR_LEFT, DOOR_TOP)
        val doorSize = Size(s * DOOR_WIDTH, s * DOOR_HEIGHT)
        val doorCorner = CornerRadius(s * 0.05f)

        // Behind the door: only there once it has started to open.
        if (door > 0f) {
            drawRoundRect(Color.Black.copy(alpha = 0.55f), doorTopLeft, doorSize, doorCorner)
            papers.forEachIndexed { i, p -> if (p <= 0f) drawPaper(i, 0f, s, origin, paper, ink) }
        }

        // The hinges on the left, then the door, turned about them.
        for (y in listOf(0.28f, 0.58f)) {
            drawRoundRect(lines.copy(alpha = 0.7f), at(0.165f, y), Size(s * 0.035f, s * 0.10f), CornerRadius(s * 0.015f))
        }
        // Seen from the front, a door swinging on its left edge narrows towards it; past a right
        // angle it is its back that shows, to the left of the hinges.
        val swing = cos((door * DOOR_SWING * PI / 180).toFloat())
        withTransform({ scale(scaleX = swing, scaleY = 1f, pivot = doorTopLeft) }) {
            if (door > 0f) drawRoundRect(body, doorTopLeft, doorSize, doorCorner)
            drawRoundRect(
                lines.copy(alpha = 0.45f),
                doorTopLeft,
                doorSize,
                doorCorner,
                style = Stroke(width = s * 0.022f),
            )
            if (swing > 0f) drawHandle(turn, at(0.50f, 0.47f), s, lines)
        }

        // What has fallen out lands in front of everything.
        papers.forEachIndexed { i, p -> if (p > 0f) drawPaper(i, p, s, origin, paper, ink) }
    }
}

/** The ring of marks, which stays put, and the wheel inside it, which turns. */
private fun DrawScope.drawHandle(turn: Float, centre: Offset, s: Float, lines: Color) {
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
    rotate(turn, pivot = centre) {
        val rim = s * 0.11f
        drawCircle(lines, radius = rim, center = centre, style = Stroke(width = s * 0.03f))
        for (k in 0 until SPOKES) {
            val a = (k * 2 * PI / SPOKES - PI / 2).toFloat()
            val end = Offset(centre.x + cos(a) * rim * 1.42f, centre.y + sin(a) * rim * 1.42f)
            drawLine(lines, centre, end, strokeWidth = s * 0.03f, cap = StrokeCap.Round)
            drawCircle(lines, radius = s * 0.028f, center = end)
        }
        drawCircle(lines, radius = s * 0.04f, center = centre)
    }
}

/**
 * One sheet of paper: stacked inside the safe at 0, and at 1 lying in front of it where it
 * fell, turned a little, as if nearer. Values past 1 are a spring's overshoot and are allowed.
 */
private fun DrawScope.drawPaper(index: Int, p: Float, s: Float, origin: Offset, paper: Color, ink: Color) {
    val (inside, landed) = PAPER_PATHS[index % PAPER_PATHS.size]
    val x = inside.x + (landed.x - inside.x) * p
    val y = inside.y + (landed.y - inside.y) * p
    val centre = Offset(origin.x + x * s, origin.y + y * s)
    val tilt = PAPER_TILTS[index % PAPER_TILTS.size] * p
    val near = 1f + 0.18f * p
    val w = s * 0.22f
    val h = s * 0.28f
    translate(centre.x, centre.y) {
        rotate(tilt, pivot = Offset.Zero) {
            scale(near, pivot = Offset.Zero) {
                drawRoundRect(paper, Offset(-w / 2, -h / 2), Size(w, h), CornerRadius(s * 0.015f))
                drawRect(ink.copy(alpha = 0.55f), Offset(-w * 0.34f, -h * 0.34f), Size(w * 0.40f, s * 0.018f))
                for (line in 0 until 4) {
                    val ly = -h * 0.12f + line * h * 0.13f
                    drawRect(ink.copy(alpha = 0.25f), Offset(-w * 0.34f, ly), Size(w * if (line == 3) 0.42f else 0.68f, s * 0.010f))
                }
            }
        }
    }
}

/**
 * Where an opening of this safe on one screen leaves its handle, for the next screen to carry on
 * from. Mounting and what follows a mount are two screens, and the handle would otherwise jump as
 * one fades into the other.
 */
object SafeHandoff {
    @Volatile var turn: Float = 0f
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
    val angle = turn % 360f
    SafeHandoff.turn = angle
    Safe(turn = angle, modifier = modifier, body = body, lines = lines)
}

/**
 * The vault is open: the handle, picked up where the mounting screen left it, comes to rest with
 * a spoke upright, the door swings open on its hinges, and the papers inside fall out in front
 * of the safe one after another. [onDoorOpening] is the moment the door gives, for a haptic;
 * [onDone] is when the last paper has landed.
 */
@Composable
fun OpeningSafe(
    modifier: Modifier = Modifier,
    onDoorOpening: () -> Unit = {},
    onDone: () -> Unit = {},
) {
    val start = remember { SafeHandoff.turn }
    val turn = remember { Animatable(start) }
    val door = remember { Animatable(0f) }
    val papers = remember { List(PAPER_PATHS.size) { Animatable(0f) } }
    val doorOpening by rememberUpdatedState(onDoorOpening)
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        // To the next place a spoke stands upright, a little way on: the handle runs down
        // rather than snapping to a stop.
        val step = 360f / SPOKES
        val rest = ceil((start + step / 3) / step) * step
        turn.animateTo(rest, tween(Motion.SCREEN + Motion.QUICK, easing = Motion.Easing))
        delay(Motion.QUICK.toLong())
        doorOpening()
        door.animateTo(1f, tween(DOOR_OPEN, easing = Motion.Easing))
        coroutineScope {
            papers.mapIndexed { i, p ->
                async {
                    delay(i * PAPER_STAGGER)
                    p.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 260f))
                }
            }.awaitAll()
        }
        done()
    }
    Safe(
        turn = turn.value,
        modifier = modifier,
        door = door.value,
        papers = papers.map { it.value },
    )
}

/**
 * A vault being closed, the reverse of [OpeningSafe]: the safe comes in open with the papers in
 * front of it, they go back in one after another, last out first in, the door swings shut and
 * the handle turns to lock it. [onDoorShut] is the moment the door meets the body, for a haptic;
 * [onDone] is when the handle has stopped.
 */
@Composable
fun ClosingSafe(
    modifier: Modifier = Modifier,
    onDoorShut: () -> Unit = {},
    onDone: () -> Unit = {},
) {
    val turn = remember { Animatable(0f) }
    val door = remember { Animatable(1f) }
    val papers = remember { List(PAPER_PATHS.size) { Animatable(1f) } }
    val doorShut by rememberUpdatedState(onDoorShut)
    val done by rememberUpdatedState(onDone)
    LaunchedEffect(Unit) {
        delay(Motion.STANDARD.toLong())
        coroutineScope {
            // The one on top went in last: it comes back first.
            papers.reversed().mapIndexed { i, p ->
                async {
                    delay(i * PAPER_STAGGER)
                    p.animateTo(0f, tween(Motion.SCREEN, easing = Motion.Easing))
                }
            }.awaitAll()
        }
        door.animateTo(0f, tween(DOOR_OPEN, easing = Motion.Easing))
        doorShut()
        turn.animateTo(-270f, tween(Motion.SCREEN * 2, easing = Motion.Easing))
        done()
    }
    Safe(
        turn = turn.value,
        modifier = modifier,
        door = door.value,
        papers = papers.map { it.value },
    )
}

private const val MARKS = 24
private const val SPOKES = 3
private const val DIAL_CYCLE = 3_100

// The door's place on the body, as shares of the box, and how far it swings, in degrees.
private const val DOOR_LEFT = 0.21f
private const val DOOR_TOP = 0.19f
private const val DOOR_WIDTH = 0.58f
private const val DOOR_HEIGHT = 0.56f
private const val DOOR_SWING = 105f
private const val DOOR_OPEN = 550

// Each paper: where it sits inside, and where it lands in front; the last listed is drawn on top.
private val PAPER_PATHS = listOf(
    Offset(0.47f, 0.50f) to Offset(0.34f, 0.97f),
    Offset(0.53f, 0.48f) to Offset(0.66f, 0.99f),
    Offset(0.50f, 0.52f) to Offset(0.50f, 0.93f),
)
private val PAPER_TILTS = listOf(-18f, 14f, -4f)
private const val PAPER_STAGGER = 90L
