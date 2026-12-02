package zip.arcanum.arcanum.files.ui

import android.content.Context
import android.content.Intent
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import zip.arcanum.arcanum.containers.data.ContainerRepository
import zip.arcanum.arcanum.containers.domain.Container
import zip.arcanum.arcanum.files.data.FileBrowserPrefs
import zip.arcanum.arcanum.files.data.fileManagerPrefs
import zip.arcanum.arcanum.files.VaultFileCopy
import zip.arcanum.arcanum.files.VaultPaths
import zip.arcanum.arcanum.gallery.AudioPlayerQueue
import zip.arcanum.arcanum.gallery.MediaScanner
import zip.arcanum.arcanum.gallery.ThumbnailManager
import zip.arcanum.arcanum.gallery.ViewerOrder
import zip.arcanum.arcanum.saf.VaultDocumentsProvider
import zip.arcanum.R
import kotlinx.coroutines.coroutineScope
import zip.arcanum.core.utils.FileUtils
import zip.arcanum.core.utils.MediaExtensions
import zip.arcanum.core.utils.NaturalOrder
import zip.arcanum.core.database.dao.MediaFileDao
import zip.arcanum.core.security.IdleMonitor
import zip.arcanum.core.security.SessionState
import zip.arcanum.core.database.entities.MediaFileType
import zip.arcanum.core.notifications.ImportFailureReason
import zip.arcanum.core.notifications.InAppNotification
import zip.arcanum.core.notifications.NotificationCenter
import zip.arcanum.core.security.AppPreferences
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import zip.arcanum.crypto.VeraCryptEngine
import zip.arcanum.crypto.NativeFileInfo
import java.io.File
import javax.inject.Inject

@HiltViewModel
class FileManagerViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val engine: VeraCryptEngine,
    private val repo: ContainerRepository,
    private val audioQueue: AudioPlayerQueue,
    private val viewerOrder: ViewerOrder,
    private val thumbnailManager: ThumbnailManager,
    private val mediaScanner: MediaScanner,
    private val mediaFileDao: MediaFileDao,
    private val appPrefs: AppPreferences,
    private val idleMonitor: IdleMonitor,
    private val sessionState: SessionState,
    private val notifications: NotificationCenter
) : ViewModel() {

    /*
     * A file picker is another app's activity, and its result arrives through a callback
     * on a ViewModel that outlives the navigation to the lock screen. So if the session
     * locked while the user was choosing, the work would start anyway and write into a
     * vault the interface has just declared closed - observed on 2026-08-29. The timer no
     * longer fires while a picker is open, which makes this rare rather than routine; it
     * is here because "rare" is not the same as "cannot happen", and the thing it prevents
     * is writing to a vault behind the user's back.
     */
    /*
     * Name conflicts during an import (#157).
     *
     * The question is asked once per operation, at the first collision, and the answer
     * covers the rest of the batch. Asking per file would mean a thousand taps on a
     * thousand-file folder, which is a feature nobody would use; being able to answer
     * differently for different files inside one import is deliberately not offered, and
     * the dialog says so.
     *
     * The check happens at the first collision rather than by scanning ahead: a flat list
     * of files could be checked up front with one listing, but a folder import discovers
     * its tree as it walks, and one mechanism that works for both beats two that each
     * work for one.
     *
     * Directories are not asked about. An imported folder whose name already exists merges
     * into it, which is what every file manager does and what makes the file-level question
     * the meaningful one.
     */
    private var conflictAnswer: CompletableDeferred<ConflictChoice>? = null
    private var conflictPolicy: ConflictChoice? = null
    private var conflictScope: ConflictScope = ConflictScope.IMPORT

    /* Names already in each destination directory, read once per directory per operation
     * and kept up to date as files land, so a second file cannot collide with the first. */
    private val destinationNames = mutableMapOf<String, MutableSet<String>>()

    private fun beginConflictTracking(scope: ConflictScope) {
        conflictPolicy = null
        conflictScope = scope
        destinationNames.clear()
    }

    private fun namesIn(handle: Long, dir: String): MutableSet<String> =
        destinationNames.getOrPut(dir) {
            (engine.listFilesOrNull(handle, dir) ?: emptyArray())
                .map { it.name }
                .toMutableSet()
        }

    /** A name to write under, and whether writing it replaces something already there. */
    private class NameChoice(val name: String, val replacing: Boolean)

    /**
     * The name to write `name` under in `dir`, or null when the user chose to skip it.
     * Suspends on the first collision of an operation while the answer is given.
     *
     * An import writes through a path that truncates whatever holds the name, so it only
     * needs the name back. A paste can also arrive as a rename or as a new link, and both
     * of those refuse a name that is in use rather than overwriting it - so [NameChoice]
     * carries whether the way has to be cleared first (#169).
     */
    private suspend fun nameToWriteOrReplace(
        handle: Long, dir: String, name: String
    ): NameChoice? {
        val taken = namesIn(handle, dir)
        if (name !in taken) {
            taken.add(name)
            return NameChoice(name, replacing = false)
        }
        val choice = conflictPolicy ?: askAboutConflict(name)
        return when (choice) {
            ConflictChoice.SKIP      -> null
            ConflictChoice.REPLACE   -> NameChoice(name, replacing = true)
            ConflictChoice.KEEP_BOTH ->
                NameChoice(freeName(name, taken).also { taken.add(it) }, replacing = false)
        }
    }

    private suspend fun nameToWrite(handle: Long, dir: String, name: String): String? =
        nameToWriteOrReplace(handle, dir, name)?.name

    /**
     * Clears the way for a write that cannot overwrite by itself - a rename or a new link,
     * both of which refuse a name already in use. Only ever reached after the user chose
     * Replace.
     *
     * Refuses when a folder holds the name: Replace was offered for the file that was
     * named in the question, and deleting a whole tree on the strength of a name clash is
     * not something to do on that answer.
     */
    private suspend fun clearForReplace(handle: Long, dir: String, name: String): Boolean {
        val existing = runCatching { engine.listFilesOrNull(handle, dir)?.toList() }
            .getOrNull()?.find { it.name == name } ?: return true
        if (existing.isDirectory) return false
        val path = if (dir == "/") "/$name" else "$dir/$name"
        return runCatching { engine.deleteFile(handle, path) }
            .getOrDefault(VeraCryptEngine.ERR_FS) == VeraCryptEngine.ERR_OK
    }

    private suspend fun askAboutConflict(name: String): ConflictChoice {
        val answer = CompletableDeferred<ConflictChoice>()
        conflictAnswer = answer
        _state.update { it.copy(conflictPrompt = ConflictPrompt(name, conflictScope)) }
        val choice = answer.await()
        conflictAnswer = null
        conflictPolicy = choice
        _state.update { it.copy(conflictPrompt = null) }
        return choice
    }

    /** Called from the dialog. The answer applies to the whole of the current operation. */
    fun answerConflict(choice: ConflictChoice) {
        conflictAnswer?.complete(choice)
    }

    private fun refuseIfLocked(): Boolean {
        if (!sessionState.isLocked) return false
        notifications.notify(InAppNotification.OperationRefusedLocked)
        return true
    }

    /*
     * A batch operation - import, export, paste, move, delete - is work the app is doing
     * for the user, and it has to be visible as such outside this screen: the idle clock
     * must not age out during one, and nothing may unmount the volume underneath it. See
     * IdleMonitor.
     *
     * It is learned from `isOperationInProgress` rather than by bracketing each operation
     * by hand, because that flag is already load-bearing for the progress overlay - every
     * operation must set it to be visible at all - so a new operation cannot be added and
     * forget this. Bracketing seven call sites by hand could.
     */
    private var markedBusy = false

    private fun mirrorOperationState(busy: Boolean) {
        if (busy && !markedBusy) {
            idleMonitor.operationStarted()
            markedBusy = true
        } else if (!busy && markedBusy) {
            idleMonitor.operationFinished()
            markedBusy = false
        }
    }

    override fun onCleared() {
        /* The screen can go while a batch is still running. Leaving the counter raised
         * would keep the vault unlocked for the life of the process, and an import left
         * waiting on a dialog nobody can answer any more would do the same. */
        conflictAnswer?.complete(ConflictChoice.SKIP)
        mirrorOperationState(false)
        super.onCleared()
    }


    /** Has the explanation before the photo-location request already been shown once (#149). */
    val mediaLocationPromptShown: StateFlow<Boolean> = appPrefs.mediaLocationPromptShown.stateIn(
        scope        = viewModelScope,
        started      = SharingStarted.Eagerly,
        initialValue = true
    )

    fun markMediaLocationPromptShown() {
        viewModelScope.launch { appPrefs.setMediaLocationPromptShown(true) }
    }

    enum class ViewMode { LIST, GRID }
    enum class SortBy { NAME, DATE, SIZE, TYPE }

    /** Why the folder is not shown. The screen words it, in the user's language. */
    enum class Failure { VAULT_CLOSED, CANNOT_READ }

    data class FileManagerState(
        val containerId: String = "",
        val currentPath: String = "/",
        val pathSegments: List<String> = listOf("/"),
        val files: List<NativeFileInfo> = emptyList(),
        val rawFiles: List<NativeFileInfo> = emptyList(),
        /* True from the start: the first listing is on its way the moment the screen opens,
         * and "not loading, no files" is what an empty folder looks like. */
        val isLoading: Boolean = true,
        val viewMode: ViewMode = ViewMode.LIST,
        val sortBy: SortBy = SortBy.DATE,
        val sortAscending: Boolean = false,
        val showHidden: Boolean = false,
        val foldersFirst: Boolean = true,
        val selectedItems: Set<String> = emptySet(),
        val isSelectionMode: Boolean = false,
        val searchQuery: String = "",
        val isSearchActive: Boolean = false,
        /* What the search found under the current folder, subfolders included (#151), or
         * null when no search is running. Sorting and the other list settings apply to this
         * instead of [rawFiles] while it is there. Partial while [isSearching]. */
        val searchHits: List<NativeFileInfo>? = null,
        val isSearching: Boolean = false,
        /* Whether the filesystem underneath can hold a second name for one file.
         * Only ext4 can; FAT and exFAT have nothing to offer but a copy, and a
         * menu entry that silently copied would be the opposite of the ask (#128). */
        val supportsLinks: Boolean = false,
        val failure: Failure? = null,
        val isOperationInProgress: Boolean = false,
        val operationMessage: String? = null,
        /* Non-null while an import is stopped waiting for an answer about a name (#157). */
        val conflictPrompt: ConflictPrompt? = null,
        val operation: OperationProgress? = null,
        val isReadOnly: Boolean = false,
        val thumbnails: Map<String, android.graphics.Bitmap> = emptyMap()
    )

    /**
     * What the progress line shows. Separate from [FileManagerState.operationMessage]
     * because an import is the one operation that can say how far along it is: it streams
     * in chunks, so the bytes written against the file's size are known as it goes.
     *
     * [total] is 0 when the number of files is not known ahead of time, which is the
     * folder import - it walks the tree as it goes rather than counting first.
     * [fraction] is null when the provider does not report a size, and the bar then falls
     * back to running without a position rather than inventing one.
     */
    /**
     * What to do about a name that is already taken in the destination (#157).
     *
     * Importing used to write straight over whatever was there, silently and with nothing
     * to undo it - while copying inside the vault made a numbered duplicate. One app, two
     * answers, and the quiet one destroyed data.
     */
    enum class ConflictChoice { SKIP, REPLACE, KEEP_BOTH }

    /** Which operation is asking, so the dialog can say what the answer covers. */
    enum class ConflictScope { IMPORT, COPY, MOVE }

    /** The name that collided, while the operation waits for an answer about it. */
    data class ConflictPrompt(val fileName: String, val scope: ConflictScope)

    enum class OperationKind { IMPORT, EXPORT, COPY, MOVE, DELETE, LINK }

    /**
     * What one running operation is doing, for both the line above the list and the sheet
     * behind it (#158).
     *
     * Everything here is counted rather than guessed. [currentSize] and [bytesTotal] are
     * zero when nobody could say - a provider that does not declare a size, or a selection
     * with a folder in it, whose contents are discovered as the walk goes - and every
     * derived figure below is null in that case rather than made up. A bar that means
     * nothing is worse than no bar: it says the app knows something it does not.
     *
     * [finished] is the reason this outlives the operation. The sheet stays open when the
     * work ends and turns into the result, because someone watching the detail loses it
     * exactly when it becomes final otherwise.
     */
    data class OperationProgress(
        val kind: OperationKind,
        /**
         * True while the batch is still being measured rather than moved. A folder import
         * walks the tree first so that everything after it can show a position instead of a
         * bar running on its own.
         */
        val preparing: Boolean = false,
        /** Folders inside the batch, counted by that same walk. */
        val folders: Int = 0,
        /** Where the items are going, in words: a folder, a vault, or the device. */
        val destination: String = "",
        val currentName: String = "",
        val currentDone: Long = 0L,
        val currentSize: Long = 0L,
        /** 1-based position in the batch. Zero while the size of the batch is unknown. */
        val index: Int = 0,
        val total: Int = 0,
        /** Bytes of the items already finished, current one excluded. */
        val bytesDone: Long = 0L,
        val bytesTotal: Long = 0L,
        val startedAtMs: Long = 0L,
        val skipped: Int = 0,
        val failed: Int = 0,
        val leftBehind: Int = 0,
        val finished: Boolean = false,
        /** Stopped because the user said so, not because anything went wrong. */
        val cancelled: Boolean = false,
        val done: Int = 0,
        val endedAtMs: Long = 0L,
        /**
         * The notification that reported this operation, so that tapping it can open these
         * details and nothing else can. A delete in the gallery raises the same kind of
         * notification and has no operation behind it here; without this the two would be
         * indistinguishable (#158).
         */
        val result: InAppNotification? = null
    ) {
        val currentFraction: Float?
            get() = if (currentSize > 0L) (currentDone.toFloat() / currentSize).coerceIn(0f, 1f) else null

        val movedBytes: Long get() = bytesDone + currentDone

        /** By bytes when they are known, otherwise by position, otherwise not at all. */
        val totalFraction: Float?
            get() = when {
                bytesTotal > 0L -> (movedBytes.toFloat() / bytesTotal).coerceIn(0f, 1f)
                total > 0       -> ((index - 1).coerceAtLeast(0).toFloat() / total).coerceIn(0f, 1f)
                else            -> null
            }

        fun elapsedMs(nowMs: Long): Long = (if (finished) endedAtMs else nowMs) - startedAtMs

        /** Null until there is enough of a sample to mean anything. */
        fun bytesPerSecond(nowMs: Long): Long? {
            val ms = elapsedMs(nowMs)
            if (ms < 1_000L || movedBytes <= 0L) return null
            return movedBytes * 1000L / ms
        }

        fun secondsLeft(nowMs: Long): Long? {
            if (finished || bytesTotal <= 0L) return null
            val rate = bytesPerSecond(nowMs) ?: return null
            if (rate <= 0L) return null
            return ((bytesTotal - movedBytes).coerceAtLeast(0L)) / rate
        }
    }

    private val _state = MutableStateFlow(FileManagerState())
    val state = _state.asStateFlow()

    /* Below _state on purpose: an init block runs in declaration order, and reading the
     * flow from above it collects a field that is still null. */
    init {
        viewModelScope.launch {
            _state.map { it.isOperationInProgress }
                .distinctUntilChanged()
                .collect { mirrorOperationState(it) }
        }
    }

    val mountedContainers: kotlinx.coroutines.flow.StateFlow<List<Container>> = repo.getAllContainers()
        .map { list -> list.filter { it.isMounted } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private var initialized = false
    private val loadingThumbnails = mutableSetOf<String>()
    private val thumbnailSemaphore = Semaphore(4)

    init {
        // A track's cover changed under the same name. The row asks for a thumbnail only when
        // it first appears, so the old picture is dropped here and the new one asked for.
        viewModelScope.launch {
            thumbnailManager.changedFiles.collect { (containerId, path) ->
                if (containerId != _state.value.containerId) return@collect
                loadingThumbnails.remove(path)
                _state.update { s -> if (path in s.thumbnails) s.copy(thumbnails = s.thumbnails - path) else s }
                _state.value.files.firstOrNull { it.path == path }?.let(::requestThumbnail)
            }
        }
    }

    private val prefs = context.fileManagerPrefs

    companion object {
        private const val MAX_FM_THUMBNAILS = 80
        /** How long typing has to pause before a search walks the tree. */
        private const val SEARCH_DEBOUNCE_MS = 250L
        /** How often a running search shows what it has found so far. */
        private const val SEARCH_PUBLISH_MS = 150L

        /**
         * The browser's order for one sort setting. The viewer sorts a folder with this same
         * comparator when it has to work the order out itself, so the two cannot drift (#151).
         * Names compare naturally - "2" before "10" - and break every other tie, so files with
         * the same date, size or type keep one order instead of whatever the vault listed.
         */
        fun comparatorFor(sortBy: SortBy): Comparator<NativeFileInfo> {
            val byName = compareBy(NaturalOrder) { f: NativeFileInfo -> f.name }
            return when (sortBy) {
                SortBy.NAME -> byName
                SortBy.DATE -> compareBy<NativeFileInfo> { it.lastModified }.then(byName)
                SortBy.SIZE -> compareBy<NativeFileInfo> { it.size }.then(byName)
                SortBy.TYPE -> compareBy<NativeFileInfo> { MediaExtensions.of(it.name) }.then(byName)
            }
        }
    }

    fun requestThumbnail(file: NativeFileInfo) {
        if (file.isDirectory) return
        val ext = file.name.substringAfterLast('.', "").lowercase()
        val type = when (ext) {
            in MediaExtensions.IMAGE -> MediaFileType.IMAGE
            in MediaExtensions.VIDEO -> MediaFileType.VIDEO
            // ThumbnailManager has always known how to pull embedded cover art; the file
            // browser just never asked for it.
            in MediaExtensions.AUDIO -> MediaFileType.AUDIO
            else -> return
        }
        if (!loadingThumbnails.add(file.path)) return
        val containerId = _state.value.containerId
        val handle = repo.getContainerHandle(containerId) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            thumbnailSemaphore.withPermit {
                val bitmap = thumbnailManager.getThumbnail(engine, handle, containerId, file.path, type, file.size)
                withContext(Dispatchers.Main) {
                    if (bitmap != null) {
                        _state.update { s ->
                            val map = LinkedHashMap(s.thumbnails)
                            map[file.path] = bitmap
                            while (map.size > MAX_FM_THUMBNAILS) map.iterator().also { it.next(); it.remove() }
                            s.copy(thumbnails = map)
                        }
                    } else if (type != MediaFileType.AUDIO) {
                        // Allow a retry on a later pass: an image or video that yielded
                        // nothing usually hit a transient read failure. Audio is different -
                        // plenty of tracks simply carry no artwork, and that will not change,
                        // so retrying would reopen the extractor over encrypted storage for
                        // every art-less track on every scroll.
                        loadingThumbnails.remove(file.path)
                    }
                }
            }
        }
    }

    fun initialize(containerId: String) {
        if (initialized && _state.value.containerId == containerId) return
        initialized = true
        _state.update {
            it.copy(containerId = containerId,
                    isReadOnly = repo.isContainerReadOnly(containerId))
        }
        /* The filesystem has to be read, so it cannot be part of the update above.
         * Links exist only on ext4 (#128). */
        viewModelScope.launch {
            val fs = runCatching { repo.getContainerById(containerId)?.filesystem }
                .getOrNull()
            _state.update { it.copy(supportsLinks = fs.equals("ext4", ignoreCase = true)) }
        }
        viewModelScope.launch {
            runCatching {
                val p = prefs.data.first()
                _state.update { it.copy(
                    sortBy       = runCatching { SortBy.valueOf(p[FileBrowserPrefs.SORT_BY_KEY] ?: "DATE") }.getOrDefault(SortBy.DATE),
                    sortAscending = p[FileBrowserPrefs.SORT_ASC_KEY] ?: false,
                    showHidden   = p[FileBrowserPrefs.SHOW_HIDDEN_KEY] ?: false,
                    foldersFirst = p[FileBrowserPrefs.FOLDERS_FIRST_KEY] ?: true,
                    viewMode     = runCatching { ViewMode.valueOf(p[FileBrowserPrefs.VIEW_MODE_KEY] ?: "LIST") }.getOrDefault(ViewMode.LIST)
                ) }
            }
            loadDirectory("/")
        }
    }

    // Resolves a tapped media file to its Gallery DB id so the Files browser can open the shared
    // media viewer (MediaViewerScreen). Falls back to indexing the file on the spot if the gallery
    // scan hasn't reached it yet. Result is delivered on the main thread; null means unresolvable.
    fun openMediaFile(clickedFile: NativeFileInfo, onResult: (String?) -> Unit) {
        val cid = _state.value.containerId
        val onScreen = _state.value.files.filter { !it.isDirectory }.map { it.path }
        viewModelScope.launch {
            val id = withContext(Dispatchers.IO) {
                val handle = repo.getContainerHandle(cid) ?: return@withContext null
                /* Through a link to a folder, a file's path is the link's, and the gallery
                 * keeps no such paths: it leaves symbolic links out, so a picture is not in
                 * it twice. The file itself is there under its own path, so that is the one
                 * opened - indexing the link's path on the spot put it in the gallery until
                 * the next mount took it out again (#188). */
                val real = RealPaths(handle)
                // The list as it stands on screen - searched, sorted, hidden files left out -
                // is what a swipe in the viewer walks (#151). Anything in it that is not a
                // picture or a video simply has no place in the viewer and drops out there.
                viewerOrder.set(cid, onScreen.map { real.of(it) })
                val path = real.of(clickedFile.path)
                mediaFileDao.getByPath(cid, path)?.id
                    ?: mediaScanner.indexFile(handle, cid, path, clickedFile.size)?.id
            }
            onResult(id)
        }
    }

    /**
     * Resolves paths with [VaultPaths.resolve] against the vault's own listings, keeping each
     * listing for the life of one instance: a list of search results asks about the same
     * folders many times. A path that cannot be resolved is given back as it came.
     */
    private inner class RealPaths(private val handle: Long) {
        private val listings = HashMap<String, Map<String, NativeFileInfo>?>()

        fun of(path: String): String =
            VaultPaths.resolve(path) { dir, name -> listing(dir)?.get(name) } ?: path

        private fun listing(dir: String) = listings.getOrPut(dir) {
            runCatching { engine.listFilesOrNull(handle, dir) }.getOrNull()
                ?.filterNotNull()?.associateBy { it.name }
        }
    }

    /**
     * Outcome of asking to hand a file to another app (#103).
     */
    sealed interface OpenWithRequest {
        data class Ready(val chooser: Intent) : OpenWithRequest
        /** The vault's External app access is off, so the provider would refuse the URI. */
        data object NeedsExternalAccess : OpenWithRequest
        /** The vault is no longer mounted - nothing to hand over. */
        data object Unavailable : OpenWithRequest
    }

    fun requestOpenWith(file: NativeFileInfo, onResult: (OpenWithRequest) -> Unit) {
        val cid = _state.value.containerId
        viewModelScope.launch {
            if (!repo.isExternalAccessEnabled(cid)) {
                onResult(OpenWithRequest.NeedsExternalAccess)
            } else {
                onResult(buildOpenWithChooser(cid, file))
            }
        }
    }

    /**
     * Called only after the user has agreed to the prompt. Exposing a vault to other apps is
     * the user's decision to make, so this never runs as a silent side effect of Open with.
     */
    fun enableExternalAccessAndOpenWith(file: NativeFileInfo, onResult: (OpenWithRequest) -> Unit) {
        val cid = _state.value.containerId
        viewModelScope.launch {
            repo.updateExternalAccessEnabled(cid, true)
            onResult(buildOpenWithChooser(cid, file))
        }
    }

    /**
     * Hands out a SAF URI rather than a decrypted copy. VaultDocumentsProvider serves it through
     * a proxy file descriptor, so the other app reads and seeks straight out of the mounted vault
     * and no plaintext is ever written to disk - which is what #103 asks for over an export.
     */
    private fun buildOpenWithChooser(cid: String, file: NativeFileInfo): OpenWithRequest {
        if (repo.getContainerHandle(cid) == null) return OpenWithRequest.Unavailable

        val uri = DocumentsContract.buildDocumentUri(
            VaultDocumentsProvider.authority(context),
            VaultDocumentsProvider.documentId(cid, file.path)
        )
        // "*/*" rather than octet-stream for an unknown extension: octet-stream makes most
        // players decline the intent outright, leaving an empty chooser.
        val mime = getMimeType(file.name).takeIf { it != "application/octet-stream" } ?: "*/*"

        val view = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mime)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return OpenWithRequest.Ready(
            Intent.createChooser(view, context.getString(R.string.files_action_open_with))
        )
    }

    fun setAudioQueue(clickedFile: NativeFileInfo) {
        val audioFiles = _state.value.files.filter {
            !it.isDirectory && it.name.substringAfterLast('.', "").lowercase() in MediaExtensions.AUDIO
        }
        val index = audioFiles.indexOfFirst { it.path == clickedFile.path }.coerceAtLeast(0)
        audioQueue.set(_state.value.containerId, audioFiles, index)
    }

    // ── Navigation ────────────────────────────────────────────────────────

    fun navigateTo(path: String) {
        searchJob?.cancel()
        _state.update { it.copy(
            selectedItems   = emptySet(),
            isSelectionMode = false,
            isSearchActive  = false,
            searchQuery     = "",
            searchHits      = null,
            isSearching     = false
        ) }
        loadDirectory(path)
    }

    fun navigateUp() {
        val current = _state.value.currentPath
        if (current == "/") return
        val parent = current.substringBeforeLast("/").ifEmpty { "/" }
        navigateTo(parent)
    }

    fun navigateToSegment(segmentIndex: Int) {
        val path = pathForSegmentIndex(segmentIndex)
        navigateTo(path)
    }

    fun navigateToRoot() = navigateTo("/")

    private fun pathForSegmentIndex(index: Int): String {
        val segments = _state.value.pathSegments
        if (index == 0) return "/"
        return "/" + segments.drop(1).take(index).joinToString("/")
    }

    // ── View mode & sorting ───────────────────────────────────────────────

    fun toggleViewMode() {
        _state.update { it.copy(viewMode = if (it.viewMode == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST) }
        savePrefs()
    }

    fun setSortBy(sortBy: SortBy) {
        _state.update { it.copy(sortBy = sortBy) }
        viewModelScope.launch(Dispatchers.Default) {
            val s = _state.value
            val files = applyFiltersAndSort(listed(s), sortBy, s.sortAscending, s.showHidden, s.foldersFirst, s.searchQuery)
            _state.update { it.copy(files = files) }
        }
        savePrefs()
    }

    fun toggleSortDirection() {
        val asc = !_state.value.sortAscending
        _state.update { it.copy(sortAscending = asc) }
        viewModelScope.launch(Dispatchers.Default) {
            val s = _state.value
            val files = applyFiltersAndSort(listed(s), s.sortBy, asc, s.showHidden, s.foldersFirst, s.searchQuery)
            _state.update { it.copy(files = files) }
        }
        savePrefs()
    }

    fun toggleFoldersFirst() {
        val ff = !_state.value.foldersFirst
        _state.update { it.copy(foldersFirst = ff) }
        viewModelScope.launch(Dispatchers.Default) {
            val s = _state.value
            val files = applyFiltersAndSort(listed(s), s.sortBy, s.sortAscending, s.showHidden, ff, s.searchQuery)
            _state.update { it.copy(files = files) }
        }
        savePrefs()
    }

    fun toggleShowHidden() {
        val sh = !_state.value.showHidden
        _state.update { it.copy(showHidden = sh) }
        // A search has to walk again: hidden folders are either entered or skipped.
        if (_state.value.searchQuery.isNotBlank()) startSearch(_state.value.searchQuery)
        else viewModelScope.launch(Dispatchers.Default) {
            val s = _state.value
            val files = applyFiltersAndSort(s.rawFiles, s.sortBy, s.sortAscending, sh, s.foldersFirst, s.searchQuery)
            _state.update { it.copy(files = files) }
        }
        savePrefs()
    }

    // ── Search ────────────────────────────────────────────────────────────

    fun toggleSearch() {
        setSearchActive(!_state.value.isSearchActive)
    }

    fun setSearchActive(active: Boolean) {
        if (!active) {
            _state.update { it.copy(isSearchActive = false, searchQuery = "") }
            startSearch("")
        } else {
            _state.update { it.copy(isSearchActive = true) }
        }
    }

    fun setSearchQuery(query: String) {
        _state.update { it.copy(searchQuery = query) }
        startSearch(query)
    }

    /** What the list settings apply to: the search's finds while there are any, else the folder. */
    private fun listed(s: FileManagerState): List<NativeFileInfo> =
        if (s.searchQuery.isNotBlank()) s.searchHits ?: s.rawFiles else s.rawFiles

    private var searchJob: Job? = null

    /**
     * Searches the current folder and everything under it (#151). It used to filter the
     * folder on screen only, so a file one level down could not be found without first
     * knowing where it was - which is what a search is for.
     *
     * The folder's own matches show at once from the listing already in hand; the walk
     * then goes breadth first, so the nearer a match the sooner it appears, and the list
     * is published as it grows rather than only at the end. Every keystroke cancels the
     * walk before it and waits a moment first, so typing a word does not start a walk per
     * letter. Links are not followed - a link to a folder above itself would walk forever -
     * and hidden folders are skipped unless hidden files are shown, as they are on screen.
     */
    private fun startSearch(query: String) {
        searchJob?.cancel()
        if (query.isBlank()) {
            _state.update { s ->
                s.copy(
                    searchHits  = null,
                    isSearching = false,
                    files       = applyFiltersAndSort(s.rawFiles, s.sortBy, s.sortAscending, s.showHidden, s.foldersFirst, "")
                )
            }
            return
        }
        val start  = _state.value
        val handle = repo.getContainerHandle(start.containerId) ?: return
        val root   = start.currentPath
        val showHidden = start.showHidden

        fun publish(hits: List<NativeFileInfo>, done: Boolean) = _state.update { s ->
            // Only into the search it was started for; anything else has moved on.
            if (s.searchQuery != query || s.currentPath != root) s
            else s.copy(
                searchHits  = hits,
                isSearching = !done,
                files       = applyFiltersAndSort(hits, s.sortBy, s.sortAscending, s.showHidden, s.foldersFirst, query)
            )
        }

        searchJob = viewModelScope.launch(Dispatchers.IO) {
            publish(start.rawFiles.filter { it.name.contains(query, ignoreCase = true) }, done = false)
            delay(SEARCH_DEBOUNCE_MS)
            val hits  = mutableListOf<NativeFileInfo>()
            val queue = ArrayDeque<String>().apply { add(root) }
            var published = android.os.SystemClock.uptimeMillis()
            while (queue.isNotEmpty()) {
                ensureActive()
                val dir = queue.removeFirst()
                val entries = runCatching { engine.listFilesOrNull(handle, dir) }.getOrNull() ?: continue
                for (entry in entries) {
                    if (!showHidden && entry.name.startsWith(".")) continue
                    if (entry.name.contains(query, ignoreCase = true)) hits += entry
                    // isDirectory is false for a link, whatever it points at.
                    if (entry.isDirectory) queue.addLast(if (dir == "/") "/${entry.name}" else "$dir/${entry.name}")
                }
                val now = android.os.SystemClock.uptimeMillis()
                if (now - published >= SEARCH_PUBLISH_MS) {
                    ensureActive()
                    publish(hits.toList(), done = false)
                    published = now
                }
            }
            ensureActive()
            publish(hits.toList(), done = true)
        }
    }

    // ── Selection ─────────────────────────────────────────────────────────

    fun enterSelectionMode(initialPath: String) {
        _state.update { it.copy(isSelectionMode = true, selectedItems = setOf(initialPath)) }
    }

    fun exitSelectionMode() {
        _state.update { it.copy(isSelectionMode = false, selectedItems = emptySet()) }
    }

    fun toggleSelection(path: String) {
        _state.update { s ->
            val newSet = if (path in s.selectedItems) s.selectedItems - path else s.selectedItems + path
            val stillInSelection = newSet.isNotEmpty()
            s.copy(selectedItems = newSet, isSelectionMode = stillInSelection)
        }
    }

    fun selectAll() {
        _state.update { s ->
            s.copy(selectedItems = s.files.map { it.path }.toSet())
        }
    }

    fun clearSelection() = exitSelectionMode()

    /**
     * Gives each of `items` a second name in `destPath`, inside this same vault (#128).
     *
     * One vault only, and that is not a limitation to be lifted later: a link is a
     * name pointing at something in the same filesystem, and there is no such thing
     * as one that reaches into another container. What could be offered instead is a
     * copy, which takes the space again and stops being the same file — the two
     * things the feature exists to avoid.
     *
     * Which kind each one gets is decided natively from what is being linked: a file
     * gets a hard link, a folder a symbolic one. The user is shown one word.
     */
    fun createLinkAt(items: List<NativeFileInfo>, destPath: String) {
        if (_state.value.isReadOnly || items.isEmpty()) return
        val containerId = _state.value.containerId
        val handle = repo.getContainerHandle(containerId) ?: return

        viewModelScope.launch(Dispatchers.IO) {
            beginOperation(OperationKind.LINK, folderName(destPath), total = items.size)
            var count = 0
            var failed = 0
            val taken = runCatching {
                engine.listFilesOrNull(handle, destPath)?.map { it.name }?.toMutableSet()
            }.getOrNull() ?: mutableSetOf()
            val linkedFiles = mutableListOf<Pair<String, Long>>()

            for (item in items) {
                val name = freeName(item.name, taken)
                taken.add(name)
                val linkPath = if (destPath == "/") "/$name" else "$destPath/$name"
                val rc = runCatching { engine.createLink(handle, linkPath, item.path) }
                    .getOrDefault(VeraCryptEngine.ERR_FS)
                if (rc == VeraCryptEngine.ERR_OK) {
                    count++
                    if (!item.isDirectory) linkedFiles += linkPath to item.size
                } else failed++
            }

            /* A file's link is a hard link - a second name for the file, which the gallery
             * shows like any other once a mount has scanned it. Until then it was missing
             * from the gallery and from a swipe, and turned up only after being opened once
             * (#188). Indexed here, the way a copy is; indexFile passes over what is not
             * media. A folder's link is symbolic and the gallery leaves those out on purpose. */
            if (linkedFiles.isNotEmpty()) indexAndThumbnail(handle, containerId, linkedFiles)

            /* What was linked decides what may be promised about it: a file gets
             * a hard link and cannot come apart, a folder gets a symbolic one and
             * can. Taken from the items rather than from the results, since a
             * failure does not change what was being asked for. */
            val dirs = items.count { it.isDirectory }
            val kind = when {
                dirs == 0            -> InAppNotification.LinkedKind.FILES
                dirs == items.size   -> InAppNotification.LinkedKind.FOLDERS
                else                 -> InAppNotification.LinkedKind.MIXED
            }

            clearSelection()
            loadDirectory(_state.value.currentPath)
            finishOperation(done = count, failed = failed)
            notifyResult(when {
                failed > 0 -> InAppNotification.FilesPasteFailed(failed, failed + count)
                count > 0  -> InAppNotification.FilesLinked(count, kind)
                else       -> null
            })
        }
    }

    /**
     * First name of the form "base (n).ext" not already in [taken], starting at
     * "base (1).ext". Used when copying an item into the folder it already
     * lives in, where reusing the name would mean writing it onto itself.
     */
    private fun freeName(fileName: String, taken: Set<String>): String {
        if (fileName !in taken) return fileName
        val dot  = fileName.lastIndexOf('.')
        val base = if (dot > 0) fileName.substring(0, dot) else fileName
        val ext  = if (dot > 0) fileName.substring(dot) else ""
        var n = 1
        while (true) {
            val candidate = "$base ($n)$ext"
            if (candidate !in taken) return candidate
            n++
        }
    }

    fun copyToDestination(
        destinationContainerId: String,
        destinationPath: String,
        destinationName: String
    ) {
        val s = _state.value
        copyItems(
            sourceContainerId      = s.containerId,
            toCopy                 = s.selectedItems.mapNotNull { path -> s.files.find { it.path == path } },
            destinationContainerId = destinationContainerId,
            destinationPath        = destinationPath,
            destinationName        = destinationName
        )
    }

    /** The copy itself, for any list of items: the file list's selection, or the gallery's (#206). */
    fun copyItems(
        sourceContainerId: String,
        toCopy: List<NativeFileInfo>,
        destinationContainerId: String,
        destinationPath: String,
        destinationName: String
    ) {
        val sourceHandle = repo.getContainerHandle(sourceContainerId) ?: return
        val destHandle = repo.getContainerHandle(destinationContainerId) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            beginOperation(
                OperationKind.COPY,
                destination = destinationName,
                total       = toCopy.size,
                // Zero when a folder is in the selection: its contents are discovered while
                // walking, so there is no honest total to promise.
                bytesTotal  = if (toCopy.any { it.isDirectory }) 0L else toCopy.sumOf { it.size }
            )
            // Three outcomes, not two. A paste that moved nothing because the items are
            // already here is fine; a paste where every item failed is not, and until now
            // both ended in silence and looked exactly like success (#129).
            beginConflictTracking(ConflictScope.COPY)
            var count   = 0
            var failed  = 0
            var skipped = 0
            val tally   = CarryTally()

            val live = liveEntries(sourceHandle, toCopy)
            for ((itemIndex, picked) in toCopy.withIndex()) {
                val item = live[picked.path]
                if (item == null) { failed++; continue }
                val parentDir = item.path.substringBeforeLast("/").let { if (it.isEmpty()) "/" else it }
                val intoOwnFolder = destinationContainerId == sourceContainerId && parentDir == destinationPath
                /* A copy of a folder inside itself keeps finding its own new copy and
                   nests until the path is too long to write (#208). */
                if (destinationContainerId == sourceContainerId && item.isDirectory &&
                    VaultPaths.isWithin(destinationPath, item.path)) { failed++; continue }

                try {
                    /*
                     * Choosing the folder the item already lives in is how a file is
                     * duplicated - the numbered copy that Copy and Paste used to make
                     * (#113). It is not a clash to ask about, since it is one the user
                     * has just asked for on purpose; anywhere else a taken name is put to
                     * them as a question, exactly as an import does (#157, #169).
                     */
                    var destName  = item.name
                    var replacing = false
                    if (intoOwnFolder) {
                        val taken = namesIn(destHandle, destinationPath)
                        destName = freeName(item.name, taken)
                        taken.add(destName)
                    } else if (!item.isDirectory) {
                        val choice = nameToWriteOrReplace(destHandle, destinationPath, item.name)
                        if (choice == null) { tally.refused++; continue }
                        destName  = choice.name
                        replacing = choice.replacing
                    }
                    val destItemPath = if (destinationPath == "/") "/$destName" else "$destinationPath/$destName"
                    operationItem(item.name, if (item.isDirectory) 0L else item.size, itemIndex + 1)

                    if (replacing && !clearForReplace(destHandle, destinationPath, destName)) {
                        failed++
                        continue
                    }

                    val carried = carryOddEntry(
                        EntryKind(item), sourceHandle, item.path,
                        destHandle, destItemPath,
                        sameVault = destinationContainerId == sourceContainerId,
                        isMove = false, tally = tally
                    )
                    if (carried != null) {
                        when (carried) {
                            Carried.DONE        -> count++
                            Carried.FAILED      -> failed++
                            Carried.LEFT_BEHIND -> {}
                        }
                        continue
                    }

                    if (item.isDirectory) {
                        val ok = copyDirectoryRecursive(sourceHandle, item.path, destHandle, destItemPath, tally)
                        if (ok) {
                            count++
                            // A copy is a new file wherever it lands, and the gallery knows
                            // only what is indexed - the same gap a move had.
                            indexAndThumbnail(
                                destHandle, destinationContainerId, filesUnder(destHandle, destItemPath)
                            )
                        } else failed++
                    } else {
                        if (copyWhole(sourceHandle, item.path, destHandle, destItemPath, item.size, ::operationBytes)) {
                            count++
                            indexAndThumbnail(
                                destHandle, destinationContainerId, listOf(destItemPath to item.size)
                            )
                        } else failed++
                    }
                } catch (_: Exception) { failed++ }
            }

            exitSelectionMode()
            /* The copy may have landed in the folder on screen - duplicating a file into
               its own folder is the ordinary way to duplicate one - so the listing has to
               be read again. Move already did this; copy did not, and the new file only
               appeared after leaving the folder and coming back. */
            refreshNow()
            finishOperation(done = count, skipped = skipped + tally.refused,
                            failed = failed, leftBehind = tally.leftBehind)
            notifyResult(when {
                failed > 0  -> InAppNotification.FilesPasteFailed(failed, toCopy.size)
                count > 0 || tally.leftBehind > 0 || tally.refused > 0 ->
                    InAppNotification.FilesPasted(count, tally.leftBehind, tally.refused)
                skipped > 0 -> InAppNotification.FilesAlreadyHere
                else        -> null
            })
        }
    }

    fun moveSelected(
        destinationContainerId: String,
        destinationPath: String,
        destinationName: String
    ) {
        val s = _state.value
        moveItems(
            sourceContainerId      = s.containerId,
            toMove            = s.selectedItems.mapNotNull { path -> s.files.find { it.path == path } },
            destinationContainerId = destinationContainerId,
            destinationPath        = destinationPath,
            destinationName        = destinationName
        )
    }

    /** The move itself, for any list of items: the file list's selection, or the gallery's (#206). */
    fun moveItems(
        sourceContainerId: String,
        toMove: List<NativeFileInfo>,
        destinationContainerId: String,
        destinationPath: String,
        destinationName: String
    ) {
        val sourceHandle = repo.getContainerHandle(sourceContainerId) ?: return
        val destHandle = repo.getContainerHandle(destinationContainerId) ?: return
        viewModelScope.launch(Dispatchers.IO) {
            beginOperation(
                OperationKind.MOVE,
                destination = destinationName,
                total       = toMove.size,
                bytesTotal  = if (toMove.any { it.isDirectory }) 0L else toMove.sumOf { it.size }
            )
            // See paste(): a move that moves nothing has to say which kind of nothing.
            beginConflictTracking(ConflictScope.MOVE)
            var count   = 0
            var failed  = 0
            var skipped = 0
            val tally   = CarryTally()

            val live = liveEntries(sourceHandle, toMove)
            for ((itemIndex, picked) in toMove.withIndex()) {
                val item = live[picked.path]
                if (item == null) { failed++; continue }
                val parentDir = item.path.substringBeforeLast("/").let { if (it.isEmpty()) "/" else it }
                if (destinationContainerId == sourceContainerId && parentDir == destinationPath) { skipped++; continue }
                /* Never a folder into itself or into one of its own (#208). On FAT and
                   exFAT the rename went through and the folder vanished with all it held;
                   the picker no longer offers it, and this holds whatever else asks. */
                if (destinationContainerId == sourceContainerId && item.isDirectory &&
                    VaultPaths.isWithin(destinationPath, item.path)) { failed++; continue }

                var destName  = item.name
                var replacing = false
                if (!item.isDirectory) {
                    val choice = nameToWriteOrReplace(destHandle, destinationPath, item.name)
                    if (choice == null) { tally.refused++; continue }
                    destName  = choice.name
                    replacing = choice.replacing
                }
                val destItemPath = if (destinationPath == "/") "/$destName" else "$destinationPath/$destName"
                operationItem(item.name, if (item.isDirectory) 0L else item.size, itemIndex + 1)

                if (replacing && !clearForReplace(destHandle, destinationPath, destName)) {
                    failed++
                    continue
                }

                /* Into another vault a link cannot travel as a link and a special file
                   cannot travel at all, so both stay where they are rather than being
                   turned into something else on the way (#168). A move inside the vault
                   is a rename below and keeps everything it is. */
                val carried = carryOddEntry(
                    EntryKind(item), sourceHandle, item.path, destHandle, destItemPath,
                    sameVault = destinationContainerId == sourceContainerId,
                    isMove = true, tally = tally
                )
                if (carried != null) {
                    when (carried) {
                        Carried.DONE        -> count++
                        Carried.FAILED      -> failed++
                        Carried.LEFT_BEHIND -> {}
                    }
                    continue
                }

                val moved = when {
                    destinationContainerId == sourceContainerId -> {
                        val result = runCatching {
                            engine.renameFile(sourceHandle, item.path, destItemPath)
                        }.getOrDefault(VeraCryptEngine.ERR_FS)
                        result == VeraCryptEngine.ERR_OK
                    }
                    item.isDirectory -> moveDirectoryRecursive(sourceHandle, item.path, destHandle, destItemPath, tally)
                    else -> moveFile(sourceHandle, item.path, destHandle, destItemPath, item.size)
                }
                if (moved) {
                    count++
                    /* The gallery's index is a table of paths, and a move changes them.
                       Without this the row still points at where the file WAS: the grid
                       shows it, opening it gives a broken image, and only a remount puts it
                       right - which is what was reported. Delete and rename have followed
                       the index for a long time; move never did. */
                    moveMedia(
                        item                   = item,
                        sourceContainerId      = sourceContainerId,
                        destinationContainerId = destinationContainerId,
                        destHandle             = destHandle,
                        destItemPath           = destItemPath,
                        destName               = destName
                    )
                } else failed++
            }

            exitSelectionMode()
            refreshNow()
            finishOperation(done = count, skipped = skipped + tally.refused,
                            failed = failed, leftBehind = tally.leftBehind)
            notifyResult(when {
                failed > 0  -> InAppNotification.FilesPasteFailed(failed, toMove.size)
                count > 0 || tally.leftBehind > 0 || tally.refused > 0 ->
                    InAppNotification.FilesMoved(count, destinationName, tally.leftBehind, tally.refused)
                skipped > 0 -> InAppNotification.FilesAlreadyHere
                else        -> null
            })
        }
    }

    fun listDirectoriesAt(containerId: String, path: String, onResult: (List<NativeFileInfo>) -> Unit) {
        val handle = repo.getContainerHandle(containerId) ?: run { onResult(emptyList()); return }
        viewModelScope.launch(Dispatchers.IO) {
            val dirs = runCatching {
                engine.listFilesOrNull(handle, path)?.toList()?.filter { it.isDirectory }
            }.getOrNull() ?: emptyList()
            withContext(Dispatchers.Main) { onResult(dirs) }
        }
    }

    // ── Post-import indexing & thumbnail generation ───────────────────────

    private suspend fun indexAndThumbnail(
        handle: Long,
        containerId: String,
        files: List<Pair<String, Long>>
    ) {
        // Phase 1: index all files into DB sequentially (fast — just EXIF read + insert).
        // Do this before thumbnail generation so Gallery's Room Flow sees them immediately.
        val entities = files.mapNotNull { (path, size) ->
            mediaScanner.indexFile(handle, containerId, path, size)
        }
        if (entities.isEmpty()) return

        // Explicitly notify GalleryViewModel in case Room Flow debounce hasn't fired yet.
        thumbnailManager.notifyFilesImported(containerId)

        // Phase 2: generate thumbnails concurrently (slow — image decode + cache write).
        // flatMapMerge bounds both coroutine count AND concurrency to 3; a raw forEach+launch
        // with a Semaphore would spawn entities.size coroutines immediately regardless of cap.
        entities.asFlow()
            .flatMapMerge(concurrency = 3) { entity ->
                flow {
                    thumbnailManager.getThumbnail(engine, handle, entity)
                    emit(Unit)
                }
            }
            .collect {}
    }

    // ── File operations ───────────────────────────────────────────────────

    fun deleteSelected() {
        val s = _state.value
        if (s.isReadOnly) return
        val handle = repo.getContainerHandle(s.containerId) ?: return
        val toDelete = s.selectedItems.mapNotNull { path -> s.files.find { it.path == path } }

        viewModelScope.launch(Dispatchers.IO) {
            beginOperation(OperationKind.DELETE, folderName(s.currentPath), total = toDelete.size)
            var count = 0
            for ((n, file) in toDelete.withIndex()) {
                operationItem(file.name, size = 0L, index = n + 1)
                val rc = runCatching {
                    if (file.isDirectory) engine.deleteDirectory(handle, file.path)
                    else engine.deleteFile(handle, file.path)
                }.getOrDefault(VeraCryptEngine.ERR_FS)
                if (rc == VeraCryptEngine.ERR_OK) {
                    if (file.isDirectory) cleanupDirectoryMedia(s.containerId, file.path)
                    else cleanupFileMedia(s.containerId, file.path)
                    count++
                }
            }
            exitSelectionMode()
            refreshNow()
            finishOperation(done = count, failed = toDelete.size - count)
            notifyResult(if (count > 0) InAppNotification.FilesDeleted(count) else null)
            if (count > 0) thumbnailManager.notifyFilesDeleted(s.containerId)
        }
    }

    private suspend fun cleanupFileMedia(containerId: String, path: String) {
        // Get entity first for fileId (needed to evict bitmap from GalleryViewModel memory).
        val entity = mediaFileDao.getByPath(containerId, path)
        // Direct @Query DELETE works even if getByPath returned null (path format mismatch edge case).
        mediaFileDao.deleteByPath(containerId, path)
        if (entity != null) {
            thumbnailManager.clearFileCache(entity.containerId, entity.relativePath, entity.id)
        } else {
            thumbnailManager.deleteFileCacheEntry(containerId, path)
        }
    }

    private suspend fun cleanupDirectoryMedia(containerId: String, dirPath: String) {
        val prefix = if (dirPath.endsWith("/")) dirPath else "$dirPath/"
        // Evict bitmaps for any entity we can identify by path prefix.
        mediaFileDao.getAllForContainerOnce(containerId)
            .filter { it.relativePath.startsWith(prefix) }
            .forEach { entity ->
                thumbnailManager.clearFileCache(entity.containerId, entity.relativePath, entity.id)
            }
        // Direct DELETE triggers Room's InvalidationTracker for Gallery's Flow.
        mediaFileDao.deleteByPathPrefix(containerId, prefix)
    }

    // Follows a file rename into the Gallery: the same row keeps its stable id (so the
    // in-memory bitmap survives) but takes the new path and name, and its thumbnail cache
    // is moved to match. The @Update re-emits Room's Flow, so the gallery updates live.
    // A no-op when the renamed file is not indexed media (getByPath returns null).
    private suspend fun renameFileMedia(containerId: String, oldPath: String, newPath: String, newName: String) {
        val entity = mediaFileDao.getByPath(containerId, oldPath) ?: return
        mediaFileDao.updateMediaFile(entity.copy(relativePath = newPath, fileName = newName))
        thumbnailManager.renameFileCache(containerId, oldPath, newPath, entity.id)
    }

    // A renamed directory moves every media file beneath it. Only the path prefix changes;
    // each file keeps its own name. Mirrors cleanupDirectoryMedia, rewriting instead of deleting.
    private suspend fun renameDirectoryMedia(containerId: String, oldDir: String, newDir: String) {
        // Normalise trailing slashes so the prefix swap is exact whichever form the path
        // arrives in: "/a/b.jpg".substring("/a".length) is "/b.jpg", giving newDir + "/b.jpg".
        val cleanOld = oldDir.trimEnd('/')
        val cleanNew = newDir.trimEnd('/')
        val prefix = "$cleanOld/"
        mediaFileDao.getAllForContainerOnce(containerId)
            .filter { it.relativePath.startsWith(prefix) }
            .forEach { entity ->
                val newPath = cleanNew + entity.relativePath.substring(cleanOld.length)
                mediaFileDao.updateMediaFile(entity.copy(relativePath = newPath))
                thumbnailManager.renameFileCache(containerId, entity.relativePath, newPath, entity.id)
            }
    }

    /**
     * Carries the gallery's index along with a moved file or folder.
     *
     * Inside one vault a move is a rename, so the rows are rewritten and keep their ids -
     * which keeps the thumbnails, and keeps a photo open in the viewer from losing its place.
     * Into another vault the file leaves one index and joins another: the old rows go, and
     * what landed is indexed where it landed, the way an import is.
     */
    private suspend fun moveMedia(
        item: NativeFileInfo,
        sourceContainerId: String,
        destinationContainerId: String,
        destHandle: Long,
        destItemPath: String,
        destName: String
    ) {
        if (destinationContainerId == sourceContainerId) {
            if (item.isDirectory) renameDirectoryMedia(sourceContainerId, item.path, destItemPath)
            else                  renameFileMedia(sourceContainerId, item.path, destItemPath, destName)
            return
        }
        if (item.isDirectory) {
            cleanupDirectoryMedia(sourceContainerId, item.path)
            indexAndThumbnail(destHandle, destinationContainerId, filesUnder(destHandle, destItemPath))
        } else {
            cleanupFileMedia(sourceContainerId, item.path)
            indexAndThumbnail(destHandle, destinationContainerId, listOf(destItemPath to item.size))
        }
    }

    /**
     * Every ordinary file under [path], as the (path, size) pairs the indexer takes.
     *
     * Links are not followed: one that points at a folder above itself would walk forever,
     * and a link is not media of its own in any case. Nothing here decides what is media -
     * [MediaScanner.indexFile] does, and returns null for the rest.
     */
    private fun filesUnder(handle: Long, path: String): List<Pair<String, Long>> {
        val out   = mutableListOf<Pair<String, Long>>()
        val stack = ArrayDeque<String>().apply { add(path) }
        while (stack.isNotEmpty()) {
            val dir = stack.removeLast()
            val entries = runCatching { engine.listFilesOrNull(handle, dir)?.toList() }
                .getOrNull() ?: continue
            for (entry in entries) {
                if (entry.isSymlink || entry.isSpecial) continue
                val child = if (dir == "/") "/${entry.name}" else "$dir/${entry.name}"
                if (entry.isDirectory) stack.addLast(child) else out += child to entry.size
            }
        }
        return out
    }

    /** Whether a document made here should open in the editor at once (#109). */
    val openNewInEditor = appPrefs.textEditor
        .map { it.openAfterCreate }
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    fun createFolder(name: String) {
        val s = _state.value
        if (s.isReadOnly) {
            notifications.notify(InAppNotification.ReadOnlyError)
            return
        }
        val handle = repo.getContainerHandle(s.containerId) ?: return
        val folderPath = if (s.currentPath == "/") "/$name" else "${s.currentPath}/$name"

        viewModelScope.launch(Dispatchers.IO) {
            val rc = runCatching { engine.createDirectory(handle, folderPath) }.getOrDefault(VeraCryptEngine.ERR_FS)
            refreshNow()
            notifications.notify(
                if (rc == VeraCryptEngine.ERR_OK) InAppNotification.FolderCreated(name)
                else InAppNotification.ReadOnlyError)
        }
    }

    /**
     * Makes an empty text document in the folder on screen.
     *
     * Written through [VeraCryptEngine.writeAt] rather than `writeFile`: an empty array there
     * touches a file into existence on both filesystems, and - unlike the truncating write an
     * import uses - it cannot empty a file that turns out to hold the name already.
     *
     * The name is checked against the directory as it is on disk rather than against the
     * listing on screen, and case-insensitively, because FAT and exFAT do not tell "Notes.txt"
     * from "notes.txt" - there the second name opens the first file. The sheet refuses a clash
     * while it is being typed, so reaching this is the race, and the answer to it is to make
     * nothing rather than to invent another name.
     */
    fun createTextDocument(name: String, onCreated: (path: String, name: String) -> Unit = { _, _ -> }) {
        val s = _state.value
        if (s.isReadOnly) {
            notifications.notify(InAppNotification.ReadOnlyError)
            return
        }
        val handle = repo.getContainerHandle(s.containerId) ?: return
        val path = if (s.currentPath == "/") "/$name" else "${s.currentPath}/$name"

        viewModelScope.launch(Dispatchers.IO) {
            val taken = runCatching { engine.listFilesOrNull(handle, s.currentPath) }
                .getOrNull()?.any { it.name.equals(name, ignoreCase = true) } ?: false
            if (taken) {
                notifications.notify(InAppNotification.NameTaken(name))
                return@launch
            }
            val rc = runCatching { engine.writeAt(handle, path, ByteArray(0), 0L) }
                .getOrDefault(VeraCryptEngine.ERR_FS)
            refreshNow()
            notifications.notify(
                if (rc == VeraCryptEngine.ERR_OK) InAppNotification.DocumentCreated(name)
                else InAppNotification.ReadOnlyError)
            if (rc == VeraCryptEngine.ERR_OK) {
                withContext(Dispatchers.Main) { onCreated(path, name) }
            }
        }
    }

    fun renameFile(file: NativeFileInfo, newName: String, onResult: (Boolean) -> Unit) {
        if (_state.value.isReadOnly) { onResult(false); return }
        val s = _state.value
        val handle = repo.getContainerHandle(s.containerId) ?: return
        val dir = file.path.substringBeforeLast("/", "")
        val ext = file.name.substringAfterLast(".", "")
        // Folders have no extension to preserve: re-appending one would turn
        // "photos.2026" renamed to "archive" into "archive.2026".
        val finalName = when {
            file.isDirectory      -> newName
            newName.contains('.') -> newName
            ext.isNotEmpty()      -> "$newName.$ext"
            else                  -> newName
        }
        val newPath = if (dir.isEmpty() || dir == "") "/$finalName" else "$dir/$finalName"

        viewModelScope.launch(Dispatchers.IO) {
            val result = runCatching { engine.renameFile(handle, file.path, newPath) }.getOrDefault(VeraCryptEngine.ERR_FS)
            val success = result == VeraCryptEngine.ERR_OK
            if (success) {
                // The Gallery's Room row and the thumbnail cache are keyed by the file's
                // path, so a rename has to move them too - otherwise the media viewer shows
                // the old name and a placeholder until the container is remounted. The disk
                // rename already succeeded, so a hiccup syncing the index must not crash or
                // block the result - at worst it falls back to the old remount behaviour.
                runCatching {
                    if (file.isDirectory) renameDirectoryMedia(s.containerId, file.path, newPath)
                    else                  renameFileMedia(s.containerId, file.path, newPath, finalName)
                }
                refreshNow()
                notifications.notify(InAppNotification.FileRenamed(finalName))
            }
            withContext(Dispatchers.Main) { onResult(success) }
        }
    }

    fun importFiles(context: Context, uris: List<android.net.Uri>, deleteAfterImport: Boolean = false) {
        if (refuseIfLocked()) return
        val s = _state.value
        if (s.isReadOnly) {
            notifications.notify(InAppNotification.ReadOnlyError)
            return
        }
        val handle = repo.getContainerHandle(s.containerId) ?: return

        viewModelScope.launch(Dispatchers.IO) {
            /* Asked once, up front, and kept: the same query answers the bar for each file
               and the total for the batch, instead of being run twice per file. */
            val declaredSizes = uris.map { uriSize(context, it) }
            beginOperation(
                OperationKind.IMPORT,
                destination = folderName(s.currentPath),
                total       = uris.size,
                bytesTotal  = if (declaredSizes.any { it <= 0L }) 0L else declaredSizes.sum()
            )
            beginConflictTracking(ConflictScope.IMPORT)
            var count = 0
            var skipped = 0
            /* Files this import could not write. The banner names the cause; the sheet has
             * to say how many, and "at least one" is not a count (#158). */
            var failedFiles = 0
            /** True once the user has stopped it: what is already in stays, the rest is
             *  never started, and none of it is reported as a failure. */
            var stopped = false
            var hiddenProtected = false
            /* Null while everything is fine; set to the first failing native
               code so the banner can say what actually went wrong (#114). */
            var failureCode: Int? = null
            /* Sources it was asked to delete and could not, so the user hears of it. */
            var originalsKept = 0
            val chunkSize = 1 * 1024 * 1024
            val importedMedia = mutableListOf<Pair<String, Long>>()
            for ((index, uri) in uris.withIndex()) {
                if (hiddenProtected || failureCode != null) break
                if (cancelRequested()) { stopped = true; break }
                try {
                    val rawName = getFileNameFromUri(context, uri) ?: continue
                    val original = File(rawName).name.ifEmpty { continue }
                    /* May wait here for an answer about a name already taken (#157). */
                    val name = nameToWrite(handle, s.currentPath, original)
                    if (name == null) { skipped++; continue }
                    val destPath = buildDestinationPath(s.currentPath, name)
                    val declaredSize = declaredSizes[index]
                    operationItem(name, declaredSize, index + 1)
                    var fileOk = false
                    var fileSize = 0L
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        var offset = 0L
                        val buffer = ByteArray(chunkSize)
                        var read: Int = 0
                        var done = false
                        while (!done && input.read(buffer).also { read = it } != -1) {
                            /* Asked before the write, so a Yes takes effect before another
                               chunk lands rather than after it. */
                            if (cancelRequested()) {
                                stopped = true
                                /* The source is still outside, so half a file in the vault
                                   is worth nothing and looks whole. It goes. */
                                runCatching { engine.deleteFile(handle, destPath) }
                                fileOk = false
                                done = true
                                break
                            }
                            val rc = engine.writeFile(handle, destPath, buffer.copyOf(read), offset)
                            when {
                                rc == VeraCryptEngine.ERR_HIDDEN_BOUNDARY -> {
                                    hiddenProtected = true
                                    failedFiles++
                                    runCatching { engine.deleteFile(handle, destPath) }
                                    done = true
                                }
                                rc != VeraCryptEngine.ERR_OK -> {
                                    failureCode = rc
                                    failedFiles++
                                    runCatching { engine.deleteFile(handle, destPath) }
                                    done = true
                                }
                                else -> {
                                    offset += read
                                    fileOk = true
                                    operationBytes(offset)
                                }
                            }
                        }
                        /* Nothing to write is nothing written: an empty file was counted as
                           imported and never made. */
                        if (offset == 0L && !done) {
                            val rc = makeEmpty(handle, destPath)
                            if (rc == VeraCryptEngine.ERR_OK) fileOk = true
                            else { failureCode = rc; failedFiles++ }
                        }
                        fileSize = offset
                    }
                    if (!hiddenProtected && failureCode == null && !stopped) {
                        count++
                        if (fileOk) {
                            val srcTime = FileUtils.uriLastModified(context, uri)
                            if (srcTime > 0L)
                                runCatching { engine.setFileTime(handle, destPath, srcTime) }
                        }
                        val ext = name.substringAfterLast('.', "").lowercase()
                        if (ext in MediaExtensions.IMAGE || ext in MediaExtensions.VIDEO) {
                            importedMedia.add(Pair(destPath, fileSize))
                        }
                        if (deleteAfterImport && fileOk) {
                            val gone = runCatching { DocumentsContract.deleteDocument(context.contentResolver, uri) }
                                .getOrDefault(false)
                            if (!gone) originalsKept++
                        }
                    }
                } catch (_: Exception) { }
            }
            refreshNow()
            finishOperation(done = count, skipped = skipped, failed = failedFiles)
            notifyResult(when {
                stopped              -> InAppNotification.ImportCancelled(count)
                hiddenProtected      -> InAppNotification.HiddenVolumeWriteProtection
                failureCode != null  -> InAppNotification.ImportFailed(importFailureReason(failureCode))
                count > 0            -> InAppNotification.FilesImported(count, skipped, originalsKept)
                skipped > 0          -> InAppNotification.FilesImported(0, skipped)
                else                 -> null
            })
            /* A stop or a failure has its own banner, which has no room for this, and the
               files already in may have left originals that were to be deleted. */
            if (originalsKept > 0 && (stopped || hiddenProtected || failureCode != null))
                notifications.notify(InAppNotification.FilesImported(count, skipped, originalsKept))
            /* What did land is indexed even when the rest was stopped: those files are in
               the vault and the gallery has to know about them. */
            if (importedMedia.isNotEmpty()) {
                indexAndThumbnail(handle, s.containerId, importedMedia)
            }
        }
    }

    fun importFolder(context: Context, treeUri: android.net.Uri, deleteAfterImport: Boolean = false) {
        if (refuseIfLocked()) return
        val s = _state.value
        if (s.isReadOnly) {
            notifications.notify(InAppNotification.ReadOnlyError)
            return
        }
        val handle = repo.getContainerHandle(s.containerId) ?: return

        viewModelScope.launch(Dispatchers.IO) {
            beginOperation(OperationKind.IMPORT, destination = folderName(s.currentPath),
                           preparing = true)
            beginConflictTracking(ConflictScope.IMPORT)

            val rootDocId  = DocumentsContract.getTreeDocumentId(treeUri)
            val rootDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            val folderName = context.contentResolver.query(
                rootDocUri,
                arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                null, null, null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
                ?: rootDocId.substringAfterLast('/')

            /* Measured before a byte is written, so the rest of it looks like an import of
               files: a position in the batch, a percentage, a speed and a time left. The
               walk costs one cursor per folder and nothing is written during it. */
            val counted = countTree(context, treeUri, rootDocId)
            operationCounted(
                files   = counted.files,
                folders = counted.folders,
                bytes   = if (counted.sizesKnown) counted.bytes else 0L
            )

            val destPath = buildDestinationPath(s.currentPath, folderName)
            runCatching { engine.createDirectory(handle, destPath) }

            val importedMedia = mutableListOf<Pair<String, Long>>()
            val result = importFolderRecursive(context, handle, treeUri, rootDocId, destPath, importedMedia)
            val (count, skipped, hiddenProtected, failureCode, failedFiles) = result

            /* Read before finishOperation clears it. A stopped import must not take the
               source folder with it: most of it never came in. */
            val stopped = operationCancelled.value

            /* The folder goes as one, with whatever is in it, so it goes only when all of that
               came in. A name answered with Skip used to be deleted along with the rest. */
            val folderKept = deleteAfterImport && !stopped && !(result.complete &&
                runCatching { DocumentsContract.deleteDocument(context.contentResolver, rootDocUri) }.getOrDefault(false))

            refreshNow()
            finishOperation(done = count, skipped = skipped, failed = failedFiles)
            notifyResult(when {
                stopped              -> InAppNotification.ImportCancelled(count)
                hiddenProtected      -> InAppNotification.HiddenVolumeWriteProtection
                failureCode != null  -> InAppNotification.ImportFailed(importFailureReason(failureCode))
                count > 0            -> InAppNotification.FilesImported(count, skipped, if (folderKept) 1 else 0)
                skipped > 0          -> InAppNotification.FilesImported(0, skipped, if (folderKept) 1 else 0)
                else                 -> null
            })
            if (importedMedia.isNotEmpty()) {
                indexAndThumbnail(handle, s.containerId, importedMedia)
            }
        }
    }

    /**
     * Turns the native write error into the reason the banner reports.
     *
     * Every failure used to be shown as "not enough space in the vault", which
     * is the one thing the code path could not actually distinguish (#114).
     * ERR_FILE stays UNKNOWN on purpose: it covers an unopenable path, a name
     * FatFs rejects and a stale handle, which have nothing useful in common to
     * tell the user.
     */
    private fun importFailureReason(code: Int): ImportFailureReason = when (code) {
        VeraCryptEngine.ERR_DIR_FULL       -> ImportFailureReason.DIRECTORY_FULL
        VeraCryptEngine.ERR_NO_SPACE       -> ImportFailureReason.NO_SPACE
        VeraCryptEngine.ERR_TOO_FRAGMENTED -> ImportFailureReason.TOO_FRAGMENTED
        VeraCryptEngine.ERR_READ_ONLY      -> ImportFailureReason.READ_ONLY
        else                               -> ImportFailureReason.UNKNOWN
    }

    // Reduces an untrusted SAF display name to a bare filename, rejecting empty,
    // "." and ".." so it can never be used to climb out of the destination folder.
    private fun sanitizeEntryName(name: String): String? =
        File(name).name.takeUnless { it.isEmpty() || it == "." || it == ".." }

    /** An empty file at [path], whether or not one with content is there to be replaced. */
    private fun makeEmpty(handle: Long, path: String): Int {
        if (engine.emptyFile(handle, path) == VeraCryptEngine.ERR_OK) return VeraCryptEngine.ERR_OK
        return engine.writeAt(handle, path, ByteArray(0), 0L)
    }

    /* More than a Triple should carry. [failed] counts the files that could not be written,
     * which the details sheet reports; [failureCode] is the first cause, which the banner
     * names (#158). [leftOut] counts what never came in without being either of those: a
     * child with no usable name, a file that would not open, a subfolder that would not list. */
    private data class FolderImport(
        val count: Int,
        val skipped: Int,
        val hiddenProtected: Boolean,
        val failureCode: Int?,
        val failed: Int,
        val leftOut: Int
    ) {
        /** Everything the folder holds is in the vault, so nothing is lost with the folder. */
        val complete: Boolean
            get() = count > 0 && skipped == 0 && failed == 0 && leftOut == 0 &&
                !hiddenProtected && failureCode == null
    }

    /** What a folder holds, measured before anything is written. */
    private data class TreeCount(val files: Int, val folders: Int, val bytes: Long, val sizesKnown: Boolean)

    /**
     * Walks the tree without writing anything, so the import that follows can say "file 7 of
     * 340" instead of running a bar that means nothing (#158).
     *
     * One cursor per folder, the same query the import itself uses. A provider that will not
     * declare a size costs the byte total but not the count: [TreeCount.sizesKnown] says
     * which of the two can be trusted.
     */
    private fun countTree(context: Context, treeUri: android.net.Uri, docId: String): TreeCount {
        var files = 0
        var folders = 0
        var bytes = 0L
        var sizesKnown = true
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        context.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_MIME_TYPE,
                DocumentsContract.Document.COLUMN_SIZE
            ),
            null, null, null
        )?.use { cursor ->
            val idCol   = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            while (cursor.moveToNext()) {
                val childId   = cursor.getString(idCol) ?: continue
                val childMime = cursor.getString(mimeCol) ?: continue
                if (childMime == DocumentsContract.Document.MIME_TYPE_DIR) {
                    folders++
                    val sub = countTree(context, treeUri, childId)
                    files   += sub.files
                    folders += sub.folders
                    bytes   += sub.bytes
                    if (!sub.sizesKnown) sizesKnown = false
                } else {
                    files++
                    val size = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else -1L
                    if (size < 0L) sizesKnown = false else bytes += size
                }
            }
        }
        return TreeCount(files, folders, bytes, sizesKnown)
    }

    private suspend fun importFolderRecursive(
        context: Context,
        handle: Long,
        treeUri: android.net.Uri,
        docId: String,
        destPath: String,
        importedMedia: MutableList<Pair<String, Long>> = mutableListOf()
    ): FolderImport {
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
        val projection  = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            // Asked for here rather than queried per file: the listing already costs one
            // cursor, the size is what lets the bar show a position, and the modification
            // time is the date the copy has to be stamped back to (#154).
            DocumentsContract.Document.COLUMN_SIZE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED
        )
        var count           = 0
        var skipped         = 0
        var failed          = 0
        var leftOut         = 0
        var stopped         = false
        var hiddenProtected = false
        /* First failing native code, or null while everything succeeded. */
        var failureCode: Int? = null
        val chunkSize       = 1 * 1024 * 1024

        val children = context.contentResolver.query(childrenUri, projection, null, null, null)
        if (children == null) leftOut++
        children?.use { cursor ->
            val idCol   = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeCol = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_MIME_TYPE)
            val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)
            val timeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)

            while (cursor.moveToNext() && !hiddenProtected && failureCode == null && !stopped) {
                if (cancelRequested()) { stopped = true; break }
                val childDocId  = cursor.getString(idCol)
                val childName   = cursor.getString(nameCol)
                val childMime   = cursor.getString(mimeCol)
                if (childDocId == null || childName == null || childMime == null) { leftOut++; continue }
                // Strip any path components a hostile DocumentsProvider might smuggle in
                // COLUMN_DISPLAY_NAME before using it as an in-vault path (defense-in-depth;
                // the single-file import path sanitizes the same way).
                val safeName    = sanitizeEntryName(childName)
                if (safeName == null) { leftOut++; continue }

                try {
                    if (childMime == DocumentsContract.Document.MIME_TYPE_DIR) {
                        /* A folder that is already there is merged into, not asked about. */
                        val childDest = buildDestinationPath(destPath, safeName)
                        runCatching { engine.createDirectory(handle, childDest) }
                        val sub =
                            importFolderRecursive(context, handle, treeUri, childDocId, childDest, importedMedia)
                        count += sub.count
                        skipped += sub.skipped
                        failed += sub.failed
                        leftOut += sub.leftOut
                        if (sub.hiddenProtected) hiddenProtected = true
                        if (sub.failureCode != null) failureCode = sub.failureCode
                    } else {
                        /* May wait here for an answer about a name already taken (#157). */
                        val writeName = nameToWrite(handle, destPath, safeName)
                        if (writeName == null) { skipped++; continue }
                        val childDest = buildDestinationPath(destPath, writeName)
                        val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childDocId)
                        val childSize = if (sizeCol >= 0 && !cursor.isNull(sizeCol))
                            cursor.getLong(sizeCol) else 0L
                        val childMtime = if (timeCol >= 0 && !cursor.isNull(timeCol))
                            cursor.getLong(timeCol) else 0L
                        /* The position comes from the running count rather than from an
                           index into a list: the walk finds its files one at a time, and the
                           batch it is counting against was measured before it started. */
                        operationNextItem(safeName, childSize)
                        var childFileSize = 0L
                        val stream = context.contentResolver.openInputStream(childUri)
                        if (stream == null) { leftOut++; continue }
                        stream.use { input ->
                            var offset = 0L
                            val buffer = ByteArray(chunkSize)
                            var read = 0
                            var done = false
                            while (!done && input.read(buffer).also { read = it } != -1) {
                                if (cancelRequested()) {
                                    stopped = true
                                    runCatching { engine.deleteFile(handle, childDest) }
                                    done = true
                                    break
                                }
                                val rc = engine.writeFile(handle, childDest, buffer.copyOf(read), offset)
                                when {
                                    rc == VeraCryptEngine.ERR_HIDDEN_BOUNDARY -> {
                                        hiddenProtected = true
                                        failed++
                                        runCatching { engine.deleteFile(handle, childDest) }
                                        done = true
                                    }
                                    rc != VeraCryptEngine.ERR_OK -> {
                                        failureCode = rc
                                        failed++
                                        runCatching { engine.deleteFile(handle, childDest) }
                                        done = true
                                    }
                                    else -> {
                                        offset += read
                                        operationBytes(offset)
                                    }
                                }
                            }
                            if (offset == 0L && !done) {
                                val rc = makeEmpty(handle, childDest)
                                if (rc != VeraCryptEngine.ERR_OK) { failureCode = rc; failed++ }
                            }
                            childFileSize = offset
                        }
                        if (!hiddenProtected && failureCode == null && !stopped) {
                            count++
                            if (childMtime > 0L)
                                runCatching { engine.setFileTime(handle, childDest, childMtime) }
                            val ext = childName.substringAfterLast('.', "").lowercase()
                            if (ext in MediaExtensions.IMAGE || ext in MediaExtensions.VIDEO) {
                                importedMedia.add(Pair(childDest, childFileSize))
                            }
                        }
                    }
                } catch (_: Exception) { failureCode = VeraCryptEngine.ERR_FS }
            }
        }
        return FolderImport(count, skipped, hiddenProtected, failureCode, failed, leftOut)
    }

    /**
     * What one export produced. A count on its own cannot describe an export out of
     * an ext4 vault: a link lives inside the vault and there is nowhere outside to
     * put one, so some items land as something other than themselves and some
     * cannot land at all (#167).
     *
     * [exported] counts the picked items that produced something, as it always did -
     * a folder is one of them. [skipped] counts items at any depth there was nothing
     * to write for. [duplicates] counts files written out more than once, which is
     * what a second name for one file has to become outside the vault.
     */
    private class ExportTally {
        var exported = 0
        var skipped  = 0
        /** Items that did not come out whole: a read that stopped short, or nothing
         *  written at all. What did come out is kept, named ".part" (#170). */
        var failed   = 0
        private val written    = HashSet<Long>()
        private val duplicated = HashSet<Long>()

        /** How many distinct files left as more than one copy, not how many extra writes. */
        val duplicates: Int get() = duplicated.size

        /** Once per file actually written, at any depth. Inode 0 means the filesystem
         *  cannot tell two entries apart - FAT and exFAT - so nothing is claimed there. */
        fun noteWritten(inode: Long) {
            if (inode > 0L && !written.add(inode)) duplicated.add(inode)
        }
    }

    fun exportSelected(context: Context, treeUri: android.net.Uri) {
        if (refuseIfLocked()) return
        val s = _state.value
        val handle = repo.getContainerHandle(s.containerId) ?: return
        val toExport = s.selectedItems.mapNotNull { path -> s.files.find { it.path == path } }

        viewModelScope.launch(Dispatchers.IO) {
            beginOperation(
                OperationKind.EXPORT,
                destination = treeDocName(context, treeUri),
                total       = toExport.size,
                bytesTotal  = if (toExport.any { it.isDirectory }) 0L else toExport.sumOf { it.size }
            )
            val tally = ExportTally()
            val treeDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val treeDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, treeDocId)
            for ((fileIndex, file) in toExport.withIndex()) {
                try {
                    operationItem(file.name, if (file.isDirectory) 0L else file.size, fileIndex + 1)
                    when {
                        /*
                         * Nothing behind it to write. Both used to be created outside as
                         * an empty file under the item's own name and counted as
                         * exported, which is the worst of the answers available: the
                         * user is told the item left the vault and what they have is
                         * zero bytes (#167).
                         */
                        file.isSpecial || (file.isSymlink && file.linkBroken) -> tally.skipped++

                        /*
                         * A folder, or a link to one. SAF has no notion of a link, so
                         * the only thing that can leave is what the link leads to,
                         * written out under the link's own name - which is what the
                         * user sees when they open it here.
                         */
                        file.opensAsDirectory -> {
                            val failedBefore = tally.failed
                            val ok = exportDirectoryRecursive(
                                context, handle, file.path, treeDocUri, file.name,
                                tally, setOf(file.inode)
                            )
                            /* The walk counts what failed inside it, so a folder that lost
                               one file is not counted again here - only one that could not
                               be created or listed at all. */
                            if (ok) tally.exported++
                            else if (tally.failed == failedBefore) tally.failed++
                        }

                        else -> {
                            val ok = exportOneFile(
                                context, handle, file.path, file.size, file.name, treeDocUri
                            )
                            if (ok) {
                                tally.noteWritten(file.inode)
                                tally.exported++
                            } else {
                                tally.failed++
                            }
                        }
                    }
                } catch (_: Exception) { }
            }
            /* Debug builds say what the walk decided, so a device pass has something to
             * check the banner against - what a link became is invisible once it is
             * outside the vault. Counts only, never a name. */
            if (zip.arcanum.BuildConfig.DEBUG)
                android.util.Log.d("ArcanumExport", "exported=${tally.exported} " +
                    "skipped=${tally.skipped} duplicates=${tally.duplicates} " +
                    "failed=${tally.failed}")
            exitSelectionMode()
            finishOperation(done = tally.exported, skipped = tally.skipped, failed = tally.failed)
            /* Reported even when nothing landed: an export of one dead link used to end in
             * silence, and silence after an operation reads as success. */
            notifyResult(
                if (tally.exported > 0 || tally.skipped > 0 || tally.failed > 0)
                    InAppNotification.FilesExported(
                        tally.exported, tally.skipped, tally.duplicates, tally.failed)
                else null)
        }
    }

    /** The last part of a path, in words, for saying where something is going. */
    private fun folderName(path: String): String =
        path.trimEnd('/').substringAfterLast('/').ifEmpty { "/" }

    /** The name of the folder a tree URI points at, falling back to nothing rather than
     *  to a document id, which is not a place anyone recognises. */
    private fun treeDocName(context: Context, treeUri: android.net.Uri): String =
        runCatching {
            val docId  = DocumentsContract.getTreeDocumentId(treeUri)
            val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
            context.contentResolver.query(
                docUri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null
            )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        }.getOrNull() ?: ""

    // ── Operation progress (#158) ─────────────────────────────────────────
    // Six operations, one model. Each says what it is starting, what item it is on, how
    // many bytes of that item have moved, and how it ended.

    /*
     * Cancelling an import (#158). Two flags rather than one, because the question is asked
     * with the work still running: while the dialog is up the loop parks between chunks, so
     * nothing more is written under someone who is deciding whether to stop. A dialog closed
     * without an answer is a No, and the loop carries on where it parked.
     *
     * Checked between chunks, never inside a write: a half-written chunk is not something
     * the vault should have to think about.
     */
    private val operationPaused    = MutableStateFlow(false)
    private val operationCancelled = MutableStateFlow(false)

    fun pauseOperation()  { operationPaused.value = true }
    fun resumeOperation() { operationPaused.value = false }

    fun cancelOperation() {
        operationCancelled.value = true
        // Released so the loop can wake and see the flag it is being cancelled by.
        operationPaused.value = false
    }

    /** Parks while the user decides, then says whether the work should stop. */
    private suspend fun cancelRequested(): Boolean {
        if (operationPaused.value) operationPaused.first { !it }
        return operationCancelled.value
    }

    private fun beginOperation(
        kind: OperationKind,
        destination: String,
        total: Int = 0,
        bytesTotal: Long = 0L,
        preparing: Boolean = false
    ) {
        operationPaused.value    = false
        operationCancelled.value = false
        _state.update { it.copy(
            isOperationInProgress = true,
            operation = OperationProgress(
                kind        = kind,
                destination = destination,
                total       = total,
                bytesTotal  = bytesTotal,
                preparing   = preparing,
                startedAtMs = android.os.SystemClock.elapsedRealtime()
            )
        ) }
    }

    /** Moving on to the next item: its bytes are added to the batch, and the count moves. */
    private fun operationItem(name: String, size: Long, index: Int) {
        _state.update { st ->
            val op = st.operation ?: return@update st
            st.copy(operation = op.copy(
                currentName = name,
                currentSize = size,
                currentDone = 0L,
                bytesDone   = op.bytesDone + op.currentDone,
                index       = index
            ))
        }
    }

    /** The batch turned out to hold this much. Ends the measuring phase. */
    private fun operationCounted(files: Int, folders: Int, bytes: Long) {
        _state.update { st ->
            val op = st.operation ?: return@update st
            st.copy(operation = op.copy(
                preparing  = false,
                total      = files,
                folders    = folders,
                bytesTotal = bytes
            ))
        }
    }

    /** Like [operationItem], for a walk that finds its items one at a time. */
    private fun operationNextItem(name: String, size: Long) {
        _state.update { st ->
            val op = st.operation ?: return@update st
            st.copy(operation = op.copy(
                currentName = name,
                currentSize = size,
                currentDone = 0L,
                bytesDone   = op.bytesDone + op.currentDone,
                index       = op.index + 1
            ))
        }
    }

    private fun operationBytes(doneInCurrent: Long) {
        _state.update { st ->
            val op = st.operation ?: return@update st
            st.copy(operation = op.copy(currentDone = doneInCurrent))
        }
    }

    private fun operationTally(skipped: Int = 0, failed: Int = 0, leftBehind: Int = 0) {
        _state.update { st ->
            val op = st.operation ?: return@update st
            st.copy(operation = op.copy(
                skipped    = op.skipped + skipped,
                failed     = op.failed + failed,
                leftBehind = op.leftBehind + leftBehind
            ))
        }
    }

    /**
     * The operation is over. The progress survives it, because the sheet stays open and
     * turns into the result - see [OperationProgress.finished]. It is dropped when the
     * sheet is closed, or when the next operation starts.
     */
    private fun finishOperation(done: Int, skipped: Int = 0, failed: Int = 0, leftBehind: Int = 0) {
        val wasCancelled = operationCancelled.value
        operationPaused.value    = false
        operationCancelled.value = false
        _state.update { st ->
            val op = st.operation ?: return@update st.copy(isOperationInProgress = false)
            st.copy(
                isOperationInProgress = false,
                operationMessage      = null,
                operation = op.copy(
                    finished   = true,
                    cancelled  = wasCancelled,
                    done       = done,
                    skipped    = skipped,
                    failed     = failed,
                    leftBehind = leftBehind,
                    bytesDone  = op.bytesDone + op.currentDone,
                    currentDone = 0L,
                    currentSize = 0L,
                    currentName = "",
                    endedAtMs  = android.os.SystemClock.elapsedRealtime()
                )
            )
        }
    }

    /** The user closed the details of an operation that has ended. */
    fun clearFinishedOperation() {
        _state.update { st ->
            if (st.operation?.finished == true) st.copy(operation = null) else st
        }
    }

    /** Results are optional: an operation that did nothing worth reporting says nothing. */
    private fun notifyResult(notification: InAppNotification?) {
        if (notification == null) return
        // Stamped on the operation first: the tap can arrive as soon as the banner is up.
        _state.update { st ->
            val op = st.operation ?: return@update st
            st.copy(operation = op.copy(result = notification))
        }
        notifications.notify(notification)
    }

    // ── Private helpers ───────────────────────────────────────────────────

    /**
     * What a copy or a move could not carry. [leftBehind] is what it could not take at
     * all - a link going where nothing can hold one, a special file (#168). [refused] is
     * what the user chose to leave alone when its name was already taken (#169), counted
     * here rather than beside each caller because a folder walk meets those names too.
     */
    private class CarryTally {
        var leftBehind = 0
        var refused    = 0
    }

    /** What carrying one entry came to. */
    private enum class Carried { DONE, LEFT_BEHIND, FAILED }

    /** The facts about an entry that decide how it can be carried, from either side. */
    private class EntryKind(
        val isSymlink: Boolean,
        val isSpecial: Boolean,
        val linkTarget: String?,
        val linkBroken: Boolean,
        val opensAsDirectory: Boolean
    ) {
        constructor(f: NativeFileInfo) : this(
            f.isSymlink, f.isSpecial, f.linkTarget, f.linkBroken, f.opensAsDirectory)
    }

    /**
     * Carries a link or a special file - the two things a plain read cannot move.
     * Returns null for an ordinary file or folder, which the caller carries its own way.
     *
     * One sentence decides all of it: a link stays a link inside the vault it lives in,
     * and cannot be one anywhere else. What used to happen instead was that a folder
     * link went down the file branch, read back empty, and landed as a 0 byte file under
     * the link's name - and a cut deleted the link afterwards (#168).
     *
     * - a special file (FIFO, socket, device node) is left where it is wherever it was
     *   going: nothing here can create one, and reading it gives nothing
     * - moved inside its own vault, it is a rename - the entry changes folder and not one
     *   byte is read or written, which is also the only form that keeps a file with two
     *   names one file
     * - copied inside its own vault, the link is written again with the same target, dead
     *   ones included: a link that leads nowhere copies as a link that leads nowhere
     * - copied into another vault, or onto FAT, it becomes what it leads to, which is the
     *   answer export gives for the same reason. A dead one has nothing to become and is
     *   left where it is
     * - MOVED where it cannot stay a link, it is left where it is rather than converted.
     *   Turning it into a copy and then deleting it is precisely the fault being fixed
     */
    private suspend fun carryOddEntry(
        entry: EntryKind,
        srcHandle: Long, srcPath: String,
        destHandle: Long, destPath: String,
        sameVault: Boolean,
        isMove: Boolean,
        tally: CarryTally
    ): Carried? {
        if (entry.isSpecial) { tally.leftBehind++; return Carried.LEFT_BEHIND }
        if (!entry.isSymlink) return null

        if (sameVault) {
            val rc = if (isMove) {
                runCatching { engine.renameFile(srcHandle, srcPath, destPath) }
                    .getOrDefault(VeraCryptEngine.ERR_FS)
            } else {
                val target = entry.linkTarget ?: return Carried.FAILED
                runCatching { engine.createSymlink(destHandle, destPath, target) }
                    .getOrDefault(VeraCryptEngine.ERR_FS)
            }
            return if (rc == VeraCryptEngine.ERR_OK) Carried.DONE else Carried.FAILED
        }

        if (isMove || entry.linkBroken) { tally.leftBehind++; return Carried.LEFT_BEHIND }

        if (entry.opensAsDirectory) {
            val ok = copyDirectoryRecursive(srcHandle, srcPath, destHandle, destPath, tally)
            return if (ok) Carried.DONE else Carried.FAILED
        }
        /* A link to a file, going somewhere that cannot hold a link: reading it follows
           it, so the caller's ordinary file copy already writes out the file itself. */
        return null
    }

    /** The original goes only once every byte of it is in the other vault. */
    private fun moveFile(
        srcHandle: Long, srcPath: String,
        destHandle: Long, destPath: String,
        fileSize: Long
    ): Boolean {
        if (!copyWhole(srcHandle, srcPath, destHandle, destPath, fileSize)) return false
        runCatching { engine.deleteFile(srcHandle, srcPath) }
        return true
    }

    /** One file, vault to vault: all of it, or nothing left where it was going. */
    private fun copyWhole(
        srcHandle: Long, srcPath: String,
        destHandle: Long, destPath: String,
        size: Long,
        onBytes: (Long) -> Unit = {}
    ): Boolean {
        val whole = runCatching {
            VaultFileCopy.copy(
                size        = size,
                onBytes     = onBytes,
                createEmpty = { engine.writeAt(destHandle, destPath, ByteArray(0), 0L) },
                read        = { offset, length -> engine.readFile(srcHandle, srcPath, offset, length) },
                write       = { chunk, offset -> engine.writeFile(destHandle, destPath, chunk, offset) }
            )
        }.getOrDefault(false)
        if (!whole) runCatching { engine.deleteFile(destHandle, destPath) }
        return whole
    }

    /**
     * The picked items as the vault has them now, by path. What picked them may be out of
     * date: the gallery goes by its index, and another app writing a photo over SAF does not
     * update that, so its size there can be the old one (#206).
     */
    private fun liveEntries(handle: Long, items: List<NativeFileInfo>): Map<String, NativeFileInfo> =
        items.map { it.path.substringBeforeLast('/').ifEmpty { "/" } }.distinct()
            .flatMap { dir -> runCatching { engine.listFilesOrNull(handle, dir)?.toList() }.getOrNull().orEmpty() }
            .associateBy { it.path }

    /**
     * Writes one file out through SAF. Shared by the picked items and by the walk, so
     * a link found inside a folder leaves exactly as one picked by hand does.
     *
     * [size] is the size of what will be read, which for a link is its target's rather
     * than the length of the path it holds.
     */
    private suspend fun exportOneFile(
        context: Context,
        handle: Long,
        srcPath: String,
        size: Long,
        name: String,
        parentDocUri: android.net.Uri
    ): Boolean {
        val docUri = DocumentsContract.createDocument(
            context.contentResolver, parentDocUri, getMimeType(name), name
        ) ?: return false
        val out = context.contentResolver.openOutputStream(docUri) ?: return false
        val chunkSize = 1 * 1024 * 1024
        var written = 0L
        var chunks  = 0
        var lastLen = -1
        out.use { stream ->
            while (written < size) {
                /*
                 * The one caller allowed to read what it can rather than nothing at all
                 * (#173). An export is how a vault in trouble is emptied, so a file
                 * whose last part is unreachable should still give up the rest - and
                 * what comes out short is marked .part below, never passed off as whole.
                 */
                val chunk = engine.readFilePartial(handle, srcPath, written, chunkSize) ?: break
                stream.write(chunk)
                written += chunk.size
                chunks++
                lastLen = chunk.size
                if (chunk.size < chunkSize) break
            }
        }
        /* Counts only, never a name - the same rule the tally line follows. What it is
         * for: a short export is decided by these four numbers, and reading them off the
         * log is how the .part case was confirmed to be the file's readable part rather
         * than a coincidence of the right length (#170, #173). */
        if (zip.arcanum.BuildConfig.DEBUG)
            android.util.Log.d("ArcanumExport", "one file: size=$size written=$written " +
                "chunks=$chunks lastChunk=$lastLen chunkSize=$chunkSize")
        if (written >= size) return true

        /*
         * Fewer bytes out than the file holds - a read that failed, a read that came back
         * short, a stream that stopped. What landed is kept rather than deleted: if a vault
         * is going wrong an export is how the rest of it is rescued, and throwing away the
         * part that did come out would be the worst answer available. It cannot keep the
         * name of the whole file either, because nothing about a short file looks short, so
         * it is marked .part the way a half-finished download is (#170).
         */
        runCatching {
            DocumentsContract.renameDocument(context.contentResolver, docUri, "$name.part")
        }
        return false
    }

    /**
     * [ancestors] holds the inodes of the folders on the way here, this one included.
     */
    private suspend fun exportDirectoryRecursive(
        context: Context,
        handle: Long,
        srcPath: String,
        parentDocUri: android.net.Uri,
        dirName: String,
        tally: ExportTally,
        ancestors: Set<Long>
    ): Boolean {
        val dirUri = DocumentsContract.createDocument(
            context.contentResolver, parentDocUri,
            DocumentsContract.Document.MIME_TYPE_DIR, dirName
        ) ?: return false
        val entries = runCatching { engine.listFilesOrNull(handle, srcPath)?.toList() }.getOrNull()
            ?: return false
        var allOk = true
        for (entry in entries) {
            val entryPath = if (srcPath == "/") "/${entry.name}" else "$srcPath/${entry.name}"
            try {
                when {
                    entry.isSpecial || (entry.isSymlink && entry.linkBroken) -> tally.skipped++

                    entry.opensAsDirectory -> {
                        /*
                         * A folder link is followed like any other folder, since that is
                         * the only way what it holds can leave the vault. Following one
                         * that leads back into a folder already on the way here would
                         * copy that folder into itself until the storage or the stack
                         * gives out; a ring has to revisit a folder it is already
                         * inside, so refusing exactly that is enough to stop every one.
                         */
                        if (entry.inode > 0L && entry.inode in ancestors) {
                            tally.skipped++
                        } else {
                            val ok = exportDirectoryRecursive(
                                context, handle, entryPath, dirUri, entry.name,
                                tally, ancestors + entry.inode
                            )
                            if (!ok) allOk = false
                        }
                    }

                    else -> {
                        val ok = exportOneFile(
                            context, handle, entryPath, entry.size, entry.name, dirUri
                        )
                        if (ok) tally.noteWritten(entry.inode)
                        else { tally.failed++; allOk = false }
                    }
                }
            } catch (_: Exception) { allOk = false }
        }
        return allOk
    }

    private suspend fun copyDirectoryRecursive(
        srcHandle: Long, srcPath: String,
        destHandle: Long, destPath: String,
        tally: CarryTally
    ): Boolean {
        return try {
            runCatching { engine.createDirectory(destHandle, destPath) }
            val entries = engine.listFilesOrNull(srcHandle, srcPath)?.toList()
                ?: return false
            var allCopied = true
            val sameVault = srcHandle == destHandle
            for (entry in entries) {
                val srcEntry  = if (srcPath  == "/") "/${entry.name}" else "$srcPath/${entry.name}"
                /*
                 * A folder merges into one of the same name, so the names that clash are
                 * the ones inside it - and those are asked about exactly as an import
                 * asks about the files inside a folder it is merging (#157, #169). The
                 * answer given at the first clash covers the whole walk. Folders
                 * themselves are not asked about, at any depth: they merge.
                 */
                val choice = if (entry.isDirectory) NameChoice(entry.name, replacing = false)
                             else nameToWriteOrReplace(destHandle, destPath, entry.name)
                if (choice == null) { tally.refused++; continue }
                val destEntry = if (destPath == "/") "/${choice.name}" else "$destPath/${choice.name}"
                if (choice.replacing && !clearForReplace(destHandle, destPath, choice.name)) {
                    allCopied = false
                    continue
                }
                /* A link inside a folder is carried exactly as one picked by hand is. */
                val carried = carryOddEntry(
                    EntryKind(entry), srcHandle, srcEntry, destHandle, destEntry,
                    sameVault, isMove = false, tally = tally
                )
                if (carried != null) {
                    /* Left behind is not a failure of the copy: nothing was lost and the
                       tally has counted it. */
                    if (carried == Carried.FAILED) allCopied = false
                    continue
                }
                val copied = if (entry.opensAsDirectory) {
                    copyDirectoryRecursive(srcHandle, srcEntry, destHandle, destEntry, tally)
                } else {
                    copyWhole(srcHandle, srcEntry, destHandle, destEntry, entry.size)
                }
                if (!copied) allCopied = false
            }
            allCopied
        } catch (_: Exception) { false }
    }

    private suspend fun moveDirectoryRecursive(
        srcHandle: Long, srcPath: String,
        destHandle: Long, destPath: String,
        tally: CarryTally
    ): Boolean {
        return try {
            runCatching { engine.createDirectory(destHandle, destPath) }
            val entries = engine.listFilesOrNull(srcHandle, srcPath)?.toList()
                ?: return false
            var allMoved = true
            val sameVault = srcHandle == destHandle
            for (entry in entries) {
                val srcEntry  = if (srcPath  == "/") "/${entry.name}" else "$srcPath/${entry.name}"
                val choice = if (entry.isDirectory) NameChoice(entry.name, replacing = false)
                             else nameToWriteOrReplace(destHandle, destPath, entry.name)
                /* A name left alone is a file that did not move, so the source folder below
                   must survive with it still inside. */
                if (choice == null) { tally.refused++; allMoved = false; continue }
                val destEntry = if (destPath == "/") "/${choice.name}" else "$destPath/${choice.name}"
                if (choice.replacing && !clearForReplace(destHandle, destPath, choice.name)) {
                    allMoved = false
                    continue
                }
                val carried = carryOddEntry(
                    EntryKind(entry), srcHandle, srcEntry, destHandle, destEntry,
                    sameVault, isMove = true, tally = tally
                )
                if (carried != null) {
                    /* Here, unlike a copy, a link left behind DOES stop the move counting
                       as complete - that is what keeps the source folder below from being
                       deleted with the link still inside it. */
                    if (carried != Carried.DONE) allMoved = false
                    continue
                }
                val moved = if (entry.opensAsDirectory) {
                    moveDirectoryRecursive(srcHandle, srcEntry, destHandle, destEntry, tally)
                } else {
                    moveFile(srcHandle, srcEntry, destHandle, destEntry, entry.size)
                }
                if (!moved) allMoved = false
            }
            if (allMoved) runCatching { engine.deleteDirectory(srcHandle, srcPath) }
            allMoved
        } catch (_: Exception) { false }
    }

    fun refreshCurrentDirectory() {
        loadDirectory(_state.value.currentPath)
    }

    // Inline (suspending) refresh — use this inside operation coroutines so
    // the listing completes before the notification is set.
    private suspend fun refreshNow() {
        val s = _state.value
        val handle = repo.getContainerHandle(s.containerId) ?: return
        runCatching {
            val rawFiles = engine.listFilesOrNull(handle, s.currentPath)
                ?: return  // null = disk error, not empty dir
            _state.update { st ->
                // A search on screen is walked again below instead of being cut back to
                // this folder's matches.
                if (st.searchQuery.isNotBlank()) st.copy(rawFiles = rawFiles.toList())
                else st.copy(
                    rawFiles = rawFiles.toList(),
                    files    = applyFiltersAndSort(rawFiles.toList(), st.sortBy, st.sortAscending, st.showHidden, st.foldersFirst, "")
                )
            }
            _state.value.searchQuery.takeIf { it.isNotBlank() }?.let { startSearch(it) }
        }
    }

    private fun loadDirectory(path: String) {
        val containerId = _state.value.containerId
        val handle = repo.getContainerHandle(containerId) ?: run {
            _state.update { it.copy(isLoading = false, failure = Failure.VAULT_CLOSED) }
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            _state.update { it.copy(isLoading = true, failure = null) }
            try {
                val rawFiles = engine.listFilesOrNull(handle, path)
                if (rawFiles == null) {
                    _state.update { it.copy(isLoading = false, failure = Failure.CANNOT_READ) }
                    return@launch
                }
                val rawList = rawFiles.toList()
                _state.update { s ->
                    val searching = s.searchQuery.isNotBlank() && s.currentPath == path
                    s.copy(
                        rawFiles        = rawList,
                        files           = if (searching) s.files
                                          else applyFiltersAndSort(rawList, s.sortBy, s.sortAscending, s.showHidden, s.foldersFirst, s.searchQuery),
                        isLoading       = false,
                        currentPath     = path,
                        pathSegments    = buildPathSegments(path)
                    )
                }
                // A refresh of the folder being searched walks the search again (#151).
                _state.value.let { s -> if (s.searchQuery.isNotBlank() && s.currentPath == path) startSearch(s.searchQuery) }
            } catch (_: Exception) {
                _state.update { it.copy(isLoading = false, failure = Failure.CANNOT_READ) }
            }
        }
    }

    private fun applyFiltersAndSort(
        rawFiles: List<NativeFileInfo>,
        sortBy: SortBy,
        ascending: Boolean,
        showHidden: Boolean,
        foldersFirst: Boolean,
        query: String
    ): List<NativeFileInfo> {
        var result = rawFiles
        if (!showHidden) result = result.filter { !it.name.startsWith(".") }
        if (query.isNotBlank()) result = result.filter { it.name.contains(query, ignoreCase = true) }
        val comparator = comparatorFor(sortBy)
        result = if (ascending) result.sortedWith(comparator) else result.sortedWith(comparator.reversed())
        return if (foldersFirst) result.sortedWith(compareByDescending { it.isDirectory }) else result
    }

    private fun buildPathSegments(path: String): List<String> {
        if (path == "/") return listOf("/")
        return listOf("/") + path.split("/").filter { it.isNotEmpty() }
    }

    private fun buildDestinationPath(currentPath: String, fileName: String): String =
        if (currentPath == "/") "/$fileName" else "$currentPath/$fileName"

    private fun getFileNameFromUri(context: Context, uri: android.net.Uri): String? =
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && idx >= 0) cursor.getString(idx) else null
        } ?: uri.lastPathSegment

    /**
     * What the provider says the file is, in bytes, or 0 when it will not say. Only the
     * progress bar reads this, so an absent or nonsense size costs a bar without a
     * position rather than a wrong one - never a failed import.
     */
    private fun uriSize(context: Context, uri: android.net.Uri): Long =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    val idx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (cursor.moveToFirst() && idx >= 0 && !cursor.isNull(idx)) cursor.getLong(idx)
                    else 0L
                } ?: 0L
        }.getOrDefault(0L)

    fun getMimeType(fileName: String): String {
        val ext = fileName.substringAfterLast('.', "").lowercase()
        return when (ext) {
            "jpg", "jpeg" -> "image/jpeg"
            "png"         -> "image/png"
            "gif"         -> "image/gif"
            "webp"        -> "image/webp"
            "bmp"         -> "image/bmp"
            "mp4", "m4v"  -> "video/mp4"
            "mkv"         -> "video/x-matroska"
            "avi"         -> "video/avi"
            "mov"         -> "video/quicktime"
            "mp3"         -> "audio/mpeg"
            "m4a", "aac"  -> "audio/aac"
            "ogg"         -> "audio/ogg"
            "flac"        -> "audio/flac"
            "wav"         -> "audio/wav"
            "pdf"         -> "application/pdf"
            "doc", "docx" -> "application/msword"
            "xls", "xlsx" -> "application/vnd.ms-excel"
            "ppt", "pptx" -> "application/vnd.ms-powerpoint"
            "txt", "md"   -> "text/plain"
            "zip"         -> "application/zip"
            "rar"         -> "application/x-rar-compressed"
            "7z"          -> "application/x-7z-compressed"
            "json"        -> "application/json"
            "xml"         -> "application/xml"
            "html", "htm" -> "text/html"
            "apk"         -> "application/vnd.android.package-archive"
            else          -> "application/octet-stream"
        }
    }

    fun formatFileSize(bytes: Long): String = when {
        bytes < 1024L        -> "$bytes B"
        bytes < 1024L * 1024 -> "%.1f KB".format(bytes / 1024.0)
        bytes < 1024L * 1024 * 1024 -> "%.1f MB".format(bytes / (1024.0 * 1024))
        else -> "%.2f GB".format(bytes / (1024.0 * 1024 * 1024))
    }

    private fun savePrefs() {
        viewModelScope.launch {
            val s = _state.value
            prefs.edit { p ->
                p[FileBrowserPrefs.SORT_BY_KEY]       = s.sortBy.name
                p[FileBrowserPrefs.SORT_ASC_KEY]      = s.sortAscending
                p[FileBrowserPrefs.SHOW_HIDDEN_KEY]   = s.showHidden
                p[FileBrowserPrefs.FOLDERS_FIRST_KEY] = s.foldersFirst
                p[FileBrowserPrefs.VIEW_MODE_KEY]     = s.viewMode.name
            }
        }
    }

}
