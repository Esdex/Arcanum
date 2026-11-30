package zip.arcanum.arcanum.gallery.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.media.MediaMetadataRetriever
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import zip.arcanum.arcanum.gallery.JniMediaDataSource
import android.net.Uri
import android.os.Bundle
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Slider
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import android.content.ComponentName
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import androidx.media3.ui.PlayerView
import zip.arcanum.arcanum.gallery.ServiceEncryptedDataSource
import zip.arcanum.arcanum.gallery.service.NEUTRAL_METADATA
import zip.arcanum.arcanum.gallery.service.ArcanumMediaService
import zip.arcanum.arcanum.gallery.service.HINT_VIDEO_SESSION
import zip.arcanum.core.database.entities.MediaFileType
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.rememberSplineBasedDecay
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.input.pointer.util.addPointerInputChange
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.zIndex
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForwardIos
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.Fullscreen
import androidx.compose.material.icons.outlined.FullscreenExit
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.RepeatOne
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.BrightnessMedium
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material.icons.automirrored.outlined.VolumeOff
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.ui.input.pointer.positionChange
import android.media.AudioManager
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import android.content.ClipData
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.toClipEntry
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import android.app.Activity
import android.content.pm.ActivityInfo
import android.view.LayoutInflater
import android.view.WindowManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import zip.arcanum.R
import zip.arcanum.arcanum.gallery.AnimatedImages
import zip.arcanum.arcanum.gallery.ExifTag
import zip.arcanum.arcanum.gallery.MediaExifData
import zip.arcanum.core.components.AppDialog
import zip.arcanum.core.components.AppSheet
import zip.arcanum.core.components.LocalHazeState
import zip.arcanum.core.components.WheelDateTimePicker
import zip.arcanum.core.database.entities.MediaFileEntity
import zip.arcanum.core.notifications.InAppNotification
import zip.arcanum.core.notifications.LocalNotifications
import zip.arcanum.core.theme.Motion
import zip.arcanum.core.utils.MediaExtensions
import java.text.DecimalFormat
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import zip.arcanum.core.components.BackButton
import zip.arcanum.core.theme.Corners

@OptIn(ExperimentalMaterial3Api::class)
@androidx.annotation.OptIn(UnstableApi::class)
@Composable
fun MediaViewerScreen(
    photoId: String,
    onBack: () -> Unit,
    onOpenEditor: (String) -> Unit = {},
    viewModel: PhotoViewerViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val scope   = rememberCoroutineScope()
    val context = LocalContext.current

    // ── Video player (service-backed for notification) ────────────────────
    val appContext   = context.applicationContext
    val sessionToken = remember { SessionToken(appContext, ComponentName(appContext, ArcanumMediaService::class.java)) }
    // The video session, not the music's: the service keeps a player for each (#194).
    val controllerFuture = remember {
        MediaController.Builder(appContext, sessionToken)
            .setConnectionHints(Bundle().apply { putBoolean(HINT_VIDEO_SESSION, true) })
            .buildAsync()
    }
    var mc by remember { mutableStateOf<MediaController?>(null) }

    DisposableEffect(Unit) {
        controllerFuture.addListener(
            { mc = runCatching { controllerFuture.get() }.getOrNull() },
            ContextCompat.getMainExecutor(appContext)
        )
        onDispose {
            // Emptied, not paused: an empty video player is how the service knows the video
            // was left, and gives the music back.
            mc?.run { stop(); clearMediaItems() }
            MediaController.releaseFuture(controllerFuture)
        }
    }

    var isPlaying   by remember { mutableStateOf(false) }
    var positionMs  by remember { mutableStateOf(0L)    }
    var durationMs  by remember { mutableStateOf(0L)    }
    var isBuffering by remember { mutableStateOf(false) }
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubMs     by remember { mutableStateOf(0L)    }
    // Non-null once playback fails - surfaces a message instead of an endless black screen.
    // The code name (e.g. ERROR_CODE_IO_FILE_NOT_FOUND vs ERROR_CODE_DECODING_FORMAT_UNSUPPORTED)
    // distinguishes a read/source failure from a decoder one.
    var playbackError by remember { mutableStateOf<String?>(null) }

    // Displayed width/height of the video. Kept as the ratio rather than a bare flag
    // because the fullscreen button is placed inside the letterboxed picture, which means
    // working out where that picture actually is.
    var videoAspect by remember { mutableStateOf(0f) }
    // Wider than it is tall, so it shows as a strip in a portrait window and has something
    // to gain from turning the screen. A video shot upright already fills the window, so it
    // never offers the button.
    val isWideVideo = videoAspect > 1.05f
    var isFullscreen by remember { mutableStateOf(false) }

    // ── Player extras (#151), each behind its own switch in Settings ──────
    val playerPrefs by viewModel.playerPrefs.collectAsState()
    // Chosen for this viewing only: the viewer opens at 1x and playing once every time.
    var playbackSpeed by remember { mutableFloatStateOf(1f) }
    var looping       by remember { mutableStateOf(false) }
    // Held down for 2x; whether the hold started the video, so letting go can pause it again.
    var holdingFast   by remember { mutableStateOf(false) }
    var holdResumed   by remember { mutableStateOf(false) }
    var isLocked      by remember { mutableStateOf(false) }
    var showUnlock    by remember { mutableStateOf(false) }
    var unlockToken   by remember { mutableStateOf(0) }
    // What a vertical swipe is changing, how far along it is, and whether it is on screen.
    var swipeKind     by remember { mutableStateOf(SwipeKind.VOLUME) }
    var swipeLevel    by remember { mutableFloatStateOf(0f) }
    var swipeVisible  by remember { mutableStateOf(false) }
    var swipeActive   by remember { mutableStateOf(false) }
    var swipeEndToken by remember { mutableStateOf(0) }

    DisposableEffect(mc) {
        val controller = mc ?: return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) { isPlaying = playing }
            override fun onPlaybackStateChanged(state: Int) {
                isBuffering = state == Player.STATE_BUFFERING
                controller.duration.takeIf { it > 0L }?.let { durationMs = it }
            }
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                // pixelWidthHeightRatio matters: anamorphic content reports square-ish
                // dimensions and is only wide once the sample aspect is applied.
                val w = videoSize.width * videoSize.pixelWidthHeightRatio
                val h = videoSize.height.toFloat()
                videoAspect = if (w > 0f && h > 0f) w / h else 0f
            }
            override fun onPlayerError(error: PlaybackException) {
                isBuffering   = false
                playbackError = error.errorCodeName
            }
        }
        controller.addListener(listener)
        onDispose { controller.removeListener(listener) }
    }

    // Turning the window is what "fullscreen" means here - the player itself keeps running,
    // so playback carries on from the same moment rather than restarting. SENSOR_LANDSCAPE so
    // either way up works once turned. The reset in onDispose is not optional: without it the
    // whole app would stay locked landscape after backing out of a video.
    val activity = LocalContext.current as? Activity
    DisposableEffect(isFullscreen, activity) {
        activity?.requestedOrientation = if (isFullscreen)
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        else
            ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    // A video that stops being wide (next item in the pager) has nothing to be fullscreen for.
    LaunchedEffect(isWideVideo) { if (!isWideVideo) isFullscreen = false }

    // A switch turned off in Settings takes its effect away at once, not at the next video.
    val effectiveSpeed = when {
        holdingFast             -> 2f
        playerPrefs.speedMenu   -> playbackSpeed
        else                    -> 1f
    }
    val effectiveLoop = playerPrefs.loop && looping
    // Keyed on the file too: a new media item is set for every video, and the speed and
    // repeat mode are re-applied to it rather than trusted to carry over.
    LaunchedEffect(mc, effectiveSpeed, uiState.currentFile?.id) { mc?.setPlaybackSpeed(effectiveSpeed) }
    LaunchedEffect(mc, effectiveLoop, uiState.currentFile?.id) {
        mc?.repeatMode = if (effectiveLoop) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
    }

    // Locked: the system back shows the way out instead of leaving, since a stray back
    // gesture is exactly the kind of touch the lock is for.
    BackHandler(enabled = isLocked) { showUnlock = true; unlockToken++ }
    LaunchedEffect(unlockToken) { if (showUnlock) { delay(3_000); showUnlock = false } }
    LaunchedEffect(swipeEndToken) { if (swipeEndToken > 0) { delay(600); swipeVisible = false } }

    // Volume is the media stream's own, as the hardware keys would set it. Brightness is the
    // window's only and is handed back to the system when the viewer goes, so leaving the
    // video can never strand the phone at the level it was watched at.
    val audioManager = remember { context.getSystemService(AudioManager::class.java) }
    DisposableEffect(activity) {
        onDispose {
            activity?.window?.let { w ->
                val lp = w.attributes
                if (lp.screenBrightness != WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE) {
                    lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    w.attributes = lp
                }
            }
        }
    }
    val onSwipeStart: (Boolean) -> Unit = start@{ left ->
        // A finger already holding for 2x that then slides is still holding, not swiping.
        swipeActive = !holdingFast
        if (!swipeActive) return@start
        if (left) {
            val current = activity?.window?.attributes?.screenBrightness ?: -1f
            swipeKind  = SwipeKind.BRIGHTNESS
            swipeLevel = if (current >= 0f) current else runCatching {
                android.provider.Settings.System.getInt(
                    context.contentResolver, android.provider.Settings.System.SCREEN_BRIGHTNESS
                ) / 255f
            }.getOrDefault(0.5f).coerceIn(0f, 1f)
        } else {
            val max = audioManager?.getStreamMaxVolume(AudioManager.STREAM_MUSIC) ?: 0
            swipeKind  = SwipeKind.VOLUME
            swipeLevel = if (max > 0) audioManager!!.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max else 0f
        }
        swipeVisible = true
    }
    val onSwipe: (Float) -> Unit = swipe@{ fraction ->
        if (!swipeActive) return@swipe
        swipeLevel = (swipeLevel + fraction * SWIPE_GAIN).coerceIn(0f, 1f)
        when (swipeKind) {
            SwipeKind.BRIGHTNESS -> activity?.window?.let { w ->
                // Never quite 0: a window at zero brightness reads as a phone that died.
                w.attributes = w.attributes.apply { screenBrightness = swipeLevel.coerceAtLeast(0.01f) }
            }
            SwipeKind.VOLUME -> audioManager?.let { am ->
                val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                val index = Math.round(swipeLevel * max)
                if (index != am.getStreamVolume(AudioManager.STREAM_MUSIC)) {
                    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, index, 0) }
                }
            }
        }
    }

    // Sampled once per frame rather than on a 200 ms timer, which advanced the seek bar in
    // five visible steps a second. MediaController extrapolates its position locally between
    // updates from the session, so reading it this often costs no extra IPC, and while the
    // controls are hidden AnimatedVisibility drops the bar from composition, so nothing
    // recomposes for the values written here.
    LaunchedEffect(isPlaying, isScrubbing) {
        while (isPlaying && !isScrubbing) {
            withFrameNanos { }
            positionMs = mc?.currentPosition ?: 0L
        }
    }

    // Keep the screen awake while a video is actually playing (#105) so long videos aren't cut off
    // by the display timeout. The flag is released on pause/stop and when leaving the viewer, so the
    // screen never stays on longer than needed. FLAG_SECURE (set on the Activity) is unaffected.
    DisposableEffect(isPlaying) {
        val window = (context as? Activity)?.window
        if (isPlaying) window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose { window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
    }

    // Watching a video is real activity even though it produces no touch events, so a playing video
    // must not trip idle auto-lock. Refresh the idle baseline periodically (well under the 30s
    // shortest window) while playback runs. Gated on RESUMED via repeatOnLifecycle so a backgrounded
    // video still ages the vault out, per the auto-lock security model; pausing stops the refresh,
    // letting the timer count normally.
    val idleLifecycleOwner = LocalLifecycleOwner.current
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        idleLifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                viewModel.recordInteraction()
                delay(10_000)
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("*/*")
    ) { uri -> if (uri != null) viewModel.exportToUri(uri) }

    /* The export notification is raised here rather than in the view model because the
     * name of what was exported is what the user needs to read, and the screen is what
     * holds it. */
    val notifications = LocalNotifications.current
    LaunchedEffect(uiState.exportDone) {
        if (uiState.exportDone) {
            notifications.notify(InAppNotification.ExportSuccess(uiState.currentFile?.fileName ?: ""))
            viewModel.clearExportDone()
        }
    }

    val pageCount = uiState.siblings.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(initialPage = uiState.currentIndex) { pageCount }

    // Sync pager to the ViewModel's resolved index (siblings load asynchronously,
    // so initialPage=0 is always captured on first composition).
    LaunchedEffect(uiState.currentIndex) {
        if (pagerState.currentPage != uiState.currentIndex) {
            pagerState.scrollToPage(uiState.currentIndex)
        }
    }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .drop(1)
            .collect { viewModel.navigateTo(it) }
    }

    val view = LocalView.current
    DisposableEffect(view) {
        val window = (context as? Activity)?.window ?: return@DisposableEffect onDispose {}
        onDispose { WindowCompat.getInsetsController(window, view).show(WindowInsetsCompat.Type.systemBars()) }
    }

    var showBars by remember { mutableStateOf(true) }
    // Bump to restart the 3s auto-hide countdown while the bars are already visible - e.g. when
    // the user taps or drags the seek bar, which shouldn't let the controls vanish under them.
    var barsPokeToken by remember { mutableStateOf(0) }
    // Declared up here because the auto-hide below has to know about it: the video menu is
    // anchored inside the top bar, so hiding the bar takes the open menu down with it (#138).
    var videoMenuExpanded by remember { mutableStateOf(false) }
    var speedMenuExpanded by remember { mutableStateOf(false) }
    val anyVideoMenu = videoMenuExpanded || speedMenuExpanded
    LaunchedEffect(showBars, barsPokeToken, anyVideoMenu) {
        val window = (context as? Activity)?.window ?: return@LaunchedEffect
        val wic = WindowCompat.getInsetsController(window, view)
        if (showBars) {
            wic.show(WindowInsetsCompat.Type.statusBars())
            // The menu lives in the bar - leave both up until it is dismissed, then the effect
            // re-runs on videoMenuExpanded and the countdown starts over from the full 3s.
            if (anyVideoMenu) return@LaunchedEffect
            delay(3_000); showBars = false
        } else {
            /*
             * The status bar goes, the navigation area stays.
             *
             * Hiding it too is what broke the back gesture: an immersive window is handed the
             * screen edges, which is where the back gesture lives, so a swipe from the edge
             * reached the pager and turned the page. Nothing in an app can ask for the
             * system's gesture back while it holds the edges - the choice is one or the
             * other, and the gesture is worth more than a few millimetres of picture. The
             * app already draws under the bars (enableEdgeToEdge), so the photograph is
             * full-screen either way; what remains is the thin handle, and on a phone with
             * three buttons the Back button itself, which would otherwise be taken away.
             */
            wic.hide(WindowInsetsCompat.Type.statusBars())
        }
    }

    var seekLeftToken  by remember { mutableStateOf(0) }
    var seekRightToken by remember { mutableStateOf(0) }
    var showSeekLeft   by remember { mutableStateOf(false) }
    var showSeekRight  by remember { mutableStateOf(false) }
    LaunchedEffect(seekLeftToken)  { if (seekLeftToken  > 0) { showSeekLeft  = true; delay(800); showSeekLeft  = false } }
    LaunchedEffect(seekRightToken) { if (seekRightToken > 0) { showSeekRight = true; delay(800); showSeekRight = false } }

    // True once the user has deliberately tapped the video — enables the center play button
    var userInteracted by remember { mutableStateOf(false) }

    // Reset bars and configure the shared ExoPlayer when the active file changes.
    // Also keyed on mc: the MediaController resolves asynchronously, so on first open the
    // file often lands before it is ready. Without mc as a key the effect would run once
    // with mc == null, bail early, and never reconfigure - leaving a black, non-playing
    // video until the user swiped to another item and back (#100).
    val showMediaContent by viewModel.mediaSessionContent.collectAsState()

    LaunchedEffect(uiState.currentFile?.id, mc, showMediaContent) {
        userInteracted = false
        playbackError = null
        val file = uiState.currentFile ?: return@LaunchedEffect
        /*
         * A photograph does NOT bring the interface back. Swiping used to raise it every
         * time, so a viewer put into full screen on purpose came out of it at the next
         * swipe; only a tap should undo a tap. It starts visible when the viewer opens,
         * which is what [showBars] is initialised to.
         *
         * A video does, because the controls live in those bars: landing on one with them
         * down would leave no way to play, pause or seek it without first guessing that a
         * tap is needed. They hide themselves again three seconds later, as they always do.
         */
        if (file.fileType == MediaFileType.VIDEO) showBars = true
        if (file.fileType == MediaFileType.VIDEO) {
            val controller = mc ?: return@LaunchedEffect
            // Reset the playback UI state for the new item BEFORE starting playback. The controller's
            // start events (onIsPlayingChanged / duration) arrive asynchronously while this effect is
            // suspended on the thumbnail extraction below; resetting here instead of after that await
            // avoids clobbering isPlaying=true and the duration once they land - which otherwise froze
            // the seek bar at 0:00 until the user tapped it.
            positionMs  = 0L
            durationMs  = 0L
            isPlaying   = false
            isScrubbing = false
            val serviceUri = Uri.Builder()
                .scheme(ServiceEncryptedDataSource.URI_SCHEME)
                .authority("media")
                .appendQueryParameter("cid",  file.containerId)
                .appendQueryParameter("path", "/" + file.relativePath.trimStart('/'))
                .appendQueryParameter("size", file.size.toString())
                .build()
            /* Replaced, never emptied on the way: an empty queue means the video was left,
               and the music would come back for a moment between two videos (#194). */
            controller.stop()
            /* Neutral unless the user asked for the opposite: the name of a file inside a
               vault on a lock screen is a decision, not a default. The session refuses
               anything else while the setting is off anyway - see NeutralMetadataPlayer -
               and this keeps both ends saying the same thing. */
            controller.setMediaItem(
                MediaItem.Builder()
                    .setUri(serviceUri)
                    .setMediaMetadata(
                        if (showMediaContent)
                            MediaMetadata.Builder().setTitle(file.fileName).build()
                        else NEUTRAL_METADATA
                    )
                    .build()
            )
            controller.prepare()
            controller.playWhenReady = true

            /* The cover for the notification is a frame from the video itself, so it is only
               taken when the user has asked for what is playing to be shown outside the app.
               With the setting off nothing is extracted and nothing is published. */
            if (showMediaContent) {
                val h = viewModel.getHandleForContainer(file.containerId)
                if (h != null) {
                    val thumb = withContext(Dispatchers.IO) {
                        extractVideoThumb(viewModel.engine, h, "/" + file.relativePath.trimStart('/'), file.size)
                    }
                    if (thumb != null && controller.mediaItemCount > 0) {
                        controller.replaceMediaItem(0, MediaItem.Builder()
                            .setUri(serviceUri)
                            .setMediaMetadata(MediaMetadata.Builder()
                                .setTitle(file.fileName)
                                .setArtworkData(thumb, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
                                .build())
                            .build())
                    }
                }
            }
        } else {
            // A photo is leaving the video: emptying the player gives the music back (#194).
            mc?.run { stop(); clearMediaItems() }
        }
    }

    var isImageZoomed by remember { mutableStateOf(false) }
    var isVideoZoomed by remember { mutableStateOf(false) }

    var showDeleteDialog   by remember { mutableStateOf(false) }
    var showInfoSheet      by remember { mutableStateOf(false) }
    var showDateSheet      by remember { mutableStateOf(false) }
    var showExifSheet      by remember { mutableStateOf(false) }
    var showRenameDialog   by remember { mutableStateOf(false) }
    var showGpsDialog      by remember { mutableStateOf(false) }

    LaunchedEffect(showInfoSheet, uiState.currentFile?.id) {
        if (showInfoSheet && uiState.exifData == null && !uiState.isExifLoading) {
            viewModel.loadExif()
        }
    }

    val hazeState = remember { HazeState() }

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .hazeSource(hazeState)
        ) {
            // ── Pager ────────────────────────────────────────────────────
            HorizontalPager(
                state             = pagerState,
                userScrollEnabled = !isImageZoomed && !isVideoZoomed && !isLocked,
                modifier          = Modifier.fillMaxSize()
            ) { page ->
                val isCurrent = page == pagerState.currentPage
                val pageFile  = uiState.siblings.getOrNull(page)
                val bitmap    = pageFile?.let { uiState.bitmapCache[it.id] }
                val animated  = pageFile?.let { uiState.animatedCache[it.id] }
                when (pageFile?.fileType) {
                    MediaFileType.IMAGE -> ZoomableImagePage(
                        bitmap         = bitmap,
                        animated       = animated,
                        isCurrent      = isCurrent,
                        isLoading      = uiState.isLoading && isCurrent,
                        onTap          = { showBars = !showBars },
                        onScaleChanged = { isImageZoomed = it > 1.05f }
                    )
                    MediaFileType.VIDEO -> VideoSurfacePage(
                        exoPlayer       = if (isCurrent) mc else null,
                        videoAspect     = videoAspect,
                        onZoomChanged   = { isVideoZoomed = it > 1.05f },
                        onTap           = { userInteracted = true; showBars = !showBars },
                        // A double tap is a seek, not a request for the controls: if they
                        // are hidden they stay hidden and only the +/-10s marker shows. If
                        // they are already up, restart their countdown - letting them
                        // vanish while the user is still seeking would be the wrong read of
                        // an interaction.
                        onDoubleTapLeft  = {
                            mc?.let { p -> p.seekTo((p.currentPosition - 10_000L).coerceAtLeast(0L)) }
                            seekLeftToken++
                            if (showBars) barsPokeToken++
                        },
                        onDoubleTapRight = {
                            mc?.let { p -> p.seekTo(p.currentPosition + 10_000L) }
                            seekRightToken++
                            if (showBars) barsPokeToken++
                        },
                        swipeLeft    = playerPrefs.swipeBrightness,
                        swipeRight   = playerPrefs.swipeVolume,
                        onSwipeStart = onSwipeStart,
                        onSwipe      = onSwipe,
                        onSwipeEnd   = { if (swipeActive) { swipeActive = false; swipeEndToken++ } },
                        onHoldStart  = if (!playerPrefs.holdForSpeed) null else {
                            {
                                holdResumed = !isPlaying
                                holdingFast = true
                                if (holdResumed) mc?.play()
                            }
                        },
                        onHoldEnd    = {
                            if (holdingFast) {
                                holdingFast = false
                                if (holdResumed) mc?.pause()
                                holdResumed = false
                            }
                        }
                    )
                    else -> Box(Modifier.fillMaxSize().background(Color.Black))
                }
            }

            // ── Overlays anchored to the picture, not to the window ───────
            // PlayerView fits the video into the window, so on a portrait screen a wide
            // video is a strip with black above and below it. Everything that belongs to
            // the video rather than to the screen - the seek feedback and the fullscreen
            // button - is laid out against that strip, recomputed here from the same
            // aspect the player is fitting to. Anchoring them to the window instead is
            // what put them in the black margin.
            //
            // Nothing here takes pointer input except the fullscreen button, so taps on
            // the picture still reach the pager underneath.
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val boxAspect = maxWidth / maxHeight
                // Falls back to the window's own shape until the first frame reports a
                // size, so seek feedback still appears on a video that never does.
                val aspect   = if (videoAspect > 0f) videoAspect else boxAspect
                // Wider than the window: full width, shortened height (letterboxed).
                // Otherwise the height fills and the sides go black.
                val pictureW = if (aspect >= boxAspect) maxWidth else maxHeight * aspect
                val pictureH = if (aspect >= boxAspect) maxWidth / aspect else maxHeight

                Box(modifier = Modifier.size(pictureW, pictureH).align(Alignment.Center)) {
                    AnimatedVisibility(
                        visible  = showSeekLeft,
                        enter    = fadeIn(Motion.quick()),
                        exit     = fadeOut(Motion.standard()),
                        modifier = Modifier.align(Alignment.CenterStart).padding(start = 16.dp)
                    ) {
                        Row(
                            verticalAlignment     = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(Corners.Small))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Icon(Icons.Filled.FastRewind, null, tint = Color.White, modifier = Modifier.size(20.dp))
                            Text(stringResource(R.string.viewer_seek_back), color = Color.White, style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    AnimatedVisibility(
                        visible  = showSeekRight,
                        enter    = fadeIn(Motion.quick()),
                        exit     = fadeOut(Motion.standard()),
                        modifier = Modifier.align(Alignment.CenterEnd).padding(end = 16.dp)
                    ) {
                        Row(
                            verticalAlignment     = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(Corners.Small))
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                        ) {
                            Text(stringResource(R.string.viewer_seek_forward), color = Color.White, style = MaterialTheme.typography.labelLarge)
                            Icon(Icons.Filled.FastForward, null, tint = Color.White, modifier = Modifier.size(20.dp))
                        }
                    }

                    AnimatedVisibility(
                        visible  = isWideVideo && !isFullscreen && showBars &&
                                   uiState.currentFile?.fileType == MediaFileType.VIDEO,
                        enter    = fadeIn(Motion.quick()),
                        exit     = fadeOut(Motion.quick()),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Box(modifier = Modifier.padding(8.dp)) {
                            VideoGlyphButton(
                                icon               = Icons.Outlined.Fullscreen,
                                contentDescription = stringResource(R.string.video_enter_fullscreen),
                                onClick = { isFullscreen = true; showBars = true; barsPokeToken++ }
                            )
                        }
                    }
                }
            }


            // ── Center play/pause — circle button, shown only after user tap ─
            if (uiState.currentFile?.fileType == MediaFileType.VIDEO) {
                AnimatedVisibility(
                    visible  = showBars && userInteracted,
                    enter    = fadeIn(Motion.standard()),
                    exit     = fadeOut(Motion.quick()),
                    modifier = Modifier.align(Alignment.Center)
                ) {
                    Box(
                        modifier = Modifier
                            .size(72.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable { if (isPlaying) mc?.pause() else mc?.play() },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isBuffering) {
                            CircularProgressIndicator(color = Color.White, modifier = Modifier.size(34.dp), strokeWidth = 2.5.dp)
                        } else {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                if (isPlaying) stringResource(R.string.viewer_cd_pause) else stringResource(R.string.viewer_cd_play),
                                tint     = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                }
            }

            // ── Playback error — shown instead of an endless black screen ──
            if (uiState.currentFile?.fileType == MediaFileType.VIDEO && playbackError != null) {
                Column(
                    modifier            = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector        = Icons.Outlined.ErrorOutline,
                        contentDescription = null,
                        tint               = Color.White.copy(alpha = 0.85f),
                        modifier           = Modifier.size(48.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text      = stringResource(R.string.viewer_playback_error),
                        style     = MaterialTheme.typography.bodyLarge,
                        color     = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.height(4.dp))
                    // Raw error code - lets us tell a read/source failure from a decoder one.
                    Text(
                        text      = playbackError ?: "",
                        style     = MaterialTheme.typography.labelSmall,
                        color     = Color.White.copy(alpha = 0.6f),
                        textAlign = TextAlign.Center
                    )
                }
            }

            // ── Hold for 2x: says why the video is running fast ──────────
            AnimatedVisibility(
                visible  = holdingFast,
                enter    = fadeIn(Motion.quick()),
                exit     = fadeOut(Motion.standard()),
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 56.dp)
            ) {
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.6f), Corners.pill)
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(stringResource(R.string.player_hold_speed), color = Color.White, style = MaterialTheme.typography.labelLarge)
                    Icon(Icons.Filled.FastForward, null, tint = Color.White, modifier = Modifier.size(18.dp))
                }
            }

            // ── Volume / brightness level while a swipe changes it ────────
            AnimatedVisibility(
                visible  = swipeVisible,
                enter    = fadeIn(Motion.quick()),
                exit     = fadeOut(Motion.standard()),
                modifier = Modifier.align(Alignment.Center)
            ) {
                SwipeLevelIndicator(kind = swipeKind, level = swipeLevel)
            }

            // ── Lock: everything under it stops answering touches ────────
            if (isLocked) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false).consume()
                                do {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { it.consume() }
                                } while (event.changes.any { it.pressed })
                                showUnlock = true
                                unlockToken++
                            }
                        }
                )
            }
            AnimatedVisibility(
                visible  = isLocked && showUnlock,
                enter    = fadeIn(Motion.quick()),
                exit     = fadeOut(Motion.standard()),
                modifier = Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 32.dp)
            ) {
                Row(
                    verticalAlignment     = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .clip(Corners.pill)
                        .background(Color.Black.copy(alpha = 0.6f))
                        .clickable {
                            isLocked   = false
                            showUnlock = false
                            showBars   = true
                            barsPokeToken++
                        }
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                ) {
                    Icon(Icons.Outlined.LockOpen, null, tint = Color.White, modifier = Modifier.size(20.dp))
                    Text(stringResource(R.string.player_unlock), color = Color.White, style = MaterialTheme.typography.labelLarge)
                }
            }

            // ── Top bar ───────────────────────────────────────────────────
            AnimatedVisibility(
                visible  = showBars,
                enter    = fadeIn(Motion.standard()) + slideInVertically(Motion.standard()) { -it },
                exit     = fadeOut(Motion.quick()) + slideOutVertically(Motion.quick()) { -it },
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Black.copy(0.65f), Color.Transparent)))
                ) {
                    Row(
                        modifier          = Modifier.fillMaxWidth().statusBarsPadding()
                            .padding(horizontal = 4.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BackButton(onClick = onBack, overMedia = true, contentDescription = stringResource(R.string.viewer_cd_back))
                        Text(
                            text     = uiState.currentFile?.fileName ?: "",
                            style    = MaterialTheme.typography.bodyMedium,
                            color    = Color.White,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (uiState.currentFile?.fileType == MediaFileType.VIDEO) {
                            Box {
                                IconButton(onClick = { videoMenuExpanded = true }) {
                                    Icon(Icons.Filled.MoreVert, stringResource(R.string.viewer_cd_more_options), tint = Color.White)
                                }
                                DropdownMenu(
                                    expanded         = videoMenuExpanded,
                                    onDismissRequest = { videoMenuExpanded = false }
                                ) {
                                    if (playerPrefs.speedMenu) {
                                        DropdownMenuItem(
                                            leadingIcon  = { Icon(Icons.Outlined.Speed, null) },
                                            text         = { Text(stringResource(R.string.player_speed)) },
                                            trailingIcon = { Text(speedLabel(playbackSpeed)) },
                                            onClick      = { videoMenuExpanded = false; speedMenuExpanded = true }
                                        )
                                    }
                                    if (playerPrefs.loop) {
                                        DropdownMenuItem(
                                            leadingIcon  = { Icon(Icons.Outlined.RepeatOne, null) },
                                            text         = { Text(stringResource(R.string.player_loop)) },
                                            trailingIcon = { if (looping) Icon(Icons.Outlined.Check, null) },
                                            onClick      = { looping = !looping; videoMenuExpanded = false }
                                        )
                                    }
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Filled.Share, null) },
                                        text        = { Text(stringResource(R.string.viewer_action_export)) },
                                        onClick     = { exportLauncher.launch(uiState.currentFile?.fileName ?: "export"); videoMenuExpanded = false }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Filled.Delete, null) },
                                        text        = { Text(stringResource(R.string.viewer_action_delete)) },
                                        onClick     = { showDeleteDialog = true; videoMenuExpanded = false }
                                    )
                                    DropdownMenuItem(
                                        leadingIcon = { Icon(Icons.Filled.Info, null) },
                                        text        = { Text(stringResource(R.string.viewer_action_details)) },
                                        onClick     = { showInfoSheet = true; videoMenuExpanded = false }
                                    )
                                }
                                // Opened from the item above, in the same place, so the choice
                                // is made where it was asked for.
                                DropdownMenu(
                                    expanded         = speedMenuExpanded,
                                    onDismissRequest = { speedMenuExpanded = false }
                                ) {
                                    PLAYBACK_SPEEDS.forEach { speed ->
                                        DropdownMenuItem(
                                            text = {
                                                Text(if (speed == 1f) stringResource(R.string.player_speed_normal)
                                                     else speedLabel(speed))
                                            },
                                            trailingIcon = { if (speed == playbackSpeed) Icon(Icons.Outlined.Check, null) },
                                            onClick      = { playbackSpeed = speed; speedMenuExpanded = false }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // ── Bottom bar ────────────────────────────────────────────────
            AnimatedVisibility(
                visible  = showBars,
                enter    = fadeIn(Motion.standard()) + slideInVertically(Motion.standard()) { it },
                exit     = fadeOut(Motion.quick()) + slideOutVertically(Motion.quick()) { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                if (uiState.currentFile?.fileType == MediaFileType.VIDEO) {
                    val sliderValue = if (durationMs > 0L) {
                        ((if (isScrubbing) scrubMs else positionMs).toFloat() / durationMs).coerceIn(0f, 1f)
                    } else 0f
                    VideoBottomBar(
                        sliderValue            = sliderValue,
                        positionMs             = if (isScrubbing) scrubMs else positionMs,
                        durationMs             = durationMs,
                        onSliderChange         = { f -> val ms = (f * durationMs).toLong(); isScrubbing = true; scrubMs = ms; mc?.seekTo(ms); showBars = true; barsPokeToken++ },
                        onSliderChangeFinished = { mc?.seekTo(scrubMs); isScrubbing = false; showBars = true; barsPokeToken++ },
                        isFullscreen           = isFullscreen,
                        onExitFullscreen       = { isFullscreen = false; showBars = true; barsPokeToken++ },
                        speedLabel             = effectiveSpeed.takeIf { it != 1f && !holdingFast }?.let { speedLabel(it) },
                        looping                = effectiveLoop,
                        onLock                 = if (!playerPrefs.lockButton) null else {
                            { isLocked = true; showBars = false; showUnlock = true; unlockToken++ }
                        }
                    )
                } else {
                    Box(
                        modifier = Modifier.fillMaxWidth()
                            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.65f))))
                    ) {
                        Row(
                            modifier              = Modifier.fillMaxWidth().navigationBarsPadding()
                                .padding(horizontal = 8.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment     = Alignment.CenterVertically
                        ) {
                            /* The editor bakes its result into a single frame and writes it over
                               the original, so it is closed for anything that plays: editing a GIF
                               would replace it with one still and there would be no way back (#159).
                               Judged by name as well as by what was decoded, because the decode of
                               the file on screen may not have finished yet. */
                            val editable = uiState.currentFile?.let { f ->
                                !uiState.animatedCache.containsKey(f.id) &&
                                MediaExtensions.of(f.fileName) != "gif"
                            } ?: false
                            IconButton(
                                enabled = !uiState.isReadOnly && editable,
                                onClick = { uiState.currentFile?.id?.let { onOpenEditor(it) } }
                            ) {
                                Icon(Icons.Outlined.Edit, "Edit",
                                    tint = if (uiState.isReadOnly || !editable) Color.White.copy(alpha = 0.38f)
                                           else Color.White)
                            }
                            IconButton(onClick = {
                                exportLauncher.launch(uiState.currentFile?.fileName ?: "export")
                            }) { Icon(Icons.Filled.Share, stringResource(R.string.viewer_action_export), tint = Color.White) }
                            IconButton(
                                enabled = !uiState.isReadOnly,
                                onClick = { showDeleteDialog = true }
                            ) {
                                Icon(Icons.Filled.Delete, stringResource(R.string.viewer_action_delete),
                                    tint = if (uiState.isReadOnly) Color.White.copy(alpha = 0.38f) else Color.White)
                            }
                            IconButton(onClick = { showInfoSheet = true }) {
                                Icon(Icons.Filled.Info, stringResource(R.string.common_info), tint = Color.White)
                            }
                        }
                    }
                }
            }
        }

        // ── Info sheet ────────────────────────────────────────────────────
        if (showInfoSheet) {
            uiState.currentFile?.let { file ->
                AppSheet(
                    onDismissRequest = { showInfoSheet = false },
                    sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = false)
                ) {
                    MediaInfoSheetContent(
                        file              = file,
                        exifData          = uiState.exifData,
                        isExifLoading     = uiState.isExifLoading,
                        isReadOnly        = uiState.isReadOnly,
                        onSaveDescription = { viewModel.updateDescription(it) },
                        onEditDate        = { showInfoSheet = false; showDateSheet = true },
                        onEditFile        = { showRenameDialog = true },
                        onOpenMaps        = { lat, lng -> launchMaps(context, lat, lng) },
                        onEditGps         = { showGpsDialog = true },
                        onViewExif        = { showInfoSheet = false; showExifSheet = true }
                    )
                }
            }
        }

        // ── Date/time edit sheet ──────────────────────────────────────────
        if (showDateSheet) {
            uiState.currentFile?.let { file ->
                AppSheet(
                    onDismissRequest = { showDateSheet = false; showInfoSheet = true },
                    sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
                ) {
                    WheelDateTimePicker(
                        initialMillis = file.dateCreated,
                        onDismiss     = { showDateSheet = false; showInfoSheet = true },
                        onSave        = { millis ->
                            viewModel.updateDateTime(millis)
                            showDateSheet = false
                            showInfoSheet = true
                        }
                    )
                }
            }
        }

        // ── Full EXIF sheet ───────────────────────────────────────────────
        if (showExifSheet) {
            AppSheet(
                onDismissRequest = { showExifSheet = false; showInfoSheet = true },
                sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                FullExifSheetContent(
                    allTags   = uiState.exifData?.allTags ?: emptyList(),
                    isLoading = uiState.isExifLoading
                )
            }
        }

        // ── Rename dialog ─────────────────────────────────────────────────
        if (showRenameDialog) {
            uiState.currentFile?.let { file ->
                RenameFileDialog(
                    currentName = file.fileName,
                    onDismiss   = { showRenameDialog = false },
                    onRename    = { newName ->
                        viewModel.renameFile(newName) { _ -> }
                        showRenameDialog = false
                    }
                )
            }
        }

        // ── GPS edit dialog ───────────────────────────────────────────────
        if (showGpsDialog) {
            GpsEditDialog(
                initialLat = uiState.exifData?.gpsLatitude ?: 0.0,
                initialLng = uiState.exifData?.gpsLongitude ?: 0.0,
                onDismiss  = { showGpsDialog = false },
                onSave     = { lat, lng ->
                    viewModel.updateGps(lat, lng)
                    showGpsDialog = false
                }
            )
        }
    }

    // ── Delete dialog ─────────────────────────────────────────────────────
    if (showDeleteDialog) {
        AppDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.viewer_delete_title, uiState.currentFile?.fileName ?: "file")) },
            text  = { Text(stringResource(R.string.common_this_cannot_be_undone)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    viewModel.deleteCurrentFile { onBack() }
                }) { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }
}

// ── Video surface page ────────────────────────────────────────────────────

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
private fun VideoSurfacePage(
    exoPlayer: Player?,
    videoAspect: Float,
    onTap: () -> Unit,
    onDoubleTapLeft: () -> Unit,
    onDoubleTapRight: () -> Unit,
    onZoomChanged: (Float) -> Unit,
    swipeLeft: Boolean = false,
    swipeRight: Boolean = false,
    onSwipeStart: (left: Boolean) -> Unit = {},
    onSwipe: (fraction: Float) -> Unit = {},
    onSwipeEnd: () -> Unit = {},
    onHoldStart: (() -> Unit)? = null,
    onHoldEnd: () -> Unit = {}
) {
    // The gesture detectors below are keyed on what is switched on, not on these lambdas,
    // so they read the current ones through here rather than the ones they started with.
    val swipeStart by rememberUpdatedState(onSwipeStart)
    val swipeBy    by rememberUpdatedState(onSwipe)
    val swipeEnd   by rememberUpdatedState(onSwipeEnd)
    val holdStart  by rememberUpdatedState(onHoldStart)
    val holdEnd    by rememberUpdatedState(onHoldEnd)
    val canHold    = onHoldStart != null
    var width         by remember { mutableStateOf(0) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val scale         = remember { Animatable(1f) }
    val panX          = remember { Animatable(0f) }
    val panY          = remember { Animatable(0f) }
    val scope         = rememberCoroutineScope()
    val decaySpec     = rememberSplineBasedDecay<Float>()

    // Where the picture actually is inside the window: fitted, so letterboxed unless its
    // shape matches the screen. This is what bounds the panning - pan is limited to the
    // picture, not to the black around it.
    val renderedSize = remember(videoAspect, containerSize) {
        if (containerSize == IntSize.Zero || videoAspect <= 0f) containerSize
        else {
            val cw = containerSize.width.toFloat()
            val ch = containerSize.height.toFloat()
            if (cw / ch > videoAspect) IntSize((ch * videoAspect).toInt(), ch.toInt())
            else IntSize(cw.toInt(), (cw / videoAspect).toInt())
        }
    }

    // Swiping away resets the zoom: a magnified corner of one clip means nothing on the next.
    LaunchedEffect(exoPlayer) {
        if (exoPlayer == null) {
            scale.snapTo(1f); panX.snapTo(0f); panY.snapTo(0f)
            onZoomChanged(1f)
        }
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale.value * zoomChange).coerceIn(1f, 5f)
        val maxX = maxOf(0f, (renderedSize.width  * newScale - containerSize.width)  / 2f)
        val maxY = maxOf(0f, (renderedSize.height * newScale - containerSize.height) / 2f)
        val newX = if (newScale > 1f) (panX.value + panChange.x).coerceIn(-maxX, maxX) else 0f
        val newY = if (newScale > 1f) (panY.value + panChange.y).coerceIn(-maxY, maxY) else 0f
        scope.launch {
            scale.snapTo(newScale)
            panX.snapTo(newX)
            panY.snapTo(newY)
        }
        onZoomChanged(newScale)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { width = it.width; containerSize = it }
            .pointerInput(canHold) {
                detectTapGestures(
                    onTap = { onTap() },
                    // No double-tap zoom here, unlike a photo: on a video that gesture is a
                    // seek, and one of the two has to give way.
                    onDoubleTap = { offset ->
                        if (offset.x < width / 2f) onDoubleTapLeft() else onDoubleTapRight()
                    },
                    // Hold for 2x (#151). Giving onLongPress a handler is also what stops the
                    // release at the end of a hold from counting as a tap and toggling the
                    // controls. Every press ends the hold; the screen ignores the ones that
                    // never started one.
                    onLongPress = if (canHold) { _ -> holdStart?.invoke() } else null,
                    onPress = { if (canHold) { tryAwaitRelease(); holdEnd() } }
                )
            }
            // Vertical swipes for brightness (left half) and volume (right half), #151.
            // Inner to the zoom, so it sees a drag first - which is why it stands aside
            // entirely while zoomed, where a vertical drag pans, and the moment a second
            // finger lands, where it is a pinch.
            .pointerInput(swipeLeft, swipeRight) {
                if (!swipeLeft && !swipeRight) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val left = down.position.x < size.width / 2f
                    if (scale.value > 1.05f || (left && !swipeLeft) || (!left && !swipeRight)) return@awaitEachGesture
                    val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, _ ->
                        if (currentEvent.changes.count { it.pressed } == 1) change.consume()
                    } ?: return@awaitEachGesture
                    swipeStart(left)
                    while (true) {
                        val event  = awaitPointerEvent()
                        if (event.changes.count { it.pressed } != 1) break
                        val change = event.changes.firstOrNull { it.id == start.id } ?: break
                        val dy = change.positionChange().y
                        if (dy != 0f) {
                            change.consume()
                            // Up is more; a swipe the full height of the picture is the whole range.
                            swipeBy(-dy / size.height)
                        }
                    }
                    swipeEnd()
                }
            }
            .transformable(state = transformState, canPan = { scale.value > 1.05f })
            .pointerInput(Unit) {
                awaitEachGesture {
                    val vt = VelocityTracker()
                    val down = awaitFirstDown(requireUnconsumed = false)
                    vt.addPointerInputChange(down)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size == 1) vt.addPointerInputChange(pressed[0])
                        else if (pressed.size > 1) vt.resetTracking()
                        if (pressed.isEmpty()) break
                    }
                    if (scale.value > 1.05f) {
                        val vel = vt.calculateVelocity()
                        val vx  = vel.x.coerceIn(-5000f, 5000f)
                        val vy  = vel.y.coerceIn(-5000f, 5000f)
                        scope.launch {
                            val maxX = maxOf(0f, (renderedSize.width  * scale.value - containerSize.width)  / 2f)
                            val maxY = maxOf(0f, (renderedSize.height * scale.value - containerSize.height) / 2f)
                            launch {
                                panX.animateDecay(vx, decaySpec)
                                panX.snapTo(panX.value.coerceIn(-maxX, maxX))
                            }
                            launch {
                                panY.animateDecay(vy, decaySpec)
                                panY.snapTo(panY.value.coerceIn(-maxY, maxY))
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                val sc = scale.value
                val mX = maxOf(0f, (renderedSize.width  * sc - containerSize.width)  / 2f)
                val mY = maxOf(0f, (renderedSize.height * sc - containerSize.height) / 2f)
                scaleX       = sc
                scaleY       = sc
                translationX = panX.value.coerceIn(-mX, mX)
                translationY = panY.value.coerceIn(-mY, mY)
            }
    ) {
        if (exoPlayer != null) {
            AndroidView(
                factory  = { ctx ->
                    (LayoutInflater.from(ctx).inflate(R.layout.video_surface, null) as PlayerView)
                        .apply { useController = false }
                },
                update   = { view -> view.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(modifier = Modifier.fillMaxSize().background(Color.Black))
        }
    }
}

// ── Video bottom bar ──────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoBottomBar(
    sliderValue: Float,
    positionMs: Long,
    durationMs: Long,
    onSliderChange: (Float) -> Unit,
    onSliderChangeFinished: () -> Unit,
    isFullscreen: Boolean,
    onExitFullscreen: () -> Unit,
    speedLabel: String? = null,
    looping: Boolean = false,
    onLock: (() -> Unit)? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.75f))))
            // Swallow taps that miss the slider so they don't fall through to the full-screen
            // video surface below and toggle the controls off - which made a tap near the seek
            // bar hide the controls instead of seeking. The Slider (a child) still gets taps first.
            .pointerInput(Unit) { detectTapGestures {} }
    ) {
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 8.dp, end = 16.dp, bottom = 12.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onLock != null) {
                IconButton(onClick = onLock, modifier = Modifier.size(36.dp)) {
                    Icon(
                        imageVector        = Icons.Outlined.Lock,
                        contentDescription = stringResource(R.string.player_lock),
                        tint               = Color.White.copy(alpha = 0.85f),
                        modifier           = Modifier.size(20.dp)
                    )
                }
                Spacer(Modifier.width(4.dp))
            }
            Slider(
                value                 = sliderValue,
                onValueChange         = onSliderChange,
                onValueChangeFinished = onSliderChangeFinished,
                thumb = { _ ->
                    // Box height matches the track's 24dp box so the dot and the 3dp line share the
                    // same vertical center (the Slider centers thumb and track by their own heights).
                    Box(
                        modifier         = Modifier.height(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Small white handle with a soft shadow so it stands out against the track.
                        Spacer(
                            Modifier
                                .size(12.dp)
                                .shadow(elevation = 4.dp, shape = CircleShape)
                                .background(Color.White, CircleShape)
                        )
                    }
                },
                track = { _ ->
                    // Thin, full-width track: no stop-indicator dot, no thumb gap, no side inset.
                    // The 24dp box only widens the touch strip; the visible line stays 3dp.
                    val fraction = sliderValue.coerceIn(0f, 1f)
                    Box(
                        modifier         = Modifier.fillMaxWidth().height(24.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Spacer(
                            Modifier.fillMaxWidth().height(3.dp)
                                .clip(CircleShape).background(Color.White.copy(alpha = 0.35f))
                        )
                        Spacer(
                            Modifier.fillMaxWidth(fraction).height(3.dp)
                                .clip(CircleShape).background(Color.White)
                        )
                    }
                },
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(10.dp))
            Text(
                text     = "${formatTime(positionMs)} / ${formatTime(durationMs)}",
                color    = Color.White.copy(alpha = 0.85f),
                style    = MaterialTheme.typography.labelSmall,
                maxLines = 1
            )
            // A speed other than normal and a loop are both easy to forget having set, and
            // both change what the video does next - so they stay in sight while they hold.
            if (speedLabel != null) {
                Spacer(Modifier.width(8.dp))
                Text(speedLabel, color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelSmall)
            }
            if (looping) {
                Spacer(Modifier.width(6.dp))
                Icon(Icons.Outlined.RepeatOne, null, tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
            }
            // Exit only. Entering lives over the video, where there is still video to sit
            // on; in fullscreen there is not, so the way out belongs beside the timecode.
            if (isFullscreen) {
                Spacer(Modifier.width(4.dp))
                IconButton(onClick = onExitFullscreen, modifier = Modifier.size(32.dp)) {
                    Icon(
                        imageVector        = Icons.Outlined.FullscreenExit,
                        contentDescription = stringResource(R.string.video_exit_fullscreen),
                        tint               = Color.White.copy(alpha = 0.85f),
                        modifier           = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = ms / 1000L
    val h = totalSec / 3600L
    val m = (totalSec % 3600L) / 60L
    val s = totalSec % 60L
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

// ── Maps launcher (non-composable) ───────────────────────────────────────

private fun launchMaps(context: Context, lat: Double, lng: Double) {
    val uri = Uri.parse("geo:$lat,$lng?q=$lat,$lng")
    val intent = Intent(Intent.ACTION_VIEW, uri).apply { setPackage("com.google.android.apps.maps") }
    try {
        context.startActivity(intent)
    } catch (_: Exception) {
        intent.setPackage(null)
        try { context.startActivity(Intent.createChooser(intent, "Open in Maps")) } catch (_: Exception) {}
    }
}

// ── Zoomable image page ───────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ZoomableImagePage(
    bitmap: Bitmap?,
    animated: Drawable?,
    isCurrent: Boolean,
    isLoading: Boolean,
    onTap: () -> Unit,
    onScaleChanged: (Float) -> Unit
) {
    /* Only the page being looked at runs. A drawable off to the side would go on decoding
       frames and posting the next one for as long as the pager keeps it composed. */
    if (animated != null) {
        DisposableEffect(animated, isCurrent) {
            if (isCurrent) AnimatedImages.playForever(animated) else AnimatedImages.stop(animated)
            onDispose { AnimatedImages.stop(animated) }
        }
    }
    val scale         = remember { Animatable(1f) }
    val panX          = remember { Animatable(0f) }
    val panY          = remember { Animatable(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    val scope         = rememberCoroutineScope()
    val decaySpec     = rememberSplineBasedDecay<Float>()

    // Actual rendered size of the image inside the container (ContentScale.Fit may letterbox).
    val renderedSize = remember(bitmap, animated, containerSize) {
        val bw = bitmap?.width  ?: animated?.intrinsicWidth  ?: 0
        val bh = bitmap?.height ?: animated?.intrinsicHeight ?: 0
        if (bw == 0 || bh == 0 || containerSize == IntSize.Zero) containerSize
        else {
            val fitScale = minOf(
                containerSize.width.toFloat()  / bw,
                containerSize.height.toFloat() / bh
            )
            IntSize((bw * fitScale).toInt(), (bh * fitScale).toInt())
        }
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale.value * zoomChange).coerceIn(1f, 5f)
        val maxX = maxOf(0f, (renderedSize.width  * newScale - containerSize.width)  / 2f)
        val maxY = maxOf(0f, (renderedSize.height * newScale - containerSize.height) / 2f)
        val newX = if (newScale > 1f) (panX.value + panChange.x).coerceIn(-maxX, maxX) else 0f
        val newY = if (newScale > 1f) (panY.value + panChange.y).coerceIn(-maxY, maxY) else 0f
        scope.launch {
            scale.snapTo(newScale)
            panX.snapTo(newX)
            panY.snapTo(newY)
        }
        onScaleChanged(newScale)
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap       = { onTap() },
                    onDoubleTap = {
                        scope.launch {
                            if (scale.value > 1.05f) {
                                onScaleChanged(1f)
                                launch { scale.animateTo(1f, Motion.standard()) }
                                launch { panX.animateTo(0f, Motion.standard()) }
                                launch { panY.animateTo(0f, Motion.standard()) }
                            } else {
                                onScaleChanged(2.5f)
                                scale.animateTo(2.5f, Motion.standard())
                            }
                        }
                    }
                )
            }
            .transformable(state = transformState, canPan = { scale.value > 1.05f })
            // Track pan velocity and launch fling on finger lift
            .pointerInput(Unit) {
                awaitEachGesture {
                    val vt = VelocityTracker()
                    val down = awaitFirstDown(requireUnconsumed = false)
                    vt.addPointerInputChange(down)
                    while (true) {
                        val event = awaitPointerEvent()
                        val pressed = event.changes.filter { it.pressed }
                        if (pressed.size == 1) vt.addPointerInputChange(pressed[0])
                        else if (pressed.size > 1) vt.resetTracking()
                        if (pressed.isEmpty()) break
                    }
                    if (scale.value > 1.05f) {
                        val vel = vt.calculateVelocity()
                        val vx  = vel.x.coerceIn(-5000f, 5000f)
                        val vy  = vel.y.coerceIn(-5000f, 5000f)
                        scope.launch {
                            val maxX = maxOf(0f, (renderedSize.width  * scale.value - containerSize.width)  / 2f)
                            val maxY = maxOf(0f, (renderedSize.height * scale.value - containerSize.height) / 2f)
                            launch {
                                panX.animateDecay(vx, decaySpec)
                                panX.snapTo(panX.value.coerceIn(-maxX, maxX))
                            }
                            launch {
                                panY.animateDecay(vy, decaySpec)
                                panY.snapTo(panY.value.coerceIn(-maxY, maxY))
                            }
                        }
                    }
                }
            }
            .graphicsLayer {
                val s  = scale.value
                val mX = maxOf(0f, (renderedSize.width  * s - containerSize.width)  / 2f)
                val mY = maxOf(0f, (renderedSize.height * s - containerSize.height) / 2f)
                scaleX       = s
                scaleY       = s
                translationX = panX.value.coerceIn(-mX, mX)
                translationY = panY.value.coerceIn(-mY, mY)
            }
    ) {
        when {
            animated != null -> Image(rememberDrawablePainter(animated), null,
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            isLoading    -> CircularProgressIndicator(color = Color.White, modifier = Modifier.size(48.dp))
            bitmap != null -> Image(bitmap.asImageBitmap(), null,
                contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
            else -> Icon(Icons.Filled.BrokenImage, null,
                tint = Color.White.copy(alpha = 0.3f), modifier = Modifier.size(72.dp))
        }
    }
}

// ── Media info sheet content ──────────────────────────────────────────────

@Composable
private fun MediaInfoSheetContent(
    file: MediaFileEntity,
    exifData: MediaExifData?,
    isExifLoading: Boolean,
    isReadOnly: Boolean = false,
    onSaveDescription: (String) -> Unit,
    onEditDate: () -> Unit,
    onEditFile: () -> Unit,
    onOpenMaps: (Double, Double) -> Unit,
    onEditGps: () -> Unit,
    onViewExif: () -> Unit
) {
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 36.dp)
    ) {
        Text(
            text       = stringResource(R.string.viewer_sheet_info_title),
            style      = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier   = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
        )

        if (isExifLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        // Description
        DescriptionField(description = file.description, onSaveDescription = onSaveDescription)

        InfoDivider()

        // Date row
        val dateMillis = exifData?.dateTimeOriginal ?: file.dateCreated
        val is24 = android.text.format.DateFormat.is24HourFormat(LocalContext.current)
        val (dateStr, timeStr) = formatDateParts(dateMillis, is24)
        InfoRow(
            icon     = Icons.Outlined.CalendarMonth,
            onClick  = if (isReadOnly) null else onEditDate,
            trailing = if (isReadOnly) null else { { RowEditIcon(onEditDate) } }
        ) {
            Text(dateStr, style = MaterialTheme.typography.bodyLarge)
            Text(timeStr, style = MaterialTheme.typography.bodySmall, color = secondary)
        }

        InfoDivider()

        // Filename row
        val w  = (exifData?.widthPx?.takeIf { it > 0 } ?: file.width.takeIf { it > 0 })
        val h  = (exifData?.heightPx?.takeIf { it > 0 } ?: file.height.takeIf { it > 0 })
        val mp = exifData?.megapixels
        InfoRow(
            icon     = Icons.Outlined.Image,
            onClick  = if (isReadOnly) null else onEditFile,
            trailing = if (isReadOnly) null else { { RowEditIcon(onEditFile) } }
        ) {
            Text(file.fileName, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            when {
                mp != null && w != null && h != null ->
                    Text("%.1fMP · %d×%d".format(mp, w, h), style = MaterialTheme.typography.bodySmall, color = secondary)
                w != null && h != null ->
                    Text("%d×%d".format(w, h), style = MaterialTheme.typography.bodySmall, color = secondary)
            }
            Text(file.size.formatFileSize(), style = MaterialTheme.typography.bodySmall, color = secondary)
        }

        // Camera row (only if EXIF has camera data)
        val hasCam = exifData != null && (exifData.cameraMake != null || exifData.cameraModel != null)
        if (hasCam) {
            InfoDivider()
            val cameraName = listOfNotNull(exifData?.cameraMake, exifData?.cameraModel).joinToString(" ")
            val params     = listOfNotNull(exifData?.fNumber, exifData?.exposureTime, exifData?.focalLength).joinToString(" · ")
            InfoRow(icon = Icons.Outlined.CameraAlt) {
                Text(cameraName, style = MaterialTheme.typography.bodyLarge)
                if (params.isNotEmpty()) Text(params, style = MaterialTheme.typography.bodySmall, color = secondary)
                exifData?.iso?.let { Text("ISO $it", style = MaterialTheme.typography.bodySmall, color = secondary) }
            }
        }

        // GPS row (only if EXIF has location)
        val lat = exifData?.gpsLatitude
        val lng = exifData?.gpsLongitude
        if (lat != null && lng != null) {
            InfoDivider()
            InfoRow(
                icon     = Icons.Outlined.LocationOn,
                onClick  = { onOpenMaps(lat, lng) },
                trailing = { RowEditIcon(onEditGps) }
            ) {
                Text("${lat.formatCoord(true)}, ${lng.formatCoord(false)}", style = MaterialTheme.typography.bodyLarge)
                Text(stringResource(R.string.viewer_exif_maps_hint), style = MaterialTheme.typography.bodySmall, color = secondary)
            }
        }

        // EXIF row
        InfoDivider()
        InfoRow(
            icon     = Icons.Outlined.PhotoLibrary,
            onClick  = onViewExif,
            trailing = {
                Icon(Icons.AutoMirrored.Outlined.ArrowForwardIos, null,
                    tint = secondary, modifier = Modifier.size(16.dp))
            }
        ) {
            Text(stringResource(R.string.viewer_exif_section), style = MaterialTheme.typography.bodyLarge)
            Text(stringResource(R.string.viewer_exif_view_all), style = MaterialTheme.typography.bodySmall, color = secondary)
        }
    }
}

// ── Description text field ────────────────────────────────────────────────

@Composable
private fun DescriptionField(description: String, onSaveDescription: (String) -> Unit) {
    var text by rememberSaveable(description) { mutableStateOf(description) }

    Box(modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp)) {
        BasicTextField(
            value         = text.take(500),
            onValueChange = { if (it.length <= 500) text = it },
            textStyle     = MaterialTheme.typography.bodyLarge.copy(
                color = MaterialTheme.colorScheme.onSurface
            ),
            cursorBrush   = SolidColor(MaterialTheme.colorScheme.primary),
            maxLines      = 3,
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction      = ImeAction.Done
            ),
            keyboardActions = KeyboardActions(onDone = { onSaveDescription(text) }),
            modifier      = Modifier.fillMaxWidth(),
            decorationBox = { inner ->
                if (text.isEmpty()) {
                    Text(
                        text  = stringResource(R.string.viewer_description_placeholder),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
                inner()
            }
        )
    }
}

// ── Row / divider helpers ─────────────────────────────────────────────────

@Composable
private fun InfoRow(
    icon: ImageVector,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null,
            tint     = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f), content = content)
        if (trailing != null) { Spacer(Modifier.width(8.dp)); trailing() }
    }
}

@Composable
private fun RowEditIcon(onClick: () -> Unit) {
    Icon(Icons.Outlined.Edit, stringResource(R.string.viewer_cd_edit),
        tint     = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.size(18.dp).clickable(onClick = onClick))
}

@Composable
private fun InfoDivider() {
    HorizontalDivider(
        modifier  = Modifier.padding(horizontal = 20.dp),
        thickness = 0.5.dp,
        color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    )
}

// DateTimeEditContent delegates to the shared WheelDateTimePicker composable.

// ── Rename dialog ─────────────────────────────────────────────────────────

@Composable
private fun RenameFileDialog(
    currentName: String,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    var name by rememberSaveable(currentName) { mutableStateOf(currentName) }
    val ext  = currentName.substringAfterLast(".", "")
    val invalidChars = Regex("""[/\\:*?"<>|]""")
    val errorEmpty   = stringResource(R.string.viewer_rename_error_empty)
    val errorInvalid = stringResource(R.string.viewer_rename_error_invalid)
    val nameError = when {
        name.isBlank()                     -> errorEmpty
        invalidChars.containsMatchIn(name) -> errorInvalid
        else                               -> null
    }
    val canRename = nameError == null && name != currentName

    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.viewer_rename_title)) },
        text = {
            Column {
                OutlinedTextField(
                    value         = name,
                    onValueChange = { name = it },
                    label         = { Text(stringResource(R.string.viewer_rename_label)) },
                    isError       = nameError != null,
                    supportingText = {
                        when {
                            nameError != null -> Text(nameError)
                            ext.isNotEmpty() && !name.contains('.') ->
                                Text(stringResource(R.string.viewer_rename_ext_hint, ext.uppercase()))
                        }
                    },
                    singleLine = true,
                    modifier   = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = canRename, onClick = { onRename(name) }) { Text(stringResource(R.string.viewer_rename_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) }
        }
    )
}

// ── GPS edit dialog ───────────────────────────────────────────────────────

@Composable
private fun GpsEditDialog(
    initialLat: Double,
    initialLng: Double,
    onDismiss: () -> Unit,
    onSave: (Double, Double) -> Unit
) {
    var latStr by rememberSaveable { mutableStateOf("%.6f".format(initialLat)) }
    var lngStr by rememberSaveable { mutableStateOf("%.6f".format(initialLng)) }

    fun valid(s: String, lo: Double, hi: Double) = s.toDoubleOrNull()?.takeIf { it in lo..hi }

    val lat = valid(latStr, -90.0, 90.0)
    val lng = valid(lngStr, -180.0, 180.0)

    AppDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.viewer_gps_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value         = latStr,
                    onValueChange = { latStr = it },
                    label         = { Text(stringResource(R.string.viewer_gps_latitude)) },
                    isError       = latStr.isNotEmpty() && lat == null,
                    singleLine    = true,
                    modifier      = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value         = lngStr,
                    onValueChange = { lngStr = it },
                    label         = { Text(stringResource(R.string.viewer_gps_longitude)) },
                    isError       = lngStr.isNotEmpty() && lng == null,
                    singleLine    = true,
                    modifier      = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(enabled = lat != null && lng != null,
                onClick = { onSave(lat!!, lng!!) }) { Text(stringResource(R.string.common_save)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

// ── Full EXIF sheet content ───────────────────────────────────────────────

@Composable
private fun FullExifSheetContent(allTags: List<ExifTag>, isLoading: Boolean) {
    val clipboard = LocalClipboard.current
    val scope     = rememberCoroutineScope()
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    val grouped   = allTags.groupBy { it.directory }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 36.dp)
    ) {
        Text(
            text       = stringResource(R.string.viewer_exif_title),
            style      = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier   = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)
        )

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(12.dp))
        }

        if (!isLoading && allTags.isEmpty()) {
            Text(
                text     = stringResource(R.string.viewer_exif_empty),
                style    = MaterialTheme.typography.bodyMedium,
                color    = secondary,
                modifier = Modifier.padding(24.dp)
            )
        }

        grouped.forEach { (dirName, tags) ->
            Text(
                text       = dirName,
                style      = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color      = MaterialTheme.colorScheme.primary,
                modifier   = Modifier.padding(start = 24.dp, end = 24.dp, top = 16.dp, bottom = 4.dp)
            )
            tags.forEach { tag ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pointerInput(tag) {
                            detectTapGestures(
                                onLongPress = { scope.launch { clipboard.setClipEntry(ClipData.newPlainText("", tag.value).toClipEntry()) } }
                            )
                        }
                        .padding(horizontal = 24.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text     = tag.name,
                        style    = MaterialTheme.typography.bodySmall,
                        color    = secondary,
                        modifier = Modifier.weight(0.45f)
                    )
                    Text(
                        text     = tag.value,
                        style    = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(0.55f)
                    )
                }
            }
            HorizontalDivider(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
                color    = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            )
        }
    }
}

// ── Formatters ────────────────────────────────────────────────────────────

private fun Long.formatFileSize(): String {
    val fmt = DecimalFormat("#.##")
    return when {
        this >= 1_073_741_824L -> "${fmt.format(this / 1_073_741_824.0)} GB"
        this >= 1_048_576L     -> "${fmt.format(this / 1_048_576.0)} MB"
        else                   -> "${fmt.format(this / 1024.0)} KB"
    }
}

private fun formatDateParts(millis: Long, is24: Boolean): Pair<String, String> {
    if (millis == 0L) return Pair("—", "—")
    val zdt  = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
    val dow  = zdt.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    val mon  = zdt.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())
    val date = "$dow, $mon ${zdt.dayOfMonth}, ${zdt.year}"
    // Seconds shown, since they can be set (#192), on the clock the phone is set to.
    val time = zdt.format(java.time.format.DateTimeFormatter.ofPattern(
        if (is24) "HH:mm:ss" else "h:mm:ss a", Locale.getDefault()))
    return Pair(date, time)
}

private fun Double.formatCoord(isLat: Boolean): String {
    val dir = if (isLat) (if (this >= 0) "N" else "S") else (if (this >= 0) "E" else "W")
    return "%.4f° %s".format(abs(this), dir)
}


private fun extractVideoThumb(
    engine: zip.arcanum.crypto.VeraCryptEngine,
    handle: Long,
    path: String,
    size: Long
): ByteArray? {
    return try {
        val retriever = MediaMetadataRetriever()
        retriever.setDataSource(JniMediaDataSource(engine, handle, path, size))
        val raw = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
        retriever.release()
        val frame = raw ?: return null
        val maxDim = maxOf(frame.width, frame.height).coerceAtLeast(1)
        val bmp = if (maxDim > 512) {
            val s = 512f / maxDim
            Bitmap.createScaledBitmap(frame, (frame.width * s).toInt(), (frame.height * s).toInt(), true)
                .also { frame.recycle() }
        } else frame
        val baos = java.io.ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, 80, baos)
        bmp.recycle()
        baos.toByteArray()
    } catch (_: Exception) { null }
}

/**
 * One of the small round glyphs that sit over the picture. The scrim is not decoration: a
 * white glyph alone lands on a pale frame and disappears.
 */
@Composable
private fun VideoGlyphButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(36.dp)
            .clip(CircleShape)
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector        = icon,
            contentDescription = contentDescription,
            tint               = Color.White,
            modifier           = Modifier.size(20.dp)
        )
    }
}

// ── Player extras (#151) ──────────────────────────────────────────────────

private enum class SwipeKind { VOLUME, BRIGHTNESS }

/** How much of the range one picture-height of swipe covers; above 1 so a thumb's reach is enough. */
private const val SWIPE_GAIN = 1.5f

private val PLAYBACK_SPEEDS = listOf(0.25f, 0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/** "1.5x", "2x", "0.25x" - a whole number without its ".0". */
private fun speedLabel(speed: Float): String =
    (if (speed % 1f == 0f) speed.toInt().toString() else speed.toString()) + "x"

@Composable
private fun SwipeLevelIndicator(kind: SwipeKind, level: Float) {
    Row(
        verticalAlignment     = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier
            .background(Color.Black.copy(alpha = 0.6f), Corners.pill)
            .padding(horizontal = 16.dp, vertical = 10.dp)
    ) {
        Icon(
            imageVector = when {
                kind == SwipeKind.BRIGHTNESS -> Icons.Outlined.BrightnessMedium
                level <= 0f                  -> Icons.AutoMirrored.Outlined.VolumeOff
                else                         -> Icons.AutoMirrored.Outlined.VolumeUp
            },
            contentDescription = null,
            tint     = Color.White,
            modifier = Modifier.size(20.dp)
        )
        LinearProgressIndicator(
            progress   = { level },
            color      = Color.White,
            trackColor = Color.White.copy(alpha = 0.3f),
            modifier   = Modifier.width(120.dp)
        )
        Text(
            text  = "${Math.round(level * 100)}%",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge
        )
    }
}
