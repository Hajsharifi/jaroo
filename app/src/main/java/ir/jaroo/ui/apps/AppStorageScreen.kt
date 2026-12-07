package ir.jaroo.ui.apps

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.util.AppStorageSort
import ir.jaroo.util.AppStorageSorter
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

/** Per-app data/cache attribution, opt-in through Android's usage-access screen. */
@Composable
fun AppStorageScreen(onBack: () -> Unit = {}) {
    val vm: AppStorageViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var query by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf(AppStorageSort.TOTAL) }
    var onlyUnused by remember { mutableStateOf(false) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) vm.onResume()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text("سهم اپ‌ها از حافظه", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            TextButton(onClick = vm::load) { Text("به‌روزرسانی", fontSize = 11.sp) }
        }

        if (state.loading) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp)) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                Text(
                    "در حال خواندن آمار حافظهٔ اپ‌ها… (چند ثانیه طول می‌کشد)",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!state.loading) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("جستجوی اپ") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 4.dp),
                singleLine = true
            )
        }

        if (state.showPermissionCard) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text(
                        AppStorageUi.permissionTitle(state.access),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        AppStorageUi.permissionBody(state.access),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Spacer(Modifier.size(8.dp))
                    Button(
                        onClick = {
                            val specific = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                .setData(Uri.parse("package:${context.packageName}"))
                            runCatching { context.startActivity(specific) }
                                .onFailure {
                                    runCatching {
                                        context.startActivity(
                                            Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
                                        )
                                    }
                                }
                        }
                    ) { Text("باز کردن تنظیمات دسترسی") }
                    Text(
                        "اگر جارو در لیست نبود، از «دسترسی به آمار مصرف» همین صفحه را باز کن.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }
        }

        state.message?.let { message ->
            Text(
                message,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
            )
        }

        state.diagnostics?.let { diagnostics ->
            var showDiagnostics by remember { mutableStateOf(false) }
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "عیب‌یابی",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { showDiagnostics = !showDiagnostics }) {
                            Text(
                                if (showDiagnostics) "بستن" else "نمایش گزارش",
                                fontSize = 11.sp
                            )
                        }
                    }
                    if (showDiagnostics) {
                        Text(
                            AppStorageDiagnosticsReport.format(diagnostics),
                            fontSize = 9.sp,
                            lineHeight = 14.sp,
                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            TextButton(
                                onClick = {
                                    val clipboard = context.getSystemService(
                                        Context.CLIPBOARD_SERVICE
                                    ) as? ClipboardManager
                                    clipboard?.setPrimaryClip(
                                        ClipData.newPlainText(
                                            "Jaroo storage diagnostics",
                                            AppStorageDiagnosticsReport.format(diagnostics)
                                        )
                                    )
                                }
                            ) { Text("کپی گزارش", fontSize = 11.sp) }
                            TextButton(onClick = vm::load) {
                                Text("تلاش دوباره", fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        if (state.entries.isNotEmpty()) {
            Text(
                "در کل ${state.totalBytes.formatBytesPrecise()} داده و کش",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
            Text(
                "منبع: ${AppStorageUi.sourceLabel(state.source)}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
            Text(
                AppStorageUi.platformNote(),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 2.dp)
            )
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                )
            ) {
                Text(
                    AppStorageUi.guideText(),
                    fontSize = 11.sp,
                    lineHeight = 18.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }

        if (state.unused.isNotEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "اپ‌های بلااستفاده",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "${state.unused.size.toPersianDigits()} اپ در ۶ ماه گذشته باز نشده‌اند · " +
                            state.unusedBytes.formatBytesPrecise(),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onTertiaryContainer
                    )
                    TextButton(onClick = { onlyUnused = !onlyUnused }) {
                        Text(
                            if (onlyUnused) "نمایش همهٔ اپ‌ها" else "فقط همین‌ها را نشان بده",
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }

        if (state.entries.isNotEmpty()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AppStorageSort.entries.forEach { mode ->
                    FilterChip(
                        selected = sortMode == mode,
                        onClick = { sortMode = mode },
                        label = { Text(sortLabel(mode), fontSize = 11.sp) }
                    )
                }
            }
        }

        val visible = AppStorageSearch.filter(
            if (onlyUnused) AppStorageSorter.sort(state.unused, sortMode)
            else AppStorageSorter.sort(state.entries, sortMode),
            query
        )

        if (state.entries.isNotEmpty() && visible.isEmpty()) {
            Text(
                AppStorageUi.emptySearchText(),
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(visible, key = { it.packageName }) { entry ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val icon = remember(entry.packageName) {
                            loadAppIcon(context, entry.packageName)
                        }
                        icon?.let {
                            Image(
                                bitmap = it,
                                contentDescription = null,
                                modifier = Modifier.size(34.dp),
                                contentScale = ContentScale.Fit
                            )
                            Spacer(Modifier.size(10.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(
                                entry.label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                entry.packageName,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                "اپ ${entry.appBytes.formatBytesPrecise()} · " +
                                    "داده ${entry.dataBytes.formatBytesPrecise()} · " +
                                    "کش ${entry.cacheBytes.formatBytesPrecise()}",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            entry.totalBytes.formatBytesPrecise(),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(Modifier.size(4.dp))
                        TextButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        AppSettingsIntent.appDetails(entry.packageName)
                                    )
                                }.onFailure {
                                    android.widget.Toast.makeText(
                                        context,
                                        "برنامه باز نشد",
                                        android.widget.Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        ) { Text("تنظیمات", fontSize = 11.sp) }
                    }
                }
            }
            item {
                TextButton(onClick = vm::load) {
                    Text("به‌روزرسانی (${visible.size.toPersianDigits()} اپ)")
                }
            }
        }
    }
}

private fun sortLabel(mode: AppStorageSort): String = when (mode) {
    AppStorageSort.TOTAL -> "کل"
    AppStorageSort.CACHE -> "کش"
    AppStorageSort.DATA -> "داده"
}

private val appIconCache = android.util.LruCache<String, androidx.compose.ui.graphics.ImageBitmap>(96)

/** The app's launcher icon as a bitmap, cached; null when it cannot be read. */
private fun loadAppIcon(
    context: Context,
    packageName: String
): androidx.compose.ui.graphics.ImageBitmap? {
    appIconCache.get(packageName)?.let { return it }
    return runCatching {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        val width = drawable.intrinsicWidth.coerceAtLeast(48)
        val height = drawable.intrinsicHeight.coerceAtLeast(48)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        bitmap.asImageBitmap().also { appIconCache.put(packageName, it) }
    }.getOrNull()
}
