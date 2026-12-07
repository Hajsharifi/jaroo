package ir.jaroo.ui.files

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.photo.PhotoSource
import ir.jaroo.scan.FileKind
import ir.jaroo.search.MetadataQuery
import ir.jaroo.storage.FolderGrowth
import ir.jaroo.ui.components.MediaPreviewDialog
import ir.jaroo.ui.components.MediaThumb
import ir.jaroo.ui.theme.StorageGradient
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun FilesScreen(onBack: () -> Unit = {}) {
    val vm: FilesViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val similar by vm.similar.collectAsStateWithLifecycle()
    var preview by remember { mutableStateOf<ScannedFile?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(StorageGradient))
                .padding(14.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) {
                        Text("← بازگشت", color = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "فایل‌ها",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Text(
                    "${state.all.size.toPersianDigits()} فایل · " +
                        state.totalBytes.formatBytesPrecise(),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = state.query,
                onValueChange = vm::setQuery,
                modifier = Modifier.weight(1f),
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = "جست‌وجو",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                placeholder = {
                    Text(
                        if (state.smartSearch) {
                            "مثلاً: عکس‌های بزرگ‌تر از ۵ مگابایت از پارسال"
                        } else {
                            "جست‌وجوی نام فایل…"
                        },
                        fontSize = 12.sp
                    )
                }
            )
            FilterChip(
                selected = state.smartSearch,
                onClick = { vm.setSmartSearch(!state.smartSearch) },
                label = { Text("هوشمند", fontSize = 10.sp) }
            )
        }

        if (state.smartSearch) {
            state.parsedQuery?.let { query ->
                val summary = metadataSummary(query)
                if (summary.isNotBlank()) {
                    Text(
                        summary,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 2.dp)
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf(
                    "بزرگ‌تر از ۱۰ مگابایت",
                    "بزرگ‌تر از ۱۰۰ مگابایت",
                    "جدیدتر از ۳۰ روز",
                    "قدیمی‌تر از ۳۰ روز"
                ).forEach { phrase ->
                    val active = state.query.contains(phrase)
                    FilterChip(
                        selected = active,
                        onClick = {
                            val q = state.query
                            vm.setQuery(
                                if (active) {
                                    q.replace(phrase, " ")
                                        .replace(Regex("\\s+"), " ")
                                        .trim()
                                } else {
                                    (q + " " + phrase).trim()
                                }
                            )
                        },
                        label = { Text(phrase, fontSize = 10.sp) }
                    )
                }
            }
        }

        ModeRow(state.mode, vm::setMode)

        AnimatedVisibility(
            visible = state.message != null,
            enter = fadeIn() + expandVertically(),
            exit = fadeOut() + shrinkVertically()
        ) {
            state.message?.let { message ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                        .animateContentSize(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(message, fontSize = 12.sp, modifier = Modifier.weight(1f))
                        if (state.lastTrashIds.isNotEmpty()) {
                            TextButton(onClick = vm::undoTrash) { Text("بازگردانی") }
                        }
                        TextButton(onClick = vm::clearMessage) { Text("باشه") }
                    }
                }
            }
        }

        when (state.mode) {
            BrowserMode.FILES -> FilesContent(
                state = state,
                onKind = vm::setKind,
                onSort = vm::setSort,
                onClearFolder = { vm.setFolder(null) },
                onPreview = { preview = it },
                onToggleSelect = vm::toggleSelect,
                onZip = vm::zipSelected,
                onShare = vm::shareSelected,
                onClearSelection = vm::clearSelection,
                onSource = vm::setSourceFilter
            )
            BrowserMode.FOLDERS -> FoldersContent(state, onOpenFolder = vm::setFolder)
            BrowserMode.CHANGES -> ChangesContent(state)
        }
    }

    preview?.let { file ->
        MediaPreviewDialog(
            name = file.name,
            path = file.path,
            sizeBytes = file.sizeBytes,
            mimeType = file.mimeType,
            subtitle = file.path,
            kind = file.kind,
            width = file.width,
            height = file.height,
            durationMs = file.durationMs,
            modifiedEpochMs = file.lastModifiedEpochMs,
            blurScore = file.blurScore,
            qualityScore = state.qualityByPath[file.path],
            pinned = file.path in state.pinnedPaths,
            onTogglePin = { vm.togglePin(file.path) },
            similar = similar,
            onFindSimilar = if (file.kind == "PHOTO") {
                { vm.findSimilar(file.path) }
            } else {
                null
            },
            onOpenSimilar = { item ->
                state.all.firstOrNull { it.path == item.path }?.let {
                    vm.clearSimilar()
                    preview = it
                }
            },
            onDismiss = {
                preview = null
                vm.clearSimilar()
            },
            onTrash = {
                vm.trash(file)
                preview = null
                vm.clearSimilar()
            }
        )
    }
}

@Composable
private fun ModeRow(mode: BrowserMode, onMode: (BrowserMode) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = mode == BrowserMode.FILES,
            onClick = { onMode(BrowserMode.FILES) },
            label = { Text("فایل‌ها", fontSize = 11.sp) }
        )
        FilterChip(
            selected = mode == BrowserMode.FOLDERS,
            onClick = { onMode(BrowserMode.FOLDERS) },
            label = { Text("پوشه‌ها", fontSize = 11.sp) }
        )
        FilterChip(
            selected = mode == BrowserMode.CHANGES,
            onClick = { onMode(BrowserMode.CHANGES) },
            label = { Text("تغییرها", fontSize = 11.sp) }
        )
    }
}

@Composable
private fun ColumnScope.FilesContent(
    state: FilesUiState,
    onKind: (FileKind?) -> Unit,
    onSort: (FileSort) -> Unit,
    onClearFolder: () -> Unit,
    onPreview: (ScannedFile) -> Unit,
    onToggleSelect: (Long) -> Unit,
    onZip: () -> Unit,
    onShare: () -> Unit,
    onClearSelection: () -> Unit,
    onSource: (PhotoSource?) -> Unit
) {
    if (state.selectionMode) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    "${state.selectedIds.size.toPersianDigits()} انتخاب",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onZip) { Text("zip", fontSize = 11.sp) }
                TextButton(onClick = onShare) { Text("ارسال", fontSize = 11.sp) }
                TextButton(onClick = onClearSelection) { Text("لغو", fontSize = 11.sp) }
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = state.sourceFilter == null,
            onClick = { onSource(null) },
            label = { Text("همه", fontSize = 10.sp) }
        )
        FilterChip(
            selected = state.sourceFilter == PhotoSource.CAMERA,
            onClick = { onSource(PhotoSource.CAMERA) },
            label = { Text("دوربین", fontSize = 10.sp) }
        )
        FilterChip(
            selected = state.sourceFilter == PhotoSource.SCREENSHOT,
            onClick = { onSource(PhotoSource.SCREENSHOT) },
            label = { Text("اسکرین‌شات", fontSize = 10.sp) }
        )
        FilterChip(
            selected = state.sourceFilter == PhotoSource.DOWNLOAD,
            onClick = { onSource(PhotoSource.DOWNLOAD) },
            label = { Text("دانلود", fontSize = 10.sp) }
        )
    }

    if (state.availableKinds.size > 1 || state.kind != null) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            FilterChip(
                selected = state.kind == null,
                onClick = { onKind(null) },
                label = { Text("همه", fontSize = 11.sp) }
            )
            state.availableKinds.forEach { kind ->
                FilterChip(
                    selected = state.kind == kind,
                    onClick = { onKind(kind) },
                    label = { Text(fileKindLabel(kind.name), fontSize = 11.sp) }
                )
            }
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("مرتب:", fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SortChip("حجم", state.sort == FileSort.SIZE) { onSort(FileSort.SIZE) }
        SortChip("تاریخ", state.sort == FileSort.DATE) { onSort(FileSort.DATE) }
        SortChip("نام", state.sort == FileSort.NAME) { onSort(FileSort.NAME) }
        state.folder?.let { folder ->
            TextButton(onClick = onClearFolder) {
                Text("پوشه: ${folder.substringAfterLast('/')} ✕", fontSize = 10.sp)
            }
        }
    }

    if (state.display.isEmpty()) {
        EmptyBox(
            title = if (state.all.isEmpty()) "هنوز فایلی اسکن نشده" else "چیزی با این فیلتر پیدا نشد",
            hint = if (state.all.isEmpty()) "اول یک اسکن کامل بزن." else "فیلتر یا جست‌وجو را عوض کن."
        )
    } else {
        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            gridItems(state.display, key = { it.id }) { file ->
                FileCell(
                    file = file,
                    selected = file.id in state.selectedIds,
                    pinned = file.path in state.pinnedPaths,
                    onClick = {
                        if (state.selectionMode) onToggleSelect(file.id) else onPreview(file)
                    },
                    onLongClick = { onToggleSelect(file.id) }
                )
            }
        }
    }
}

@Composable
private fun SortChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 10.sp) }
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileCell(
    file: ScannedFile,
    selected: Boolean,
    pinned: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .semantics { contentDescription = file.name }
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        MediaThumb(
            path = file.path,
            mimeType = file.mimeType,
            modifier = Modifier.fillMaxSize(),
            corner = 0.dp
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x662563EB))
            )
        }
        if (pinned) {
            Text(
                "📌",
                fontSize = 12.sp,
                modifier = Modifier.align(Alignment.TopStart).padding(4.dp)
            )
        }
        Text(
            text = fileKindLabel(file.kind),
            fontSize = 8.sp,
            color = Color.White,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .background(Color.Black.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                .padding(horizontal = 4.dp, vertical = 1.dp)
        )
        Text(
            text = file.name,
            fontSize = 9.sp,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Color.Black.copy(alpha = 0.55f))
                .padding(horizontal = 4.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun ColumnScope.FoldersContent(state: FilesUiState, onOpenFolder: (String) -> Unit) {
    if (state.folders.isEmpty()) {
        EmptyBox(
            title = "پوشه‌ای پیدا نشد",
            hint = "بعد از یک اسکن کامل، بزرگ‌ترین پوشه‌ها اینجا می‌آیند."
        )
        return
    }
    LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(state.folders, key = { it.path }) { folder ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                onClick = { onOpenFolder(folder.path) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("📁", fontSize = 24.sp)
                    Spacer(Modifier.size(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(folder.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Text(
                            folder.path,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        "${folder.count.toPersianDigits()} فایل · ${folder.bytes.formatBytesPrecise()}",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.ChangesContent(state: FilesUiState) {
    if (!state.hasPrevious) {
        EmptyBox(
            title = "اسکن قبلی‌ای نیست",
            hint = "برای دیدن تغییرها، دست‌کم دو اسکن کامل لازم است."
        )
        return
    }
    LazyColumn(
        modifier = Modifier.weight(1f),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item {
            ChangeHeader("تازه", state.changes.added.size, "فایل‌هایی که در اسکن قبلی نبودند")
        }
        items(state.changes.added, key = { "added-${it.id}" }) { ChangeRow(it) }

        item {
            ChangeHeader("حذف‌شده", state.changes.removed.size, "فایل‌هایی که دیگر در گوشی نیستند")
        }
        items(state.changes.removed, key = { "removed-${it.id}" }) { ChangeRow(it) }

        item {
            ChangeHeader("بزرگ‌شده", state.changes.grown.size, "همان فایل، با حجم بیشتر")
        }
        items(state.changes.grown, key = { "grown-${it.id}" }) { ChangeRow(it) }

        item {
            ChangeHeader(
                "رشد پوشه‌ها",
                state.growth.size,
                "پوشه‌هایی که بین دو اسکن بزرگ‌تر یا کوچک‌تر شده‌اند"
            )
        }
        items(state.growth.take(12), key = { "growth-${it.path}" }) { GrowthRow(it) }
    }
}

@Composable
private fun GrowthRow(growth: FolderGrowth) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("📁", fontSize = 18.sp)
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                growth.name,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "تازه ${growth.addedCount.toPersianDigits()} · " +
                    "حذف ${growth.removedCount.toPersianDigits()}",
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            (if (growth.deltaBytes >= 0) "+" else "") + growth.deltaBytes.formatBytesPrecise(),
            fontSize = 11.sp,
            color = if (growth.deltaBytes >= 0) {
                MaterialTheme.colorScheme.error
            } else {
                MaterialTheme.colorScheme.primary
            }
        )
    }
}

@Composable
private fun ChangeHeader(title: String, count: Int, hint: String) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)) {
        Text(
            "$title (${count.toPersianDigits()})",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
        Text(hint, fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun ChangeRow(file: ScannedFile) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        MediaThumb(
            path = file.path,
            mimeType = file.mimeType,
            modifier = Modifier.size(40.dp),
            corner = 8.dp
        )
        Spacer(Modifier.size(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                file.name,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                file.sizeBytes.formatBytesPrecise(),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun metadataSummary(query: MetadataQuery): String {
    val parts = mutableListOf<String>()
    if (query.kinds.isNotEmpty()) {
        parts += query.kinds.joinToString("، ") { fileKindLabel(it.name) }
    }
    query.minBytes?.let { parts += "بزرگ‌تر از ${it.formatBytesPrecise()}" }
    query.maxBytes?.let { parts += "کوچک‌تر از ${it.formatBytesPrecise()}" }
    if (query.modifiedAfter != null) parts += "تاریخ‌دار"
    if (query.blurry) parts += "تار"
    if (query.duplicate) parts += "تکراری"
    if (query.screenshot) parts += "اسکرین‌شات"
    query.folderContains?.let { parts += "پوشهٔ $it" }
    query.text?.let { parts += "«$it»" }
    return parts.joinToString(" · ")
}

@Composable
private fun EmptyBox(title: String, hint: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.size(6.dp))
        Text(
            hint,
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}
