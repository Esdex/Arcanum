package zip.arcanum.settings

import android.content.Context
import android.net.Uri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import zip.arcanum.BuildConfig
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.StateFlow
import zip.arcanum.arcanum.share.ShareIntake
import zip.arcanum.arcanum.share.ShareReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import zip.arcanum.core.navigation_components.DefaultContainerTab
import zip.arcanum.core.security.AppEntryBiometricManager
import zip.arcanum.core.security.AppPreferences
import zip.arcanum.core.security.TextEditorPrefs
import zip.arcanum.core.security.VideoPlayerPrefs
import zip.arcanum.core.security.BiometricAuth
import zip.arcanum.core.security.DisguiseManager
import zip.arcanum.core.security.IdleMonitor
import zip.arcanum.core.security.LockController
import zip.arcanum.core.security.PinManager
import zip.arcanum.core.security.PinResult
import zip.arcanum.core.security.SessionState
import zip.arcanum.core.theme.ThemeMode
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val prefs: AppPreferences,
    private val biometricAuth: BiometricAuth,
    private val pinManager: PinManager,
    private val disguiseManager: DisguiseManager,
    private val idleMonitor: IdleMonitor,
    private val sessionState: SessionState,
    private val lockController: LockController,
    private val shareIntake: ShareIntake,
    private val traceCleaner: zip.arcanum.core.security.VaultTraceCleaner,
    private val appEntryBiometric: AppEntryBiometricManager,
    @ApplicationContext private val appContext: Context
) : ViewModel() {

    /*
     * Fingerprint (or face) instead of the PIN on the way in (#198). It used to have no
     * setting at all: it was switched on by typing the PIN and then tapping the fingerprint
     * button on the PIN screen, which did nothing at all without a PIN typed first, and
     * nothing said so. The switch enrols it - a real biometric wraps the unlock token, as
     * the PIN screen's own way did (#89) - and turning it off forgets the token.
     */
    val biometricAvailable: Boolean = biometricAuth.isAvailable()

    val appBiometricEnabled = prefs.biometricUnlockEnabled.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), false
    )

    fun enableAppBiometric(activity: FragmentActivity, title: String, subtitle: String) {
        val crypto = appEntryBiometric.getCryptoObjectForEnroll() ?: return
        biometricAuth.authenticateWithCryptoObject(
            activity     = activity,
            title        = title,
            subtitle     = subtitle,
            cryptoObject = crypto,
            onSuccess    = { cipher ->
                viewModelScope.launch {
                    if (appEntryBiometric.saveToken(cipher)) prefs.setBiometricUnlockEnabled(true)
                }
            },
            onError  = { _, _ -> },
            onFailed = {}
        )
    }

    fun disableAppBiometric() {
        viewModelScope.launch {
            appEntryBiometric.clear()
            prefs.setBiometricUnlockEnabled(false)
        }
    }

    /**
     * The "what's new" notification is answered rather than dismissed: it keeps coming back
     * until the user opens the release notes. Lives here because the notification host in
     * AppNavigation is what handles the tap, and it cannot reach VaultViewModel.
     */
    fun markUpdateSeen() {
        viewModelScope.launch { prefs.setLastSeenVersionCode(BuildConfig.VERSION_CODE) }
    }

    val receiveShares = prefs.receiveShares.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )

    val mediaSessionContent = prefs.mediaSessionContent.stateIn(
        viewModelScope, SharingStarted.Eagerly, false
    )

    fun setMediaSessionContent(enabled: Boolean) {
        viewModelScope.launch { prefs.setMediaSessionContent(enabled) }
    }

    /** On by default - see AppPreferences.argon2Offer (#177). */
    val argon2Offer = prefs.argon2Offer.stateIn(
        viewModelScope, SharingStarted.Eagerly, true
    )

    fun setArgon2Offer(enabled: Boolean) {
        viewModelScope.launch { prefs.setArgon2Offer(enabled) }
    }

    // ── Text editor (#109) ────────────────────────────────────────────────────

    val textEditor = prefs.textEditor.stateIn(
        viewModelScope, SharingStarted.Eagerly, TextEditorPrefs()
    )

    fun setEditorFontSize(sp: Int)       { viewModelScope.launch { prefs.setEditorFontSize(sp) } }
    fun setEditorMonospace(on: Boolean)  { viewModelScope.launch { prefs.setEditorMonospace(on) } }
    fun setEditorLineNumbers(on: Boolean){ viewModelScope.launch { prefs.setEditorLineNumbers(on) } }
    fun setEditorWordWrap(on: Boolean)   { viewModelScope.launch { prefs.setEditorWordWrap(on) } }
    fun setEditorHighlight(on: Boolean)  { viewModelScope.launch { prefs.setEditorHighlight(on) } }
    fun setEditorWhitespace(on: Boolean) { viewModelScope.launch { prefs.setEditorShowWhitespace(on) } }
    fun setEditorOpenNew(on: Boolean)    { viewModelScope.launch { prefs.setEditorOpenAfterCreate(on) } }
    fun setEditorHideIme(on: Boolean)    { viewModelScope.launch { prefs.setEditorHideImeOnScroll(on) } }

    // ── Gallery (#191) ────────────────────────────────────────────────────────

    val galleryFastScroll = prefs.galleryFastScroll.stateIn(viewModelScope, SharingStarted.Eagerly, true)
    fun setGalleryFastScroll(on: Boolean) { viewModelScope.launch { prefs.setGalleryFastScroll(on) } }

    // ── Video player (#151) ───────────────────────────────────────────────────

    val videoPlayer = prefs.videoPlayer.stateIn(
        viewModelScope, SharingStarted.Eagerly, VideoPlayerPrefs()
    )

    fun setPlayerLockButton(on: Boolean)      { viewModelScope.launch { prefs.setPlayerLockButton(on) } }
    fun setPlayerSwipeVolume(on: Boolean)     { viewModelScope.launch { prefs.setPlayerSwipeVolume(on) } }
    fun setPlayerSwipeBrightness(on: Boolean) { viewModelScope.launch { prefs.setPlayerSwipeBrightness(on) } }
    fun setPlayerHoldForSpeed(on: Boolean)    { viewModelScope.launch { prefs.setPlayerHoldForSpeed(on) } }
    fun setPlayerSpeedMenu(on: Boolean)       { viewModelScope.launch { prefs.setPlayerSpeedMenu(on) } }
    fun setPlayerLoop(on: Boolean)            { viewModelScope.launch { prefs.setPlayerLoop(on) } }
    fun setPlayerResumeMusic(on: Boolean)     { viewModelScope.launch { prefs.setPlayerResumeMusic(on) } }

    fun setReceiveShares(enabled: Boolean) {
        viewModelScope.launch { prefs.setReceiveShares(enabled) }
        // Enable/disable the disabled-by-default share-sheet alias so Arcanum only appears as a
        // share target when the user opts in - keeps the app out of every share sheet otherwise.
        ShareReceiver.setEnabled(appContext, enabled)
    }

    /** Files handed to the app via the share sheet, pending a destination. Drives routing in AppNavigation. */
    val pendingShare: StateFlow<List<Uri>> = shareIntake.pending

    fun clearPendingShare() = shareIntake.clear()

    /*
     * The idle clock and the lock state itself are no longer read through here. Asking the
     * session how idle it is, or telling it that the screen has been locked, was how the UI
     * enforced auto-lock; [LockController] does that in the process now, and leaving a second
     * door open to the same state is how the two would drift apart (#102).
     */

    /** Reset the inactivity timer, e.g. when the authenticated area is (re)entered. */
    fun recordInteraction() = idleMonitor.recordInteraction()

    /** Record that the user authenticated, so a restored back stack can be trusted. */
    fun markUnlocked() = sessionState.markUnlocked()

    /**
     * Whether the session is locked, as a flow.
     *
     * The navigation layer watches this instead of running the auto-lock clock itself: the
     * clock now lives in [LockController], in the process, so that a kept-alive app with no
     * Activity left is still something that locks (#102). The UI's remaining job is to leave
     * the authenticated area when this turns true.
     */
    val locked: StateFlow<Boolean> = sessionState.lockedFlow

    /** Lock now - for the UI's own reasons, such as a restored stack this process never unlocked. */
    fun lockNow() = lockController.lockNow()

    val keepVaultsMounted = prefs.keepVaultsMounted.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )

    fun setKeepVaultsMounted(enabled: Boolean) {
        viewModelScope.launch { prefs.setKeepVaultsMounted(enabled) }
    }

    val autoLockEnabled = prefs.autoLockEnabled.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = true
    )

    val autoLockDelayIndex = prefs.autoLockDelayIndex.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = 0
    )

    val debugMode = prefs.debugMode.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )

    val themeMode = prefs.themeMode.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = ThemeMode.SYSTEM
    )

    val isAmoledGlass = prefs.isAmoledGlass.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )

    val isDynamicColor = prefs.isDynamicColor.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = true
    )

    val screenCaptureProtection = prefs.screenCaptureProtection.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = true
    )

    // null = still reading from DataStore (initial value, before the first disk emission).
    // Once loaded it is never null: key present → its value; key absent (fresh install) →
    // false, since the calculator disguise is opt-in (enabled via the disguise prompt or
    // Settings). AppNavigation gates the start destination on this being non-null so the
    // launch race in issue #97 (isPinSet resolves first → PIN screen despite the disguise)
    // can't fall back to the wrong lock screen.
    val calculatorEnabled: StateFlow<Boolean?> = prefs.calculatorEnabled
        .map { it ?: false }
        .stateIn(
            scope        = viewModelScope,
            started      = SharingStarted.Eagerly,
            initialValue = null
        )

    private val _manualShowDisguise = MutableStateFlow(false)
    private val _disguiseApplied    = MutableStateFlow(disguiseManager.isDisguiseApplied())
    val disguiseApplied = _disguiseApplied.asStateFlow()

    /*
     * Shown only when the user asks for it, from the disguise switch in Settings.
     *
     * It used to offer itself on the first visit to the vault list as well, which is the one
     * moment someone is least able to judge it: they have just set a PIN, have no vault yet,
     * and the offer is for a change that cannot be undone without reinstalling.
     */
    val showDisguiseOverlay = _manualShowDisguise.asStateFlow()

    fun setAutoLock(enabled: Boolean) {
        viewModelScope.launch { prefs.setAutoLock(enabled) }
    }

    fun setAutoLockDelayIndex(index: Int) {
        viewModelScope.launch { prefs.setAutoLockDelayIndex(index) }
    }

    val showMountLog = prefs.showMountLog.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )

    fun setShowMountLog(enabled: Boolean) {
        viewModelScope.launch { prefs.setShowMountLog(enabled) }
    }

    val saveMountLog = prefs.saveMountLog.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )

    /**
     * Turning this off takes the file with it. The log names the vault, its path and whether
     * a hidden volume was protected, and it outlived the switch that wrote it: the only other
     * way to remove it is the Debug screen, which is gone the moment debug mode goes off.
     */
    fun setSaveMountLog(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setSaveMountLog(enabled)
            if (!enabled) traceCleaner.clearMountLog()
        }
    }

    val galleryResyncButton = prefs.galleryResyncButton.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )

    fun setGalleryResyncButton(enabled: Boolean) {
        viewModelScope.launch { prefs.setGalleryResyncButton(enabled) }
    }

    val defaultContainerTab = prefs.defaultContainerTab.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = DefaultContainerTab.FILES
    )

    fun setDefaultContainerTab(tab: DefaultContainerTab) {
        viewModelScope.launch { prefs.setDefaultContainerTab(tab) }
    }

    fun setDebugMode(enabled: Boolean) {
        viewModelScope.launch {
            prefs.setDebugMode(enabled)
            if (!enabled) {
                prefs.setShowMountLog(false)
                prefs.setSaveMountLog(false)
                prefs.setGalleryResyncButton(false)
                // The switches go, so the log they wrote goes with them - see setSaveMountLog.
                traceCleaner.clearMountLog()
            }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefs.setThemeMode(mode) }
    }

    fun setAmoledGlass(enabled: Boolean) {
        viewModelScope.launch { prefs.setAmoledGlass(enabled) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { prefs.setDynamicColor(enabled) }
    }

    fun setScreenCaptureProtection(enabled: Boolean) {
        viewModelScope.launch { prefs.setScreenCaptureProtection(enabled) }
    }

    fun setCalculatorEnabled(enabled: Boolean) {
        viewModelScope.launch { prefs.setCalculatorEnabled(enabled) }
    }

    fun requestDisguise() { _manualShowDisguise.value = true }

    fun dismissDisguiseOverlay() {
        _manualShowDisguise.value = false
    }

    /**
     * The launcher icon is the system's to keep, not the app's: an activity-alias state that
     * clearing the app's storage leaves alone. So a calculator icon could open a fresh app on
     * its onboarding, or an app whose lock screen setting had been lost would show its PIN
     * screen under the calculator's icon. Called once the PIN state is known.
     *  - No PIN: the app is as if just installed, so the icon is too.
     *  - A PIN: the icon is the user's last word on the disguise, so the lock screen follows it.
     */
    fun reconcileDisguise(pinSet: Boolean) {
        if (!disguiseManager.isDisguiseApplied()) return
        viewModelScope.launch {
            if (pinSet) {
                prefs.setCalculatorEnabled(true)
            } else {
                disguiseManager.reset()
                _disguiseApplied.value = false
            }
        }
    }

    fun resetDisguise() {
        viewModelScope.launch {
            disguiseManager.reset()
            _disguiseApplied.value = false
        }
    }

    fun applyDisguise(onRestart: () -> Unit) {
        viewModelScope.launch {
            // Write calculatorEnabled and apply the alias atomically in one coroutine so a
            // crash between them cannot leave the alias active with calculatorEnabled=false
            // (which would show PinEntry under the calculator launcher icon).
            prefs.setCalculatorEnabled(true)
            disguiseManager.apply()
            _disguiseApplied.value = true
            _manualShowDisguise.value = false
            withContext(Dispatchers.Main) { onRestart() }
        }
    }

    fun hasDeviceLock(): Boolean = biometricAuth.hasDeviceLock()

    fun authenticateForScreenshotDisable(
        activity: FragmentActivity,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (Int, CharSequence) -> Unit,
        onNoDeviceLock: () -> Unit
    ) {
        if (biometricAuth.hasDeviceLock()) {
            biometricAuth.authenticateWithDeviceLock(activity, title, subtitle, onSuccess, onError)
        } else {
            onNoDeviceLock()
        }
    }

    suspend fun verifyPin(pin: String): Boolean =
        pinManager.verifyPin(pin) == PinResult.NORMAL

    fun authenticateForDebug(
        activity: FragmentActivity,
        onSuccess: () -> Unit,
        onError: (Int, CharSequence) -> Unit
    ) = biometricAuth.authenticateForDebug(activity, onSuccess, onError)

    val unmountOnAutoLock = prefs.unmountOnAutoLock.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = false
    )

    fun setUnmountOnAutoLock(enabled: Boolean) {
        viewModelScope.launch { prefs.setUnmountOnAutoLock(enabled) }
    }
}
