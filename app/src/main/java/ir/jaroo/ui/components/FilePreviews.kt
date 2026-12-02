package ir.jaroo.ui.components

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.jaroo.documents.ApkDetails
import ir.jaroo.documents.ApkDetailsReader
import ir.jaroo.documents.ZipEntryInfo
import ir.jaroo.documents.ZipInspector
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Read-only preview of a zip: entry list plus duplicate entries inside it. */
@Composable
fun ArchivePreview(path: String) {
    val entries by produceState<List<ZipEntryInfo>>(emptyList(), path) {
        value = withContext(Dispatchers.IO) { ZipInspector.entries(path) }
    }
    var checkDuplicates by remember(path) { mutableStateOf(false) }
    val duplicates = remember(entries, checkDuplicates) {
        if (checkDuplicates) ZipInspector.verifiedDuplicates(path, entries) else emptyList()
    }

    if (entries.isEmpty()) {
        PreviewMessage("محتوای این آرشیو خوانده نشد یا خالی است. برای rar و 7z فقط نام فایل در دسترس است.")
        return
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${entries.size.toPersianDigits()} فایل داخل آرشیو",
                color = Color.White,
                fontSize = 12.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = { checkDuplicates = !checkDuplicates }) {
                Text(
                    if (checkDuplicates) "بستن بررسی" else "تکراری‌های داخل zip",
                    color = Color.White,
                    fontSize = 11.sp
                )
            }
        }

        if (checkDuplicates) {
            if (duplicates.isEmpty()) {
                Text(
                    "تکراری‌ای داخل این آرشیو پیدا نشد.",
                    color = Color.White.copy(alpha = 0.8f),
                    fontSize = 12.sp
                )
            } else {
                Text(
                    "${duplicates.size.toPersianDigits()} گروه تکراری" +
                        if (duplicates.all { it.verified }) " (تأییدشده با SHA-256)" else " (بر اساس CRC)",
                    color = Color.White,
                    fontSize = 12.sp
                )
                duplicates.take(8).forEach { group ->
                    Text(
                        "${group.names.size.toPersianDigits()} نسخه · " +
                            "${group.size.formatBytesPrecise()} · ${group.names.first()}",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 10.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(Modifier.size(6.dp))
        LazyColumn(Modifier.weight(1f)) {
            items(entries.take(500)) { entry ->
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        entry.name,
                        color = Color.White,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.size(8.dp))
                    Text(
                        entry.size.formatBytesPrecise(),
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 10.sp
                    )
                }
            }
        }
        if (entries.size > 500) {
            Text(
                "فقط ۵۰۰ مورد اول نمایش داده شده.",
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 10.sp
            )
        }
    }
}

/** Manifest and signing certificate of an APK, without installing it. */
@Composable
fun ApkPreview(path: String) {
    val context = LocalContext.current
    val details by produceState<ApkDetails?>(null, path) {
        value = withContext(Dispatchers.IO) { ApkDetailsReader(context).read(path) }
    }
    val apk = details
    if (apk == null) {
        PreviewMessage("اطلاعات این APK خوانده نشد؛ ممکن است فایل خراب یا ناقص باشد.")
        return
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("📦", fontSize = 52.sp)
        InfoLine("نام بسته", apk.packageName)
        InfoLine("نسخه", "${apk.versionName ?: "?"} (${apk.versionCode})")
        InfoLine(
            "وضعیت",
            if (apk.installed) "روی گوشی نصب است" else "روی گوشی نصب نیست"
        )
        apk.signerSha256?.let { fingerprint ->
            InfoLine("اثر انگشت امضا", fingerprint)
        }
    }
}

/** First page of a PDF with simple page navigation. */
@Composable
fun PdfPreview(path: String) {
    var pageIndex by remember(path) { mutableStateOf(0) }
    val page by produceState<PdfPage?>(null, path, pageIndex) {
        value = withContext(Dispatchers.IO) { renderPdfPage(path, pageIndex) }
    }
    val current = page
    if (current == null) {
        PreviewMessage("این PDF خوانده نشد.")
        return
    }

    Column(Modifier.fillMaxSize()) {
        Image(
            bitmap = current.bitmap.asImageBitmap(),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.weight(1f).fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(
                onClick = { if (pageIndex > 0) pageIndex -= 1 },
                enabled = pageIndex > 0
            ) { Text("قبلی", color = Color.White, fontSize = 11.sp) }
            Spacer(Modifier.weight(1f))
            Text(
                "صفحهٔ ${(pageIndex + 1).toPersianDigits()} از " +
                    current.pageCount.toPersianDigits(),
                color = Color.White,
                fontSize = 11.sp
            )
            Spacer(Modifier.weight(1f))
            TextButton(
                onClick = { if (pageIndex < current.pageCount - 1) pageIndex += 1 },
                enabled = pageIndex < current.pageCount - 1
            ) { Text("بعدی", color = Color.White, fontSize = 11.sp) }
        }
    }
}

/** First 200 KB of a text file, enough for a glance. */
@Composable
fun TextPreview(path: String) {
    val content by produceState<String?>(null, path) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                File(path).bufferedReader().use { reader ->
                    val buffer = CharArray(200_000)
                    val read = reader.read(buffer)
                    if (read <= 0) "" else String(buffer, 0, read)
                }
            }.getOrNull()
        }
    }
    val text = content
    if (text == null) {
        PreviewMessage("این فایل متنی خوانده نشد.")
        return
    }

    LazyColumn(Modifier.fillMaxSize()) {
        item {
            Text(
                text,
                color = Color.White,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(Modifier.fillMaxWidth()) {
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 10.sp)
        Text(value, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun PreviewMessage(text: String) {
    Text(
        text,
        color = Color.White.copy(alpha = 0.85f),
        fontSize = 13.sp,
        textAlign = TextAlign.Center
    )
}

private data class PdfPage(
    val bitmap: Bitmap,
    val pageCount: Int
)

private fun renderPdfPage(path: String, index: Int): PdfPage? = runCatching {
    ParcelFileDescriptor.open(File(path), ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { renderer ->
            if (index !in 0 until renderer.pageCount) return@runCatching null
            renderer.openPage(index).use { page ->
                val scale = 2
                val bitmap = Bitmap.createBitmap(
                    (page.width * scale).coerceAtLeast(1),
                    (page.height * scale).coerceAtLeast(1),
                    Bitmap.Config.ARGB_8888
                )
                bitmap.eraseColor(android.graphics.Color.WHITE)
                val matrix = android.graphics.Matrix().apply {
                    setScale(scale.toFloat(), scale.toFloat())
                }
                page.render(bitmap, null, matrix, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                PdfPage(bitmap, renderer.pageCount)
            }
        }
    }
}.getOrNull()
