package zip.arcanum.core.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ProgressIndicatorDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/*
 * Two spinners for the whole app, where there were nine sizes and three line widths. A wait
 * that a whole screen is about is not a spinner at all but a picture: Hero.LOADING.
 */

/** Something is on its way to this place on the screen: a page, a list, a picture. */
@Composable
fun LoadingSpinner(modifier: Modifier = Modifier, color: Color = ProgressIndicatorDefaults.circularColor) {
    CircularProgressIndicator(modifier.size(40.dp), color = color)
}

/** In place of a button's label or icon while what the button started is running. */
@Composable
fun InlineSpinner(modifier: Modifier = Modifier, color: Color = ProgressIndicatorDefaults.circularColor) {
    CircularProgressIndicator(modifier.size(20.dp), color = color, strokeWidth = 2.dp)
}
