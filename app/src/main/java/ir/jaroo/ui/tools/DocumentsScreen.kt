package ir.jaroo.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.documents.DocumentHit
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun DocumentsScreen(onBack: () -> Unit = {}) {
    val vm: DocumentsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) { Text("← بازگشت") }
                Spacer(Modifier.weight(1f))
                Text("اسناد و جست‌وجو", fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
        }

        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        "متن txt و docx خوانده می‌شود. می‌توانی خلاصه بگیری، برای " +
                            "جست‌وجو ایندکس کنی و از مدل بخواهی بر اساس همان بخش‌ها " +
                            "پاسخ بدهد. PDF فعلاً پشتیبانی نمی‌شود.",
                        fontSize = 12.sp,
                        lineHeight = 19.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (state.running) {
            item {
                Column(Modifier.fillMaxWidth()) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "در حال پردازش…",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    TextButton(onClick = vm::stop) { Text("توقف", fontSize = 11.sp) }
                }
            }
        }

        state.message?.let { message ->
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer
                    )
                ) {
                    Text(
                        message,
                        modifier = Modifier.padding(12.dp),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        val selected = state.selected
        if (selected == null) {
            item {
                Text(
                    "یک سند را انتخاب کن:",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            items(state.documents, key = { it.path }) { file ->
                DocumentRow(file, onClick = { vm.select(file) })
            }
        } else {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            selected.name,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            "${selected.sizeBytes.formatBytesPrecise()} · ${selected.path}",
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.size(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = vm::summarize,
                                enabled = !state.running && state.text != null
                            ) { Text("خلاصه", fontSize = 12.sp) }
                            OutlinedButton(
                                onClick = vm::indexDocument,
                                enabled = !state.running && state.text != null
                            ) { Text("ایندکس", fontSize = 12.sp) }
                            TextButton(onClick = vm::clearSelection) {
                                Text("بستن", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }

            state.text?.let { text ->
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "متن سند",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(
                                text.take(1500) + if (text.length > 1500) "…" else "",
                                fontSize = 11.sp,
                                lineHeight = 19.sp
                            )
                        }
                    }
                }
            }

            state.summary?.let { summary ->
                item {
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                "خلاصه",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                            Spacer(Modifier.size(4.dp))
                            Text(summary, fontSize = 12.sp, lineHeight = 20.sp)
                        }
                    }
                }
            }
        }

        item {
            Text(
                "جست‌وجو در اسناد ایندکس‌شده",
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = vm::onQueryChange,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    placeholder = { Text("مثلاً: مبلغ قرارداد چقدر است؟", fontSize = 11.sp) }
                )
                Button(
                    onClick = vm::search,
                    enabled = state.query.isNotBlank() && !state.running
                ) { Text("جست‌وجو", fontSize = 11.sp) }
            }
        }

        if (state.hits.isNotEmpty()) {
            item {
                Button(
                    onClick = vm::ask,
                    enabled = !state.running,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("پاسخ با مدل", fontSize = 12.sp) }
            }
            items(state.hits, key = { "${it.chunk.path}-${it.chunk.chunkIndex}" }) { hit ->
                HitRow(hit)
            }
        }

        if (state.answer.isNotBlank()) {
            item {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(14.dp)) {
                        Text(
                            "پاسخ",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(state.answer, fontSize = 12.sp, lineHeight = 20.sp)
                    }
                }
            }
        }

        item { Spacer(Modifier.size(20.dp)) }
    }
}

@Composable
private fun DocumentRow(file: ScannedFile, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📄", fontSize = 20.sp)
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    file.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    file.path,
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                file.sizeBytes.formatBytesPrecise(),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun HitRow(hit: DocumentHit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp)) {
            Text(
                "${hit.chunk.name} · بخش ${(hit.chunk.chunkIndex + 1).toPersianDigits()}",
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.size(4.dp))
            Text(
                hit.chunk.text.take(400) + if (hit.chunk.text.length > 400) "…" else "",
                fontSize = 11.sp,
                lineHeight = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
