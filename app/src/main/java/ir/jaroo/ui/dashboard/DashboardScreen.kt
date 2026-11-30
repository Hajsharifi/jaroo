package ir.jaroo.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.scan.ScanPhase
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun DashboardScreen(onNavigateToCategory: (String) -> Unit) {
    val vm: DashboardViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            HeaderBlock(state)
        }
        item {
            StorageCard(state, onScan = {
                vm.startScan()
            })
        }
        if (state.categories.isEmpty()) {
            item { EmptyState(state.hasCompletedScan) }
        } else {
            items(state.categories, key = { it.tag }) { category ->
                CategoryCard(category) { onNavigateToCategory(category.tag) }
            }
        }
        item { Spacer(Modifier.size(24.dp)) }
    }
}

@Composable
private fun HeaderBlock(state: DashboardState) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("جارو", fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Text(
            "مشاور حافظهٔ اندروید",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StorageCard(state: DashboardState, onScan: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "فضای آزاد: ${state.freeBytes.formatBytesPrecise()} از ${state.totalBytes.formatBytesPrecise()}",
                fontSize = 17.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.size(8.dp))
            LinearProgressIndicator(
                progress = { state.usedFractionSafe() },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.size(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    "آزادشده: ${state.freedBytes.formatBytesPrecise()}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    "در سبد: ${state.trashBytes.formatBytesPrecise()}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            Spacer(Modifier.size(12.dp))
            val progress = state.progress
            if (state.scanning || progress?.paused == true) {
                Column(Modifier.fillMaxWidth()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            "${(progress?.overallPercent?.toInt() ?: 0).toPersianDigits()}٪",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (progress?.paused == true) {
                                "متوقف شد — برای ادامه دوباره اسکن کن"
                            } else {
                                phaseLabel(progress?.phase)
                            },
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.size(8.dp))
                    LinearProgressIndicator(
                        progress = { ((progress?.overallPercent ?: 0f) / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    val total = progress?.totalFiles ?: 0
                    if (total > 0) {
                        Spacer(Modifier.size(6.dp))
                        Text(
                            "${(progress?.filesSeen ?: 0).toPersianDigits()} از ${total.toPersianDigits()} فایل" +
                                etaSuffix(progress?.etaSeconds),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            if (!state.scanning) {
                Spacer(Modifier.size(8.dp))
                Button(onClick = onScan, modifier = Modifier.fillMaxWidth()) {
                    Text(
                        if (progress?.paused == true) "ادامهٔ اسکن" else "شروع اسکن",
                        fontSize = 16.sp
                    )
                }
            }
        }
    }
}

private fun DashboardState.usedFractionSafe(): Float {
    if (totalBytes <= 0L) return 0f
    return (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

private fun phaseLabel(phase: ScanPhase?): String = when (phase) {
    ScanPhase.COUNTING -> "شمارش فایل‌ها…"
    ScanPhase.METADATA -> "خواندن اطلاعات فایل‌ها…"
    ScanPhase.HASHING -> "محاسبهٔ اثر انگشت…"
    ScanPhase.DUPLICATES -> "یافتن تکراری‌ها…"
    ScanPhase.TAGGING -> "دسته‌بندی فایل‌ها…"
    ScanPhase.FINISHING -> "پایان اسکن…"
    null -> "در حال اسکن…"
}

private fun etaSuffix(etaSeconds: Long?): String {
    if (etaSeconds == null || etaSeconds <= 0L) return ""
    return if (etaSeconds < 60L) {
        " — حدود ${etaSeconds.toPersianDigits()} ثانیه"
    } else {
        " — حدود ${(etaSeconds / 60L).toPersianDigits()} دقیقه"
    }
}

@Composable
private fun EmptyState(hasCompletedScan: Boolean) {
    Card(modifier = Modifier.fillMaxWidth(), elevation = CardDefaults.cardElevation(1.dp)) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                if (hasCompletedScan) "چیز قابل حذفی پیدا نشد"
                else "هنوز اسکنی انجام نشده",
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.size(6.dp))
            Text(
                if (hasCompletedScan) "حافظهٔ گوشی مرتب است؛ بعداً دوباره اسکن کن."
                else "دکمهٔ «شروع اسکن» را بزن تا جارو پیشنهادهای حذف را پیدا کند.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CategoryCard(category: CategorySummary, onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(category.title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    "${category.count.toPersianDigits()} فایل · ${category.totalBytes.formatBytesPrecise()}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (category.isWarning) {
                Spacer(Modifier.size(6.dp))
                Text(
                    "⚠ با احتیاط حذف کن",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
            category.aiHint?.let { hint ->
                Spacer(Modifier.size(8.dp))
                Text(
                    hint,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}