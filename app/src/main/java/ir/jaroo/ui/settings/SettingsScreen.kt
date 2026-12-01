package ir.jaroo.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.util.toPersianDigits

@Composable
fun SettingsScreen() {
    val vm: SettingsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(vm::importModel) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("تنظیمات", fontSize = 20.sp, fontWeight = FontWeight.Bold)

        SettingsSection("آستانه‌های اسکن") {
            CycleRow(
                title = "حداقل اندازهٔ فایل تکراری",
                value = "${state.minDuplicateKb.toPersianDigits()} کیلوبایت",
                options = listOf(128, 256, 512, 1024),
                current = state.minDuplicateKb,
                onSelect = vm::setMinDuplicateKb
            )
            Divider()
            CycleRow(
                title = "اسکرین‌شات‌های قدیمی‌تر از",
                value = "${state.screenshotDays.toPersianDigits()} روز",
                options = listOf(7, 30, 60, 90),
                current = state.screenshotDays,
                onSelect = vm::setScreenshotDays
            )
            Divider()
            CycleRow(
                title = "دانلودهای قدیمی‌تر از",
                value = "${state.downloadDays.toPersianDigits()} روز",
                options = listOf(30, 60, 90, 180),
                current = state.downloadDays,
                onSelect = vm::setDownloadDays
            )
            Divider()
            CycleRow(
                title = "فایل‌های بزرگ‌تر از",
                value = "${state.largeFileMb.toPersianDigits()} مگابایت",
                options = listOf(50, 100, 200, 500),
                current = state.largeFileMb,
                onSelect = vm::setLargeFileMb
            )
            Divider()
            CycleRow(
                title = "حساسیت تشخیص تاری",
                value = when (state.blurPreset) {
                    60 -> "سخت‌گیرانه"
                    100 -> "متوسط"
                    else -> "ملایم"
                },
                options = listOf(60, 100, 160),
                current = state.blurPreset,
                onSelect = vm::setBlurPreset
            )
            Divider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("نمایش فایل‌های مخفی", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "پوشه‌هایی که با نقطه شروع می‌شوند",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = state.includeHidden, onCheckedChange = vm::setIncludeHidden)
            }
        }

        SettingsSection("ظاهر") {
            Text(
                "حالت رنگی برنامه",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Row(
                modifier = Modifier.padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = state.themeMode == 0,
                    onClick = { vm.setThemeMode(0) },
                    label = { Text("سیستم", fontSize = 12.sp) }
                )
                FilterChip(
                    selected = state.themeMode == 1,
                    onClick = { vm.setThemeMode(1) },
                    label = { Text("روشن", fontSize = 12.sp) }
                )
                FilterChip(
                    selected = state.themeMode == 2,
                    onClick = { vm.setThemeMode(2) },
                    label = { Text("تاریک", fontSize = 12.sp) }
                )
            }
        }

        SettingsSection("مدل هوش مصنوعی") {
            Text(
                "وضعیت: ${if (state.modelInstalled) "مدل نصب و فعال است" else "مدلی نصب نشده"}",
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                "مدل کامل روی خود گوشی اجرا می‌شود (LiteRT-LM) و هیچ درخواستی به اینترنت نمی‌رود. " +
                    "برای دانلود، بررسی امضا و انتخاب میان مدل‌ها از تب «مدل‌ها» استفاده کن.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { picker.launch(arrayOf("application/octet-stream", "*/*")) },
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f)
                ) { Text("افزودن فایل مدل") }
                Button(
                    onClick = vm::downloadDefaultModel,
                    modifier = Modifier.weight(1f)
                ) { Text("مدل پیشنهادی") }
            }
        }

        state.message?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
            ) {
                Text(
                    message,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        SettingsSection("درباره") {
            Text("جارو — مشاور حافظهٔ اندروید", fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(
                "همه‌چیز روی خود گوشی پردازش می‌شود. هیچ فایلی آپلود نمی‌شود و هیچ فایلی بدون تأیید تو حذف نمی‌شود.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        androidx.compose.foundation.layout.Spacer(Modifier.size(24.dp))
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            androidx.compose.foundation.layout.Spacer(Modifier.size(8.dp))
            content()
        }
    }
}

@Composable
private fun Divider() = HorizontalDivider(
    modifier = Modifier.padding(vertical = 4.dp),
    color = MaterialTheme.colorScheme.outlineVariant
)

@Composable
private fun CycleRow(
    title: String,
    value: String,
    options: List<Int>,
    current: Int,
    onSelect: (Int) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            Text(value, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        TextButton(onClick = {
            val idx = options.indexOf(current)
            val next = options[(idx + 1).coerceAtLeast(0) % options.size]
            onSelect(next)
        }) { Text("تغییر") }
    }
}