package ir.jaroo.ui.settings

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
import androidx.compose.material3.Divider
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.jaroo.util.toPersianDigits

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen() {
    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = { Text(text = "تنظیمات", fontSize = 18.sp, fontWeight = FontWeight.Medium) },
            colors = TopAppBarDefaults.topAppBarColors(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceContainerLow),
            navigationIcon = { 
                androidx.compose.material3.IconButton(onClick = { /* TODO: navigate back */ }) { 
                    Text(text = "←", fontSize = 24.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface) 
                } 
            }
        )
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            SettingsSection(title = "مدل هوش مصنوعی") {
                SettingsRow(
                    title = "مدل فعال",
                    subtitle = "Gemma 3 1B Q4_K_M (~۷۰۰ مگابایت)",
                    actionText = "تغییر",
                    onAction = { /* TODO: navigate to model manager */ }
                )
                Divider()
                SettingsRow(
                    title = "دانلود مدل",
                    subtitle = "فقط روی وای‌فای، با بررسی checksum",
                    actionText = "دانلود",
                    onAction = { /* TODO: download model */ }
                )
                Divider()
                SettingsRow(
                    title = "نصب دستی مدل",
                    subtitle = "انتخاب فایل GGUF از حافظه",
                    actionText = "انتخاب فایل",
                    onAction = { /* TODO: pick file */ }
                )
            }
            SettingsSection(title = "آستانه‌های اسکن") {
                SettingsRow(
                    title = "حداقل اندازه فایل برای تکراری",
                    subtitle = "۲۵۶ کیلوبایت",
                    actionText = "تغییر",
                    onAction = { /* TODO */ }
                )
                Divider()
                SettingsRow(
                    title = "اسکرین‌شات‌های قدیمی‌تر از",
                    subtitle = "۳۰ روز",
                    actionText = "تغییر",
                    onAction = { /* TODO */ }
                )
                Divider()
                SettingsRow(
                    title = "دانلودهای قدیمی‌تر از",
                    subtitle = "۹۰ روز",
                    actionText = "تغییر",
                    onAction = { /* TODO */ }
                )
                Divider()
                SettingsRow(
                    title = "فایل‌های بزرگ‌تر از",
                    subtitle = "۱۰۰ مگابایت",
                    actionText = "تغییر",
                    onAction = { /* TODO */ }
                )
                Divider()
                SettingsRow(
                    title = "حساسیت تشخیص تاری",
                    subtitle = "متوسط",
                    actionText = "تنظیم",
                    onAction = { /* TODO */ }
                )
            }
            SettingsSection(title = "پوشه‌های مستثنی") {
                SettingsRow(
                    title = "مدیریه پوشه‌های مستثنی",
                    subtitle = "افزودن/حذف پوشه‌ها از اسکن",
                    actionText = "ویرایش",
                    onAction = { /* TODO */ }
                )
            }
            SettingsSection(title = "درباره") {
                SettingsRow(
                    title = "نسخه",
                    subtitle = "۱.۰.۰",
                    actionText = "",
                    onAction = { }
                )
                Divider()
                SettingsRow(
                    title = "مجوز همهٔ فایل‌ها",
                    subtitle = "فعال است",
                    actionText = "باز کردن تنظیمات",
                    onAction = { /* TODO */ }
                )
            }
        }
    }
}

@Composable
fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(text = title, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.size(12.dp))
            content()
        }
    }
}

@Composable
fun SettingsRow(
    title: String,
    subtitle: String,
    actionText: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(end = 16.dp)
        ) {
            Text(text = title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.size(2.dp))
            Text(text = subtitle, fontSize = 12.sp, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (actionText.isNotBlank()) {
            Button(onClick = onAction) {
                Text(text = actionText, fontSize = 13.sp)
            }
        }
    }
}