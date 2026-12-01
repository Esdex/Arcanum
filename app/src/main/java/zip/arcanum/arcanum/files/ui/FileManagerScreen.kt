package zip.arcanum.arcanum.files.ui

import android.content.Intent
import androidx.compose.animation.expandVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.rounded.Add
import android.content.Context
import android.provider.DocumentsContract
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.draw.paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.PostAdd
import androidx.compose.material.icons.outlined.Archive
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.AudioFile
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DriveFolderUpload
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileOpen
import androidx.compose.material.icons.outlined.FileUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.LinkOff
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.zIndex
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.foundation.ExperimentalFoundationApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.delay
import zip.arcanum.R
import zip.arcanum.arcanum.camera.rememberCameraPermission
import zip.arcanum.arcanum.files.VaultPaths
import zip.arcanum.core.components.LoadingSpinner
import zip.arcanum.core.components.hazeOrSolid
import zip.arcanum.core.theme.Motion
import zip.arcanum.core.theme.gridItemMotion
import zip.arcanum.core.theme.listItemMotion
import zip.arcanum.core.utils.MediaExtensions
import zip.arcanum.arcanum.containers.domain.Container
import zip.arcanum.arcanum.files.ui.FileManagerViewModel.SortBy
import zip.arcanum.arcanum.files.ui.FileManagerViewModel.ViewMode
import zip.arcanum.core.components.AppDialog
import zip.arcanum.core.components.rememberMediaLocationGate
import zip.arcanum.arcanum.files.text.TextExtensions
import zip.arcanum.core.components.AppSheet
import zip.arcanum.core.components.TopBarSearchField
import zip.arcanum.core.components.EmptyStateView
import zip.arcanum.core.components.Hero
import zip.arcanum.core.components.LocalHazeState
import zip.arcanum.core.notifications.InAppNotification
import zip.arcanum.core.notifications.LocalNotifications
import zip.arcanum.core.theme.ArcanumHazeStyle
import zip.arcanum.core.theme.LocalAmoledMode
import zip.arcanum.crypto.NativeFileInfo
import androidx.compose.material3.TopAppBarDefaults
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt
import zip.arcanum.core.components.BackButton
import zip.arcanum.core.theme.Corners

private val MEDIA_EXTENSIONS = setOf(
    "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif",
    "mp4", "mkv", "avi", "mov", "m4v", "webm", "3gp"
)

/** Opened by the app's own reader rather than handed to another app (#137). */
private const val PDF_EXTENSION = "pdf"

/**
 * How long a folder may take to list before a spinner says so. Most list in a few
 * milliseconds, and a spinner that blinks on and off for them reads as a flicker.
 */
private const val SPINNER_GRACE_MS = 400L

/** What the file area shows, one at a time, so a change between them is a fade, not a cut. */
private enum class FilesPhase { NOTHING, LOADING, ERROR, EMPTY, LIST, GRID }

/** The last phase shown while nothing was loading, kept outside the snapshot on purpose. */
private class SettledPhase(var phase: FilesPhase)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun FileManagerScreen(
    containerId: String,
    onBack: () -> Unit,
    bottomPadding: Dp = 0.dp,
    onAudioFileClick: ((path: String, name: String, size: Long) -> Unit)? = null,
    onPdfFileClick: ((path: String, name: String, size: Long) -> Unit)? = null,
    onTextFileClick: ((path: String, name: String, size: Long) -> Unit)? = null,
    /** Opens the camera on the folder on screen (#145). */
    onTakePhoto: ((dir: String) -> Unit)? = null,
    onMediaFileClick: ((fileId: String) -> Unit)? = null,
    viewModel: FileManagerViewModel = hiltViewModel()
) {
    val context          = LocalContext.current
    val state            by viewModel.state.collectAsState()
    val openNewInEditor  by viewModel.openNewInEditor.collectAsState()
    val mountedContainers by viewModel.mountedContainers.collectAsState()

    var showFabMenu by remember { mutableStateOf(false) }
    val fabRotation by animateFloatAsState(
        targetValue   = if (showFabMenu) 45f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label         = "fab_rotation"
    )
    val scrimAlpha  by animateFloatAsState(
        targetValue   = if (showFabMenu) 0.6f else 0f,
        animationSpec = Motion.standard(),
        label         = "scrim_alpha"
    )

    LaunchedEffect(containerId) { viewModel.initialize(containerId) }

    // Coming back from a full-screen route - the editor above all, which can change a file's
    // size and its date - re-enters this composition with a listing read before that
    // happened. The first entry is skipped because initialize has just read the folder.
    var listingSeen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (listingSeen) viewModel.refreshCurrentDirectory() else listingSeen = true
    }

    // Close FAB when selection mode activates
    LaunchedEffect(state.isSelectionMode) { if (state.isSelectionMode) showFabMenu = false }

    // BackHandler: close FAB menu → exit selection → navigate up → onBack
    BackHandler(enabled = showFabMenu) { showFabMenu = false }
    BackHandler(enabled = state.isSelectionMode) { viewModel.exitSelectionMode() }
    /* Before navigating up, and before leaving: the search box is the most recent thing
       opened, so it is the first thing back should take away. The conditions keep these
       two mutually exclusive rather than leaving the order to the dispatcher. */
    BackHandler(enabled = !state.isSelectionMode && state.isSearchActive) { viewModel.setSearchActive(false) }
    BackHandler(enabled = !state.isSelectionMode && !state.isSearchActive && state.currentPath != "/") { viewModel.navigateUp() }

    // Activity result launchers
    var showImportSheet       by remember { mutableStateOf(false) }
    var deleteAfterImport     by rememberSaveable { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris -> if (uris.isNotEmpty()) viewModel.importFiles(context, uris, deleteAfterImport) }

    /*
     * Any app that hands out files - the phone's gallery, a photos app, a file manager - as
     * Google Drive's picker offers them (#206). What such an app gives is a copy to read, not
     * a document Arcanum may delete, so this import never deletes and says so: a "delete after
     * import" that quietly left the photo in the gallery would be worse than none.
     */
    val importFromAppLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data ?: return@rememberLauncherForActivityResult
        val uris = buildList {
            data.clipData?.let { clip -> for (i in 0 until clip.itemCount) add(clip.getItemAt(i).uri) }
            if (isEmpty()) data.data?.let { add(it) }
        }
        if (uris.isNotEmpty()) viewModel.importFiles(context, uris, deleteAfterImport = false)
    }
    val importChooserTitle = stringResource(R.string.files_import_app_chooser)

    val importFolderLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let { viewModel.importFolder(context, it, deleteAfterImport) } }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> uri?.let { viewModel.exportSelected(context, it) } }

    val withMediaLocation = rememberMediaLocationGate(
        promptShown       = viewModel.mediaLocationPromptShown.collectAsState().value,
        onMarkPromptShown = viewModel::markMediaLocationPromptShown
    )

    // The camera's item is there only on a phone that has one; the permission is asked for
    // when it is first used, not before.
    val hasCamera = remember { context.packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_CAMERA_ANY) }
    val takePhoto = rememberCameraPermission { onTakePhoto?.invoke(state.currentPath) }

    // Dialog/sheet visibility
    var showCreateNewSheet     by rememberSaveable { mutableStateOf(false) }
    var showDeleteConfirm      by rememberSaveable { mutableStateOf(false) }
    var showSortSheet          by remember { mutableStateOf(false) }
    var showMoveSheet          by remember { mutableStateOf(false) }
    var showCopySheet          by remember { mutableStateOf(false) }
    var showMoreMenu           by remember { mutableStateOf(false) }
    var renameTarget           by remember { mutableStateOf<NativeFileInfo?>(null) }
    var propertiesTarget       by remember { mutableStateOf<NativeFileInfo?>(null) }
    /* Tapping something that cannot be opened has to say why. A dead link and a
     * device node both look like ordinary rows, so silence reads as the app being
     * broken rather than as the vault holding something odd (#163). */
    var explainTarget          by remember { mutableStateOf<NativeFileInfo?>(null) }
    /* What a Create link is about to act on - one row from its own menu, or the
     * whole selection. Held here rather than read at confirm time, because the
     * selection is cleared while the sheet is open (#128). */
    var linkTargets            by remember { mutableStateOf<List<NativeFileInfo>>(emptyList()) }
    // Set when Open with is blocked on the vault's External app access being off
    var enableAccessTarget     by remember { mutableStateOf<NativeFileInfo?>(null) }

    // Hoist sheet states unconditionally (Compose rule: no hooks inside conditions)
    /*
     * Sheet states are created where the sheet is, not up here. A hoisted SheetState
     * outlives the sheet that used it, and a reused one can arrive at the next opening
     * already settled as hidden - the sheet then appears and dismisses itself on the same
     * frame, which is what "it opens and closes, one time in two" was.
     */

    val notifications = LocalNotifications.current
    var showOperationSheet by remember { mutableStateOf(false) }

    /*
     * Nothing opens this sheet but the user: the row while the work runs, the banner after
     * it. So it leaves with the operation rather than turning into the result under someone
     * who did not ask for it. The result itself is kept - the banner reopens it.
     */
    val operationFinished = state.operation?.finished == true
    LaunchedEffect(operationFinished) {
        if (operationFinished) showOperationSheet = false
    }

    /*
     * The banner is the short version of what an operation did; tapping it asks for the
     * long one (#158). Only the notification this screen's own finished operation raised
     * opens it - the gallery raises the same kinds and has no operation behind them here.
     */
    LaunchedEffect(Unit) {
        notifications.acted.collect { acted ->
            val op = viewModel.state.value.operation
            if (op != null && op.finished && op.result == acted) showOperationSheet = true
        }
    }

    // Single entry point for Open with, shared by the item menu and by tapping a file that
    // has no in-app viewer, so both routes behave identically (#103).
    val openWithResult: (FileManagerViewModel.OpenWithRequest) -> Unit = { result ->
        when (result) {
            is FileManagerViewModel.OpenWithRequest.Ready ->
                if (runCatching { context.startActivity(result.chooser) }.isFailure) {
                    notifications.notify(InAppNotification.VaultError(
                        state.containerId, context.getString(R.string.files_open_with_no_app)
                    ))
                }
            FileManagerViewModel.OpenWithRequest.NeedsExternalAccess -> {}
            FileManagerViewModel.OpenWithRequest.Unavailable ->
                notifications.notify(InAppNotification.VaultError(
                    state.containerId, context.getString(R.string.files_open_with_unavailable)
                ))
        }
    }
    val launchOpenWith: (NativeFileInfo) -> Unit = { file ->
        viewModel.requestOpenWith(file) { result ->
            if (result is FileManagerViewModel.OpenWithRequest.NeedsExternalAccess) {
                enableAccessTarget = file
            } else {
                openWithResult(result)
            }
        }
    }

    // One handler for both layouts. The list and the grid each carried their own copy of
    // this, identical line for line, so every new kind of file that opens in the app had to
    // be added twice or it worked in one layout only.
    val handleFileClick: (NativeFileInfo) -> Unit = { file ->
        val extension = MediaExtensions.of(file.name)
        if (state.isSelectionMode) viewModel.toggleSelection(file.path)
        else if (file.isSpecial || file.linkBroken) explainTarget = file
        else if (file.opensAsDirectory) viewModel.navigateTo(file.path)
        else if (onAudioFileClick != null && extension in MediaExtensions.AUDIO) {
            viewModel.setAudioQueue(file)
            onAudioFileClick(file.path, file.name, file.size)
        } else if (onPdfFileClick != null && extension == PDF_EXTENSION) {
            onPdfFileClick(file.path, file.name, file.size)
        } else if (onTextFileClick != null && TextExtensions.isText(file.name)) {
            onTextFileClick(file.path, file.name, file.size)
        } else if (onMediaFileClick != null && extension in MEDIA_EXTENSIONS) {
            val open = onMediaFileClick
            viewModel.openMediaFile(file) { fileId ->
                if (fileId != null) open(fileId)
                else launchOpenWith(file)
            }
        } else launchOpenWith(file)
    }

    val isAtRoot          = state.currentPath == "/"
    val isAmoled          = LocalAmoledMode.current

    /*
     * While a folder lists, the area keeps what it showed before: the old list, which then
     * slides to the new one, and before the vault's first listing nothing at all instead of
     * the ghost of an empty folder. Only a listing slower than SPINNER_GRACE_MS swaps that
     * for a spinner. It used to switch to the spinner at once, so a slow folder cut from list
     * to spinner to list, and the folder slide never played for it. Keyed on a captured value
     * (#176).
     */
    val loading = state.isLoading
    var spinnerDue by remember { mutableStateOf(false) }
    LaunchedEffect(loading) {
        spinnerDue = false
        if (loading) {
            delay(SPINNER_GRACE_MS)
            spinnerDue = true
        }
    }
    val settledNow = when {
        state.failure != null                      -> FilesPhase.ERROR
        // Nothing yet, but the search is still walking: "no results" would be a guess.
        state.files.isEmpty() && state.isSearching -> FilesPhase.LOADING
        state.files.isEmpty()                      -> FilesPhase.EMPTY
        state.viewMode == ViewMode.LIST            -> FilesPhase.LIST
        else                                       -> FilesPhase.GRID
    }
    val settled = remember { SettledPhase(FilesPhase.NOTHING) }
    SideEffect { if (!loading) settled.phase = settledNow }
    val phase = when {
        !loading   -> settledNow
        spinnerDue -> FilesPhase.LOADING
        else       -> settled.phase
    }
    val localHazeState    = remember { HazeState() }
    var headerHeight      by remember { mutableStateOf(0) }
    val density           = LocalDensity.current

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalHazeState provides localHazeState) {
            val topPadding = with(density) { headerHeight.toDp() }

            // ── Content area (hazeSource) ─────────────────────────────────
            Box(
                Modifier
                    .fillMaxSize()
                    .hazeSource(localHazeState)
            ) {
                AnimatedContent(
                    targetState    = phase,
                    transitionSpec = { fadeIn(Motion.standard()) togetherWith fadeOut(Motion.quick()) },
                    label          = "files_phase"
                ) { shown ->
                    when (shown) {
                        FilesPhase.NOTHING -> Box(Modifier.fillMaxSize())
                        FilesPhase.LOADING -> Box(Modifier.fillMaxSize().padding(top = topPadding)) {
                            LoadingSpinner(Modifier.align(Alignment.Center))
                        }
                        FilesPhase.ERROR -> Box(Modifier.fillMaxSize().padding(top = topPadding)) {
                            /* Not the ghost: that is for nothing being there. A vault closed under
                             * the list is not an error either, so it gets the padlock shutting, as
                             * in the PDF and text viewers; a folder that could not be read gets the
                             * error mark. The reason used to be an English sentence from the view
                             * model, shown as it was in every language. */
                            val closed = state.failure == FileManagerViewModel.Failure.VAULT_CLOSED
                            EmptyStateView(
                                hero      = if (closed) Hero.LOCKED else Hero.ERROR,
                                title     = stringResource(
                                    if (closed) R.string.files_error_vault_closed else R.string.files_error_cannot_browse
                                ),
                                modifier  = Modifier.fillMaxSize()
                            )
                        }
                        FilesPhase.EMPTY -> Box(Modifier.fillMaxSize().padding(top = topPadding)) {
                            EmptyStateView(
                                hero      = Hero.GHOST,
                                title     = if (state.searchQuery.isNotBlank()) stringResource(R.string.files_empty_no_results_title) else stringResource(R.string.files_empty_folder_title),
                                subtitle  = if (state.searchQuery.isNotBlank()) stringResource(R.string.files_empty_no_results_subtitle)
                                            else stringResource(R.string.files_empty_folder_subtitle),
                                modifier  = Modifier.fillMaxSize()
                            )
                        }
                        FilesPhase.LIST -> {
                            AnimatedContent(
                                targetState = state.currentPath,
                                transitionSpec = {
                                    val deeper = targetState.length > initialState.length
                                    if (deeper) {
                                        (slideInHorizontally(Motion.screen()) { it } + fadeIn(Motion.screen())) togetherWith
                                        (slideOutHorizontally(Motion.screen()) { -it } + fadeOut(Motion.standard()))
                                    } else {
                                        (slideInHorizontally(Motion.screen()) { -it } + fadeIn(Motion.screen())) togetherWith
                                        (slideOutHorizontally(Motion.screen()) { it } + fadeOut(Motion.standard()))
                                    }
                                },
                                label = "file_list"
                            ) {
                                FileListContent(
                                    files                = state.files,
                                    currentPath          = state.currentPath,
                                    selectedItems        = state.selectedItems,
                                    isSelectionMode      = state.isSelectionMode,
                                    isReadOnly           = state.isReadOnly,
                                    searchQuery          = state.searchQuery,
                                    thumbnails           = state.thumbnails,
                                    topPadding           = topPadding,
                                    bottomPadding        = bottomPadding + if (state.isSelectionMode) 72.dp else 80.dp,
                                    onThumbnailRequest   = viewModel::requestThumbnail,
                                    onFileClick          = handleFileClick,
                                    onFileLongClick      = { file ->
                                        if (!state.isSelectionMode) viewModel.enterSelectionMode(file.path)
                                        else viewModel.toggleSelection(file.path)
                                    },
                                    onRename             = { renameTarget = it },
                                    onProperties         = { propertiesTarget = it },
                                    canLink              = state.supportsLinks,
                                    onCreateLink         = { linkTargets = listOf(it) },
                                    onOpenWith           = launchOpenWith,
                                    onEditAsText         = onTextFileClick?.let { open ->
                                        { file -> open(file.path, file.name, file.size) }
                                    },
                                    formatSize           = viewModel::formatFileSize
                                )
                            }
                        }
                        FilesPhase.GRID -> {
                            FileGridContent(
                                files              = state.files,
                                selectedItems      = state.selectedItems,
                                isSelectionMode    = state.isSelectionMode,
                                thumbnails         = state.thumbnails,
                                topPadding         = topPadding,
                                bottomPadding      = bottomPadding + if (state.isSelectionMode) 72.dp else 80.dp,
                                onThumbnailRequest = viewModel::requestThumbnail,
                                onFileClick     = handleFileClick,
                                onFileLongClick = { file ->
                                    if (!state.isSelectionMode) viewModel.enterSelectionMode(file.path)
                                    else viewModel.toggleSelection(file.path)
                                }
                            )
                        }
                    }
                }
            }

            // ── Floating header (hazeEffect) ──────────────────────────────
            Column(
                Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerHeight = it.height }
            ) {
                AnimatedContent(
                    targetState = state.isSelectionMode,
                    transitionSpec = { fadeIn(Motion.standard()) togetherWith fadeOut(Motion.quick()) },
                    label = "topbar_mode"
                ) { selectionMode ->
                    if (selectionMode) {
                        SelectionTopBar(
                            selectedCount  = state.selectedItems.size,
                            singleSelected = state.selectedItems.singleOrNull()
                                ?.let { p -> state.files.find { it.path == p } },
                            isReadOnly     = state.isReadOnly,
                            onCancel       = viewModel::exitSelectionMode,
                            onSelectAll    = viewModel::selectAll,
                            onRename       = { renameTarget = it },
                            onProperties   = { propertiesTarget = it },
                            /* Gone when nothing picked could have a second name:
                             * a button that opens a folder picker and then does
                             * nothing is worse than no button. */
                            canLink        = state.supportsLinks && state.files.any {
                                it.path in state.selectedItems &&
                                    !it.isSymlink && !it.isSpecial
                            },
                            onCreateLink   = {
                                /* The whole selection, and links are never made to
                                 * links or to special files - a second name for a
                                 * link would name what IT points at, which is not
                                 * what the row said. */
                                linkTargets = state.files.filter {
                                    it.path in state.selectedItems &&
                                        !it.isSymlink && !it.isSpecial
                                }
                            },
                            onOpenWith     = launchOpenWith
                        )
                    } else {
                        FileManagerTopBar(
                            isSearchActive   = state.isSearchActive,
                            searchQuery      = state.searchQuery,
                            viewMode         = state.viewMode,
                            isAtRoot         = isAtRoot,
                            isReadOnly       = state.isReadOnly,
                            onBack           = { if (isAtRoot) onBack() else viewModel.navigateUp() },
                            onSearchToggle   = viewModel::toggleSearch,
                            onSearchChange   = viewModel::setSearchQuery,
                            onSearchClose    = { viewModel.setSearchActive(false) },
                            onViewModeToggle = viewModel::toggleViewMode,
                            onMoreClick      = { showMoreMenu = true },
                            moreMenuExpanded = showMoreMenu,
                            onMoreDismiss    = { showMoreMenu = false },
                            onSort           = { showSortSheet = true; showMoreMenu = false },
                            onToggleHidden   = { viewModel.toggleShowHidden(); showMoreMenu = false },
                            showHidden       = state.showHidden,
                        )
                    }
                }

                AnimatedVisibility(
                    visible = !state.isSelectionMode && !state.isSearchActive,
                    enter = fadeIn(Motion.standard()),
                    exit = fadeOut(Motion.quick())
                ) {
                    BreadcrumbRow(
                        pathSegments   = state.pathSegments,
                        onSegmentClick = { idx -> viewModel.navigateToSegment(idx) }
                    )
                }

                AnimatedVisibility(
                    visible = state.isOperationInProgress,
                    enter   = fadeIn(Motion.standard()) + expandVertically(Motion.standard()),
                    exit    = fadeOut(Motion.quick()) + shrinkVertically(Motion.quick())
                ) {
                    // Tapping it opens the whole picture (#158). One line is not much when a
                    // folder of a hundred files is going in.
                    //
                    // It carries the top bar's own background: it sits directly under it and
                    // belongs to it rather than to the list, which scrolls away beneath.
                    val barIsAmoled  = LocalAmoledMode.current
                    val barHazeState = LocalHazeState.current
                    val barColor     = TopAppBarDefaults.topAppBarColors().containerColor
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .then(
                                if (barIsAmoled)
                                    Modifier.hazeOrSolid(barHazeState, ArcanumHazeStyle.topBar, Color.Black)
                                else Modifier.background(barColor)
                            )
                            .clickable { showOperationSheet = true }
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        val running = state.operation
                        if (running != null) {
                            OperationProgressRow(running)
                        } else {
                            state.operationMessage?.let {
                                Text(it, style = MaterialTheme.typography.bodySmall,
                                     color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Spacer(Modifier.height(4.dp))
                            }
                            LinearProgressIndicator(Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }

        // ── Selection Bottom Bar ──────────────────────────────────────────
        AnimatedVisibility(
            visible  = state.isSelectionMode,
            enter    = slideInVertically(Motion.standard()) { it } + fadeIn(Motion.standard()),
            exit     = slideOutVertically(Motion.quick()) { it } + fadeOut(Motion.quick()),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            SelectionBottomBar(
                isReadOnly = state.isReadOnly,
                /* Both always ask where to. There used to be two different answers
                   to one button - a clipboard when a single vault was mounted, a
                   destination sheet when more than one were - and the clipboard half
                   meant finding Paste in a menu at the top afterwards. */
                onCopy   = { showCopySheet = true },
                onMove   = { showMoveSheet = true },
                onExport = { exportLauncher.launch(null) },
                onDelete = { showDeleteConfirm = true }
            )
        }

        // ── Scrim ─────────────────────────────────────────────────────────
        if (!state.isSelectionMode && (showFabMenu || scrimAlpha > 0f)) {
            Box(
                Modifier
                    .fillMaxSize()
                    .zIndex(3f)
                    .alpha(scrimAlpha)
                    .background(Color.Black)
                    .clickable(enabled = showFabMenu) { showFabMenu = false }
            )
        }

        // ── FAB menu items ─────────────────────────────────────────────────
        if (!state.isSelectionMode && !state.isReadOnly) Column(
            modifier            = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 8.dp, bottom = bottomPadding + 88.dp)
                .zIndex(4f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End
        ) {
            AnimatedVisibility(
                visible = showFabMenu,
                enter   = slideInVertically(
                    animationSpec  = tween(Motion.STANDARD, delayMillis = 50, easing = Motion.Easing),
                    initialOffsetY = { it / 2 }
                ) + fadeIn(tween(Motion.QUICK, delayMillis = 50, easing = Motion.Easing)),
                exit    = slideOutVertically(Motion.quick(), targetOffsetY = { it / 2 }) + fadeOut(Motion.quick())
            ) {
                FabMenuItem(stringResource(R.string.files_action_import), Icons.Outlined.FileUpload) {
                    showImportSheet = true; showFabMenu = false
                }
            }
            AnimatedVisibility(
                visible = showFabMenu,
                enter   = slideInVertically(
                    animationSpec  = Motion.standard(),
                    initialOffsetY = { it / 2 }
                ) + fadeIn(Motion.quick()),
                exit    = slideOutVertically(Motion.quick(), targetOffsetY = { it / 2 }) + fadeOut(Motion.quick())
            ) {
                FabMenuItem(stringResource(R.string.files_action_new), Icons.Outlined.PostAdd) {
                    showCreateNewSheet = true; showFabMenu = false
                }
            }
        }

        // ── Diamond FAB ────────────────────────────────────────────────────
        if (!state.isSelectionMode && !state.isReadOnly) Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 16.dp, bottom = bottomPadding + 16.dp)
                .zIndex(5f)
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .rotate(fabRotation)
                    .clip(RoundedCornerShape(Corners.Card))
                    .background(MaterialTheme.colorScheme.primary)
                    .clickable { showFabMenu = !showFabMenu },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector        = Icons.Rounded.Add,
                    contentDescription = if (showFabMenu) stringResource(R.string.files_cd_close_fab) else stringResource(R.string.files_cd_file_actions_fab),
                    tint               = MaterialTheme.colorScheme.onPrimary,
                    modifier           = Modifier.size(24.dp)
                )
            }
        }
    }

    // ── Dialogs ───────────────────────────────────────────────────────────

    if (showCreateNewSheet) {
        AppSheet(
            onDismissRequest = { showCreateNewSheet = false },
            sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            CreateNewSheetContent(
                // The listing behind the sheet, so a name already in this folder is refused
                // while it is being typed rather than after the sheet has closed.
                takenNames       = remember(state.rawFiles) { state.rawFiles.map { it.name }.toSet() },
                onCreateFolder   = { name ->
                    viewModel.createFolder(name)
                    showCreateNewSheet = false
                },
                onCreateDocument = { name ->
                    // Straight into the editor unless that has been turned off: an empty
                    // file is not the point, what goes in it is (#109).
                    viewModel.createTextDocument(name) { path, created ->
                        if (openNewInEditor) onTextFileClick?.invoke(path, created, 0L)
                    }
                    showCreateNewSheet = false
                },
                onTakePhoto      = if (onTakePhoto != null && hasCamera) {
                    { showCreateNewSheet = false; takePhoto() }
                } else null
            )
        }
    }

    explainTarget?.let { file ->
        AppDialog(
            onDismissRequest = { explainTarget = null },
            title = { Text(file.name) },
            text  = {
                Text(
                    if (file.isSpecial) stringResource(R.string.files_special_message)
                    else stringResource(R.string.files_link_broken_message,
                                        file.linkTarget ?: "")
                )
            },
            confirmButton = {
                TextButton(onClick = { explainTarget = null }) {
                    Text(stringResource(R.string.common_ok))
                }
            }
        )
    }

    if (showDeleteConfirm) {
        val count = state.selectedItems.size
        /*
         * A file with more than one name does not go anywhere when one of them is
         * removed, and no space comes back. The dialog's usual line - that this
         * cannot be undone - is then simply untrue, so this is not an extra warning
         * bolted on but the same sentence corrected where it is wrong (#128).
         *
         * How many, never where. The link between an inode and its names runs one
         * way on disk: a name knows its inode, an inode knows nothing about its
         * names. Finding the other place means walking the whole vault comparing
         * inode numbers, which is not something to do in front of a delete button.
         */
        val alsoElsewhere = state.files.count {
            it.path in state.selectedItems && it.nameCount > 1
        }
        val single = state.files.singleOrNull { it.path in state.selectedItems }
        AppDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title  = { Text(pluralStringResource(R.plurals.files_delete_count, count, count)) },
            text   = {
                Text(when {
                    alsoElsewhere == 0 ->
                        stringResource(R.string.common_this_cannot_be_undone)
                    single != null && single.nameCount > 1 ->
                        stringResource(R.string.files_delete_also_elsewhere_one,
                                       single.nameCount)
                    else ->
                        stringResource(R.string.common_this_cannot_be_undone) + "\n\n" +
                        pluralStringResource(R.plurals.files_delete_also_elsewhere_many,
                                             alsoElsewhere, alsoElsewhere)
                })
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.deleteSelected()
                    showDeleteConfirm = false
                }) { Text(stringResource(R.string.files_delete_confirm), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text(stringResource(R.string.common_cancel)) }
            }
        )
    }

    /*
     * A name already taken in the destination (#157). Asked once per import, at the first
     * collision, and the answer covers the rest - which the body text says out loud, since
     * a dialog that quietly decides for a hundred more files would be worse than no dialog.
     *
     * Three choices need three buttons, so they are stacked rather than laid in a row where
     * the third would be squeezed off a narrow screen. Dismissing counts as Skip: leaving it
     * unanswered would strand the import waiting for an answer that is never coming.
     */
    state.conflictPrompt?.let { prompt ->
        AppDialog(
            onDismissRequest = { viewModel.answerConflict(FileManagerViewModel.ConflictChoice.SKIP) },
            title = { Text(stringResource(R.string.import_conflict_title)) },
            text  = {
                Text(stringResource(
                    when (prompt.scope) {
                        FileManagerViewModel.ConflictScope.IMPORT -> R.string.import_conflict_body
                        FileManagerViewModel.ConflictScope.COPY   -> R.string.copy_conflict_body
                        FileManagerViewModel.ConflictScope.MOVE   -> R.string.move_conflict_body
                    },
                    prompt.fileName
                ))
            },
            confirmButton = {
                Column(horizontalAlignment = Alignment.End) {
                    TextButton(onClick = {
                        viewModel.answerConflict(FileManagerViewModel.ConflictChoice.KEEP_BOTH)
                    }) { Text(stringResource(R.string.import_conflict_keep_both)) }
                    TextButton(onClick = {
                        viewModel.answerConflict(FileManagerViewModel.ConflictChoice.SKIP)
                    }) { Text(stringResource(R.string.import_conflict_skip)) }
                    TextButton(onClick = {
                        viewModel.answerConflict(FileManagerViewModel.ConflictChoice.REPLACE)
                    }) {
                        Text(stringResource(R.string.import_conflict_replace),
                             color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        )
    }

    renameTarget?.let { file ->
        RenameDialog(
            currentName = file.name,
            isDirectory = file.isDirectory,
            onDismiss   = { renameTarget = null },
            onRename    = { newName ->
                viewModel.renameFile(file, newName) { success ->
                    renameTarget = null
                    // Renaming from selection mode leaves the selection pointing
                    // at a path that no longer exists, so close it out.
                    if (success) viewModel.exitSelectionMode()
                }
            }
        )
    }

    if (propertiesTarget != null) {
        AppSheet(
            onDismissRequest = { propertiesTarget = null },
            sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            propertiesTarget?.let { file ->
                FilePropertiesContent(file = file, formatSize = viewModel::formatFileSize)
            }
        }
    }

    // Open with needs the vault exposed through the SAF provider. Turning that on widens what
    // other apps can reach, so it is asked for rather than flipped silently.
    enableAccessTarget?.let { file ->
        AppDialog(
            onDismissRequest = { enableAccessTarget = null },
            title  = { Text(stringResource(R.string.files_open_with_enable_title)) },
            text   = { Text(stringResource(R.string.files_open_with_enable_message)) },
            confirmButton = {
                TextButton(onClick = {
                    enableAccessTarget = null
                    viewModel.enableExternalAccessAndOpenWith(file, openWithResult)
                }) { Text(stringResource(R.string.files_open_with_enable_confirm)) }
            },
            dismissButton = {
                TextButton(onClick = { enableAccessTarget = null }) {
                    Text(stringResource(R.string.common_cancel))
                }
            }
        )
    }

    if (showImportSheet) {
        AppSheet(
            onDismissRequest = { showImportSheet = false },
            sheetState       = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Text(
                text       = stringResource(R.string.files_action_import),
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier   = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
            ListItem(
                colors          = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent  = { Icon(Icons.Outlined.Description, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.files_action_import_files)) },
                trailingContent = { Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                modifier        = Modifier.clickable {
                    showImportSheet = false
                    withMediaLocation { importLauncher.launch(arrayOf("*/*")) }
                }
            )
            ListItem(
                colors          = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent  = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                headlineContent = { Text(stringResource(R.string.files_action_import_folder)) },
                trailingContent = { Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                modifier        = Modifier.clickable {
                    showImportSheet = false
                    withMediaLocation { importFolderLauncher.launch(null) }
                }
            )
            ListItem(
                colors            = ListItemDefaults.colors(containerColor = Color.Transparent),
                leadingContent    = { Icon(Icons.Outlined.Apps, contentDescription = null) },
                headlineContent   = { Text(stringResource(R.string.files_action_import_app)) },
                supportingContent = { Text(stringResource(R.string.files_action_import_app_desc)) },
                trailingContent   = { Icon(Icons.Outlined.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant) },
                modifier          = Modifier.clickable {
                    showImportSheet = false
                    val pick = Intent(Intent.ACTION_GET_CONTENT)
                        .setType("*/*")
                        .addCategory(Intent.CATEGORY_OPENABLE)
                        .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, true)
                    withMediaLocation { importFromAppLauncher.launch(Intent.createChooser(pick, importChooserTitle)) }
                }
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
            Row(
                modifier          = Modifier
                    .fillMaxWidth()
                    .clickable { deleteAfterImport = !deleteAfterImport }
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector        = Icons.Outlined.Delete,
                    contentDescription = null,
                    tint               = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text  = stringResource(R.string.files_import_delete_source),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text  = stringResource(R.string.files_import_delete_source_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = deleteAfterImport, onCheckedChange = { deleteAfterImport = it })
            }
            Spacer(Modifier.navigationBarsPadding().padding(bottom = 8.dp))
        }
    }

    if (showSortSheet) {
        AppSheet(
            onDismissRequest = { showSortSheet = false },
            sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            SortSheetContent(
                sortBy        = state.sortBy,
                ascending     = state.sortAscending,
                foldersFirst  = state.foldersFirst,
                onSortBy      = { viewModel.setSortBy(it); showSortSheet = false },
                onToggleDir   = viewModel::toggleSortDirection,
                onToggleFoldersFirst = viewModel::toggleFoldersFirst
            )
        }
    }

    if (showMoveSheet) {
        AppSheet(
            onDismissRequest = { showMoveSheet = false },
            sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            DestinationPickerSheetContent(
                title              = stringResource(R.string.files_move_to_title),
                currentContainerId = containerId,
                selectedPaths      = state.selectedItems,
                containers         = mountedContainers,
                onListDirs         = viewModel::listDirectoriesAt,
                onConfirm          = { destContainerId, path, name ->
                    viewModel.moveSelected(destContainerId, path, name)
                    showMoveSheet = false
                },
                confirmLabel       = stringResource(R.string.files_move_here)
            )
        }
    }

    if (linkTargets.isNotEmpty()) {
        AppSheet(
            onDismissRequest = { linkTargets = emptyList() },
            sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            DestinationPickerSheetContent(
                title              = stringResource(R.string.files_link_to_title),
                currentContainerId = containerId,
                selectedPaths      = linkTargets.map { it.path }.toSet(),
                /* This vault and no other. A link names something in the same
                 * filesystem; offering another vault could only ever end in a
                 * refusal or, worse, a copy (#128). */
                containers         = mountedContainers.filter { it.id == containerId },
                onListDirs         = viewModel::listDirectoriesAt,
                onConfirm          = { _, path, _ ->
                    viewModel.createLinkAt(linkTargets, path)
                    linkTargets = emptyList()
                },
                confirmLabel       = stringResource(R.string.files_link_here)
            )
        }
    }

    /*
     * The details of the operation (#158). It is opened from the progress line and, unlike
     * that line, does not go away when the work ends: it turns into the result and waits to
     * be closed. The state is created inside the `if` on purpose - a hoisted SheetState
     * outlives its sheet and can arrive at the next opening already hidden (49996f0).
     */
    state.operation?.let { op ->
        if (showOperationSheet) {
            OperationDetailsSheet(
                progress   = op,
                sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
                formatSize = viewModel::formatFileSize,
                /* Only an import can be stopped so far, and only while it runs. Read from
                   the state the screen already observes, so the button goes when it does. */
                canCancel  = op.kind == FileManagerViewModel.OperationKind.IMPORT && !op.finished,
                onPause    = viewModel::pauseOperation,
                onResume   = viewModel::resumeOperation,
                onCancel   = viewModel::cancelOperation,
                onDismiss  = {
                    showOperationSheet = false
                    viewModel.clearFinishedOperation()
                }
            )
        }
    }

    if (showCopySheet) {
        AppSheet(
            onDismissRequest = { showCopySheet = false },
            sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            DestinationPickerSheetContent(
                title              = stringResource(R.string.files_copy_to_title),
                currentContainerId = containerId,
                selectedPaths      = state.selectedItems,
                containers         = mountedContainers,
                onListDirs         = viewModel::listDirectoriesAt,
                onConfirm          = { destContainerId, path, name ->
                    viewModel.copyToDestination(destContainerId, path, name)
                    showCopySheet = false
                },
                confirmLabel       = stringResource(R.string.files_copy_here)
            )
        }
    }
}

// ── Top App Bar ───────────────────────────────────────────────────────────────

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun FileManagerTopBar(
    isSearchActive: Boolean,
    searchQuery: String,
    viewMode: ViewMode,
    isAtRoot: Boolean,
    isReadOnly: Boolean,
    onBack: () -> Unit,
    onSearchToggle: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    onViewModeToggle: () -> Unit,
    onMoreClick: () -> Unit,
    moreMenuExpanded: Boolean,
    onMoreDismiss: () -> Unit,
    onSort: () -> Unit,
    onToggleHidden: () -> Unit,
    showHidden: Boolean,
) {
    val isAmoled  = LocalAmoledMode.current
    val hazeState = LocalHazeState.current

    TopAppBar(
        modifier     = if (isAmoled) Modifier.hazeOrSolid(hazeState, ArcanumHazeStyle.topBar, Color.Black) else Modifier,
        colors       = if (isAmoled) TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                       else TopAppBarDefaults.topAppBarColors(),
        navigationIcon = {
            BackButton(onClick = onBack)
        },
        title = {
            if (isSearchActive) {
                TopBarSearchField(
                    query         = searchQuery,
                    onQueryChange = onSearchChange,
                    placeholder   = stringResource(R.string.files_search_placeholder),
                    modifier      = Modifier.fillMaxWidth(),
                    imeAction     = ImeAction.Search
                )
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.files_title))
                    if (isReadOnly) {
                        Surface(shape = Corners.pill, color = MaterialTheme.colorScheme.primary) {
                            Text(
                                text     = stringResource(R.string.vault_mount_read_only),
                                style    = MaterialTheme.typography.labelSmall,
                                color    = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        },
        actions = {
            if (isSearchActive) {
                IconButton(onClick = onSearchClose) {
                    Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.files_search_close))
                }
            } else {
                IconButton(onClick = onSearchToggle) {
                    Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.files_search_open))
                }
                Box {
                    IconButton(onClick = onMoreClick) {
                        Icon(Icons.Outlined.MoreVert, contentDescription = stringResource(R.string.files_cd_more))
                    }
                    DropdownMenu(expanded = moreMenuExpanded, onDismissRequest = onMoreDismiss) {
                        DropdownMenuItem(
                            text = { Text(if (showHidden) stringResource(R.string.files_hide_hidden) else stringResource(R.string.files_show_hidden)) },
                            leadingIcon = { Icon(Icons.Outlined.FileOpen, null) },
                            onClick = onToggleHidden
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.files_sort_by)) },
                            leadingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, null) },
                            onClick = onSort
                        )
                        DropdownMenuItem(
                            text = { Text(if (viewMode == ViewMode.LIST) stringResource(R.string.files_grid_view) else stringResource(R.string.files_list_view)) },
                            leadingIcon = {
                                Icon(
                                    if (viewMode == ViewMode.LIST) Icons.Outlined.GridView
                                    else Icons.AutoMirrored.Outlined.ViewList,
                                    null
                                )
                            },
                            onClick = { onViewModeToggle(); onMoreDismiss() }
                        )
                    }
                }
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
private fun SelectionTopBar(
    selectedCount: Int,
    singleSelected: NativeFileInfo?,
    isReadOnly: Boolean,
    onCancel: () -> Unit,
    onSelectAll: () -> Unit,
    onRename: (NativeFileInfo) -> Unit,
    onProperties: (NativeFileInfo) -> Unit,
    onOpenWith: (NativeFileInfo) -> Unit,
    canLink: Boolean,
    onCreateLink: () -> Unit
) {
    val isAmoled  = LocalAmoledMode.current
    val hazeState = LocalHazeState.current
    var showMenu by remember { mutableStateOf(false) }

    TopAppBar(
        modifier       = if (isAmoled) Modifier.hazeOrSolid(hazeState, ArcanumHazeStyle.topBar, Color.Black) else Modifier,
        colors         = if (isAmoled) TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                         else TopAppBarDefaults.topAppBarColors(),
        navigationIcon = {
            IconButton(onClick = onCancel) {
                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.files_cd_cancel_selection))
            }
        },
        title = { Text(stringResource(R.string.files_selection_count, selectedCount)) },
        actions = {
            IconButton(onClick = onSelectAll) {
                Icon(Icons.Outlined.SelectAll, contentDescription = stringResource(R.string.files_cd_select_all))
            }
            /* Beside Select all rather than in the overflow, because that menu
             * only exists while exactly one item is picked, and linking means the
             * same thing for one item and for forty (#128). Absent, not disabled,
             * when the vault cannot hold links or nothing picked can have one. */
            if (canLink && !isReadOnly) {
                IconButton(onClick = onCreateLink) {
                    Icon(Icons.Outlined.Link,
                         contentDescription = stringResource(R.string.files_action_create_link))
                }
            }
            // Single-item actions live here rather than in the bottom bar: that
            // row is SpaceEvenly with a label under each icon, and six entries
            // overflow a narrow screen. This is also the only route to Rename
            // and Properties in the grid layout, whose tiles have no menu of
            // their own - no grid in the app does.
            if (singleSelected != null) {
                Box {
                    IconButton(onClick = { showMenu = true }) {
                        Icon(Icons.Outlined.MoreVert,
                             contentDescription = stringResource(R.string.files_cd_more_actions))
                    }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(
                            text        = { Text(stringResource(R.string.files_action_rename)) },
                            leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                            onClick     = { showMenu = false; onRename(singleSelected) },
                            enabled     = !isReadOnly
                        )
                        if (!singleSelected.isDirectory) {
                            DropdownMenuItem(
                                text        = { Text(stringResource(R.string.files_action_open_with)) },
                                leadingIcon = { Icon(Icons.Outlined.FileOpen, null) },
                                onClick     = { showMenu = false; onOpenWith(singleSelected) }
                            )
                        }
                        DropdownMenuItem(
                            text        = { Text(stringResource(R.string.files_action_properties)) },
                            leadingIcon = { Icon(Icons.Outlined.Info, null) },
                            onClick     = { showMenu = false; onProperties(singleSelected) }
                        )
                    }
                }
            }
        }
    )
}

// ── Breadcrumb Row ────────────────────────────────────────────────────────────

@Composable
private fun BreadcrumbRow(
    pathSegments: List<String>,
    onSegmentClick: (Int) -> Unit
) {
    val scrollState = rememberScrollState()
    LaunchedEffect(pathSegments) { scrollState.animateScrollTo(scrollState.maxValue) }
    val isAmoled  = LocalAmoledMode.current
    val hazeState = LocalHazeState.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isAmoled) Modifier.hazeOrSolid(hazeState, ArcanumHazeStyle.topBar, Color.Black)
                // Off AMOLED there is no glass to sit on, and with nothing of its own the
                // path had the file list scrolling visibly through it. Takes the top bar's
                // own colour rather than choosing one, so the header stays one surface.
                else Modifier.background(TopAppBarDefaults.topAppBarColors().containerColor)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(scrollState)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            pathSegments.forEachIndexed { index, segment ->
                val isLast = index == pathSegments.lastIndex
                if (index == 0) {
                    Icon(
                        imageVector        = Icons.Outlined.Home,
                        contentDescription = stringResource(R.string.files_cd_root),
                        modifier           = Modifier
                            .size(18.dp)
                            .then(if (!isLast) Modifier.clickable { onSegmentClick(0) } else Modifier),
                        tint               = if (isLast) MaterialTheme.colorScheme.primary
                                             else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text       = segment,
                        style      = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                        color      = if (isLast) MaterialTheme.colorScheme.primary
                                     else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier   = if (!isLast) Modifier.clickable { onSegmentClick(index) } else Modifier
                    )
                }
                if (!isLast) {
                    Icon(
                        Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp).padding(horizontal = 2.dp),
                        tint     = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                    )
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    }
}

// ── File List ─────────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListContent(
    files: List<NativeFileInfo>,
    currentPath: String,
    selectedItems: Set<String>,
    isSelectionMode: Boolean,
    isReadOnly: Boolean,
    searchQuery: String,
    thumbnails: Map<String, android.graphics.Bitmap>,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp,
    onThumbnailRequest: (NativeFileInfo) -> Unit,
    onFileClick: (NativeFileInfo) -> Unit,
    onFileLongClick: (NativeFileInfo) -> Unit,
    onRename: (NativeFileInfo) -> Unit,
    onProperties: (NativeFileInfo) -> Unit,
    onOpenWith: (NativeFileInfo) -> Unit,
    onEditAsText: ((NativeFileInfo) -> Unit)?,
    canLink: Boolean,
    onCreateLink: (NativeFileInfo) -> Unit,
    formatSize: (Long) -> String
) {
    LazyColumn(
        contentPadding = PaddingValues(top = topPadding, bottom = bottomPadding),
        modifier = Modifier.fillMaxSize()
    ) {
        items(files, key = { it.path }) { file ->
            FileListItem(
                file               = file,
                location           = searchLocation(file.path, currentPath),
                isSelected         = file.path in selectedItems,
                isSelectionMode    = isSelectionMode,
                isReadOnly         = isReadOnly,
                searchQuery        = searchQuery,
                thumbnail          = thumbnails[file.path],
                onThumbnailRequest = { onThumbnailRequest(file) },
                onFileClick        = { onFileClick(file) },
                onFileLongClick    = { onFileLongClick(file) },
                onRename           = { onRename(file) },
                onProperties       = { onProperties(file) },
                onOpenWith         = { onOpenWith(file) },
                onEditAsText       = onEditAsText?.let { edit -> { edit(file) } },
                canLink            = canLink,
                onCreateLink       = { onCreateLink(file) },
                formatSize         = formatSize,
                modifier           = listItemMotion()
            )
        }
    }
}

/**
 * Where a search result sits, relative to the folder the search started in - "Trips/2024" -
 * or null when it is in that folder itself and the row needs no more than its name.
 */
private fun searchLocation(path: String, currentPath: String): String? {
    val parent = path.substringBeforeLast('/', "").ifEmpty { "/" }
    if (parent == currentPath) return null
    val prefix = if (currentPath == "/") "/" else "$currentPath/"
    return parent.removePrefix(prefix)
}

/**
 * The marker drawn over a thumbnail to say what kind of file it belongs to: a play
 * triangle for video, a note for a track's cover art. Images get nothing - the picture
 * already is the file.
 *
 * Shared by the list and grid layouts so the two cannot end up marking different things;
 * they previously each carried their own copy of the video check.
 */
@Composable
private fun BoxScope.MediaBadge(fileName: String, size: Dp) {
    val badge = when {
        MediaExtensions.isVideo(fileName) -> Icons.Filled.PlayArrow
        MediaExtensions.isAudio(fileName) -> Icons.Filled.MusicNote
        else                              -> null
    } ?: return

    Icon(
        imageVector        = badge,
        contentDescription = null,
        tint               = Color.White,
        // Cover art is often bright, and a bare white glyph disappears into it. The video
        // badge sits on a frame that is usually darker, but one shadow for both keeps the
        // two markers looking like a set.
        modifier = Modifier
            .align(Alignment.Center)
            .size(size)
            .shadow(elevation = 6.dp, shape = CircleShape, clip = false)
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListItem(
    file: NativeFileInfo,
    location: String? = null,
    isSelected: Boolean,
    isSelectionMode: Boolean,
    isReadOnly: Boolean,
    searchQuery: String,
    thumbnail: android.graphics.Bitmap? = null,
    onThumbnailRequest: () -> Unit = {},
    onFileClick: () -> Unit,
    onFileLongClick: () -> Unit,
    onRename: () -> Unit,
    onProperties: () -> Unit,
    onOpenWith: () -> Unit,
    onEditAsText: (() -> Unit)?,
    canLink: Boolean,
    onCreateLink: () -> Unit,
    formatSize: (Long) -> String,
    modifier: Modifier = Modifier
) {
    val isHidden = file.name.startsWith(".")
    val (icon, iconColor) = fileTypeIconAndColor(file)
    LaunchedEffect(file.path) { if (thumbnail == null && !file.isDirectory) onThumbnailRequest() }
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                      else Color.Transparent,
        label = "item_bg"
    )
    var showItemMenu by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .alpha(if (isHidden) 0.6f else 1f)
            .background(bgColor)
            .combinedClickable(
                onClick     = onFileClick,
                onLongClick = onFileLongClick
            )
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // The picture stays while selecting - a thumbnail is how a photo is told from the
        // next one - and a mark in its corner says whether it is picked. Selecting used to
        // swap the thumbnail for a plain icon (#206).
        Box(Modifier.size(42.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(Corners.Tile))
                    .background(iconColor.copy(alpha = 0.12f))
            ) {
                if (thumbnail != null) {
                    Box(Modifier.fillMaxSize()) {
                        Box(
                            Modifier.fillMaxSize().paint(
                                painter      = BitmapPainter(thumbnail.asImageBitmap()),
                                contentScale = ContentScale.Crop
                            )
                        )
                        // Cover art and a photo are both just a picture at this size, so
                        // the badge is what says which one you are looking at - same job
                        // the play triangle does for video.
                        MediaBadge(file.name, size = 20.dp)
                    }
                } else {
                    Icon(icon, null, tint = iconColor, modifier = Modifier.size(22.dp))
                }
            }
            SelectionMark(
                inSelection = isSelectionMode,
                selected    = isSelected,
                modifier    = Modifier.align(Alignment.BottomEnd).offset(x = 4.dp, y = 4.dp)
            )
        }

        Spacer(Modifier.width(12.dp))

        Column(Modifier.weight(1f)) {
            Text(
                text      = file.name,
                style     = MaterialTheme.typography.bodyLarge,
                maxLines  = 1,
                overflow  = TextOverflow.Ellipsis
            )
            // A search result from a subfolder says where it is, or two files with one
            // name in two folders would be two identical rows (#151).
            if (location != null) {
                Text(
                    text     = stringResource(R.string.files_search_found_in, location),
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.StartEllipsis
                )
            }
            Spacer(Modifier.height(2.dp))
            Text(
                text  = when {
                    file.isDirectory  -> stringResource(R.string.files_type_folder)
                    file.linkBroken   -> stringResource(R.string.files_type_link_broken)
                    file.isSpecial    -> stringResource(R.string.files_type_special)
                    /* A link says where it goes rather than how big it is: the size
                     * shown is the target's, and two rows with the same size are
                     * easier to tell apart by their destination. */
                    file.isSymlink    -> stringResource(R.string.files_link_points_to,
                                                        file.linkTarget ?: "")
                    else -> "${formatSize(file.size)} · ${formatDate(file.lastModified)}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (!isSelectionMode) {
            // Folders get the same menu as files. They used to show only a
            // chevron, which left no way to rename one — the gap that led the
            // reporter of #113 to try Move-as-rename and lose the folder. The
            // row itself still opens the folder on tap.
            Box {
                IconButton(onClick = { showItemMenu = true }, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Outlined.MoreVert, null, modifier = Modifier.size(18.dp),
                         tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                DropdownMenu(expanded = showItemMenu, onDismissRequest = { showItemMenu = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_action_rename)) },
                        leadingIcon = { Icon(Icons.Outlined.Edit, null) },
                        onClick = { onRename(); showItemMenu = false },
                        enabled = !isReadOnly
                    )
                    // Folders have nothing to hand to another app
                    if (!file.isDirectory) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.files_action_open_with)) },
                            leadingIcon = { Icon(Icons.Outlined.FileOpen, null) },
                            onClick = { onOpenWith(); showItemMenu = false }
                        )
                    }
                    /* Only where a tap would not already do it: the editor opens the
                     * extensions people expect to be text, and this is the way in for the
                     * ones it will not guess at - a file with no extension, a .bak, a
                     * config named after the program that wrote it. Opening something that
                     * is not text is not a risk: the editor reads it, sees bytes no text
                     * has, and says so instead of showing rubbish. */
                    if (onEditAsText != null && !file.isDirectory && !file.isSpecial &&
                        !file.linkBroken && !TextExtensions.isText(file.name)) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.files_action_edit_as_text)) },
                            leadingIcon = { Icon(Icons.Outlined.EditNote, null) },
                            onClick = { onEditAsText(); showItemMenu = false }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.files_action_properties)) },
                        leadingIcon = { Icon(Icons.Outlined.Info, null) },
                        onClick = { onProperties(); showItemMenu = false }
                    )
                    /* Only where the filesystem can hold a second name for one
                     * file, which is ext4 alone. On FAT and exFAT the entry is
                     * absent rather than greyed out: there is nothing to explain,
                     * they simply have no such thing (#128).
                     *
                     * Never on a link. A second name for a link is a name for the
                     * thing it points at, which is not what the row says it would
                     * do - and a link to a link is a chain nobody asked for. */
                    if (canLink && !file.isSymlink && !file.isSpecial) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.files_action_create_link)) },
                            leadingIcon = { Icon(Icons.Outlined.Link, null) },
                            onClick = { onCreateLink(); showItemMenu = false },
                            enabled = !isReadOnly
                        )
                    }
                }
            }
        }
    }

    HorizontalDivider(
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
        modifier = Modifier.padding(start = 70.dp)
    )
}

// ── File Grid ─────────────────────────────────────────────────────────────────

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileGridContent(
    files: List<NativeFileInfo>,
    selectedItems: Set<String>,
    isSelectionMode: Boolean,
    thumbnails: Map<String, android.graphics.Bitmap>,
    topPadding: Dp = 0.dp,
    bottomPadding: Dp,
    onThumbnailRequest: (NativeFileInfo) -> Unit,
    onFileClick: (NativeFileInfo) -> Unit,
    onFileLongClick: (NativeFileInfo) -> Unit
) {
    val folders = files.filter { it.isDirectory }
    val nonFolders = files.filter { !it.isDirectory }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(start = 8.dp, top = topPadding + 8.dp, end = 8.dp, bottom = bottomPadding),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Folders span 2 columns (using 1 column here since we can't span in LazyVerticalGrid without custom)
        items(folders + nonFolders, key = { it.path }) { file ->
            val isSelected = file.path in selectedItems
            val (icon, iconColor) = fileTypeIconAndColor(file)
            val thumbnail = thumbnails[file.path]
            LaunchedEffect(file.path) { if (thumbnail == null && !file.isDirectory) onThumbnailRequest(file) }
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                              else MaterialTheme.colorScheme.surfaceVariant,
                label = "grid_bg"
            )
            Box(
                modifier = gridItemMotion()
                    .alpha(if (file.name.startsWith(".")) 0.6f else 1f)
                    .clip(RoundedCornerShape(Corners.Tile))
                    .background(bgColor)
                    .combinedClickable(
                        onClick     = { onFileClick(file) },
                        onLongClick = { onFileLongClick(file) }
                    )
                    .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(contentAlignment = Alignment.TopEnd) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(Corners.Tile))
                                .background(iconColor.copy(alpha = 0.15f))
                        ) {
                            if (thumbnail != null) {
                                Box(Modifier.fillMaxSize()) {
                                    Box(
                                        Modifier.fillMaxSize().paint(
                                            painter      = BitmapPainter(thumbnail.asImageBitmap()),
                                            contentScale = ContentScale.Crop
                                        )
                                    )
                                    MediaBadge(file.name, size = 22.dp)
                                }
                            } else {
                                Icon(icon, null, tint = iconColor, modifier = Modifier.size(28.dp))
                            }
                        }
                        SelectionMark(
                            inSelection = isSelectionMode,
                            selected    = isSelected,
                            modifier    = Modifier.offset(x = 4.dp, y = (-4).dp)
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text      = file.name,
                        style     = MaterialTheme.typography.labelSmall,
                        maxLines  = 2,
                        overflow  = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }
    }
}

/**
 * Picked or not, on the corner of a file's picture while files are being selected: a ring
 * when not, filled with a check when it is. One mark for the list and the grid, so the two
 * views say the same thing the same way.
 */
@Composable
private fun SelectionMark(inSelection: Boolean, selected: Boolean, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible  = inSelection,
        enter    = fadeIn(Motion.quick()) + scaleIn(Motion.quick()),
        exit     = fadeOut(Motion.quick()) + scaleOut(Motion.quick()),
        modifier = modifier
    ) {
        val fill by animateColorAsState(
            targetValue   = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            animationSpec = Motion.quick(),
            label         = "selection_mark"
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(20.dp)
                .clip(CircleShape)
                .background(fill)
                .border(
                    width = if (selected) 2.dp else 1.5.dp,
                    color = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.outline,
                    shape = CircleShape
                )
        ) {
            if (selected) {
                Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(13.dp))
            }
        }
    }
}

// ── Selection Bottom Bar ──────────────────────────────────────────────────────

@Composable
private fun SelectionBottomBar(
    isReadOnly: Boolean,
    onCopy: () -> Unit,
    onMove: () -> Unit,
    onExport: () -> Unit,
    onDelete: () -> Unit
) {
    // The bar's colour runs under the navigation bar to the edge; its buttons stay above it.
    // They sat under the three navigation buttons before, out of reach (#209).
    Surface(
        tonalElevation = 3.dp,
        shadowElevation = 8.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            SelectionAction(stringResource(R.string.files_action_copy),   Icons.Outlined.ContentCopy,                onCopy)
            SelectionAction(stringResource(R.string.files_action_move),   Icons.AutoMirrored.Outlined.DriveFileMove, onMove,   enabled = !isReadOnly)
            SelectionAction(stringResource(R.string.files_action_export), Icons.Outlined.FileUpload,                 onExport)
            SelectionAction(stringResource(R.string.files_action_delete), Icons.Outlined.Delete,                     onDelete,
                            tint = MaterialTheme.colorScheme.error, enabled = !isReadOnly)
        }
    }
}

@Composable
private fun SelectionAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    enabled: Boolean = true
) {
    val effectiveTint = if (enabled) tint else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .then(if (enabled) Modifier.clickable(onClick = onClick) else Modifier)
            .alpha(if (enabled) 1f else 0.38f)
            .padding(12.dp)
    ) {
        Icon(icon, null, tint = effectiveTint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = effectiveTint)
    }
}

// ── FAB Menu ──────────────────────────────────────────────────────────────────

@Composable
private fun FabMenuItem(label: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(bottom = 4.dp)
    ) {
        Card(
            onClick = onClick,
            shape = RoundedCornerShape(Corners.Small),
            elevation = CardDefaults.cardElevation(4.dp)
        ) {
            Text(label, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                 style = MaterialTheme.typography.labelMedium)
        }
        Spacer(Modifier.width(8.dp))
        Surface(
            shape = CircleShape,
            tonalElevation = 4.dp,
            shadowElevation = 4.dp,
            color = MaterialTheme.colorScheme.secondaryContainer,
            modifier = Modifier.size(40.dp).clickable(onClick = onClick)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(icon, null, modifier = Modifier.size(20.dp))
            }
        }
    }
}

// ── Dialogs & Sheets ──────────────────────────────────────────────────────────

@Composable
private fun RenameDialog(
    currentName: String,
    isDirectory: Boolean,
    onDismiss: () -> Unit,
    onRename: (String) -> Unit
) {
    // Only files have an extension to hide. A folder called "photos.2026" would
    // otherwise be presented as "photos", and the part after the dot would look
    // like it had been dropped.
    val initial = if (isDirectory) currentName
                  else currentName.substringBeforeLast(".", currentName)
    var newName by rememberSaveable { mutableStateOf(initial) }
    AppDialog(
        onDismissRequest = onDismiss,
        title            = { Text(stringResource(R.string.files_rename_title)) },
        text = {
            OutlinedTextField(
                value         = newName,
                onValueChange = { newName = it },
                label         = { Text(stringResource(R.string.files_rename_label)) },
                singleLine    = true,
                modifier      = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick  = { if (newName.isNotBlank()) onRename(newName.trim()) },
                enabled  = newName.isNotBlank()
            ) { Text(stringResource(R.string.files_rename_title)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.common_cancel)) } }
    )
}

@Composable
private fun FilePropertiesContent(file: NativeFileInfo, formatSize: (Long) -> String) {
    val context = LocalContext.current
    val (icon, iconColor) = fileTypeIconAndColor(file)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
            .padding(bottom = 32.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(bottom = 16.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(Corners.Tile))
                    .background(iconColor.copy(alpha = 0.12f))
            ) {
                Icon(icon, null, tint = iconColor, modifier = Modifier.size(26.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(file.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                 maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
        HorizontalDivider()
        PropertiesRow(stringResource(R.string.files_props_name),     file.name)
        PropertiesRow(
            stringResource(R.string.files_props_type),
            when {
                file.isDirectory -> stringResource(R.string.files_props_type_folder)
                file.isSymlink   -> stringResource(R.string.files_props_type_link)
                file.isSpecial   -> stringResource(R.string.files_type_special)
                else             -> fileTypeCategory(context, file.name)
            }
        )
        /* Where a link goes belongs next to what it is, and above its size - the
         * size is the target's, which only makes sense once the target is named. */
        file.linkTarget?.let {
            PropertiesRow(stringResource(R.string.files_props_target), it)
        }
        /* A file under more than one name. Shown only when there is more than one,
         * because otherwise it is the answer for every file in the vault and says
         * nothing - and shown at all because a second name is the file itself, so
         * there is no other way to tell one from the copy it was made instead of
         * (#128). */
        if (file.nameCount > 1) {
            PropertiesRow(
                stringResource(R.string.files_props_places),
                pluralStringResource(R.plurals.files_props_places_count,
                                     file.nameCount, file.nameCount)
            )
        }
        PropertiesRow(stringResource(R.string.files_props_size),
                      if (file.isDirectory || file.linkBroken || file.isSpecial) "—"
                      else formatSize(file.size))
        PropertiesRow(stringResource(R.string.files_props_location), file.path.substringBeforeLast("/").ifEmpty { "/" })
        PropertiesRow(stringResource(R.string.files_props_modified), formatDate(file.lastModified))
    }
}

@Composable
private fun PropertiesRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium,
             color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(0.4f))
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium,
             modifier = Modifier.weight(0.6f), textAlign = TextAlign.End,
             maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
}

@Composable
private fun SortSheetContent(
    sortBy: SortBy,
    ascending: Boolean,
    foldersFirst: Boolean,
    onSortBy: (SortBy) -> Unit,
    onToggleDir: () -> Unit,
    onToggleFoldersFirst: () -> Unit
) {
    // Laid out like zip.arcanum.core.components.PickerSheet, which is what every other
    // picker in the app looks like: title at 16/8, rows at 16/4, no dividers.
    Column(
        modifier = Modifier
            .padding(bottom = 32.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text     = stringResource(R.string.files_sort_title),
            style    = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        val sortOptions = listOf(
            SortBy.NAME to stringResource(R.string.files_sort_name),
            SortBy.DATE to stringResource(R.string.files_sort_date),
            SortBy.SIZE to stringResource(R.string.files_sort_size),
            SortBy.TYPE to stringResource(R.string.files_sort_type)
        )
        sortOptions.forEach { (option, label) ->
            Row(
                modifier          = Modifier
                    .fillMaxWidth()
                    .clickable { onSortBy(option) }
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(selected = sortBy == option, onClick = { onSortBy(option) })
                Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                if (sortBy == option) {
                    IconButton(onClick = onToggleDir) {
                        Icon(
                            if (ascending) Icons.Outlined.KeyboardArrowUp
                            else Icons.Outlined.KeyboardArrowDown,
                            contentDescription = if (ascending)
                                stringResource(R.string.files_sort_cd_ascending)
                            else
                                stringResource(R.string.files_sort_cd_descending)
                        )
                    }
                }
            }
        }
        // A switch, not a sort option: it reorders whatever the sort produced. It gets a
        // little more space above it instead of a heading, which would only repeat its label.
        Row(
            modifier          = Modifier
                .fillMaxWidth()
                .clickable { onToggleFoldersFirst() }
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                stringResource(R.string.files_sort_folders_first),
                style    = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = foldersFirst, onCheckedChange = { onToggleFoldersFirst() })
        }
    }
}

/** The same green the current vault is marked with in this sheet. */
private val HERE_GREEN = Color(0xFF16A34A)

@Composable
internal fun DestinationPickerSheetContent(
    title: String,
    confirmLabel: String,
    currentContainerId: String,
    /** Full paths of what is being copied, moved or linked - marked where they appear. */
    selectedPaths: Set<String>,
    containers: List<Container>,
    onListDirs: (containerId: String, path: String, onResult: (List<NativeFileInfo>) -> Unit) -> Unit,
    onConfirm: (destinationContainerId: String, destinationPath: String, destinationName: String) -> Unit
) {
    val sortedContainers = remember(containers, currentContainerId) {
        val current = containers.filter { it.id == currentContainerId }
        val others  = containers.filter { it.id != currentContainerId }
        current + others
    }
    /* One vault mounted means there is nothing to choose between, so the sheet opens
       inside it rather than on a list of one. */
    var selectedContainer by remember {
        mutableStateOf<Container?>(sortedContainers.singleOrNull())
    }
    var browsePath        by remember { mutableStateOf("/") }
    var browseDirs        by remember { mutableStateOf<List<NativeFileInfo>>(emptyList()) }
    var isLoadingDirs     by remember { mutableStateOf(false) }
    var filter            by remember { mutableStateOf("") }
    var searchOpen        by remember { mutableStateOf(false) }
    val searchFocus       = remember { FocusRequester() }

    /*
     * The list has to be BOUNDED, and this is the whole reason the sheet was unusable in a
     * folder with many subfolders: AppSheet lays its content out in a plain Column and adds
     * no scrolling of its own, so the rows simply ran past the bottom of the screen - and
     * the confirm button, which sits under them, went with them. Nothing could be moved
     * into such a folder at all (#179).
     *
     * A fraction of the screen rather than weight(): the sheet's content is measured with
     * unbounded height, so weight has nothing to divide. What is left over is for the
     * header, the filter field and the button, which must stay reachable with the keyboard
     * up as well.
     */
    val listMaxHeight = (LocalConfiguration.current.screenHeightDp * 0.45f).dp

    fun loadDirs(container: Container, path: String) {
        isLoadingDirs = true
        onListDirs(container.id, path) { dirs ->
            browseDirs = dirs
            isLoadingDirs = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .padding(bottom = 32.dp)
    ) {
        val container = selectedContainer
        if (container == null) {
            // ── Container picker ──────────────────────────────────────────
            Text(
                title,
                style      = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                modifier   = Modifier.padding(vertical = 8.dp)
            )
            HorizontalDivider()
            if (sortedContainers.isEmpty()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.files_no_mounted_vaults), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                LazyColumn(modifier = Modifier.heightIn(max = listMaxHeight)) {
                items(sortedContainers, key = { it.id }) { c ->
                    val isCurrent   = c.id == currentContainerId
                    val displayName = if (isCurrent) stringResource(R.string.files_this_vault) else c.name
                    val iconTint    = if (isCurrent) HERE_GREEN else Color(0xFFF59E0B)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedContainer = c
                                browsePath = "/"
                                loadDirs(c, "/")
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        /* Where the vault's file lives, not a generic folder: with two
                           or three of them listed, the storage is what tells them apart
                           at a glance. Same rule as the vault's own screen. */
                        Icon(
                            zip.arcanum.arcanum.containers.ui.vaultStorageIcon(
                                path = c.path, safUri = c.safUri, usbSaltHash = c.usbSaltHash
                            ), null,
                            tint     = iconTint,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(displayName, style = MaterialTheme.typography.bodyLarge,
                             modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.ChevronRight, null,
                             tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }
                }
            }
        } else {
            // ── Directory browser ─────────────────────────────────────────
            /* Entering the browser is what loads a folder; when the sheet opens straight
               inside the only mounted vault, nothing has tapped anything, so the root has
               to be asked for here. */
            LaunchedEffect(container) { loadDirs(container, browsePath) }

            /*
             * The vault's name with a magnifier beside it, and the magnifier opens into the
             * field rather than sitting above the list as a permanent row: the sheet is short,
             * and a field that is only there when it is wanted leaves that space to the folders.
             * The field collapses again on the cross, and on entering a folder - having found
             * what you were looking for, the query has done its work.
             */
            AnimatedContent(
                targetState    = searchOpen,
                transitionSpec = {
                    /* The two directions are not mirror images: the field opens out from
                     * the left edge and folds back into it, while the name only fades.
                     * Making the name expand as well would read as two things moving at once. */
                    if (targetState) {
                        (fadeIn(Motion.quick()) + expandHorizontally(expandFrom = Alignment.Start)) togetherWith
                            fadeOut(Motion.quick())
                    } else {
                        fadeIn(Motion.quick()) togetherWith
                            (fadeOut(Motion.quick()) + shrinkHorizontally(shrinkTowards = Alignment.Start))
                    }
                },
                label = "dest_search"
            ) { open ->
                if (open) {
                    OutlinedTextField(
                        value         = filter,
                        onValueChange = { filter = it },
                        singleLine    = true,
                        leadingIcon   = { Icon(Icons.Outlined.Search, null, modifier = Modifier.size(20.dp)) },
                        trailingIcon  = {
                            IconButton(onClick = { filter = ""; searchOpen = false }) {
                                Icon(Icons.Outlined.Close,
                                     contentDescription = stringResource(R.string.files_search_close))
                            }
                        },
                        placeholder   = { Text(stringResource(R.string.files_dest_filter_placeholder)) },
                        shape         = Corners.pill,
                        modifier      = Modifier.fillMaxWidth().focusRequester(searchFocus)
                    )
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (sortedContainers.size > 1) {
                            IconButton(onClick = { selectedContainer = null; filter = "" }) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack,
                                     contentDescription = stringResource(R.string.files_cd_back_to_vaults))
                            }
                        }
                        Text(
                            container.name,
                            style      = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier   = Modifier.weight(1f)
                        )
                        IconButton(onClick = { searchOpen = true }) {
                            Icon(Icons.Outlined.Search,
                                 contentDescription = stringResource(R.string.files_dest_filter_placeholder))
                        }
                    }
                }
            }
            /* Opening it without the keyboard would mean a second tap to type. */
            LaunchedEffect(searchOpen) {
                if (searchOpen) runCatching { searchFocus.requestFocus() }
            }
            if (browsePath != "/") {
                Text(
                    "↳ $browsePath",
                    style    = MaterialTheme.typography.bodySmall,
                    color    = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 8.dp, bottom = 4.dp)
                )
            }
            HorizontalDivider()

            /* Filters the folders of THIS level by name, which is what the file manager's
             * own search does to a listing (#179). It is not a search of the vault: nothing
             * here walks the tree. Both the query and the open field are dropped on every
             * move between folders - carrying the query along would open the next folder
             * already looking empty, and the field has served its purpose by then. */
            LaunchedEffect(browsePath) { filter = ""; searchOpen = false }

            val shownDirs = remember(browseDirs, filter) {
                if (filter.isBlank()) browseDirs
                else browseDirs.filter { it.name.contains(filter, ignoreCase = true) }
            }

            if (isLoadingDirs) {
                Box(
                    Modifier.fillMaxWidth().padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    LoadingSpinner()
                }
            }

            LazyColumn(modifier = Modifier.heightIn(max = listMaxHeight)) {
                /* The way up is not a folder and is never filtered away: it is how you leave
                 * a folder whose children do not match. */
                if (browsePath != "/") item("..") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                val parent = browsePath.substringBeforeLast("/").ifEmpty { "/" }
                                browsePath = parent
                                loadDirs(container, parent)
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack, null,
                            modifier = Modifier.size(20.dp),
                            tint     = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(Modifier.width(12.dp))
                        Text("..", style = MaterialTheme.typography.bodyLarge,
                             color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }

                items(shownDirs, key = { it.name }) { dir ->
                    val dirPath = if (browsePath == "/") "/${dir.name}" else "$browsePath/${dir.name}"
                    /* A folder that is itself being moved or copied, marked the way the
                       vault the user came from already is: green for "this one is yours".
                       Without it the sheet lists the folder being moved among the places to
                       move it to, and nothing says which row is which. */
                    val isHere  = container.id == currentContainerId && dirPath in selectedPaths
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                browsePath = dirPath
                                loadDirs(container, dirPath)
                            }
                            .padding(vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Outlined.Folder, null,
                            tint     = if (isHere) HERE_GREEN else Color(0xFFF59E0B),
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(dir.name, style = MaterialTheme.typography.bodyLarge,
                             color = if (isHere) HERE_GREEN else Color.Unspecified,
                             modifier = Modifier.weight(1f))
                        Icon(Icons.Outlined.ChevronRight, null,
                             tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color     = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )
                }

                /* Without this a filter that matches nothing looks like a folder with
                 * nothing in it, and the difference matters here. */
                if (shownDirs.isEmpty() && !isLoadingDirs && filter.isNotBlank()) item("empty") {
                    Text(
                        stringResource(R.string.files_dest_filter_empty),
                        style    = MaterialTheme.typography.bodyMedium,
                        color    = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            val destLabel = container.name + if (browsePath == "/") "" else browsePath
            /* Inside a folder that is itself being moved or copied, nothing can go here: a
               folder moved into itself vanished from FAT and exFAT vaults with all it held
               (#208), and one copied into itself nested without end. */
            val intoItself = container.id == currentContainerId &&
                selectedPaths.any { VaultPaths.isWithin(browsePath, it) }
            if (intoItself) {
                Text(
                    text      = stringResource(R.string.files_dest_into_itself),
                    style     = MaterialTheme.typography.bodyMedium,
                    color     = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                    modifier  = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                )
            }
            androidx.compose.material3.Button(
                onClick  = { onConfirm(container.id, browsePath, destLabel) },
                enabled  = !intoItself,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.AutoMirrored.Outlined.DriveFileMove, null,
                     modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("$confirmLabel — $destLabel", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

// ── Helper utilities ──────────────────────────────────────────────────────────

/**
 * The icon a row gets.
 *
 * A link takes its icon from what it points at, not from its own name, so a link
 * to a photo looks like a photo — following on open is the behaviour, and the icon
 * should not promise something else. What a link does NOT take from its target is
 * the ordinary look of a working file when it is broken: a dead one gets an icon
 * of its own, because there is nothing behind it to stand for (#163).
 */
private fun fileTypeIconAndColor(file: NativeFileInfo): Pair<ImageVector, Color> {
    if (file.linkBroken) return Icons.Outlined.LinkOff to Color(0xFFEF4444)
    if (file.isSpecial)  return Icons.Outlined.SettingsEthernet to Color(0xFF94A3B8)
    if (file.opensAsDirectory) return Icons.Outlined.Folder to Color(0xFFF59E0B)
    return fileTypeIconAndColor(file.name, false)
}

private fun fileTypeIconAndColor(name: String, isDirectory: Boolean): Pair<ImageVector, Color> {
    if (isDirectory) return Icons.Outlined.Folder to Color(0xFFF59E0B)
    return when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "heif" ->
            Icons.Outlined.Image to Color(0xFF3B82F6)
        "mp4", "mkv", "avi", "mov", "m4v", "webm", "3gp" ->
            Icons.Outlined.Videocam to Color(0xFFEF4444)
        "mp3", "m4a", "aac", "ogg", "flac", "wav", "opus" ->
            Icons.Outlined.AudioFile to Color(0xFF8B5CF6)
        "xls", "xlsx", "csv", "ods" ->
            Icons.Outlined.TableChart to Color(0xFF16A34A)
        "zip", "rar", "7z", "tar", "gz", "bz2" ->
            Icons.Outlined.Archive to Color(0xFF92400E)
        PDF_EXTENSION ->
            Icons.Outlined.PictureAsPdf to Color(0xFFDC2626)
        else -> Icons.Outlined.Description to Color(0xFF2563EB)
    }
}

private fun fileTypeCategory(context: Context, name: String): String =
    when (name.substringAfterLast('.', "").lowercase()) {
        "jpg", "jpeg", "png", "gif", "webp", "bmp" -> context.getString(R.string.files_type_image)
        "mp4", "mkv", "avi", "mov"                  -> context.getString(R.string.files_type_video)
        "mp3", "m4a", "aac", "flac", "wav"          -> context.getString(R.string.files_type_audio)
        "pdf"                                        -> context.getString(R.string.files_type_pdf)
        "doc", "docx"                                -> context.getString(R.string.files_type_word)
        "xls", "xlsx"                                -> context.getString(R.string.files_type_spreadsheet)
        "ppt", "pptx"                                -> context.getString(R.string.files_type_presentation)
        "txt", "md"                                  -> context.getString(R.string.files_type_text)
        "zip", "rar", "7z"                           -> context.getString(R.string.files_type_archive)
        "apk"                                        -> context.getString(R.string.files_type_apk)
        else                                         -> context.getString(R.string.files_type_file)
    }

private val DATE_FMT = SimpleDateFormat("MMM dd, yyyy", Locale.getDefault())
private fun formatDate(millis: Long): String =
    if (millis > 0) DATE_FMT.format(Date(millis)) else "—"

/**
 * The line above the list: what is being worked on now, where it is in the batch, and how
 * far along. Every operation drives it, not just an import (#158) - before this, paste,
 * move, delete and export showed a few words and a bar that ran on its own and meant
 * nothing.
 *
 * The counter takes the right-hand slot in the header and the percentage takes the one
 * beside the bar, so the two never compete for the same space: with one item there is no
 * count worth showing, and with several the count is the more useful of the two.
 */
@Composable
private fun OperationProgressRow(progress: FileManagerViewModel.OperationProgress) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text     = operationLine(progress),
            style    = MaterialTheme.typography.bodySmall,
            color    = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        if (progress.total > 1) {
            Spacer(Modifier.width(8.dp))
            Text(
                text  = stringResource(R.string.files_import_counter, progress.index, progress.total),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
    Spacer(Modifier.height(4.dp))
    Row(verticalAlignment = Alignment.CenterVertically) {
        /* With several items the batch is what the bar should show; with one, the file is
         * the batch. Either can be unknown, and then the bar runs without a position
         * rather than showing one that is made up. */
        val fraction = if (progress.total > 1) progress.totalFraction ?: progress.currentFraction
                       else progress.currentFraction ?: progress.totalFraction
        if (fraction == null) {
            LinearProgressIndicator(Modifier.weight(1f))
        } else {
            val animated by animateFloatAsState(
                targetValue   = fraction,
                animationSpec = Motion.linear(Motion.STANDARD),
                label         = "operationProgress"
            )
            LinearProgressIndicator(progress = { animated }, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(8.dp))
            Text(
                text      = stringResource(R.string.files_import_percent, (animated * 100).roundToInt()),
                style     = MaterialTheme.typography.bodySmall,
                color     = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                // Fixed width so the bar does not shrink as the number grows a digit.
                modifier  = Modifier.width(40.dp)
            )
        }
    }
}

/** "Importing holiday.jpg", or just "Importing" until the first name is known. */
@Composable
private fun operationLine(progress: FileManagerViewModel.OperationProgress): String {
    if (progress.preparing) return stringResource(R.string.files_op_preparing)
    val verb = stringResource(operationVerbRes(progress.kind))
    return if (progress.currentName.isEmpty()) verb
           else stringResource(R.string.files_operation_line, verb, progress.currentName)
}
