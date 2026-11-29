package zip.arcanum.core.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.LottieConstants
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition

/**
 * Animated empty-state placeholder. [hero] is the drawn animation over the text; [lottieRes]
 * is the old way, still taken by the few screens whose picture is not drawn yet. Neither shows
 * just the text.
 *
 * [loop] is what an empty screen wants and what a failed one does not: nothing is going to
 * change while the message is up, and an error that keeps replaying its animation reads as
 * something still happening.
 */
@Composable
fun EmptyStateView(
    title: String,
    modifier: Modifier = Modifier,
    hero: Hero? = null,
    lottieRes: Int? = null,
    subtitle: String? = null,
    loop: Boolean = true
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Column(
            modifier            = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (hero != null) {
                HeroAnimation(hero, size = HERO_SIZE, speed = if (hero.loops) HERO_SPEED else 1f)
                Spacer(Modifier.height(16.dp))
            } else if (lottieRes != null) {
                val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(lottieRes))
                val progress    by animateLottieCompositionAsState(
                    composition = composition,
                    iterations  = if (loop) LottieConstants.IterateForever else 1,
                    speed       = HERO_SPEED
                )
                LottieAnimation(
                    composition = composition,
                    progress    = { progress },
                    modifier    = Modifier.size(HERO_SIZE)
                )
                Spacer(Modifier.height(16.dp))
            }
            Text(
                text       = title,
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color      = MaterialTheme.colorScheme.onSurface,
                textAlign  = TextAlign.Center
            )
            if (subtitle != null) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text      = subtitle,
                    style     = MaterialTheme.typography.bodyMedium,
                    color     = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier  = Modifier.padding(horizontal = 32.dp)
                )
            }
        }
    }
}

private val HERO_SIZE = 200.dp
private const val HERO_SPEED = 0.8f
