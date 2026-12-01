package zip.arcanum.setup

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.hilt.navigation.compose.hiltViewModel
import zip.arcanum.R
import zip.arcanum.core.components.HeroSize
import zip.arcanum.core.components.InlineSpinner
import zip.arcanum.core.components.ResultMark
import zip.arcanum.core.security.PinManager
import zip.arcanum.core.theme.Motion

@Composable
fun SetupPinScreen(
    onPinSet: () -> Unit,
    viewModel: SetupPinViewModel = hiltViewModel()
) {
    val state by viewModel.state.collectAsState()

    AnimatedContent(
        targetState   = state.isSuccess,
        transitionSpec = {
            (scaleIn(Motion.screen(), initialScale = 0.85f) + fadeIn(Motion.screen())) togetherWith
            fadeOut(Motion.quick())
        },
        label = "pinSetupContent"
    ) { isSuccess ->
        if (isSuccess) {
            PinSuccessContent(onGetStarted = onPinSet)
        } else {
            PinEntryContent(state = state, viewModel = viewModel)
        }
    }
}

@Composable
private fun PinSuccessContent(onGetStarted: () -> Unit) {
    BackHandler(enabled = true) { /* block back — user must tap I understand */ }


    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
    ) {
        Column(
            modifier            = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 40.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ResultMark(success = true, modifier = Modifier.size(HeroSize))

            Spacer(Modifier.height(16.dp))

            Text(
                text       = stringResource(R.string.setup_pin_success_title),
                style      = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color      = MaterialTheme.colorScheme.onBackground,
                textAlign  = TextAlign.Center
            )

            Spacer(Modifier.height(12.dp))

            Text(
                text      = stringResource(R.string.setup_pin_success_desc),
                style     = MaterialTheme.typography.bodyLarge,
                color     = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }

        Button(
            onClick  = onGetStarted,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 40.dp, vertical = 24.dp)
                .height(52.dp),
            shape    = CircleShape
        ) {
            Text(
                text       = stringResource(R.string.setup_pin_success_understood),
                style      = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun PinEntryContent(
    state: SetupPinViewModel.State,
    viewModel: SetupPinViewModel
) {
    val titleText = when {
        state.isError -> stringResource(R.string.pin_mismatch)
        state.step == SetupPinViewModel.Step.ENTER -> stringResource(R.string.setup_pin_title)
        else -> stringResource(R.string.setup_pin_confirm_title)
    }
    val titleColor by animateColorAsState(
        targetValue   = if (state.isError) MaterialTheme.colorScheme.error
                        else MaterialTheme.colorScheme.onBackground,
        animationSpec = Motion.standard(),
        label         = "title_color"
    )

    Column(
        modifier            = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .systemBarsPadding()
            .padding(horizontal = 40.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceEvenly
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text  = titleText,
                style = MaterialTheme.typography.headlineSmall,
                color = titleColor
            )
            Spacer(Modifier.height(40.dp))
            PinDots(pinLength = state.pin.length, isError = state.isError)
            if (state.step == SetupPinViewModel.Step.ENTER) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text  = stringResource(R.string.change_pin_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        NumPad(
            onDigit     = { if (!state.isSaving) viewModel.onDigit(it) },
            onBackspace = { if (!state.isSaving) viewModel.onBackspace() }
        )

        Button(
            onClick  = viewModel::advance,
            enabled  = state.pin.length >= 4 && !state.isSaving,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape    = CircleShape
        ) {
            if (state.isSaving) {
                InlineSpinner(color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text(
                    text  = if (state.step == SetupPinViewModel.Step.ENTER) stringResource(R.string.common_continue) else stringResource(R.string.common_confirm),
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

/**
 * The PIN typed so far, one dot a digit and nothing before the first: a dot comes in as a
 * digit does, the way Android's own lock screen shows it. Empty places said how long a PIN
 * was meant to be - six of them once, and the setup screen took no more (#201). The row
 * keeps a dot's height while empty so nothing under it moves. The one widget for every PIN
 * screen.
 */
@Composable
internal fun PinDots(pinLength: Int, isError: Boolean) {
    Row(
        modifier              = Modifier.height(PIN_DOT),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment     = Alignment.CenterVertically
    ) {
        repeat(pinLength.coerceAtMost(PinManager.MAX_LENGTH)) { i ->
            key(i) { PinDot(isError) }
        }
    }
}

@Composable
private fun PinDot(isError: Boolean) {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, Motion.quick()) }
    val color by animateColorAsState(
        targetValue   = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
        animationSpec = Motion.quick(),
        label         = "dot_color"
    )
    Box(
        modifier = Modifier
            .size(PIN_DOT)
            .graphicsLayer { scaleX = shown.value; scaleY = shown.value; alpha = shown.value }
            .clip(CircleShape)
            .background(color)
    )
}

private val PIN_DOT = 14.dp

@Composable
internal fun NumPad(
    onDigit: (Char) -> Unit,
    onBackspace: () -> Unit,
    leftSlot: @Composable () -> Unit = { Spacer(Modifier.size(72.dp)) }
) {
    val haptic = LocalHapticFeedback.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(listOf('1','2','3'), listOf('4','5','6'), listOf('7','8','9')).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                row.forEach { digit ->
                    DigitKey(digit, onClick = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onDigit(digit)
                    })
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            leftSlot()
            DigitKey('0', onClick = {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onDigit('0')
            })
            IconButton(
                onClick  = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onBackspace()
                },
                modifier = Modifier.size(72.dp)
            ) {
                Icon(
                    imageVector        = Icons.AutoMirrored.Filled.Backspace,
                    contentDescription = stringResource(R.string.common_delete),
                    tint               = MaterialTheme.colorScheme.onBackground
                )
            }
        }
    }
}

@Composable
internal fun DigitKey(digit: Char, onClick: () -> Unit) {
    TextButton(
        onClick  = onClick,
        modifier = Modifier.size(72.dp),
        shape    = CircleShape
    ) {
        Text(
            text  = digit.toString(),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
