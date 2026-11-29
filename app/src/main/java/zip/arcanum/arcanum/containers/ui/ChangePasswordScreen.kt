package zip.arcanum.arcanum.containers.ui

import android.view.HapticFeedbackConstants
import androidx.annotation.StringRes
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.spring
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ErrorOutline

import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import com.airbnb.lottie.compose.LottieAnimation
import com.airbnb.lottie.compose.LottieCompositionSpec
import com.airbnb.lottie.compose.animateLottieCompositionAsState
import com.airbnb.lottie.compose.rememberLottieComposition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import kotlinx.coroutines.delay
import kotlin.math.roundToInt
import zip.arcanum.core.utils.DotVisualTransformation
import zip.arcanum.R
import zip.arcanum.core.components.AppDialog
import zip.arcanum.core.icons.ArcanumIcons
import zip.arcanum.core.utils.FileUtils
import zip.arcanum.core.components.OperationSuccess
import zip.arcanum.core.components.OperationLoading
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import zip.arcanum.core.components.BackButton
import zip.arcanum.core.theme.Corners

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordScreen(
    containerId: String,
    onBack: () -> Unit = {},
    viewModel: ChangePasswordViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state   by viewModel.state.collectAsState()

    var prevStep          by remember { mutableIntStateOf(1) }
    var showCancelDialog  by remember { mutableStateOf(false) }

    LaunchedEffect(containerId) { viewModel.init(containerId) }

    // Keyfile reads are off the main thread: a network-backed provider can block both
    // the name query and the read for as long as it likes.
    val keyfileScope = rememberCoroutineScope()

    val oldKeyfileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        keyfileScope.launch {
            val (bytes, name) = withContext(Dispatchers.IO) { FileUtils.readKeyfileBytes(context, uri) } ?: return@launch
            viewModel.addOldKeyfile(bytes, name)
        }
    }
    val newKeyfileLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri ?: return@rememberLauncherForActivityResult
        keyfileScope.launch {
            val (bytes, name) = withContext(Dispatchers.IO) { FileUtils.readKeyfileBytes(context, uri) } ?: return@launch
            viewModel.addNewKeyfile(bytes, name)
        }
    }

    BackHandler {
        when {
            state.currentStep == 5 && state.isRunning -> showCancelDialog = true
            state.currentStep > 1 && !state.isRunning -> viewModel.prevStep()
            state.currentStep == 1                    -> onBack()
        }
    }

    LaunchedEffect(state.currentStep) {
        if (state.currentStep == 5 && !state.isRunning && !state.isSuccess && state.error == null) {
            viewModel.startChange()
        }
        prevStep = state.currentStep
    }

    if (showCancelDialog) {
        AppDialog(
            onDismissRequest = { showCancelDialog = false },
            title            = { Text(stringResource(R.string.chpwd_cancel_title)) },
            text             = { Text(stringResource(R.string.chpwd_cancel_body)) },
            confirmButton    = {
                TextButton(onClick = { showCancelDialog = false; onBack() }) {
                    Text(stringResource(R.string.common_exit))
                }
            },
            dismissButton    = {
                TextButton(onClick = { showCancelDialog = false }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {

                // ── Top bar ────────────────────────────────────────────────────
                val showTopBar = state.currentStep < 5 || state.isSuccess || state.error != null
                if (showTopBar) {
                    Row(
                        modifier          = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackButton(onClick = {
                                when {
                                    state.currentStep > 1 && !state.isRunning -> viewModel.prevStep()
                                    state.currentStep == 1                    -> onBack()
                                    state.isSuccess || state.error != null    -> onBack()
                                }
                            })
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text       = stringResource(R.string.chpwd_title),
                            style      = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier   = Modifier.weight(1f)
                        )
                        if (state.currentStep < 5) {
                            Text(
                                text     = stringResource(R.string.create_step_counter, state.currentStep, state.totalSteps - 1),
                                style    = MaterialTheme.typography.bodySmall,
                                color    = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(end = 16.dp)
                            )
                        }
                    }
                }

                if (showTopBar && state.currentStep < 5) {
                    LinearProgressIndicator(
                        progress   = { (state.currentStep - 1) / (state.totalSteps - 2f) },
                        modifier   = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(4.dp),
                        strokeCap  = StrokeCap.Round,
                        trackColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                }

                // ── Step content ───────────────────────────────────────────────
                AnimatedContent(
                    targetState = state.currentStep,
                    transitionSpec = {
                        val forward = targetState >= initialState
                        val enter = slideInHorizontally(spring()) { if (forward) it else -it }
                        val exit  = slideOutHorizontally(spring()) { if (forward) -it else it }
                        enter togetherWith exit
                    },
                    label    = "chpwd_step",
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp)
                ) { step ->
                    when (step) {
                        1 -> ChPwdStep1(
                            state           = state,
                            onUpdate        = viewModel::update,
                            onAddKeyfile    = { oldKeyfileLauncher.launch("*/*") },
                            onRemoveKeyfile = viewModel::removeOldKeyfile
                        )
                        2 -> ChPwdStep2(
                            state           = state,
                            onUpdate        = viewModel::update,
                            onAddKeyfile    = { newKeyfileLauncher.launch("*/*") },
                            onRemoveKeyfile = viewModel::removeNewKeyfile
                        )
                        3 -> ChPwdStep3(state = state, onAddEntropyPoint = viewModel::addEntropyPoint)
                        4 -> ChPwdStep4(state = state, onUpdate = viewModel::update)
                        5 -> ChPwdStep5(state = state, onBack = onBack)
                        else -> {}
                    }
                }

                // ── Bottom button ─────────────────────────────────────────────
                if (state.currentStep < 5) {
                    val canProceed = when (state.currentStep) {
                        1    -> state.oldPassword.isNotEmpty()
                        /* The same floor the create wizard applies, and VeraCrypt with it:
                           a password under 20 characters may not be paired with a PIM below
                           the PRF's default - 12 for Argon2id, 485 for the rest. This screen
                           never had the rule, so until now it could set a combination the
                           wizard refuses (#177). */
                        2    -> state.newPassword.isNotEmpty() &&
                                state.newPassword == state.newConfirmPassword &&
                                !(state.newPim in 1 until minPimForHash(state.newHashAlgorithm) &&
                                  state.newPassword.length < 20)
                        3    -> state.entropyProgress >= 1f
                        4    -> true
                        else -> false
                    }
                    Button(
                        onClick  = {
                            if (state.currentStep == 4) viewModel.startChange()
                            else viewModel.nextStep()
                        },
                        enabled  = canProceed,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp)
                    ) {
                        Text(
                            if (state.currentStep == 4) stringResource(R.string.chpwd_btn_change)
                            else stringResource(R.string.common_next)
                        )
                    }
                }
            }
        }
    }
}

// ─── Step 1: Current Credentials ─────────────────────────────────────────────

@Composable
private fun ChPwdStep1(
    state: ChangePasswordState,
    onUpdate: (ChangePasswordState.() -> ChangePasswordState) -> Unit,
    onAddKeyfile: () -> Unit,
    onRemoveKeyfile: (Int) -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }
    var showPim      by remember { mutableStateOf(false) }
    var pimText      by remember { mutableStateOf(if (state.oldPim > 0) state.oldPim.toString() else "") }

    StepContent(
        title    = stringResource(R.string.chpwd_step1_title),
        subtitle = stringResource(R.string.chpwd_step1_subtitle)
    ) {
        OutlinedTextField(
            value         = state.oldPassword,
            onValueChange = { onUpdate { copy(oldPassword = it) } },
            label         = { Text(stringResource(R.string.chpwd_current_pwd_label)) },
            singleLine    = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon  = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = null
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value         = pimText,
            onValueChange = {
                if (it.all { c -> c.isDigit() } && it.length <= 7) {
                    val v = it.toLongOrNull() ?: 0L
                    if (it.isEmpty() || v in 1L..2_147_468L) {
                        pimText = it
                        onUpdate { copy(oldPim = v.toInt()) }
                    }
                }
            },
            label                = { Text(stringResource(R.string.create_pim_short_label)) },
            placeholder          = { Text(stringResource(R.string.create_pim_placeholder)) },
            visualTransformation = if (showPim) VisualTransformation.None else DotVisualTransformation(),
            trailingIcon         = {
                IconButton(onClick = { showPim = !showPim }) {
                    Icon(if (showPim) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = null)
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine      = true,
            modifier        = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        /* Auto walks the five PBKDF2 hashes, exactly as unlocking does, and for the same
           reason never reaches Argon2id: a vault made with it has to be named here. The
           hidden volume inside a container has its own PRF, which is not the outer
           volume's, so this is asked rather than taken from what the vault remembers. */
        PrfPicker(
            hashes   = rememberPrfOptions(),
            selected = state.oldHashAlgorithm,
            label    = stringResource(R.string.chpwd_current_prf_label),
            onSelect = { hash -> onUpdate { copy(oldHashAlgorithm = hash) } }
        )
        Spacer(Modifier.height(8.dp))

        KeyfileSection(
            displayNames = state.oldKeyfileDisplayNames,
            onAdd        = onAddKeyfile,
            onRemove     = onRemoveKeyfile,
            emptyAt      = state.oldKeyfileData.emptyIndices()
        )
    }
}

// ─── Step 2: New Credentials ──────────────────────────────────────────────────

@Composable
private fun ChPwdStep2(
    state: ChangePasswordState,
    onUpdate: (ChangePasswordState.() -> ChangePasswordState) -> Unit,
    onAddKeyfile: () -> Unit,
    onRemoveKeyfile: (Int) -> Unit
) {
    var showPassword by remember { mutableStateOf(false) }
    var showConfirm  by remember { mutableStateOf(false) }
    var showPim      by remember { mutableStateOf(false) }
    var pimText      by remember { mutableStateOf(if (state.newPim > 0) state.newPim.toString() else "") }

    StepContent(
        title    = stringResource(R.string.chpwd_step2_title),
        subtitle = stringResource(R.string.chpwd_step2_subtitle)
    ) {
        OutlinedTextField(
            value         = state.newPassword,
            onValueChange = { onUpdate { copy(newPassword = it) } },
            label         = { Text(stringResource(R.string.chpwd_new_pwd_label)) },
            singleLine    = true,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon  = {
                IconButton(onClick = { showPassword = !showPassword }) {
                    Icon(
                        if (showPassword) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = null
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value         = state.newConfirmPassword,
            onValueChange = { onUpdate { copy(newConfirmPassword = it) } },
            label         = { Text(stringResource(R.string.chpwd_new_pwd_confirm_label)) },
            singleLine    = true,
            visualTransformation = if (showConfirm) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            isError        = state.newConfirmPassword.isNotEmpty() && state.newPassword != state.newConfirmPassword,
            supportingText = if (state.newConfirmPassword.isNotEmpty() && state.newPassword != state.newConfirmPassword) {
                { Text(stringResource(R.string.create_pwd_mismatch)) }
            } else null,
            trailingIcon  = {
                IconButton(onClick = { showConfirm = !showConfirm }) {
                    Icon(
                        if (showConfirm) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                        contentDescription = null
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value         = pimText,
            onValueChange = {
                if (it.all { c -> c.isDigit() } && it.length <= 7) {
                    val v = it.toLongOrNull() ?: 0L
                    if (it.isEmpty() || v in 1L..2_147_468L) {
                        pimText = it
                        onUpdate { copy(newPim = v.toInt()) }
                    }
                }
            },
            label                = { Text(stringResource(R.string.create_pim_short_label)) },
            placeholder          = { Text(stringResource(R.string.create_pim_placeholder)) },
            visualTransformation = if (showPim) VisualTransformation.None else DotVisualTransformation(),
            trailingIcon         = {
                IconButton(onClick = { showPim = !showPim }) {
                    Icon(if (showPim) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, contentDescription = null)
                }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine      = true,
            modifier        = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        KeyfileSection(
            displayNames = state.newKeyfileDisplayNames,
            onAdd        = onAddKeyfile,
            onRemove     = onRemoveKeyfile
        )
        Spacer(Modifier.height(16.dp))

        HorizontalDivider()
        Spacer(Modifier.height(12.dp))

        Text(
            stringResource(R.string.chpwd_pkcs5_label),
            style      = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement   = Arrangement.spacedBy(8.dp)
        ) {
            HashAlgorithm.entries.forEach { hash ->
                FilterChip(
                    selected = state.newHashAlgorithm == hash,
                    onClick  = { onUpdate { copy(newHashAlgorithm = hash) } },
                    label    = { Text(hash.displayName) }
                )
            }
        }
        if (state.newPim in 1 until minPimForHash(state.newHashAlgorithm) &&
            state.newPassword.length < 20) {
            Spacer(Modifier.height(8.dp))
            Text(
                stringResource(
                    if (state.newHashAlgorithm == HashAlgorithm.ARGON2ID)
                        R.string.create_pim_argon2_short_pwd_error
                    else R.string.create_pim_short_pwd_error
                ),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.error
            )
        }
    }
}

// ─── Step 3: Entropy ─────────────────────────────────────────────────────────

private data class ChPwdParticle(val offset: Offset, val birthMs: Long)

@Composable
private fun ChPwdStep3(
    state: ChangePasswordState,
    onAddEntropyPoint: (Int, Int) -> Unit
) {
    val accentColor = MaterialTheme.colorScheme.primary
    val done        = state.entropyProgress >= 1f
    val view        = LocalView.current

    val particles = remember { mutableStateListOf<ChPwdParticle>() }
    val uniquePts = remember { mutableSetOf<Pair<Int, Int>>() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(50)
            val now = System.currentTimeMillis()
            particles.removeAll { now - it.birthMs > 1000L }
        }
    }

    StepContent(
        title    = stringResource(R.string.create_entropy_title),
        subtitle = stringResource(R.string.create_entropy_subtitle)
    ) {
        Card(
            colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape    = RoundedCornerShape(20.dp),
            border   = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)),
            modifier = Modifier.fillMaxWidth().height(260.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { change, _ ->
                            val pos   = change.position
                            val gridX = (pos.x / 10).roundToInt()
                            val gridY = (pos.y / 10).roundToInt()
                            if (uniquePts.add(gridX to gridY)) {
                                onAddEntropyPoint(gridX, gridY)
                                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
                            }
                            particles.add(ChPwdParticle(pos, System.currentTimeMillis()))
                        }
                    }
            ) {
                val now = System.currentTimeMillis()
                particles.forEach { p ->
                    val age    = (now - p.birthMs) / 1000f
                    val alpha  = (1f - age).coerceIn(0f, 1f)
                    val radius = 6f * (1f - age * 0.5f)
                    drawCircle(color = accentColor.copy(alpha = alpha), radius = radius, center = p.offset)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        LinearProgressIndicator(
            progress   = { state.entropyProgress },
            color      = if (done) Color(0xFF16A34A) else accentColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            strokeCap  = StrokeCap.Round,
            modifier   = Modifier.fillMaxWidth().height(8.dp).clip(Corners.pill)
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text  = if (done) stringResource(R.string.create_entropy_done)
                    else stringResource(R.string.create_entropy_progress, (state.entropyProgress * 100).toInt()),
            style = MaterialTheme.typography.bodySmall,
            color = if (done) Color(0xFF16A34A) else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

// ─── Step 4: Wipe Mode ────────────────────────────────────────────────────────

@Composable
private fun ChPwdStep4(
    state: ChangePasswordState,
    onUpdate: (ChangePasswordState.() -> ChangePasswordState) -> Unit
) {
    data class WipeModeData(
        val mode: WipeMode,
        val nameRes: Int,
        val descRes: Int,
        val speed: AlgorithmSpeed
    )

    val modes = listOf(
        WipeModeData(WipeMode.PASS_1,   R.string.chpwd_wipe_1pass,   R.string.chpwd_wipe_1pass_desc,   AlgorithmSpeed.FAST),
        WipeModeData(WipeMode.PASS_3,   R.string.chpwd_wipe_3pass,   R.string.chpwd_wipe_3pass_desc,   AlgorithmSpeed.MEDIUM),
        WipeModeData(WipeMode.PASS_7,   R.string.chpwd_wipe_7pass,   R.string.chpwd_wipe_7pass_desc,   AlgorithmSpeed.SLOW),
        WipeModeData(WipeMode.PASS_35,  R.string.chpwd_wipe_35pass,  R.string.chpwd_wipe_35pass_desc,  AlgorithmSpeed.EXTREMELY_SLOW),
        WipeModeData(WipeMode.PASS_256, R.string.chpwd_wipe_256pass, R.string.chpwd_wipe_256pass_desc, AlgorithmSpeed.PARANOIA),
    )

    StepContent(
        title    = stringResource(R.string.chpwd_step3_title),
        subtitle = stringResource(R.string.chpwd_step3_subtitle)
    ) {
        modes.forEach { data ->
            val name     = stringResource(data.nameRes)
            val desc     = stringResource(data.descRes)
            val selected = state.wipeMode == data.mode
            val speedLabel = when (data.speed) {
                AlgorithmSpeed.FAST           -> stringResource(R.string.create_size_speed_fast)
                AlgorithmSpeed.MEDIUM         -> stringResource(R.string.create_size_speed_medium)
                AlgorithmSpeed.SLOW           -> stringResource(R.string.create_size_speed_slow)
                AlgorithmSpeed.EXTREMELY_SLOW -> stringResource(R.string.create_size_speed_extremely_slow)
                AlgorithmSpeed.PARANOIA       -> stringResource(R.string.create_size_speed_paranoia)
            }
            val speedColor = when (data.speed) {
                AlgorithmSpeed.FAST           -> MaterialTheme.colorScheme.tertiary
                AlgorithmSpeed.MEDIUM         -> MaterialTheme.colorScheme.secondary
                AlgorithmSpeed.SLOW,
                AlgorithmSpeed.EXTREMELY_SLOW,
                AlgorithmSpeed.PARANOIA       -> MaterialTheme.colorScheme.error
            }
            val borderColor = if (selected) MaterialTheme.colorScheme.primary
                              else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
            Card(
                onClick  = { onUpdate { copy(wipeMode = data.mode) } },
                border   = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
                colors   = CardDefaults.cardColors(
                    containerColor = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                                     else MaterialTheme.colorScheme.surface
                ),
                shape    = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier          = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                        Text(desc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Text(speedLabel, style = MaterialTheme.typography.labelSmall, color = speedColor, fontWeight = FontWeight.Medium)
                }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
}

// ─── Step 5: Progress / Result ────────────────────────────────────────────────

@Composable
private fun ChPwdStep5(state: ChangePasswordState, onBack: () -> Unit) {
    when {
        state.isRunning  -> ChPwdStep4Loading()
        state.isSuccess  -> ChPwdStep4Success(onBack)
        state.error != null -> ChPwdStep4Error(state.error, onBack)
    }
}

@Composable
private fun ChPwdStep4Loading() = OperationLoading(stringResource(R.string.chpwd_step4_title))

@Composable
private fun ChPwdStep4Success(onBack: () -> Unit) = OperationSuccess(
    title  = stringResource(R.string.chpwd_step4_success_title),
    body   = stringResource(R.string.chpwd_step4_success_body),
    onDone = onBack
)

@Composable
private fun ChPwdStep4Error(error: String, onBack: () -> Unit) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(R.raw.error))
    val progress    by animateLottieCompositionAsState(composition = composition, iterations = 1)

    // See the note in ChangeKeyfileScreen: a failure that knows its own headline puts it
    // on the first line, and it should not be wrapped in the generic "operation failed"
    // phrasing meant for bare error codes.
    val headline = error.substringBefore('\n').takeIf { error.contains('\n') }
    val detail   = if (headline != null) error.substringAfter('\n') else error
    val errorMsg = when {
        error == "WRONG_PASSWORD" -> stringResource(R.string.chpwd_step4_error_wrong_password)
        headline != null          -> detail
        else                      -> stringResource(R.string.chpwd_step4_error_generic, error)
    }

    Column(
        modifier            = Modifier.fillMaxSize().padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                LottieAnimation(
                    composition = composition,
                    progress    = { progress },
                    modifier    = Modifier.size(180.dp)
                )
                if (headline != null) {
                    Text(
                        headline,
                        style      = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color      = MaterialTheme.colorScheme.error,
                        textAlign  = TextAlign.Center
                    )
                }
                Text(
                    errorMsg,
                    style     = MaterialTheme.typography.bodyMedium,
                    color     = if (headline != null) MaterialTheme.colorScheme.onSurfaceVariant
                                else MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }
        }
        Button(
            onClick  = onBack,
            modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)
        ) {
            Text(stringResource(R.string.common_done), fontWeight = FontWeight.SemiBold)
        }
    }
}

// ─── Shared: Keyfile section ──────────────────────────────────────────────────

internal fun List<ByteArray>.emptyIndices(): Set<Int> = indices.filterTo(mutableSetOf()) { this[it].isEmpty() }

/** The orange mark beside a 0-byte keyfile in a list; tapping it explains, with [body] (#193). */
@Composable
internal fun EmptyKeyfileBadge(@StringRes body: Int) {
    var showHelp by remember { mutableStateOf(false) }
    IconButton(onClick = { showHelp = true }, modifier = Modifier.size(32.dp)) {
        Icon(
            Icons.Outlined.ErrorOutline,
            contentDescription = stringResource(R.string.keyfile_empty_help_title),
            modifier = Modifier.size(18.dp),
            tint     = Color(0xFFF59E0B)
        )
    }
    if (showHelp) {
        AppDialog(
            onDismissRequest = { showHelp = false },
            title            = { Text(stringResource(R.string.keyfile_empty_help_title)) },
            text             = { Text(stringResource(body)) },
            confirmButton    = {
                TextButton(onClick = { showHelp = false }) { Text(stringResource(R.string.common_ok)) }
            }
        )
    }
}

@Composable
internal fun KeyfileSection(
    displayNames: List<String>,
    onAdd: () -> Unit,
    onRemove: (Int) -> Unit,
    /* Rows whose file is 0 bytes (#193). Only the current set passes them: a new set
       refuses an empty file, and a vault made with one has to be able to name it. */
    emptyAt: Set<Int> = emptySet()
) {
    if (displayNames.isNotEmpty()) {
        Card(
            colors   = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)),
            shape    = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                displayNames.forEachIndexed { index, name ->
                    Row(
                        modifier          = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            ArcanumIcons.Keyfile,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint     = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            name,
                            style    = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        if (index in emptyAt) EmptyKeyfileBadge(R.string.keyfile_empty_current_body)
                        IconButton(onClick = { onRemove(index) }, modifier = Modifier.size(32.dp)) {
                            Icon(Icons.Outlined.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
    }
    TextButton(
        onClick  = onAdd,
        modifier = Modifier.fillMaxWidth()
    ) {
        Icon(ArcanumIcons.Keyfile, contentDescription = null)
        Spacer(Modifier.size(6.dp))
        Text(stringResource(R.string.create_keyfile_add))
    }
}

