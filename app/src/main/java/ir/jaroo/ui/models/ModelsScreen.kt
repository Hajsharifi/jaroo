package ir.jaroo.ui.models

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.ai.ModelInfo
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun ModelsScreen() {
    val vm: ModelsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("مدل‌های هوش مصنوعی", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(4.dp))
                Text(
                    "همه‌چیز روی گوشی اجرا می‌شود؛ هیچ فایلی جایی نمی‌رود.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        state.message?.let { message ->
            item {
                Card(colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            message,
                            fontSize = 13.sp,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { vm.clearMessage() }) { Text("باشه") }
                    }
                }
            }
        }

        items(state.rows, key = { it.info.id }) { row ->
            ModelCard(
                row = row,
                onDownload = { vm.download(row.info) },
                onCancel = { vm.cancelDownload(row.info) },
                onActivate = { vm.activate(row.info) },
                onDelete = { vm.delete(row.info) },
                onTest = { vm.testModel(row.info) },
                onOpenPage = {
                    runCatching {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse(row.info.homepage))
                        )
                    }
                }
            )
        }

        item {
            Card {
                Column(Modifier.padding(12.dp)) {
                    Text("نکته‌ها", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "دانلود فقط روی وای‌فای انجام می‌شود و بعد از پایان با SHA-256 بررسی می‌گردد. " +
                            "اگر دانلود قطع شود، دفعهٔ بعد از همان‌جا ادامه پیدا می‌کند.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item { Spacer(Modifier.size(24.dp)) }
    }
}

@Composable
private fun ModelCard(
    row: ModelRow,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
    onOpenPage: () -> Unit
) {
    val info: ModelInfo = row.info
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(info.displayName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                if (row.active) {
                    AssistChip(onClick = {}, label = { Text("فعال", fontSize = 11.sp) })
                } else if (row.installed) {
                    Text(
                        "نصب شده",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(Modifier.size(4.dp))
            if (info.description.isNotBlank()) {
                Text(
                    info.description,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.size(6.dp))
            Text(
                "${info.sizeBytes.formatBytesPrecise()} · لایسنس ${info.license}",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (row.downloading) {
                Spacer(Modifier.size(10.dp))
                LinearProgressIndicator(
                    progress = { row.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.size(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "${(row.progress * 100).toInt().toPersianDigits()}٪ — " +
                            row.downloadedBytes.formatBytesPrecise(),
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedButton(onClick = onCancel) { Text("توقف") }
                }
            } else {
                Spacer(Modifier.size(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!row.installed) {
                        Button(onClick = onDownload) { Text("دانلود") }
                    } else {
                        if (!row.active) {
                            Button(onClick = onActivate) { Text("فعال‌سازی") }
                        }
                        OutlinedButton(onClick = onTest) { Text("آزمایش") }
                        OutlinedButton(onClick = onDelete) { Text("حذف") }
                    }
                }
            }

            Spacer(Modifier.size(4.dp))
            TextButton(onClick = onOpenPage) {
                Text("صفحهٔ مدل در Hugging Face", fontSize = 12.sp)
            }
            Text(
                info.homepage,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
