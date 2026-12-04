package ir.jaroo.ui.category

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.data.db.entity.EmptyFolder
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.scan.FileKind
import ir.jaroo.ui.files.fileKindLabel
import ir.jaroo.ui.components.MediaPreviewDialog
import ir.jaroo.ui.components.MediaThumb
import ir.jaroo.ui.theme.StorageGradient
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun CategoryScreen(tag: String, onBack: () -> Unit = {}) {
    val vm: CategoryViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    var preview by remember { mutableStateOf<ScannedFile?>(null) }
    var pendingDelete by remember { mutableStateOf<EmptyFolder?>(null) }
    var comparing by remember { mutableStateOf<DuplicateGroupView?>(null) }
    var reviewing by remember { mutableStateOf(false) }

    LaunchedEffect(tag) { vm.init(tag) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            if (state.isReviewable && state.files.isNotEmpty()) {
                TextButton(onClick = { reviewing = true }) {
                    Text("مرور سریع", fontSize = 12.sp)
                }
            }
            if (state.visibleFiles.isNotEmpty()) {
                TextButton(onClick = vm::toggleAll) {
                    Text(
                        if (state.selectedIds.size == state.visibleFiles.size) "لغو انتخاب همه"
                        else "انتخاب همه",
                        fontSize = 12.sp
                    )
                }
            }
        }

        CategoryHeader(state)

        if (state.isWarningCategory) {
            WarningBanner()
        } else if (state.hasOtherAppMedia) {
            OtherAppMediaBanner()
        }

        if (state.hasAdvice && !state.isFolderCategory) {
            AdviceBar(state, onSelectSuggested = vm::selectSuggested)
        }

        if (!state.isFolderCategory) {
            KindFilterRow(state, onKind = vm::setKindFilter)
        }

        if (state.isFolderCategory) {
            if (state.folders.isEmpty()) {
                EmptyCategory(
                    title = "پوشهٔ خالی‌ای نیست",
                    hint = "همهٔ پوشه‌ها فایل دارند یا هنوز اسکن تازه‌ای نزده‌ای."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(state.folders, key = { it.id }) { folder ->
                        FolderRow(
                            folder = folder,
                            onDelete = { pendingDelete = folder }
                        )
                    }
                }
            }
        } else if (state.visibleFiles.isEmpty()) {
            EmptyCategory(
                title = if (state.files.isEmpty()) "فایلی در این دسته نیست" else "چیزی با این فیلتر پیدا نشد",
                hint = if (state.files.isEmpty()) {
                    "شاید همه را قبلاً حذف کرده‌ای یا اسکن تازه‌ای لازم است."
                } else {
                    "فیلتر نوع را عوض کن یا «همه» را بزن."
                }
            )
        } else if (state.groups.isNotEmpty() && state.kindFilter == null) {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.groups, key = { it.keepId }) { group ->
                    DuplicateGroupCard(
                        group = group,
                        state = state,
                        onToggle = vm::toggle,
                        onPreview = { preview = it },
                        onCompare = { comparing = group }
                    )
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                contentPadding = PaddingValues(vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                items(state.visibleFiles, key = { it.id }) { file ->
                    FileTile(
                        file = file,
                        checked = file.id in state.selectedIds,
                        isKept = file.id in state.keepIds,
                        suggested = file.id in state.suggestedDeleteIds,
                        onToggle = { vm.toggle(file.id) },
                        onPreview = { preview = file }
                    )
                }
            }
        }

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
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            message,
                            modifier = Modifier.weight(1f),
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (state.lastTrashIds.isNotEmpty()) {
                            TextButton(onClick = vm::undoTrash) { Text("بازگردانی") }
                        }
                    }
                }
            }
        }

        if (!state.isFolderCategory) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 0.dp,
                shadowElevation = 8.dp,
                shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(12.dp)
                ) {
                    val totalBytes = state.files.sumOf { it.sizeBytes }
                    if (totalBytes > 0) {
                        LinearProgressIndicator(
                            progress = {
                                (state.selectedBytes.toFloat() / totalBytes).coerceIn(0f, 1f)
                            },
                            modifier = Modifier.fillMaxWidth().height(6.dp),
                            strokeCap = StrokeCap.Round
                        )
                        Spacer(Modifier.size(8.dp))
                    }
                    Button(
                        onClick = vm::moveSelectedToTrash,
                        enabled = state.selectedIds.isNotEmpty() && !state.busy,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            if (state.selectedIds.isEmpty()) "موارد را انتخاب کن"
                            else "انتقال ${state.selectedIds.size.toPersianDigits()} فایل " +
                                "(${state.selectedBytes.formatBytesPrecise()}) به سبد",
                            fontSize = 13.sp
                        )
                    }
                }
            }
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
            onDismiss = { preview = null },
            onTrash = {
                vm.trashSingle(file.id)
                preview = null
            }
        )
    }

    pendingDelete?.let { folder ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("حذف پوشهٔ خالی؟") },
            text = {
                Text(
                    "${folder.path}\n\nاین پوشه هیچ فایلی ندارد. حذفش دائمی است و " +
                        "به سبد بازیافت نمی‌رود."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.deleteFolder(folder)
                        pendingDelete = null
                    }
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("انصراف") }
            }
        )
    }

    comparing?.let { group ->
        DuplicateCompareDialog(
            group = group,
            onTrashIds = { ids -> vm.trashIds(ids) },
            onDismiss = { comparing = null }
        )
    }

    if (reviewing) {
        val reviewFiles = if (state.suggestedDeleteIds.isNotEmpty()) {
            state.files.filter { it.id in state.suggestedDeleteIds }
        } else {
            state.files
        }
        val reference = state.keepIds.firstOrNull()?.let { keepId ->
            state.files.firstOrNull { it.id == keepId }
        }
        ReviewDialog(
            files = reviewFiles,
            reference = reference,
            onTrashIds = { ids ->
                vm.trashIds(ids)
                reviewing = false
            },
            onDismiss = { reviewing = false }
        )
    }
}

@Composable
private fun KindFilterRow(state: CategoryUiState, onKind: (FileKind?) -> Unit) {
    val kinds = state.files
        .mapNotNull { it.kind }
        .distinct()
        .mapNotNull { name -> FileKind.entries.firstOrNull { it.name == name } }
    if (kinds.size <= 1 && state.kindFilter == null) return

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp)
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FilterChip(
            selected = state.kindFilter == null,
            onClick = { onKind(null) },
            label = { Text("همه", fontSize = 10.sp) }
        )
        kinds.forEach { kind ->
            FilterChip(
                selected = state.kindFilter == kind,
                onClick = { onKind(kind) },
                label = { Text(fileKindLabel(kind.name), fontSize = 10.sp) }
            )
        }
    }
}

@Composable
private fun CategoryHeader(state: CategoryUiState) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .background(Brush.horizontalGradient(StorageGradient))
                .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(22.dp))
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    state.title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() }
                )
                if (state.isWarningCategory) {
                    Spacer(Modifier.size(8.dp))
                    Text(
                        "⚠ با احتیاط",
                        fontSize = 10.sp,
                        color = Color.White,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.White.copy(alpha = 0.18f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Spacer(Modifier.size(6.dp))
            Text(
                if (state.isFolderCategory) {
                    "${state.folders.size.toPersianDigits()} پوشهٔ خالی"
                } else {
                    "${state.files.size.toPersianDigits()} فایل · " +
                        "${state.files.sumOf { it.sizeBytes }.formatBytesPrecise()}"
                },
                fontSize = 13.sp,
                color = Color.White.copy(alpha = 0.85f)
            )
            state.hint?.let {
                Spacer(Modifier.size(8.dp))
                Text(
                    it,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun WarningBanner() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Text("⚠", fontSize = 16.sp)
            Spacer(Modifier.size(8.dp))
            Text(
                "این فایل‌ها به اپ‌های دیگر تعلق دارند. حذفشان می‌تواند در آن اپ مشکل ایجاد کند؛ " +
                    "با احتیاط انتخاب کن.",
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
private fun OtherAppMediaBanner() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Text("⚠", fontSize = 16.sp)
            Spacer(Modifier.size(8.dp))
            Text(
                "بعضی از این فایل‌ها داخل پوشهٔ اپ‌های دیگر (مثل واتساپ یا تلگرام) " +
                    "هستند؛ حذفشان می‌تواند رسانهٔ چت را خراب کند. با احتیاط انتخاب کن.",
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
private fun AdviceBar(state: CategoryUiState, onSelectSuggested: () -> Unit) {
    val allSuggestedSelected = state.suggestedDeleteIds.isNotEmpty() &&
        state.selectedIds.containsAll(state.suggestedDeleteIds)
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "بهترین نسخهٔ هر گروه با «نگه دار» مشخص شده. " +
                    state.visibleSuggestedCount.toPersianDigits() + " نسخهٔ دیگر قابل حذف است.",
                fontSize = 12.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSecondaryContainer
            )
            Spacer(Modifier.size(6.dp))
            TextButton(onClick = onSelectSuggested) {
                Text(
                    if (allSuggestedSelected) "لغو انتخاب پیشنهادی‌ها"
                    else "انتخاب پیشنهادی‌ها",
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun EmptyCategory(
    title: String = "فایلی در این دسته نیست",
    hint: String = "شاید همه را قبلاً حذف کرده‌ای یا اسکن تازه‌ای لازم است."
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("✨", fontSize = 40.sp)
        Spacer(Modifier.size(10.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.size(6.dp))
        Text(
            hint,
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FolderRow(folder: EmptyFolder, onDelete: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📁", fontSize = 26.sp)
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(folder.name, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.size(2.dp))
                Text(
                    folder.path,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.size(8.dp))
            TextButton(onClick = onDelete) { Text("حذف پوشه", fontSize = 11.sp) }
        }
    }
}

@Composable
private fun DuplicateGroupCard(
    group: DuplicateGroupView,
    state: CategoryUiState,
    onToggle: (Long) -> Unit,
    onPreview: (ScannedFile) -> Unit,
    onCompare: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "${group.members.size.toPersianDigits()} نسخه · " +
                        group.bytes.formatBytesPrecise(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onCompare) { Text("مقایسه", fontSize = 11.sp) }
            }
            Spacer(Modifier.size(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(group.members, key = { it.id }) { member ->
                    Box(Modifier.size(104.dp)) {
                        FileTile(
                            file = member,
                            checked = member.id in state.selectedIds,
                            isKept = member.id == group.keepId,
                            suggested = member.id != group.keepId,
                            onToggle = { onToggle(member.id) },
                            onPreview = { onPreview(member) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FileTile(
    file: ScannedFile,
    checked: Boolean,
    isKept: Boolean,
    suggested: Boolean,
    onToggle: () -> Unit,
    onPreview: () -> Unit
) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(12.dp))
            .border(
                width = if (checked) 3.dp else 0.dp,
                color = if (checked) MaterialTheme.colorScheme.primary else Color.Transparent,
                shape = RoundedCornerShape(12.dp)
            )
            .semantics {
                contentDescription = file.name + if (checked) "، انتخاب‌شده" else ""
            }
            .clickable(onClick = onPreview)
    ) {
        MediaThumb(
            path = file.path,
            mimeType = file.mimeType,
            modifier = Modifier.fillMaxSize(),
            corner = 0.dp
        )

        Checkbox(
            checked = checked,
            onCheckedChange = { onToggle() },
            modifier = Modifier.align(Alignment.TopStart).padding(2.dp)
        )

        if (isKept) {
            TileBadge(
                text = "نگه دار",
                color = Color(0xFF1B5E20).copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
            )
        } else if (suggested) {
            TileBadge(
                text = "پیشنهاد حذف",
                color = Color(0xFF8D2F00).copy(alpha = 0.85f),
                modifier = Modifier.align(Alignment.BottomStart).padding(4.dp)
            )
        }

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
private fun TileBadge(
    text: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(7.dp))
            .background(color)
            .padding(horizontal = 5.dp, vertical = 2.dp)
    ) {
        Text(text, fontSize = 8.sp, color = Color.White)
    }
}
