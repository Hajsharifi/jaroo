package ir.jaroo.ui.category

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.db.entity.EmptyFolder
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.data.repo.EmptyFolderRepository
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.SettingsRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import ir.jaroo.scan.CategoryCatalog
import ir.jaroo.scan.FileKind
import ir.jaroo.scan.DuplicateReconciler
import ir.jaroo.scan.detect.FileCategory
import ir.jaroo.trash.AndroidMediaStoreNotifier
import ir.jaroo.trash.TrashManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class CategoryUiState(
    val tag: String = "",
    val title: String = "",
    val files: List<ScannedFile> = emptyList(),
    val selectedIds: Set<Long> = emptySet(),
    val busy: Boolean = false,
    val message: String? = null,
    val isWarningCategory: Boolean = false,
    val hint: String? = null,
    val keepIds: Set<Long> = emptySet(),
    val suggestedDeleteIds: Set<Long> = emptySet(),
    val kindFilter: FileKind? = null,
    val folders: List<EmptyFolder> = emptyList(),
    val groups: List<DuplicateGroupView> = emptyList(),
    val lastTrashIds: List<Long> = emptyList()
) {
    val selectedBytes: Long
        get() = SelectionCalculator.selectedBytes(selectedIds, files)

    val hasAdvice: Boolean
        get() = keepIds.isNotEmpty() || suggestedDeleteIds.isNotEmpty()

    val isFolderCategory: Boolean
        get() = tag == FileCategory.EMPTY_FOLDER.name

    val visibleFiles: List<ScannedFile>
        get() = kindFilter?.let { kind -> files.filter { it.kind == kind.name } } ?: files

    /** Suggestions that are actually on screen with the current kind filter. */
    val visibleSuggestedCount: Int
        get() {
            val visibleIds = visibleFiles.mapTo(mutableSetOf()) { it.id }
            return suggestedDeleteIds.count { it in visibleIds }
        }

    /** True when the category contains media owned by another app (chat apps). */
    val hasOtherAppMedia: Boolean
        get() = files.any { it.path.contains("/Android/media/") }

    /** Categories that benefit from a one-by-one swipe review. */
    val isReviewable: Boolean
        get() = tag == FileCategory.DUPLICATE_EXACT.name ||
            tag == FileCategory.DUPLICATE_NEAR.name ||
            tag == FileCategory.BLURRY.name
}

class CategoryViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val fileRepo by lazy { FileRepository(db) }
    private val scanRepo by lazy { ScanRepository(db) }
    private val trashRepo by lazy { TrashRepository(db) }
    private val settings by lazy { SettingsRepository(application) }
    private val emptyFolderRepo by lazy { EmptyFolderRepository(db) }
    private val reconciler by lazy { DuplicateReconciler(fileRepo, scanRepo) }
    private var sessionId: Long? = null

    private lateinit var trashManager: TrashManager

    private val _state = MutableStateFlow(CategoryUiState())
    val state: StateFlow<CategoryUiState> = _state.asStateFlow()

    fun init(tag: String) {
        if (_state.value.tag == tag) return

        val trashRoot = TrashManager.rootFor(getApplication())
        trashManager = TrashManager(
            trashRoot = trashRoot,
            repository = trashRepo,
            notifier = AndroidMediaStoreNotifier(getApplication())
        )

        val info = CategoryCatalog.info(tag)
        _state.value = CategoryUiState(
            tag = tag,
            title = info.title,
            isWarningCategory = info.warning,
            hint = info.fallbackHint
        )
        load()
    }

    fun load() {
        val tag = _state.value.tag
        if (tag.isEmpty()) return
        viewModelScope.launch {
            val session = withContext(Dispatchers.IO) { scanRepo.getLatestSession() } ?: return@launch
            sessionId = session.id

            if (tag == FileCategory.EMPTY_FOLDER.name) {
                val folders = withContext(Dispatchers.IO) {
                    emptyFolderRepo.getBySession(session.id)
                }
                _state.value = _state.value.copy(
                    folders = folders,
                    files = emptyList(),
                    selectedIds = emptySet(),
                    keepIds = emptySet(),
                    suggestedDeleteIds = emptySet()
                )
                return@launch
            }

            val files = withContext(Dispatchers.IO) {
                SelectionCalculator.dedupeByPath(fileRepo.filesByTag(tag, session.id))
            }
            val (advice, groups) = withContext(Dispatchers.Default) {
                DuplicateAdvisor.advise(files, tag) to DuplicateGroups.build(files, tag)
            }
            val pinned = runCatching { settings.pinnedPaths.first() }.getOrDefault(emptySet())
            val pinnedIds = files.filter { it.path in pinned }.mapTo(mutableSetOf()) { it.id }
            _state.value = _state.value.copy(
                files = files,
                groups = groups,
                folders = emptyList(),
                kindFilter = _state.value.kindFilter?.takeIf { kind ->
                    files.any { it.kind == kind.name }
                },
                keepIds = advice.keepIds,
                suggestedDeleteIds = advice.suggestedDeleteIds - pinnedIds,
                selectedIds = _state.value.selectedIds.filter { id -> files.any { it.id == id } }.toSet()
            )
        }
    }

    /** Permanently removes an empty folder after the UI confirmed it. */
    fun deleteFolder(folder: EmptyFolder) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val deleted = withContext(Dispatchers.IO) {
                EmptyFolderCleaner.deleteIfEmpty(folder.path)
            }
            if (deleted) {
                withContext(Dispatchers.IO) { emptyFolderRepo.delete(folder.id) }
            }
            _state.value = _state.value.copy(
                busy = false,
                message = if (deleted) {
                    "پوشهٔ خالی حذف شد."
                } else {
                    "این پوشه دیگر خالی نیست؛ چیزی حذف نشد."
                }
            )
            load()
        }
    }

    fun setSelection(ids: Set<Long>) {
        _state.value = _state.value.copy(selectedIds = ids)
    }

    /** Trashes an explicit set, used by the swipe review and the compare dialog. */
    fun trashIds(ids: Set<Long>) {
        val files = _state.value.files.filter { it.id in ids }
        if (files.isNotEmpty()) trash(files)
    }

    fun setKindFilter(kind: FileKind?) {
        if (_state.value.isFolderCategory) return
        _state.value = _state.value.copy(kindFilter = kind, selectedIds = emptySet())
    }

    fun toggle(id: Long) {
        if (_state.value.isFolderCategory) return
        _state.value = _state.value.copy(
            selectedIds = SelectionCalculator.toggle(_state.value.selectedIds, id)
        )
    }

    fun toggleAll() {
        if (_state.value.isFolderCategory) return
        val files = _state.value.visibleFiles
        val all = if (SelectionCalculator.allSelected(_state.value.selectedIds, files)) {
            emptySet()
        } else {
            files.map { it.id }.toSet()
        }
        _state.value = _state.value.copy(selectedIds = all)
    }

    /** Selects the copies the advisor suggests removing, never the kept one. */
    fun selectSuggested() {
        if (_state.value.isFolderCategory) return
        val visibleIds = _state.value.visibleFiles.map { it.id }.toSet()
        val suggested = _state.value.suggestedDeleteIds.filter { it in visibleIds }.toSet()
        if (suggested.isEmpty()) return
        _state.value = _state.value.copy(
            selectedIds = if (_state.value.selectedIds.containsAll(suggested)) {
                emptySet()
            } else {
                suggested
            }
        )
    }

    fun moveSelectedToTrash() {
        if (_state.value.isFolderCategory) return
        val selected = _state.value.files.filter { it.id in _state.value.selectedIds }
        if (selected.isEmpty()) return
        trash(selected)
    }

    /** Trashes exactly one file, leaving any other selection untouched. */
    fun trashSingle(id: Long) {
        val file = _state.value.files.firstOrNull { it.id == id } ?: return
        trash(listOf(file))
    }

    private fun trash(files: List<ScannedFile>) {
        if (files.isEmpty()) return
        if (!TrashGuard.canTrash(files, _state.value.groups) { File(it).isFile }) {
            _state.value = _state.value.copy(
                message = "نسخهٔ نگه‌داشتنی یکی از گروه‌ها دیگر روی گوشی نیست؛ " +
                    "فهرست را تازه کردم. یک اسکن تازه بزن."
            )
            load()
            return
        }
        val ids = files.map { it.id }.toSet()
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true, message = null)
            val result = withContext(Dispatchers.IO) { trashManager.moveToTrash(files) }
            if (result.moved > 0) {
                sessionId?.let { id ->
                    withContext(Dispatchers.IO) { reconciler.reconcile(id) }
                }
            }
            val remaining = _state.value.files.filterNot { it.id in ids }
            _state.value = _state.value.copy(
                files = remaining,
                selectedIds = _state.value.selectedIds - ids,
                busy = false,
                lastTrashIds = result.entryIds,
                message = "${result.moved} فایل به سبد بازیافت منتقل شد" +
                    if (result.failed > 0) " (${result.failed} ناموفق)" else ""
            )
            // A failed move must come back; a successful one is now marked
            // deleted in the scan, so reload tells the truth either way.
            load()
        }
    }

    fun undoTrash() {
        val ids = _state.value.lastTrashIds
        if (ids.isEmpty()) return
        viewModelScope.launch {
            val result = withContext(Dispatchers.IO) { trashManager.restore(ids) }
            _state.value = _state.value.copy(
                lastTrashIds = emptyList(),
                message = if (result.restored > 0) "بازگردانی شد." else "بازگردانی ممکن نشد."
            )
            load()
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}