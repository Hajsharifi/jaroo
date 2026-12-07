package ir.jaroo.ui.search

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import ir.jaroo.search.IndexState
import ir.jaroo.search.RankedResult
import ir.jaroo.ui.components.MediaPreviewDialog
import ir.jaroo.ui.components.MediaThumb
import ir.jaroo.ui.theme.StorageGradient
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun SearchScreen(
    onNavigateToModels: () -> Unit = {},
    onOpenIndex: () -> Unit = {}
) {
    val vm: SearchViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    var preview by remember { mutableStateOf<RankedResult?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let(vm::searchByImageUri)
    }

    LaunchedEffect(Unit) { vm.refresh() }

    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            HeaderCard(state)
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(Modifier.size(4.dp))
        }

        if (!state.modelInstalled) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SetupCard(
                    title = "مدل جست‌وجو نصب نیست",
                    body = "برای پیدا کردن عکس‌ها با جملهٔ خودت، مدل " +
                        "«EmbeddingGemma 2» را از مرکز مدل دانلود کن. حجمش حدود " +
                        "۵۰۰ مگابایت است و همه‌چیز روی گوشی می‌ماند.",
                    button = "رفتن به مدل‌ها",
                    onClick = onNavigateToModels
                )
            }
        } else if (!state.indexReady && !state.indexing) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                SetupCard(
                    title = "هنوز ایندکسی ساخته نشده",
                    body = "با یک دکمه، عکس‌ها به بردار تبدیل می‌شوند تا بتوانی با " +
                        "توصیف جست‌وجو کنی. هر بار ۲۰۰ مورد " +
                        "ایندکس می‌شود و با دکمهٔ «ادامه» جلو می‌رود؛ اگر قطع شود، " +
                        "از همان‌جا ادامه پیدا می‌کند.",
                    button = "ساخت ایندکس",
                    onClick = vm::startIndexing
                )
            }
        } else {
            item(span = { GridItemSpan(maxLineSpan) }) {
                IndexCard(
                state = state,
                onStart = vm::startIndexing,
                onStop = vm::stopIndexing,
                onBatchSize = vm::setBatchSize,
                onOpenIndex = onOpenIndex
            )
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::onQueryChange,
                    modifier = Modifier.fillMaxWidth(),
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
                        Text("مثلاً: عکس غروب کنار دریا")
                    },
                    trailingIcon = {
                        Button(
                            onClick = vm::submit,
                            enabled = state.query.isNotBlank() && !state.searching
                        ) {
                            Text("جست‌وجو", fontSize = 12.sp)
                        }
                    }
                )

                Spacer(Modifier.size(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            picker.launch(
                                PickVisualMediaRequest(
                                    ActivityResultContracts.PickVisualMedia.ImageOnly
                                )
                            )
                        },
                        enabled = !state.searching && !state.searchingImage
                    ) {
                        Text(
                            if (state.searchingImage) "در حال مقایسه…" else "جست‌وجو با عکس",
                            fontSize = 12.sp
                        )
                    }
                    if (state.query.isNotBlank()) {
                        TextButton(onClick = vm::saveCurrentSearch) {
                            Text("ذخیره", fontSize = 11.sp)
                        }
                    }
                    if (state.history.isNotEmpty()) {
                        TextButton(onClick = vm::clearHistory) {
                            Text("پاک‌کردن تاریخچه", fontSize = 11.sp)
                        }
                    }
                }

                if (state.savedSearches.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.savedSearches.forEach { query ->
                            FilterChip(
                                selected = false,
                                onClick = { vm.useHistory(query) },
                                label = {
                                    Text(
                                        query,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                trailingIcon = {
                                    Text(
                                        "×",
                                        fontSize = 12.sp,
                                        modifier = Modifier.clickable { vm.removeSavedSearch(query) }
                                    )
                                }
                            )
                        }
                    }
                }

                if (state.history.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        state.history.forEach { query ->
                            FilterChip(
                                selected = false,
                                onClick = { vm.useHistory(query) },
                                label = {
                                    Text(
                                        query,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            AnimatedVisibility(
                visible = state.message != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                state.message?.let { message ->
                    Card(
                        modifier = Modifier.animateContentSize(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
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
        }

        if (state.searching) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                    horizontalArrangement = Arrangement.Center
                ) {
                    Text("در حال جست‌وجو…", fontSize = 13.sp)
                }
            }
        }

        if (state.results.isEmpty() && state.indexReady && !state.searching &&
            state.query.isBlank()
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "${state.indexedCount.toPersianDigits()} مورد آمادهٔ جست‌وجوست. " +
                        "یک توصیف بنویس؛ لازم نیست اسم فایل را بدانی.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
            }
        }

        if (state.results.isEmpty() && state.query.isNotBlank() && !state.searching &&
            state.indexReady
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Text(
                    "چیزی پیدا نشد. یک توصیف کوتاه‌تر یا کلی‌تر امتحان کن.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)
                )
            }
        }

        items(state.results, key = { it.item.path }) { result ->
            ResultTile(result = result, onClick = { preview = result })
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(Modifier.size(20.dp))
        }
    }

    preview?.let { result ->
        MediaPreviewDialog(
            name = result.item.name,
            path = result.item.path,
            sizeBytes = result.item.sizeBytes,
            mimeType = result.item.mimeType,
            subtitle = "شباهت ${result.percent.toPersianDigits()}٪",
            kind = result.item.kind,
            modifiedEpochMs = result.item.modifiedEpochMs,
            onDismiss = { preview = null },
            onTrash = {
                vm.moveToTrash(result)
                preview = null
            }
        )
    }
}

@Composable
private fun HeaderCard(state: SearchUiState) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .background(Brush.horizontalGradient(StorageGradient))
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Text(
                "جست‌وجوی معنایی عکس‌ها",
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(Modifier.size(6.dp))
            Text(
                "با جملهٔ خودت دنبال عکس بگرد؛ نه با اسم فایل.",
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = Color.White.copy(alpha = 0.86f)
            )
            Spacer(Modifier.size(10.dp))
            Text(
                if (state.indexedCount > 0) {
                    "${state.indexedCount.toPersianDigits()} مورد ایندکس شده"
                } else {
                    "ایندکس خالی است"
                },
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = Color.White
            )
        }
    }
}

@Composable
private fun SetupCard(
    title: String,
    body: String,
    button: String,
    onClick: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.size(6.dp))
            Text(
                body,
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(12.dp))
            Button(onClick = onClick) { Text(button) }
        }
    }
}

@Composable
private fun IndexCard(
    state: SearchUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onBatchSize: (Int) -> Unit,
    onOpenIndex: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp)) {
            if (state.indexing && state.index.state == IndexState.LOADING) {
                Text(
                    "در حال بارگذاری مدل جست‌وجو…",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.size(8.dp))
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.size(6.dp))
                Text(
                    "بار اول مدل را در حافظه می‌آورد؛ ممکن است تا نیم دقیقه طول بکشد. " +
                        "اگر خطایی رخ دهد، همین‌جا نوشته می‌شود.",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = onStop) { Text("لغو") }
            } else if (state.indexing) {
                val percent = (state.index.fraction * 100).toInt()
                Text(
                    "در حال ساخت ایندکس — ${percent.toPersianDigits()}٪",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.size(8.dp))
                LinearProgressIndicator(
                    progress = { state.index.fraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "${state.index.done.toPersianDigits()} از " +
                        "${state.index.total.toPersianDigits()} مورد" +
                        (state.index.currentName?.let { " · $it" } ?: ""),
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.size(8.dp))
                OutlinedButton(onClick = onStop) { Text("توقف") }
            } else {
                Text(
                    "${state.indexedCount.toPersianDigits()} مورد آمادهٔ جست‌وجو",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    if (state.index.state == IndexState.PAUSED) {
                        "ایندکس نیمه‌کاره است؛ با ادامه، فقط فایل‌های تازه ساخته می‌شوند."
                    } else {
                        "اگر فایل تازه‌ای اضافه شده، ایندکس را به‌روز کن."
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    "تعداد در این نوبت",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(50, 200, 500, 0).forEach { size ->
                        FilterChip(
                            selected = state.batchSize == size,
                            onClick = { onBatchSize(size) },
                            label = {
                                Text(
                                    if (size == 0) "همه" else size.toPersianDigits(),
                                    fontSize = 11.sp
                                )
                            }
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onStart) {
                        Text(
                            if (state.index.remaining > 0) {
                                "ادامه (${state.index.remaining.toPersianDigits()} مانده)"
                            } else {
                                "به‌روزرسانی ایندکس"
                            }
                        )
                    }
                    OutlinedButton(onClick = onOpenIndex) { Text("دیدن ایندکس") }
                }
            }
        }
    }
}

@Composable
private fun ResultTile(result: RankedResult, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .semantics { contentDescription = result.item.name }
            .clickable(onClick = onClick)
    ) {
        MediaThumb(
            path = result.item.path,
            mimeType = result.item.mimeType,
            modifier = Modifier.fillMaxSize(),
            corner = 12.dp
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .background(Color.Black.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                .padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Text(
                "${result.percent.toPersianDigits()}٪",
                fontSize = 9.sp,
                color = Color.White
            )
        }
        Text(
            result.item.name,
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
