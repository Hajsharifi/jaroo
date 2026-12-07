package ir.jaroo.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.jaroo.ui.theme.StorageGradient

private data class Tool(
    val emoji: String,
    val title: String,
    val body: String,
    val onClick: () -> Unit
)

/** Entry point for the new offline tools, as a modern two-column grid. */
@Composable
fun ToolsScreen(
    onBack: () -> Unit = {},
    onOpenStorageMap: () -> Unit = {},
    onOpenPhotoInsights: () -> Unit = {},
    onOpenColorSearch: () -> Unit = {},
    onOpenLocationSearch: () -> Unit = {},
    onOpenAutoTags: () -> Unit = {},
    onOpenFaces: () -> Unit = {},
    onOpenOcr: () -> Unit = {},
    onOpenAppMedia: () -> Unit = {},
    onOpenTimeline: () -> Unit = {},
    onOpenArchive: () -> Unit = {},
    onOpenBatchRename: () -> Unit = {}
) {
    val tools = listOf(
        Tool("🗺", "نقشهٔ حافظه", "پوشه‌های بزرگ روی یک نقشهٔ رنگی", onOpenStorageMap),
        Tool("🔬", "تحلیل عکس‌ها", "رنگ، مکان، نوع و کیفیت عکس", onOpenPhotoInsights),
        Tool("🎨", "جست‌وجو با رنگ", "عکس‌های نزدیک به یک رنگ", onOpenColorSearch),
        Tool("📍", "جست‌وجو با مکان", "عکس‌های هر شهر از روی GPS", onOpenLocationSearch),
        Tool("🏷", "برچسب خودکار", "ساحل، غذا، حیوان و…", onOpenAutoTags),
        Tool("👤", "خوشه‌بندی چهره", "گروه‌بندی محلی و آزمایشی", onOpenFaces),
        Tool("🔤", "OCR فارسی و انگلیسی", "خواندن متن از عکس", onOpenOcr),
        Tool("📦", "مدیای اپ‌ها", "واتساپ و تلگرام، تفکیک‌شده بر اساس نوع", onOpenAppMedia),
        Tool("🗓", "نمای زمانی عکس‌ها", "کدام ماه بیشترین عکس را دارد", onOpenTimeline),
        Tool("🗜", "مدیریت آرشیو", "دیدن محتوای zip و استخراج امن", onOpenArchive),
        Tool("✏️", "تغییر نام گروهی", "نام‌گذاری دسته‌ای عکس‌ها", onOpenBatchRename)
    )

    LazyVerticalGrid(
        columns = GridCells.Fixed(2),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(span = { GridItemSpan(maxLineSpan) }) {
            Column(Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onBack) { Text("← بازگشت") }
                    Spacer(Modifier.weight(1f))
                    Text(
                        "ابزارها",
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                }
                Spacer(Modifier.size(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.horizontalGradient(StorageGradient))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            "جعبه‌ابزار آفلاین",
                            color = Color.White,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            "همه‌چیز روی همین گوشی پردازش می‌شود.",
                            color = Color.White.copy(alpha = 0.85f),
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        items(tools, key = { it.title }) { tool ->
            ToolCard(tool)
        }

        item(span = { GridItemSpan(maxLineSpan) }) {
            Spacer(Modifier.size(20.dp))
        }
    }
}

@Composable
private fun ToolCard(tool: Tool) {
    Card(
        modifier = Modifier.fillMaxWidth().height(150.dp),
        onClick = tool.onClick,
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(tool.emoji, fontSize = 28.sp)
            Column {
                Text(
                    tool.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1
                )
                Spacer(Modifier.size(2.dp))
                Text(
                    tool.body,
                    fontSize = 10.sp,
                    lineHeight = 15.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2
                )
            }
        }
    }
}
