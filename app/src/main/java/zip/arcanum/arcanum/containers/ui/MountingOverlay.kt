package zip.arcanum.arcanum.containers.ui

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import zip.arcanum.R
import zip.arcanum.core.components.ResultMark
import zip.arcanum.core.components.UnlockingSafe
import zip.arcanum.core.theme.Corners

/**
 * Full-screen mounting overlay shown while PBKDF2 + AES decryption runs (isError = false)
 * or after a failed attempt (isError = true).
 * Fade in/out is handled by the AnimatedVisibility wrapper in VaultScreen.
 * Blocks back during loading; back acts as dismiss on error.
 */
@Composable
fun MountingOverlay(
    isError: Boolean = false,
    errorMessage: String? = null,
    showCredentialHints: Boolean = true,
    logs: List<String>? = null,
    onCancel: () -> Unit,
    onDismissError: () -> Unit = {},
    /** Non-null when this failure is one Argon2id has not been tried against (#177). */
    onTryArgon2: (() -> Unit)? = null,
    /** true when that offer is about the hidden volume being protected, not this vault. */
    argon2OfferIsHidden: Boolean = false,
    /** Non-null when the refusal was the memory guard's headroom and can be insisted on. */
    onTryAnyway: (() -> Unit)? = null
) {
    BackHandler(enabled = true) {
        if (isError) onDismissError()
        // else: silently block back while decryption is running
    }

    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }

    val sub1 = stringResource(R.string.mount_subtitle_1)
    val sub2 = stringResource(R.string.mount_subtitle_2)
    val sub3 = stringResource(R.string.mount_subtitle_3)
    val sub4 = stringResource(R.string.mount_subtitle_4)
    val sub5 = stringResource(R.string.mount_subtitle_5)
    val subtitles = remember { listOf(sub1, sub2, sub3, sub4, sub5) }
    var subtitleIndex by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(10_000)
            subtitleIndex = (subtitleIndex + 1) % subtitles.size
        }
    }

    LaunchedEffect(isError) {
        if (isError) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                view.performHapticFeedback(HapticFeedbackConstants.REJECT)
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
            }
        }
    }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication        = null
            ) { /* absorb touches — prevents click-through to vault list */ }
    ) {
        Crossfade(
            targetState   = isError,
            animationSpec = tween(400),
            modifier      = Modifier.fillMaxSize(),
            label         = "mount_overlay_state"
        ) { error ->
            if (error) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier            = Modifier.padding(horizontal = 40.dp)
                    ) {
                        ResultMark(success = false, modifier = Modifier.size(STAGE_PICTURE))

                        Spacer(Modifier.height(36.dp))

                        Text(
                            text       = stringResource(R.string.mount_error_title),
                            style      = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color      = Color.White,
                            textAlign  = TextAlign.Center
                        )

                        Spacer(Modifier.height(14.dp))

                        if (showCredentialHints) {
                            // Failed decryption - could be any of several credential factors, so keep
                            // the generic body plus the checklist of things to verify.
                            Text(
                                text      = stringResource(R.string.mount_error_body),
                                style     = MaterialTheme.typography.bodyMedium,
                                color     = Color.White.copy(alpha = 0.6f),
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(12.dp))

                            listOf(
                                stringResource(R.string.mount_error_reason_password),
                                stringResource(R.string.mount_error_reason_pim),
                                stringResource(R.string.mount_error_reason_prf),
                                stringResource(R.string.mount_error_reason_not_valid),
                                stringResource(R.string.mount_error_reason_old_algo),
                            ).forEach { item ->
                                Text(
                                    text     = "• $item",
                                    style    = MaterialTheme.typography.bodySmall,
                                    color    = Color.White.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 2.dp)
                                )
                            }
                        } else {
                            // Specific, self-explanatory failure (e.g. read-only storage location):
                            // show its reason verbatim instead of the credential checklist.
                            Text(
                                text      = errorMessage ?: stringResource(R.string.mount_error_body),
                                style     = MaterialTheme.typography.bodyMedium,
                                color     = Color.White.copy(alpha = 0.6f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                // Where the success screen puts its safe, to the pixel: the handle that stops
                // there is this one, carried on through SafeHandoff.
                MountStage(picture = { UnlockingSafe(Modifier.fillMaxSize()) }) {
                    Text(
                        text       = stringResource(R.string.mount_unlocking),
                        style      = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color      = Color.White
                    )

                    Spacer(Modifier.height(10.dp))

                    if (logs != null) {
                        MountLogTerminal(logs = logs, modifier = Modifier.fillMaxWidth())
                    } else {
                        AnimatedContent(
                            targetState    = subtitleIndex,
                            transitionSpec = { fadeIn(tween(600)) togetherWith fadeOut(tween(400)) },
                            label          = "subtitle"
                        ) { index ->
                            Text(
                                text      = subtitles[index],
                                style     = MaterialTheme.typography.bodyMedium,
                                color     = Color.White.copy(alpha = 0.6f),
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }
        }

        // Log terminal (shown in place of rotating subtitle when showMountLog is on)

        // Bottom action — anchored to the bottom
        if (isError) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp, start = 24.dp, end = 24.dp)
            ) {
                /* The whole point of the offer is that the cost is visible before it is
                   paid: a derivation of this kind takes hundreds of megabytes and
                   seconds, so it is never spent on a guess. */
                if (onTryAnyway != null) {
                    Button(onClick = onTryAnyway) {
                        Text(stringResource(R.string.mount_argon2_try_anyway),
                             style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = onDismissError) {
                        Text(stringResource(R.string.common_ok),
                             color = Color.White.copy(alpha = 0.7f),
                             style = MaterialTheme.typography.labelLarge)
                    }
                } else if (onTryArgon2 != null) {
                    Text(
                        text      = stringResource(
                            if (argon2OfferIsHidden) R.string.mount_argon2_offer_hidden
                            else R.string.mount_argon2_offer
                        ),
                        style     = MaterialTheme.typography.bodyMedium,
                        color     = Color.White.copy(alpha = 0.7f),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(onClick = onTryArgon2) {
                        Text(stringResource(
                                 if (argon2OfferIsHidden) R.string.mount_argon2_try_hidden
                                 else R.string.mount_argon2_try),
                             style = MaterialTheme.typography.labelLarge)
                    }
                    Spacer(Modifier.height(4.dp))
                    TextButton(onClick = onDismissError) {
                        Text(stringResource(R.string.common_ok),
                             color = Color.White.copy(alpha = 0.7f),
                             style = MaterialTheme.typography.labelLarge)
                    }
                } else {
                    Button(onClick = onDismissError) {
                        Text(stringResource(R.string.common_ok),
                             style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        } else {
            TextButton(
                onClick  = onCancel,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp)
            ) {
                Text(
                    text  = stringResource(R.string.common_cancel),
                    color = Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun MountLogTerminal(logs: List<String>, modifier: Modifier = Modifier) {
    val listState = rememberLazyListState()

    LaunchedEffect(logs.size) {
        if (logs.isNotEmpty()) listState.animateScrollToItem(logs.size - 1)
    }

    Box(
        modifier = modifier
            .heightIn(min = 120.dp, max = 220.dp)
            .clip(RoundedCornerShape(Corners.Small))
            .background(Color(0xFF0D1117))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        LazyColumn(state = listState) {
            items(logs) { line ->
                Text(
                    text  = line,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = Color(0xFF57FF81)
                )
            }
            // blinking cursor on the last line
            item {
                BlinkingCursor()
            }
        }
    }
}

@Composable
private fun BlinkingCursor() {
    var visible by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(530)
            visible = !visible
        }
    }
    Text(
        text  = if (visible) "█" else " ",
        style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
        color = Color(0xFF57FF81)
    )
}

/**
 * The layout the mounting screen and the success screen after it share: the picture's middle a
 * fixed way above the screen's, whatever the text under it, so one screen can fade into the
 * other with the picture standing still.
 */
@Composable
internal fun MountStage(
    picture: @Composable () -> Unit,
    text: @Composable ColumnScope.() -> Unit
) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val pictureTop = maxHeight / 2 - STAGE_LIFT - STAGE_PICTURE / 2
        Box(
            modifier         = Modifier
                .align(Alignment.TopCenter)
                .padding(top = pictureTop)
                .size(STAGE_PICTURE),
            contentAlignment = Alignment.Center
        ) { picture() }
        Column(
            modifier            = Modifier
                .align(Alignment.TopCenter)
                .padding(top = pictureTop + STAGE_PICTURE + STAGE_GAP)
                .padding(horizontal = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            content             = text
        )
    }
}

// The safe's size, and every picture's on the black mount screens: larger than the app's
// HeroSize, as the safe is the one picture there and it has the whole black screen to itself.
internal val STAGE_PICTURE = 180.dp
private val STAGE_GAP     = 36.dp
// About where the picture's middle sat while the whole block was centred.
private val STAGE_LIFT    = 60.dp
