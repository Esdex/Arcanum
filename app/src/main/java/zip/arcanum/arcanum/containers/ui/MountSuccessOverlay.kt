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
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import zip.arcanum.R
import zip.arcanum.core.components.OpeningSafe
import zip.arcanum.core.theme.Motion

/**
 * Full-screen overlay shown after a successful vault mount.
 *
 * It takes over from the mounting screen with the same safe in the same place ([MountStage]),
 * so the one fades into the other without the picture moving:
 *  1. The handle, picked up where mounting left it, runs down and stops
 *  2. The door swings open (haptic) and the papers inside fall out in front of the safe
 *  3. "Vault Unlocked" fades in under it
 *  4. [onUnlockAnimationComplete] - scanning starts in background
 *  5. Text crossfades to "Indexing Vault" + live scan status
 *  6. Overlay is dismissed by AppNavigation when [phase] reaches ScanComplete
 */
@Composable
fun MountSuccessOverlay(
    phase: MountCoordinator.Phase,
    onUnlockAnimationComplete: () -> Unit
) {
    BackHandler(enabled = true) { /* block back during entire sequence */ }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val haptic                  = LocalHapticFeedback.current
    val currentOnUnlockComplete by rememberUpdatedState(onUnlockAnimationComplete)

    val textAlpha = remember { Animatable(0f) }
    var opened    by remember { mutableStateOf(false) }

    LaunchedEffect(opened) {
        if (!opened) return@LaunchedEffect
        textAlpha.animateTo(1f, tween(Motion.SCREEN, easing = Motion.Easing))
        delay(700)
        // Begin scanning (the text below moves on to Indexing by itself, through phase)
        currentOnUnlockComplete()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
                    }
                }
            }
    ) {
        MountStage(
            picture = {
                OpeningSafe(
                    modifier      = Modifier.fillMaxSize(),
                    onDoorOpening = { haptic.performHapticFeedback(HapticFeedbackType.LongPress) },
                    onDone        = { opened = true }
                )
            }
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier            = Modifier.graphicsLayer { alpha = textAlpha.value }
            ) {
                when (phase) {
                    is MountCoordinator.Phase.Unlocking -> {
                        Text(
                            text       = stringResource(R.string.mount_vault_unlocked),
                            style      = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color      = Color.White
                        )
                    }
                    is MountCoordinator.Phase.Indexing -> {
                        Text(
                            text       = stringResource(R.string.mount_indexing_vault),
                            style      = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color      = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        val mediaFilesStr = pluralStringResource(R.plurals.mount_media_files, phase.found, phase.found)
                        val statusText = buildString {
                            if (phase.found > 0) append(mediaFilesStr)
                            if (phase.currentPath.isNotEmpty()) {
                                if (isNotEmpty()) append(" · ")
                                append(phase.currentPath.substringAfterLast('/'))
                            }
                        }
                        Text(
                            text      = statusText.ifEmpty { stringResource(R.string.mount_scanning) },
                            style     = MaterialTheme.typography.bodySmall,
                            color     = Color.White.copy(alpha = 0.6f),
                            textAlign = TextAlign.Center,
                            maxLines  = 1,
                            overflow  = TextOverflow.Ellipsis
                        )
                    }
                    is MountCoordinator.Phase.ScanComplete -> {
                        Text(
                            text       = stringResource(R.string.mount_indexing_vault),
                            style      = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color      = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text  = stringResource(R.string.common_done),
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.6f)
                        )
                    }
                    else -> {}
                }
            }
        }
    }
}
