package ir.jaroo.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.ui.theme.StorageGradient
import ir.jaroo.util.toPersianDigits

@Composable
fun SettingsScreen(onOpenGuide: () -> Unit = {}) {
    val vm: SettingsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let(vm::importModel) }

    var confirmRestore by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var pinDialog by remember { mutableStateOf<String?>(null) } // "set" | "disable" | null

    val backupWriter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri -> uri?.let(vm::exportBackup) }

    val backupReader = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> uri?.let { restoreUri = it; confirmRestore = true } }

    val csvWriter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri -> uri?.let(vm::exportCsv) }

    val htmlWriter = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/html")
    ) { uri -> uri?.let(vm::exportHtml) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(StorageGradient))
                .padding(16.dp)
        ) {
            Column {
                Text(
                    "تنظیمات",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    "همه‌چیز روی همین گوشی می‌ماند.",
                    color = Color.White.copy(alpha = 0.85f),
                    fontSize = 11.sp
                )
            }
        }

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
                title = "آرشیوهای قدیمی‌تر از",
                value = "${state.archiveDays.toPersianDigits()} روز",
                options = listOf(90, 180, 365, 730),
                current = state.archiveDays,
                onSelect = vm::setArchiveDays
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

        SettingsSection("جست‌وجوی معنایی") {
            CycleRow(
                title = "کیفیت ایندکس",
                value = if (state.indexDimension >= 768) "بالا (۷۶۸ بُعد)" else "سریع (۲۵۶ بُعد)",
                options = listOf(256, 768),
                current = state.indexDimension,
                onSelect = vm::setIndexDimension
            )
            Text(
                "کیفیت بالا دقت بیشتری می‌دهد، ولی ایندکس حدود سه برابر بزرگ‌تر و " +
                    "ساختش کندتر است. با تغییر کیفیت، ایندکس پاک و دوباره ساخته می‌شود.",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        SettingsSection("یادآور اسکن") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("یادآوری دوره‌ای", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "یک اعلان برای یادآوری اسکن؛ خودش اسکن را شروع نمی‌کند.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.scanReminderEnabled,
                    onCheckedChange = vm::setScanReminder
                )
            }
            if (state.scanReminderEnabled) {
                Divider()
                CycleRow(
                    title = "هر چند وقت یک‌بار",
                    value = "${state.scanReminderDays.toPersianDigits()} روز",
                    options = listOf(3, 7, 14, 30),
                    current = state.scanReminderDays,
                    onSelect = vm::setScanReminderDays
                )
            }
            Divider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("اسکن خودکار", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "اگر اسکن به‌موقع انجام نشده باشد، خودش اسکن را شروع می‌کند؛ " +
                            "اگر اندروید اجازه ندهد، اعلان یادآوری می‌فرستد.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.periodicScanEnabled,
                    onCheckedChange = vm::setPeriodicScan
                )
            }
        }

        SettingsSection("قفل برنامه") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("قفل با PIN", fontSize = 14.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "باز کردن برنامه نیاز به ۴ رقم دارد. اگر فراموش کنی، باید دادهٔ " +
                            "برنامه پاک شود؛ فقط قفل ساده است، نه رمزنگاری.",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = state.pinEnabled,
                    onCheckedChange = { if (it) pinDialog = "set" else pinDialog = "disable" }
                )
            }
            if (state.pinEnabled) {
                Button(onClick = { pinDialog = "set" }, modifier = Modifier.padding(top = 4.dp)) {
                    Text("تغییر PIN", fontSize = 12.sp)
                }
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

        SettingsSection("پشتیبان‌گیری و بازیابی") {
            Text(
                "اسکن‌ها، برچسب‌ها و ایندکس جست‌وجو در یک فایل ذخیره می‌شود. " +
                    "مدل‌های هوش مصنوعی شامل نمی‌شوند.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { backupWriter.launch("jaroo-backup.db") },
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f)
                ) { Text("ذخیرهٔ پشتیبان", fontSize = 12.sp) }
                Button(
                    onClick = { backupReader.launch(arrayOf("*/*")) },
                    enabled = !state.busy,
                    modifier = Modifier.weight(1f)
                ) { Text("بازیابی", fontSize = 12.sp) }
            }
            Button(
                onClick = { csvWriter.launch("jaroo-scan.csv") },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) { Text("خروجی CSV از نتیجهٔ اسکن", fontSize = 12.sp) }
            Button(
                onClick = { htmlWriter.launch("jaroo-report.html") },
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) { Text("گزارش HTML حافظه", fontSize = 12.sp) }
        }

        SettingsSection("راهنما") {
            Text(
                "توضیح کوتاه هر بخش و قاعده‌های ایمنی جارو.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Button(
                onClick = onOpenGuide,
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
            ) { Text("باز کردن راهنما", fontSize = 12.sp) }
        }

        state.lastCrash?.let { crash ->
            SettingsSection("گزارش خطای اخیر") {
                Text(
                    "اگر برنامه کرش کرده، متن زیر همان است؛ آن را کپی کن و بفرست.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    crash,
                    fontSize = 10.sp,
                    lineHeight = 14.sp,
                    fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                    maxLines = 8,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp)
                )
                TextButton(onClick = vm::clearCrash) { Text("پاک کردن گزارش") }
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

    pinDialog?.let { mode ->
        var input by remember(mode) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { pinDialog = null },
            title = { Text(if (mode == "set") "PIN جدید" else "PIN فعلی را وارد کن") },
            text = {
                androidx.compose.material3.OutlinedTextField(
                    value = input,
                    onValueChange = { if (it.all { c -> c.isDigit() }) input = it.take(8) },
                    label = { Text("PIN (حداقل ۴ رقم)") },
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                        keyboardType = androidx.compose.ui.text.input.KeyboardType.Number
                    )
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (mode == "set") vm.enablePin(input) else vm.disablePin(input)
                        pinDialog = null
                    }
                ) { Text(if (mode == "set") "فعال‌سازی" else "غیرفعال‌سازی") }
            },
            dismissButton = {
                TextButton(onClick = { pinDialog = null }) { Text("انصراف") }
            }
        )
    }

    if (confirmRestore) {
        AlertDialog(
            onDismissRequest = { confirmRestore = false; restoreUri = null },
            title = { Text("بازیابی پشتیبان؟") },
            text = {
                Text(
                    "دیتابیس فعلی (اسکن‌ها، ایندکس، سبد) با محتوای فایل پشتیبان جایگزین " +
                        "می‌شود و برنامه بسته می‌شود. مدل‌ها دست‌نخورده می‌مانند."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmRestore = false
                        restoreUri?.let(vm::importBackup)
                        restoreUri = null
                    }
                ) { Text("بازیابی") }
            },
            dismissButton = {
                TextButton(
                    onClick = { confirmRestore = false; restoreUri = null }
                ) { Text("انصراف") }
            }
        )
    }
}

@Composable
private fun SettingsSection(title: String, content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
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