package zip.arcanum.core.theme

import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.TweenSpec
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.grid.LazyGridItemScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * How long things move, for the whole app: one scale, so a screen, a wizard step and a banner
 * each move as the same kind of thing moves everywhere else. Things go a step faster than they
 * came: what leaves needs no reading (Material's rule). Times in milliseconds.
 */
object Motion {
    /** Small things appearing in place: a hint, a badge, a check box, the fast-scroll handle. */
    const val QUICK = 150

    /** Content changing in place: a title, a folder's list, a chip, a selection, controls showing. */
    const val STANDARD = 250

    /** Whole screens and panels coming in or going: a vault, a settings page, a viewer, a wizard step. */
    const val SCREEN = 350

    /** A colour drifting behind everything, slow enough not to be seen as a change. */
    const val AMBIENT = 700

    /** A drawing that shows itself once, as it is drawn: the storage ring. */
    const val REVEAL = 900

    /** One pass of the light over something still loading. */
    const val SHIMMER = 1_400

    /** The one curve for everything that moves from one place to another. */
    val Easing: Easing = EaseInOutCubic

    fun <T> quick(): TweenSpec<T> = tween(QUICK, easing = Easing)

    fun <T> standard(): TweenSpec<T> = tween(STANDARD, easing = Easing)

    fun <T> screen(): TweenSpec<T> = tween(SCREEN, easing = Easing)

    /** For what follows a measured value, like a position read a few times a second: no speeding up or slowing down. */
    fun <T> linear(durationMillis: Int): TweenSpec<T> = tween(durationMillis, easing = LinearEasing)

    /**
     * Items making room in a list. A spring rather than a time: a move cut short by the next
     * change (a second delete, a sort while things still slide) carries on from where it is
     * instead of starting over. No bounce; it settles in about [SCREEN].
     */
    fun <T> place(): SpringSpec<T> =
        spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMediumLow)
}

/**
 * How a row moves when its list changes: one that arrives fades in where it lands, one that
 * leaves fades where it stood, and the rest walk into the gap or out of the way instead of
 * jumping. The gallery was asked for this first; every list does it the same way.
 */
fun LazyItemScope.listItemMotion(): Modifier =
    Modifier.animateItem(fadeInSpec = Motion.standard(), placementSpec = Motion.place(), fadeOutSpec = Motion.quick())

/** [listItemMotion] for a tile in a grid. */
fun LazyGridItemScope.gridItemMotion(): Modifier =
    Modifier.animateItem(fadeInSpec = Motion.standard(), placementSpec = Motion.place(), fadeOutSpec = Motion.quick())

/**
 * The corners of the app, by what they round. Anything fully rounded (buttons, capsules, thin
 * progress bars) is a [pill], whatever its height.
 */
object Corners {
    /** A small mark on a tile: the file type on a preview. */
    val Badge = 5.dp

    /** A label or a hint over a picture. */
    val Small = 8.dp

    /** A file tile, a small cover, a code block. */
    val Tile = 12.dp

    /** A card in a screen: an option to pick, a notice, a warning, the floating button. */
    val Card = 16.dp

    /** A large picture: the app icon in About, the cover in the player. */
    val Large = 20.dp

    /** Dialogs, sheets and the outer corners of a group of rows (Material's extra large). */
    val Panel = 28.dp

    /** Where rows of one group meet. */
    val Inner = 6.dp

    /** Fully rounded at any height. */
    val pill = RoundedCornerShape(50)
}
