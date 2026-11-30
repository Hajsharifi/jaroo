package ir.jaroo.ui.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.jaroo.util.toPersianDigits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CategoryScreen(tag: String) {
    val displayName = when (tag) {
        "duplicate_photos" -> "عکس‌های تکراری"
        "near_duplicate_photos" -> "عکس‌های تقریباً تکراری"
        "blurry_photos" -> "عکس‌های تار"
        "old_screenshots" -> "اسکرین‌شات‌های قدیمی"
        "large_videos" -> "ویدیوهای بزرگ"
        "large_files" -> "فایل‌های بزرگ"
        "old_downloads" -> "دانلودهای قدیمی"
        "installed_apks" -> "APK نصب‌شده"
        "empty_dirs" -> "پوشه‌های خالی"
        "other_app_media" -> "رسانه‌های اپ‌های دیگر"
        else -> tag
    }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(text = displayName, fontSize = 18.sp, fontWeight = FontWeight.Medium) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow),
            navigationIcon = { 
                androidx.compose.material3.IconButton(onClick = { /* TODO: navigate back */ }) { 
                    Text(text = "←", fontSize = 24.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface) 
                } 
            }
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .requiredHeight(200.dp)
                        .padding(16.dp)
                ) {
                    Text(
                        text = "گرید عکس‌ها اینجا نمایش داده می‌شود",
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center,
                        color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(modifier = Modifier.size(16.dp))
            Text(
                text = "توضیح مدل: این دسته شامل ${"237".toPersianDigits()} فایل با حجم ${"1.2 GB".toPersianDigits()} است. پیشنهاد اولویت: حذف موارد تکراری با حفظ بهترین کیفیت.",
                fontSize = 14.sp,
                color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.size(8.dp))
            Button(
                onClick = { /* TODO: move selected to trash */ },
                modifier = Modifier.fillMaxWidth(),
                enabled = false // TODO: enable when selection > 0
            ) {
                Text(text = "انتقال موارد انتخاب‌شده به سبد بازیافت", fontSize = 16.sp)
            }
        }
    }
}