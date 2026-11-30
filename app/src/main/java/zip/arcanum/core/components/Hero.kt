package zip.arcanum.core.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import zip.arcanum.core.theme.Motion

/**
 * The animations that head a screen. Each is drawn in Compose, in the theme's colours, rather
 * than played from an animation file: the LottieFiles files came under their own license while
 * the repository says Apache-2.0 for everything in it, two of them were made for other companies,
 * and none followed the theme, Material You or AMOLED.
 */
enum class Hero(val loops: Boolean = true) {
    /** Something is on its way: dots rising in turn in a circle. */
    LOADING,

    /** Wanders to and fro where there is nothing to show. */
    GHOST,

    /** Something could not be shown: plays once, as the failed operations' does, rather than going on. */
    ERROR(loops = false),

    /** The vault was closed under it: a padlock shuts, once. Not an error, so not the cross. */
    LOCKED(loops = false),
}

/**
 * The size of the picture a screen is about: a result, a wait, an empty list, a warning. One
 * size, so going from one such screen to the next never makes the picture jump.
 */
val HeroSize: Dp = 160.dp

/** The same kind of picture in a dialog, where it shares the room with text and buttons. */
val HeroSizeInDialog: Dp = 120.dp

/** An animation at the head of a screen, in a square of [size]. [speed] paces the ones that go on. */
@Composable
fun HeroAnimation(hero: Hero, modifier: Modifier = Modifier, size: Dp = HeroSize, speed: Float = 1f) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        when (hero) {
            Hero.LOADING -> LoadingDots(Modifier.fillMaxSize())
            Hero.GHOST   -> Ghost(Modifier.fillMaxSize(), speed)
            Hero.ERROR   -> ResultMark(success = false, Modifier.fillMaxSize(0.8f))
            Hero.LOCKED  -> ShuttingPadlock(Modifier.fillMaxSize(0.7f))
        }
    }
}

/** A padlock that comes in open and shuts once it is on screen. */
@Composable
private fun ShuttingPadlock(modifier: Modifier) {
    val closed = remember { Animatable(0f) }
    LaunchedEffect(Unit) { closed.animateTo(1f, tween(Motion.SCREEN, delayMillis = Motion.QUICK, easing = Motion.Easing)) }
    Padlock(closed = closed.value, modifier = modifier)
}
