package zip.arcanum.core.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Row
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.runtime.LaunchedEffect
import zip.arcanum.arcanum.files.ui.DestinationPickerSheetContent
import zip.arcanum.core.components.AppDialog
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlin.math.abs
import kotlinx.coroutines.launch
import zip.arcanum.R
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.ui.graphics.Color
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import zip.arcanum.core.components.AppSheet
import zip.arcanum.core.components.hazeOrSolid
import zip.arcanum.core.theme.ArcanumHazeStyle
import zip.arcanum.arcanum.containers.ui.ContainerScreenViewModel
import zip.arcanum.arcanum.containers.ui.VaultStorageScreen
import zip.arcanum.arcanum.containers.ui.VaultStorageViewModel
import zip.arcanum.arcanum.files.ui.FileManagerScreen
import zip.arcanum.arcanum.files.ui.FileManagerViewModel
import zip.arcanum.core.components.TopBarSearchField
import zip.arcanum.arcanum.gallery.ui.GalleryScreen
import zip.arcanum.arcanum.gallery.ui.GalleryViewModel
import zip.arcanum.core.components.LocalHazeState
import zip.arcanum.core.database.entities.MediaFileType
import zip.arcanum.core.navigation_components.BottomNavItem
import zip.arcanum.core.navigation_components.FloatingBottomBar
import zip.arcanum.core.theme.LocalAmoledMode
import androidx.compose.material3.Surface
import zip.arcanum.core.components.BackButton
import zip.arcanum.core.theme.Corners
import zip.arcanum.core.theme.Motion

private val containerTabs = listOf(
    BottomNavItem.ContainerFiles,
    BottomNavItem.ContainerGallery,
    BottomNavItem.ContainerInfo
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContainerScreen(
    onBack: () -> Unit,
    onPhotoClick: (fileId: String) -> Unit = {},
    onVideoClick: (fileId: String) -> Unit = {},
    onAudioClick: (fileId: String) -> Unit = {},
    onAudioFileClick: (containerId: String, path: String, name: String, size: Long) -> Unit = { _, _, _, _ -> },
    onPdfFileClick: (containerId: String, path: String, name: String, size: Long) -> Unit = { _, _, _, _ -> },
    onTextFileClick: (containerId: String, path: String, name: String, size: Long) -> Unit = { _, _, _, _ -> },
    onTakePhoto: (containerId: String, dir: String) -> Unit = { _, _ -> },
    onMediaFileClick: (fileId: String) -> Unit = {},
    viewModel: ContainerScreenViewModel = hiltViewModel(),
    galleryViewModel: GalleryViewModel = hiltViewModel(),
    fileManagerViewModel: FileManagerViewModel = hiltViewModel(),
    storageViewModel: VaultStorageViewModel = hiltViewModel()
) {
    val container              by viewModel.container.collectAsState()
    val storageBreakdown       by storageViewModel.breakdown.collectAsState()
    val galleryState           by galleryViewModel.uiState.collectAsState()
    val gallerySelectedIds     by galleryViewModel.selectedIds.collectAsState()
    val galleryShowResync      by galleryViewModel.showResyncButton.collectAsState()
    val fileManagerState       by fileManagerViewModel.state.collectAsState()
    val isAmoled               = LocalAmoledMode.current
    val hazeState              = remember { HazeState() }
    var selectedTab          by rememberSaveable { mutableStateOf(BottomNavItem.ContainerFiles.route) }
    // Recompute the storage breakdown on every visit to the tab. Import and delete announce
    // themselves to the view model, but move and paste do not, and this covers whatever
    // changed the vault without needing a signal per operation.
    LaunchedEffect(selectedTab) {
        if (selectedTab == BottomNavItem.ContainerInfo.route) storageViewModel.refresh()
    }
    var defaultTabApplied      by rememberSaveable { mutableStateOf(false) }

    // Open on the user's preferred tab the first time this screen is shown. Guarded
    // so it never overrides a manual tab switch or a restored tab after process death.
    val defaultTabRoute by viewModel.defaultTabRoute.collectAsState()
    LaunchedEffect(defaultTabRoute) {
        if (!defaultTabApplied && defaultTabRoute != null) {
            selectedTab = defaultTabRoute!!
            defaultTabApplied = true
        }
    }

    val gallerySelectionMode = gallerySelectedIds.isNotEmpty()
    // Copy or Move from the gallery's own selection (#206): the file list's sheet and the
    // file list's operations, so both places pick a folder and carry files the same way.
    var galleryTransfer by remember { mutableStateOf<GalleryTransfer?>(null) }
    val mountedContainers by fileManagerViewModel.mountedContainers.collectAsState()

    val galleryScrollBehavior = TopAppBarDefaults.enterAlwaysScrollBehavior(rememberTopAppBarState())

    // Reset TopBar position when leaving Gallery so it's always visible on return
    LaunchedEffect(selectedTab) {
        if (selectedTab != BottomNavItem.ContainerGallery.route) {
            galleryScrollBehavior.state.heightOffset = 0f
            galleryScrollBehavior.state.contentOffset = 0f
        } else {
            // Entering the tab reshuffles, but only when the random order is the one chosen.
            // All four tabs stay composed here, so arriving at one is not a lifecycle event
            // the Gallery could notice on its own (#122).
            galleryViewModel.onGalleryShown()
        }
    }

    // Per-tab offset: 0f = center, 1f = off-screen right, -1f = off-screen left.
    // Initialized so the default tab (Gallery) is at 0 and others wait off to the right.
    val tabOffsets = remember {
        containerTabs.mapIndexed { i, tab ->
            Animatable(if (tab.route == selectedTab) 0f else 1f)
        }
    }
    val tabAnimScope = rememberCoroutineScope()

    val showBottomBar = !(selectedTab == BottomNavItem.ContainerFiles.route && fileManagerState.isSelectionMode) &&
                        !(selectedTab == BottomNavItem.ContainerGallery.route && gallerySelectionMode)
    val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    BackHandler { onBack() }

    CompositionLocalProvider(LocalHazeState provides hazeState) {
        Scaffold(
            modifier            = if (selectedTab == BottomNavItem.ContainerGallery.route)
                                      Modifier.nestedScroll(galleryScrollBehavior.nestedScrollConnection)
                                  else Modifier,
            contentWindowInsets = WindowInsets(0),
            topBar = {
                when (selectedTab) {
                    BottomNavItem.ContainerGallery.route -> GalleryTopBar(
                        isSearchActive   = galleryState.isSearchActive,
                        searchQuery      = galleryState.searchQuery,
                        selectionMode    = gallerySelectionMode,
                        selectedCount    = gallerySelectedIds.size,
                        isReadOnly       = galleryState.isReadOnly,
                        showResyncButton = galleryShowResync,
                        scrollBehavior   = galleryScrollBehavior,
                        onBack           = onBack,
                        onSearchToggle   = { galleryViewModel.setSearchActive(!galleryState.isSearchActive) },
                        onSearchChange   = { galleryViewModel.setSearchQuery(it) },
                        onSearchClose    = { galleryViewModel.setSearchActive(false) },
                        onRescan         = { galleryViewModel.scanContainer(viewModel.containerId) },
                        onClearSelection = { galleryViewModel.clearSelection() },
                        onDeleteSelected = { galleryViewModel.requestDeleteSelected() },
                        onCopySelected   = { galleryTransfer = GalleryTransfer.COPY },
                        onMoveSelected   = { galleryTransfer = GalleryTransfer.MOVE },
                        onOptionsClick   = { galleryViewModel.setOptionsSheet(true) },
                        foldersFiltered  = galleryState.folderFilter.isNotEmpty(),
                        onFoldersClick   = { galleryViewModel.setFolderSheet(true) }
                    )
                    BottomNavItem.ContainerFiles.route -> {} // FileManagerScreen owns its top bar
                    else -> TopAppBar(
                        title          = { Text(stringResource(R.string.nav_storage)) },
                        navigationIcon = { BackIconButton(onBack) },
                        modifier       = if (isAmoled) Modifier.hazeEffect(state = hazeState, style = ArcanumHazeStyle.topBar) else Modifier,
                        colors         = if (isAmoled) TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                                         else TopAppBarDefaults.topAppBarColors()
                    )
                }
            }
        ) { scaffoldPadding ->
            Box(
                Modifier
                    .fillMaxSize()
                    .padding(top = scaffoldPadding.calculateTopPadding())
            ) {
                // Tab contents — all kept alive via zIndex/alpha
                Box(
                    Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                ) {
                    containerTabs.forEachIndexed { index, tab ->
                        val active = selectedTab == tab.route
                        val offset = tabOffsets[index].value
                        Box(
                            Modifier
                                .fillMaxSize()
                                // During animation the outgoing tab needs a non-zero zIndex so
                                // it renders above its off-screen "parked" siblings.
                                .zIndex(if (active) 1f else if (abs(offset) < 1f) 0.5f else 0f)
                                .graphicsLayer {
                                    translationX = offset * size.width
                                    alpha = (1f - abs(offset)).coerceAtLeast(0f)
                                }
                        ) {
                            when (tab) {
                                BottomNavItem.ContainerGallery -> GalleryScreen(
                                    containerId      = viewModel.containerId,
                                    showTopBar       = false,
                                    bottomPadding    = 60.dp + navBarPadding,
                                    onMediaClick     = { file ->
                                        when (file.fileType) {
                                            MediaFileType.IMAGE -> onPhotoClick(file.id)
                                            MediaFileType.VIDEO -> onVideoClick(file.id)
                                            MediaFileType.AUDIO -> onAudioClick(file.id)
                                        }
                                    },
                                    viewModel        = galleryViewModel
                                )
                                BottomNavItem.ContainerFiles -> FileManagerScreen(
                                    containerId      = viewModel.containerId,
                                    onBack           = onBack,
                                    bottomPadding    = 60.dp + navBarPadding,
                                    onAudioFileClick = { path, name, size ->
                                        onAudioFileClick(viewModel.containerId, path, name, size)
                                    },
                                    onPdfFileClick   = { path, name, size ->
                                        onPdfFileClick(viewModel.containerId, path, name, size)
                                    },
                                    onTextFileClick  = { path, name, size ->
                                        onTextFileClick(viewModel.containerId, path, name, size)
                                    },
                                    onTakePhoto      = { dir -> onTakePhoto(viewModel.containerId, dir) },
                                    onMediaFileClick = { fileId -> onMediaFileClick(fileId) },
                                    viewModel        = fileManagerViewModel
                                )
                                BottomNavItem.ContainerInfo -> VaultStorageScreen(
                                    container        = container,
                                    breakdown        = storageBreakdown,
                                    contentPadding   = PaddingValues(bottom = 60.dp + navBarPadding),
                                    storageTabActive = active
                                )
                                else -> Box(Modifier.fillMaxSize())
                            }
                        }
                    }
                }

                // Floating bottom bar
                AnimatedVisibility(
                    visible  = showBottomBar,
                    enter    = slideInVertically(Motion.standard(), initialOffsetY = { it }) + fadeIn(Motion.standard()),
                    exit     = slideOutVertically(Motion.quick(), targetOffsetY = { it }) + fadeOut(Motion.quick()),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                        .zIndex(2f)
                ) {
                    FloatingBottomBar(
                        items        = containerTabs,
                        currentRoute = selectedTab,
                        hazeState    = hazeState,
                        isAmoled     = isAmoled,
                        onItemClick = { item ->
                            val newIndex = containerTabs.indexOfFirst { it.route == item.route }
                            val oldIndex = containerTabs.indexOfFirst { it.route == selectedTab }
                            if (newIndex != oldIndex) {
                                val direction = if (newIndex > oldIndex) 1f else -1f
                                tabAnimScope.launch {
                                    tabOffsets[newIndex].snapTo(direction)
                                    launch { tabOffsets[newIndex].animateTo(0f, Motion.screen()) }
                                    launch { tabOffsets[oldIndex].animateTo(-direction, Motion.screen()) }
                                }
                                selectedTab = item.route
                            }
                        }
                    )
                }

            }
        }

        galleryTransfer?.let { transfer ->
            AppSheet(
                onDismissRequest = { galleryTransfer = null },
                sheetState       = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ) {
                val selected = remember(gallerySelectedIds) { galleryViewModel.selectedFiles() }
                DestinationPickerSheetContent(
                    title              = stringResource(
                        if (transfer == GalleryTransfer.COPY) R.string.files_copy_to_title else R.string.files_move_to_title
                    ),
                    currentContainerId = viewModel.containerId,
                    selectedPaths      = selected.map { it.path }.toSet(),
                    containers         = mountedContainers,
                    onListDirs         = fileManagerViewModel::listDirectoriesAt,
                    onConfirm          = { destContainerId, path, name ->
                        if (transfer == GalleryTransfer.COPY)
                            fileManagerViewModel.copyItems(viewModel.containerId, selected, destContainerId, path, name)
                        else
                            fileManagerViewModel.moveItems(viewModel.containerId, selected, destContainerId, path, name)
                        galleryViewModel.clearSelection()
                        galleryTransfer = null
                    },
                    confirmLabel       = stringResource(
                        if (transfer == GalleryTransfer.COPY) R.string.files_copy_here else R.string.files_move_here
                    )
                )
            }
        }
    }
}

private enum class GalleryTransfer { COPY, MOVE }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun GalleryTopBar(
    isSearchActive: Boolean,
    searchQuery: String,
    selectionMode: Boolean,
    selectedCount: Int,
    isReadOnly: Boolean = false,
    showResyncButton: Boolean = false,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: () -> Unit,
    onSearchToggle: () -> Unit,
    onSearchChange: (String) -> Unit,
    onSearchClose: () -> Unit,
    onRescan: () -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: () -> Unit,
    onCopySelected: () -> Unit,
    onMoveSelected: () -> Unit,
    onOptionsClick: () -> Unit,
    foldersFiltered: Boolean = false,
    onFoldersClick: () -> Unit = {}
) {
    val isAmoled  = LocalAmoledMode.current
    val hazeState = LocalHazeState.current
    val modifier  = if (isAmoled) Modifier.hazeOrSolid(hazeState, ArcanumHazeStyle.topBar, Color.Black) else Modifier
    val colors    = if (isAmoled) TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
                    else TopAppBarDefaults.topAppBarColors()

    TopAppBar(
        modifier       = modifier,
        colors         = colors,
        scrollBehavior = scrollBehavior,
        navigationIcon = {
            BackButton(onClick = if (selectionMode) onClearSelection else onBack)
        },
        title = {
            AnimatedContent(
                targetState = selectionMode,
                transitionSpec = {
                    val dir = if (targetState) 1 else -1
                    (fadeIn(Motion.standard()) + slideInVertically(Motion.standard()) { it * dir / 3 }) togetherWith
                    (fadeOut(Motion.quick()) + slideOutVertically(Motion.quick()) { it * -dir / 3 })
                },
                label = "gallery_title"
            ) { inSelection ->
                if (inSelection) {
                    Text(
                        stringResource(R.string.gallery_selected_count, selectedCount),
                        style = MaterialTheme.typography.titleMedium
                    )
                } else {
                    if (isSearchActive) {
                        TopBarSearchField(
                            query         = searchQuery,
                            onQueryChange = onSearchChange,
                            placeholder   = stringResource(R.string.nav_gallery_search_placeholder),
                            modifier      = Modifier.fillMaxWidth()
                        )
                    } else {
                        Row(
                            verticalAlignment     = Alignment.CenterVertically,
                            horizontalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(8.dp)
                        ) {
                            Text(stringResource(R.string.nav_gallery))
                            if (isReadOnly) {
                                Surface(
                                    shape = Corners.pill,
                                    color = MaterialTheme.colorScheme.primary
                                ) {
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
                }
            }
        },
        actions = {
            AnimatedContent(
                targetState = selectionMode,
                transitionSpec = {
                    fadeIn(Motion.standard()) togetherWith fadeOut(Motion.quick())
                },
                label = "gallery_actions"
            ) { inSelection ->
                if (inSelection) {
                    // Copy and Move as the file list has them, so a photo can be filed from
                    // where it was found (#206). Move and Delete need a vault that can be written.
                    Row {
                        IconButton(onClick = onCopySelected) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = stringResource(R.string.files_action_copy))
                        }
                        IconButton(onClick = onMoveSelected, enabled = !isReadOnly) {
                            Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = stringResource(R.string.files_action_move))
                        }
                        IconButton(onClick = onDeleteSelected, enabled = !isReadOnly) {
                            Icon(
                                Icons.Outlined.Delete,
                                contentDescription = stringResource(R.string.gallery_delete_selected),
                                tint = if (isReadOnly) MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.38f)
                                       else MaterialTheme.colorScheme.error
                            )
                        }
                    }
                } else {
                    Row {
                        if (isSearchActive) {
                            IconButton(onClick = onSearchClose) {
                                Icon(Icons.Outlined.Close, contentDescription = stringResource(R.string.nav_gallery_cd_close_search))
                            }
                        } else {
                            if (showResyncButton) {
                                IconButton(onClick = onRescan) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = stringResource(R.string.nav_gallery_cd_rescan))
                                }
                            }
                            IconButton(onClick = onOptionsClick) {
                                Icon(Icons.Outlined.Tune, contentDescription = stringResource(R.string.gallery_options))
                            }
                            zip.arcanum.arcanum.gallery.ui.FoldersAction(foldersFiltered, onFoldersClick)
                            IconButton(onClick = onSearchToggle) {
                                Icon(Icons.Outlined.Search, contentDescription = stringResource(R.string.nav_gallery_cd_search))
                            }
                        }
                    }
                }
            }
        }
    )
}

@Composable
private fun BackIconButton(onClick: () -> Unit) {
    BackButton(onClick = onClick)
}
