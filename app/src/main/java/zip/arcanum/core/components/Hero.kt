package zip.arcanum.core.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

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
}

/** An animation at the head of a screen, in a square of [size]. [speed] paces the ones that go on. */
@Composable
fun HeroAnimation(hero: Hero, modifier: Modifier = Modifier, size: Dp = 160.dp, speed: Float = 1f) {
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        when (hero) {
            Hero.LOADING -> LoadingDots(Modifier.fillMaxSize())
            Hero.GHOST   -> Ghost(Modifier.fillMaxSize(), speed)
            Hero.ERROR   -> ResultMark(success = false, Modifier.fillMaxSize(0.8f))
        }
    }
}
