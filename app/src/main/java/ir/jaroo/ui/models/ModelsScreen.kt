package ir.jaroo.ui.models

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.ai.ModelInfo
import ir.jaroo.ui.theme.StorageGradient
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun ModelsScreen() {
    val vm: ModelsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.refresh() }
    val listState = rememberLazyListState()

    // A test finishes with a message at the top of the list. Pull the list there
    // so the button never looks like it did nothing.
    LaunchedEffect(state.message) {
        if (state.message != null) listState.animateScrollToItem(0)
    }

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.horizontalGradient(StorageGradient))
                    .padding(16.dp)
            ) {
                Column {
                    Text(
                        "مدل‌های هوش مصنوعی",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.size(4.dp))
                    Text(
                        "همه‌چیز روی گوشی اجرا می‌شود؛ هیچ فایلی جایی نمی‌رود.",
                        fontSize = 11.sp,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }
        }

        item {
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
        }

        item {
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(
                    "مدل دستیار (چت و پرسش از عکس)",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    "هر کدام از این‌ها را فعال کنی، دستیار با همان جواب می‌دهد. این انتخاب " +
                        "هیچ ربطی به مدل جست‌وجو ندارد؛ جست‌وجو مدل خودش را دارد.",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(state.rows.filter { !it.info.isEmbedding }, key = { it.info.id }) { row ->
            ModelCard(
                row = row,
                testing = state.testingId == row.info.id,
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
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(
                    "مدل جست‌وجوی معنایی",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    "این مدل همیشه و فقط برای جست‌وجوست و با انتخاب مدل دستیار عوض " +
                        "نمی‌شود. فقط وقتی استفاده می‌شود که خودت ایندکس بسازی یا " +
                        "جست‌وجو کنی. متن، عکس و صدا را در یک فضا قرار می‌دهد.",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        items(state.rows.filter { it.info.isEmbedding }, key = { it.info.id }) { row ->
            ModelCard(
                row = row,
                testing = state.testingId == row.info.id,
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
    testing: Boolean,
    onDownload: () -> Unit,
    onCancel: () -> Unit,
    onActivate: () -> Unit,
    onDelete: () -> Unit,
    onTest: () -> Unit,
    onOpenPage: () -> Unit
) {
    val info: ModelInfo = row.info
    Card(
        modifier = Modifier.fillMaxWidth().animateContentSize(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(info.displayName, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(8.dp))
                if (row.active && !info.isEmbedding) {
                    AssistChip(onClick = {}, label = { Text("فعال", fontSize = 11.sp) })
                } else if (row.installed) {
                    Text(
                        "نصب شده",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary
                    )
                } else if (info.recommended) {
                    AssistChip(onClick = {}, label = { Text("پیشنهادی", fontSize = 11.sp) })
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
                "${info.sizeBytes.formatBytesPrecise()} · لایسنس ${info.license}" +
                    if (info.requiredRamGb > 0) " · حافظهٔ لازم حدود ${info.requiredRamGb.toPersianDigits()} گیگ" else "",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (info.requiredRamGb >= 12) {
                Spacer(Modifier.size(8.dp))
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer
                    )
                ) {
                    Text(
                        "⚠ این مدل بزرگ است؛ روی گوشی ۸ گیگابایتی احتمال بالا نیامدنش زیاد است. " +
                            "قبل از حذف مدل فعلی مطمئن شو به آن نیاز نداری.",
                        fontSize = 11.sp,
                        lineHeight = 18.sp,
                        modifier = Modifier.padding(10.dp),
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                }
            }

            if (row.downloading) {
                Spacer(Modifier.size(10.dp))
                LinearProgressIndicator(
                    progress = { row.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth(),
                    strokeCap = StrokeCap.Round
                )
                Spacer(Modifier.size(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        if (row.verifying) {
                            "در حال بررسی امضا…"
                        } else {
                            "${(row.progress * 100).toInt().toPersianDigits()}٪ — " +
                                row.downloadedBytes.formatBytesPrecise()
                        },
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
                        if (!row.active && !info.isEmbedding) {
                            Button(onClick = onActivate) { Text("فعال‌سازی") }
                        }
                        OutlinedButton(onClick = onTest, enabled = !testing) {
                            Text(if (testing) "در حال آزمایش…" else "آزمایش")
                        }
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
