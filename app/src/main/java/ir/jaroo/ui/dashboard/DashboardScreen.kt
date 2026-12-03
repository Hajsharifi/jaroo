package ir.jaroo.ui.dashboard

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.scan.ScanPhase
import ir.jaroo.ui.theme.StorageGradient
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits
import kotlin.math.roundToInt

@Composable
fun DashboardScreen(
    onNavigateToCategory: (String) -> Unit,
    onNavigateToFiles: () -> Unit = {},
    onNavigateToAppStorage: () -> Unit = {},
    onNavigateToTools: () -> Unit = {},
    onNavigateToTrash: () -> Unit = {}
) {
    val vm: DashboardViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item { HeaderBlock(state) }
        item { StorageCard(state, onScan = { vm.startScan() }) }
        item {
            QuickActionsRow(
                onScan = { vm.startScan() },
                onFiles = onNavigateToFiles,
                onTools = onNavigateToTools,
                onTrash = onNavigateToTrash
            )
        }
        item { FilesEntryCard(onClick = onNavigateToFiles) }
        item { AppStorageEntryCard(onClick = onNavigateToAppStorage) }
        item { ToolsEntryCard(onClick = onNavigateToTools) }
        item { TrendCard(state.trend) }
        item { ForecastCard(state.forecast) }
        if (state.categories.isEmpty()) {
            item { EmptyState(state.hasCompletedScan) }
        } else {
            items(state.categories, key = { it.tag }) { category ->
                CategoryCard(category, state.usedBytes) {
                    onNavigateToCategory(category.tag)
                }
            }
        }
        item { Spacer(Modifier.size(24.dp)) }
    }
}

@Composable
private fun HeaderBlock(state: DashboardState) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("جارو", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text(
            if (state.hasCompletedScan) "حافظه‌ات را مرتب نگه دار" else "مشاور حافظهٔ اندروید",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun StorageCard(state: DashboardState, onScan: () -> Unit) {
    val shape = MaterialTheme.shapes.large
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(Brush.linearGradient(StorageGradient))
            .border(1.dp, Color.White.copy(alpha = 0.18f), shape)
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                StorageRing(
                    usedFraction = state.usedFractionSafe(),
                    modifier = Modifier.size(116.dp)
                )
                Spacer(Modifier.size(16.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        "فضای آزاد",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                    Text(
                        state.freeBytes.formatBytesPrecise(),
                        color = Color.White,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "از ${state.totalBytes.formatBytesPrecise()}",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        "آزادشده ${state.freedBytes.formatBytesPrecise()} · " +
                            "در سبد ${state.trashBytes.formatBytesPrecise()}",
                        color = Color.White.copy(alpha = 0.85f),
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.size(16.dp))
            ScanBlock(state, onScan)
        }
    }
}

@Composable
private fun ScanBlock(state: DashboardState, onScan: () -> Unit) {
    val progress = state.progress
    val paused = progress?.paused == true

    if (state.scanning || paused) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "${(progress?.overallPercent?.toInt() ?: 0).toPersianDigits()}٪",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (paused) "متوقف شد" else phaseLabel(progress?.phase),
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 12.sp
                )
            }
            Spacer(Modifier.size(8.dp))
            LinearProgressIndicator(
                progress = { ((progress?.overallPercent ?: 0f) / 100f).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth(),
                color = Color.White,
                trackColor = Color.White.copy(alpha = 0.25f)
            )
            val total = progress?.totalFiles ?: 0
            if (total > 0) {
                Spacer(Modifier.size(6.dp))
                Text(
                    "${(progress?.filesSeen ?: 0).toPersianDigits()} از ${total.toPersianDigits()} فایل" +
                        etaSuffix(progress?.etaSeconds),
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 11.sp
                )
            }
        }
    } else {
        Button(
            onClick = onScan,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White,
                contentColor = MaterialTheme.colorScheme.primary
            )
        ) {
            Text("شروع اسکن", fontSize = 15.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun StorageRing(usedFraction: Float, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val stroke = size.minDimension * 0.10f
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val topLeft = Offset(inset, inset)

            drawArc(
                color = Color.White.copy(alpha = 0.22f),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    listOf(Color.White, Color(0xFFC7D2FE), Color(0xFF99F6E4), Color.White)
                ),
                startAngle = -90f,
                sweepAngle = 360f * usedFraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "${(usedFraction * 100).roundToInt().toPersianDigits()}٪",
                color = Color.White,
                fontSize = 25.sp,
                fontWeight = FontWeight.Bold
            )
            Text("پرشده", color = Color.White.copy(alpha = 0.75f), fontSize = 10.sp)
        }
    }
}

private fun DashboardState.usedFractionSafe(): Float {
    if (totalBytes <= 0L) return 0f
    return (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
}

private fun phaseLabel(phase: ScanPhase?): String = when (phase) {
    ScanPhase.COUNTING -> "شمارش فایل‌ها…"
    ScanPhase.METADATA -> "خواندن اطلاعات…"
    ScanPhase.HASHING -> "محاسبهٔ اثر انگشت…"
    ScanPhase.DUPLICATES -> "یافتن تکراری‌ها…"
    ScanPhase.TAGGING -> "دسته‌بندی…"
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
private fun TrendCard(trend: List<TrendPoint>) {
    if (trend.size < 2) return
    val max = trend.maxOf { it.bytes }.coerceAtLeast(1L)

    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("روند اسکن‌ها", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(
                "حجم اسکن‌شده در ${trend.size.toPersianDigits()} اسکن آخر",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth().height(56.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                trend.forEach { point ->
                    val barHeight = (8f + 40f * (point.bytes.toFloat() / max)).dp
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(barHeight)
                            .clip(RoundedCornerShape(4.dp))
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
                    )
                }
            }
            Spacer(Modifier.size(6.dp))
            Text(
                "آخرین اسکن: ${trend.last().bytes.formatBytesPrecise()}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun ForecastCard(forecast: ir.jaroo.storage.StorageForecast) {
    val days = forecast.daysUntilFull ?: return
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(Modifier.padding(16.dp)) {
            Text("پیش‌بینی حافظه", fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.size(4.dp))
            Text(
                if (days <= 0) {
                    "حافظه تقریباً پر است؛ یک پاک‌سازی لازم است."
                } else {
                    "با این روند، حدود ${days.toPersianDigits()} روز دیگر حافظه پر می‌شود."
                },
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (forecast.dailyGrowthBytes > 0) {
                Spacer(Modifier.size(4.dp))
                Text(
                    "رشد روزانه: حدود ${forecast.dailyGrowthBytes.formatBytesPrecise()}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun FilesEntryCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🗂", fontSize = 24.sp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text("مرور فایل‌ها", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.size(2.dp))
                Text(
                    "عکس، ویدیو، سند، آرشیو و بقیه — با فیلتر، جست‌وجو و مرتب‌سازی",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AppStorageEntryCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("📊", fontSize = 24.sp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text("سهم اپ‌ها از حافظه", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.size(2.dp))
                Text(
                    "ببین کدام برنامه بیشترین داده و کش را دارد",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun ToolsEntryCard(onClick: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("🧰", fontSize = 24.sp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text("ابزارها", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.size(2.dp))
                Text(
                    "نقشهٔ حافظه، تحلیل عکس، جست‌وجو با رنگ و مکان",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun EmptyState(hasCompletedScan: Boolean) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                if (hasCompletedScan) "چیز قابل حذفی پیدا نشد" else "هنوز اسکنی انجام نشده",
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
private fun QuickActionsRow(
    onScan: () -> Unit,
    onFiles: () -> Unit,
    onTools: () -> Unit,
    onTrash: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        QuickAction("اسکن", Icons.Filled.Refresh, onScan, Modifier.weight(1f))
        QuickAction("فایل‌ها", Icons.AutoMirrored.Filled.List, onFiles, Modifier.weight(1f))
        QuickAction("ابزارها", Icons.Filled.Star, onTools, Modifier.weight(1f))
        QuickAction("سبد", Icons.Filled.Delete, onTrash, Modifier.weight(1f))
    }
}

@Composable
private fun QuickAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.size(4.dp))
            Text(label, fontSize = 10.sp, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun CategoryCard(
    category: CategorySummary,
    usedBytes: Long,
    onClick: () -> Unit
) {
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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(categoryEmoji(category.tag), fontSize = 20.sp)
                    Spacer(Modifier.size(8.dp))
                    Text(category.title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                Text(
                    "${category.count.toPersianDigits()} فایل · ${category.totalBytes.formatBytesPrecise()}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (usedBytes > 0) {
                Spacer(Modifier.size(10.dp))
                LinearProgressIndicator(
                    progress = {
                        (category.totalBytes.toFloat() / usedBytes).coerceIn(0f, 1f)
                    },
                    modifier = Modifier.fillMaxWidth().height(6.dp),
                    strokeCap = StrokeCap.Round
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

private fun categoryEmoji(tag: String): String = when (tag) {
    "DUPLICATE_EXACT" -> "🧬"
    "DUPLICATE_NEAR" -> "🖼"
    "BLURRY" -> "🌫"
    "OLD_SCREENSHOT" -> "📱"
    "LARGE_FILE" -> "📦"
    "LARGE_VIDEO" -> "🎬"
    "OLD_DOWNLOAD" -> "⬇️"
    "OLD_ARCHIVE" -> "🗜"
    "INSTALLED_APK" -> "🤖"
    "OTHER_APP_MEDIA" -> "💬"
    "EMPTY_FOLDER" -> "📁"
    else -> "📄"
}
