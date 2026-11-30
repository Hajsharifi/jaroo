package ir.jaroo.ui.dashboard

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.jaroo.util.toPersianDigits

@Composable
fun DashboardScreen(onNavigateToCategory: (String) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "جارو",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.size(8.dp))
                Text(
                    text = "مشاور حافظهٔ اندروید",
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )
            }
        }
        Card(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "فضای آزاد: ${"43 GB".toPersianDigits()} از ${"128 GB".toPersianDigits()}",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Medium,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.size(16.dp))
                Button(
                    onClick = { /* TODO: start scan */ },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(text = "شروع اسکن", fontSize = 16.sp)
                }
            }
        }
        Spacer(modifier = Modifier.size(8.dp))
        PlaceholderCategoryCard(title = "عکس‌های تکراری", count = "۲۳۷", size = "۱.۲ گیگ", onClick = { onNavigateToCategory("duplicate_photos") })
        PlaceholderCategoryCard(title = "اسکرین‌شات‌های قدیمی", count = "۸۹", size = "۴۵۰ مگ", onClick = { onNavigateToCategory("old_screenshots") })
        PlaceholderCategoryCard(title = "ویدیوهای بزرگ", count = "۱۲", size = "۳.۴ گیگ", onClick = { onNavigateToCategory("large_videos") })
        PlaceholderCategoryCard(title = "فایل‌های بزرگ (>۱۰۰ مگ)", count = "۷", size = "۲.۱ گیگ", onClick = { onNavigateToCategory("large_files") })
        PlaceholderCategoryCard(title = "دانلودهای قدیمی", count = "۳۴", size = "۸۹۰ مگ", onClick = { onNavigateToCategory("old_downloads") })
        PlaceholderCategoryCard(title = "APK نصب‌شده", count = "۵", size = "۳۲۰ مگ", onClick = { onNavigateToCategory("installed_apks") })
        PlaceholderCategoryCard(title = "پوشه‌های خالی", count = "۲۳", size = "۰ بایت", onClick = { onNavigateToCategory("empty_dirs") })
    }
}

@Composable
fun PlaceholderCategoryCard(title: String, count: String, size: String, onClick: () -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        onClick = onClick,
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 16.dp)
            ) {
                Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(modifier = Modifier.size(4.dp))
                Text(text = "$count فایل · $size", fontSize = 14.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text(text = "➤", fontSize = 20.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.primary)
        }
    }
}