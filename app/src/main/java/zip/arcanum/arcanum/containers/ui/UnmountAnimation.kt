package zip.arcanum.arcanum.containers.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import zip.arcanum.R
import zip.arcanum.core.components.ClosingSafe
import zip.arcanum.core.theme.Motion

/**
 * Full-screen unmount overlay, the mount's opening of the safe played backwards.
 *
 * Sequence:
 *  1. Fade to fully black (380 ms) — AppNavigation pops ContainerScreen in parallel
 *  2. The safe comes in open, with the papers lying in front of it
 *  3. The papers go back in, the door shuts (haptic) and the handle turns to lock it
 *  4. "Vault Unmounted / Your data is protected" fades in under it
 *  5. Everything fades out and [onComplete] removes the overlay
 *
 * It stands on the same [MountStage] as mounting does, so the safe that closes here is where
 * the one that opened stood.
 */
@Composable
fun UnmountAnimationOverlay(
    onComplete: () -> Unit
) {
    val haptic            = LocalHapticFeedback.current
    val currentOnComplete by rememberUpdatedState(onComplete)

    val scrimAlpha = remember { Animatable(0f) }
    val safeAlpha  = remember { Animatable(0f) }
    val textAlpha  = remember { Animatable(0f) }

    var showSafe by remember { mutableStateOf(false) }
    var locked   by remember { mutableStateOf(false) }

    BackHandler(enabled = true) { /* block all back presses during animation */ }

    LaunchedEffect(Unit) {
        // 1. Screen goes fully black, then the open safe comes in
        scrimAlpha.animateTo(1f, tween(380))
        showSafe = true
        safeAlpha.animateTo(1f, tween(Motion.STANDARD, easing = Motion.Easing))
    }

    LaunchedEffect(locked) {
        if (!locked) return@LaunchedEffect

        // 4. Text fades in, hold for reading
        textAlpha.animateTo(1f, tween(300))
        delay(900)

        // 5. Everything fades out together, then the overlay is removed
        launch { scrimAlpha.animateTo(0f, tween(520)) }
        launch { textAlpha.animateTo(0f, tween(280)) }
        launch { safeAlpha.animateTo(0f, tween(400)) }
        delay(560)
        currentOnComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .zIndex(200f)
    ) {
        // Full black scrim
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = scrimAlpha.value))
        )

        if (showSafe) {
            MountStage(
                picture = {
                    Box(
                        modifier         = Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = safeAlpha.value },
                        contentAlignment = Alignment.Center
                    ) {
                        // 3. Papers back in, door shut, handle turned
                        ClosingSafe(
                            modifier   = Modifier.fillMaxSize(),
                            onDoorShut = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                            onDone     = { locked = true }
                        )
                    }
                }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier            = Modifier.graphicsLayer { alpha = textAlpha.value }
                ) {
                    Text(
                        text       = stringResource(R.string.unmount_vault_unmounted),
                        style      = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color      = Color.White
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text  = stringResource(R.string.unmount_data_protected),
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.65f)
                    )
                }
            }
        }
    }
}
