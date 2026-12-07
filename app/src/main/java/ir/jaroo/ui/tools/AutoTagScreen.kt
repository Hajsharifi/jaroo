package ir.jaroo.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.ui.components.MediaPreviewDialog
import ir.jaroo.ui.components.MediaThumb
import ir.jaroo.util.toPersianDigits

@Composable
fun AutoTagScreen(onBack: () -> Unit = {}) {
    val vm: AutoTagViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    var preview by remember { mutableStateOf<ScannedFile?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text("برچسب خودکار", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }

        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "با مدل جست‌وجوی موجود، هر عکس را به چند برچسب فارسی نزدیک می‌کنیم: " +
                        "ساحل، غذا، حیوان، سند، طبیعت و… . این کار آزمایشی است و همه‌چیز " +
                        "روی گوشی می‌ماند.",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    "${state.taggedPhotos.toPersianDigits()} از " +
                        "${state.totalPhotos.toPersianDigits()} عکس برچسب دارد",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (state.running) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                val percent = (state.progress.fraction * 100).toInt()
                Text(
                    "در حال برچسب‌گذاری — ${percent.toPersianDigits()}٪",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.size(6.dp))
                LinearProgressIndicator(
                    progress = { state.progress.fraction },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "${state.progress.done.toPersianDigits()} از " +
                        "${state.progress.total.toPersianDigits()} مورد" +
                        (state.progress.currentName?.let { " · $it" } ?: ""),
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Spacer(Modifier.size(6.dp))
                OutlinedButton(onClick = vm::stop) { Text("توقف") }
            }
        } else {
            Button(
                onClick = vm::start,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                enabled = state.totalPhotos > 0
            ) {
                Text(if (state.taggedPhotos > 0) "به‌روزرسانی برچسب‌ها" else "ساخت برچسب‌ها")
            }
        }

        state.message?.let {
            Text(
                it,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (state.tags.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                state.tags.forEach { tag ->
                    FilterChip(
                        selected = state.selectedTag == tag.tag,
                        onClick = { vm.selectTag(tag.tag) },
                        label = {
                            Text(
                                "${tag.tag} (${tag.count.toPersianDigits()})",
                                fontSize = 10.sp
                            )
                        }
                    )
                }
            }
        }

        if (state.results.isEmpty()) {
            Text(
                "یک برچسب را انتخاب کن تا عکس‌هایش بیایند.",
                modifier = Modifier.padding(16.dp),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.results, key = { it.path }) { file ->
                    Box(
                        modifier = Modifier
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { preview = file }
                    ) {
                        MediaThumb(
                            path = file.path,
                            mimeType = file.mimeType,
                            modifier = Modifier.fillMaxSize(),
                            corner = 0.dp
                        )
                        Text(
                            file.name,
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
            onDismiss = { preview = null }
        )
    }
}
