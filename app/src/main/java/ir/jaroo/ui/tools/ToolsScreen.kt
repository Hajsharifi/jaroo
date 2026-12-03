package ir.jaroo.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Entry point for the new offline tools. Heavy features are opt-in here. */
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
    onOpenDocuments: () -> Unit = {}
) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text("ابزارها", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        }

        ToolCard(
            emoji = "🗺",
            title = "نقشهٔ حافظه",
            body = "پوشه‌های بزرگ را روی یک نقشهٔ رنگی ببین.",
            onClick = onOpenStorageMap
        )
        ToolCard(
            emoji = "🔬",
            title = "تحلیل عکس‌ها",
            body = "رنگ غالب، موقعیت مکانی، نوع عکس و امتیاز کیفیت را یک‌بار بساز.",
            onClick = onOpenPhotoInsights
        )
        ToolCard(
            emoji = "🎨",
            title = "جست‌وجو با رنگ",
            body = "یک رنگ انتخاب کن و عکس‌های نزدیک به آن را ببین.",
            onClick = onOpenColorSearch
        )
        ToolCard(
            emoji = "📍",
            title = "جست‌وجو با مکان",
            body = "عکس‌های هر شهر را از روی GPS عکس پیدا کن.",
            onClick = onOpenLocationSearch
        )
        ToolCard(
            emoji = "🏷",
            title = "برچسب خودکار",
            body = "ساحل، غذا، حیوان و… — با مدل جست‌وجوی موجود.",
            onClick = onOpenAutoTags
        )
        ToolCard(
            emoji = "👤",
            title = "خوشه‌بندی چهره",
            body = "گروه‌بندی چهره‌ها، کاملاً محلی و آزمایشی.",
            onClick = onOpenFaces
        )
        ToolCard(
            emoji = "🔤",
            title = "OCR فارسی",
            body = "متن عکس و اسکرین‌شات را با مدل vision بخوان.",
            onClick = onOpenOcr
        )
        ToolCard(
            emoji = "📄",
            title = "اسناد و جست‌وجو",
            body = "خلاصه، ایندکس و پرسش از txt و docx.",
            onClick = onOpenDocuments
        )
        Spacer(Modifier.size(20.dp))
    }
}

@Composable
private fun ToolCard(
    emoji: String,
    title: String,
    body: String,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onClick,
        enabled = enabled,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(emoji, fontSize = 24.sp)
            Spacer(Modifier.size(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    body,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (enabled) {
                Text("›", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
