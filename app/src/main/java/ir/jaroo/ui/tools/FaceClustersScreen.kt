package ir.jaroo.ui.tools

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
fun FaceClustersScreen(onBack: () -> Unit = {}) {
    val vm: FaceClustersViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    var preview by remember { mutableStateOf<ScannedFile?>(null) }
    var confirmClear by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Pair<Int, String>?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text("خوشه‌بندی چهره", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }

        Card(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "چهره‌ها فقط روی همین گوشی پردازش می‌شوند. این بخش آزمایشی است و " +
                        "ممکن است بعضی چهره‌ها را اشتباه گروه‌بندی کند. هیچ عکسی حذف " +
                        "نمی‌شود.",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(8.dp))
                Text(
                    "${state.totalFaces.toPersianDigits()} چهره در " +
                        "${state.clusters.size.toPersianDigits()} گروه",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }

        if (state.running) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 8.dp)) {
                val percent = (state.progress.fraction * 100).toInt()
                Text(
                    "در حال تحلیل — ${percent.toPersianDigits()}٪",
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
                        "${state.progress.total.toPersianDigits()} عکس · " +
                        "${state.progress.faces.toPersianDigits()} چهره",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(6.dp))
                OutlinedButton(onClick = vm::stop) { Text("توقف") }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = vm::start,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (state.totalFaces > 0) "به‌روزرسانی" else "شروع تحلیل")
                }
                if (state.totalFaces > 0) {
                    OutlinedButton(onClick = { confirmClear = true }) {
                        Text("حذف همه", fontSize = 11.sp)
                    }
                }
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

        val selected = state.selectedCluster
        if (selected == null) {
            if (state.clusters.isEmpty()) {
                Text(
                    "بعد از تحلیل، گروه‌های چهره اینجا می‌آیند.",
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
                    items(state.clusters, key = { it.id }) { cluster ->
                        Box(
                            modifier = Modifier
                                .aspectRatio(1f)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { vm.selectCluster(cluster.id) }
                        ) {
                            MediaThumb(
                                path = cluster.representativePath,
                                mimeType = "image/jpeg",
                                modifier = Modifier.fillMaxSize(),
                                corner = 0.dp
                            )
                            Text(
                                "${cluster.name ?: "گروه ${(cluster.id + 1).toPersianDigits()}"} · ${cluster.count.toPersianDigits()}",
                                fontSize = 10.sp,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .fillMaxWidth()
                                    .background(Color.Black.copy(alpha = 0.6f))
                                    .padding(horizontal = 4.dp, vertical = 3.dp)
                            )
                            TextButton(
                                onClick = { renameTarget = cluster.id to (cluster.name ?: "") },
                                modifier = Modifier.align(Alignment.TopEnd)
                            ) { Text("نام", fontSize = 11.sp, color = Color.White) }
                        }
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val selectedName = state.clusters.firstOrNull { it.id == selected }?.name
                Text(
                    (selectedName ?: "گروه ${(selected + 1).toPersianDigits()}") +
                        " · ${state.results.size.toPersianDigits()} عکس",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = vm::clearSelection) { Text("گروه‌ها", fontSize = 11.sp) }
            }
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

    renameTarget?.let { (clusterId, current) ->
        var input by remember(clusterId) { mutableStateOf(current) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("نام‌گذاری گروه") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    label = { Text("نام (مثلاً «مامان»)") },
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        vm.renameCluster(clusterId, input)
                        renameTarget = null
                    }
                ) { Text("ذخیره") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("انصراف") }
            }
        )
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("حذف تحلیل چهره‌ها؟") },
            text = {
                Text(
                    "همهٔ نمونه‌های چهره و گروه‌بندی حذف می‌شود. عکس‌ها دست‌نخورده می‌مانند."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmClear = false
                        vm.clearAll()
                    }
                ) { Text("حذف") }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) { Text("انصراف") }
            }
        )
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
