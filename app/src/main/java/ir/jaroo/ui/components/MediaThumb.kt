package ir.jaroo.ui.components

import android.content.Context
import android.graphics.BitmapFactory
import android.os.Environment
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import android.content.Intent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import kotlin.math.roundToInt
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.VideoFrameDecoder
import coil.request.ImageRequest
import ir.jaroo.ai.FileExplainInput
import ir.jaroo.ai.FileExplainer
import ir.jaroo.photo.PixelArt
import ir.jaroo.search.SimilarItem
import ir.jaroo.search.SimilarState
import ir.jaroo.search.VideoSampler
import ir.jaroo.storage.ZipExtractor
import ir.jaroo.util.FileActions
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** One image loader that also understands video files (frame instead of error). */
object JarooImages {

    @Volatile
    private var instance: ImageLoader? = null

    fun loader(context: Context): ImageLoader =
        instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(context)
                .components { add(VideoFrameDecoder.Factory()) }
                .crossfade(true)
                .build()
                .also { instance = it }
        }
}

/**
 * A square-ish thumbnail for any gallery item: photo, video frame, or a
 * recognisable tile for audio. It never blocks and never throws.
 */
@Composable
fun MediaThumb(
    path: String,
    mimeType: String?,
    modifier: Modifier = Modifier,
    corner: Dp = 14.dp
) {
    val context = LocalContext.current
    val shape = RoundedCornerShape(corner)
    Box(
        modifier = modifier
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        when {
            mimeType?.startsWith("audio/") == true -> {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🎵", fontSize = 26.sp)
                    Text(
                        "صدا",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            else -> {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(path))
                        .crossfade(true)
                        .build(),
                    imageLoader = JarooImages.loader(context),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                if (mimeType?.startsWith("video/") == true) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color.Black.copy(alpha = 0.55f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("▶ ویدیو", fontSize = 9.sp, color = Color.White)
                    }
                }
            }
        }
    }
}

/**
 * Full-screen look at one file before deciding what to do with it. Trash is a
 * separate, explicit button: viewing never changes anything.
 */@Composable
fun MediaPreviewDialog(
    name: String,
    path: String,
    sizeBytes: Long,
    mimeType: String?,
    subtitle: String? = null,
    kind: String? = null,
    width: Int? = null,
    height: Int? = null,
    durationMs: Long? = null,
    modifiedEpochMs: Long? = null,
    blurScore: Double? = null,
    qualityScore: Int? = null,
    pinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    similar: SimilarState? = null,
    onFindSimilar: (() -> Unit)? = null,
    onOpenSimilar: ((SimilarItem) -> Unit)? = null,
    onDismiss: () -> Unit,
    onTrash: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var actionMessage by remember(name) { mutableStateOf<String?>(null) }
    var showPixelArt by remember(name) { mutableStateOf(false) }
    val lowerMimeType = mimeType?.lowercase()
    val isPhoto = lowerMimeType?.startsWith("image/") == true
    val isVideo = lowerMimeType?.startsWith("video/") == true
    val isZip = lowerMimeType == "application/zip" || name.endsWith(".zip", ignoreCase = true)
    val isApk = lowerMimeType == "application/vnd.android.package-archive" ||
        name.endsWith(".apk", ignoreCase = true)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.92f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("بستن", color = Color.White)
                    }
                    Spacer(Modifier.weight(1f))
                    Text(
                        mimeType?.substringBefore('/') ?: "",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 12.sp
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    val lowerMime = mimeType?.lowercase()
                    when {
                        lowerMime?.startsWith("audio/") == true -> AudioPreview(path)
                        lowerMime == "application/vnd.android.package-archive" ||
                            name.endsWith(".apk", ignoreCase = true) -> ApkPreview(path)
                        lowerMime == "application/zip" ||
                            lowerMime == "application/x-zip-compressed" ||
                            lowerMime == "application/x-rar-compressed" ||
                            lowerMime == "application/x-7z-compressed" ||
                            name.endsWith(".zip", ignoreCase = true) ||
                            name.endsWith(".rar", ignoreCase = true) ||
                            name.endsWith(".7z", ignoreCase = true) -> ArchivePreview(path)
                        lowerMime == "application/pdf" ||
                            name.endsWith(".pdf", ignoreCase = true) -> PdfPreview(path)
                        lowerMime?.startsWith("text/") == true ||
                            lowerMime == "application/json" ||
                            lowerMime == "application/xml" -> TextPreview(path)
                        lowerMime?.startsWith("application/") == true ->
                            UnsupportedPreview(path = path)
                        else -> AsyncImage(
                            model = ImageRequest.Builder(LocalContext.current)
                                .data(File(path))
                                .crossfade(true)
                                .build(),
                            imageLoader = JarooImages.loader(LocalContext.current),
                            contentDescription = null,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f)
                    )
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            InfoBadge(previewKindLabel(kind))
                            blurScore?.let { InfoBadge("تیزی: ${it.roundToInt().toPersianDigits()}") }
                            qualityScore?.let { InfoBadge("کیفیت: ${it.toPersianDigits()}") }
                        }
                        Spacer(Modifier.size(6.dp))
                        Text(
                            name,
                            fontWeight = FontWeight.Medium,
                            fontSize = 14.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.size(4.dp))
                        Text(
                            sizeBytes.formatBytesPrecise(),
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (!subtitle.isNullOrBlank()) {
                            Spacer(Modifier.size(4.dp))
                            Text(
                                subtitle,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        var showExplanation by remember(name) { mutableStateOf(false) }
                        TextButton(
                            onClick = { showExplanation = !showExplanation }
                        ) {
                            Text(
                                if (showExplanation) "بستن توضیح" else "توضیح بده",
                                fontSize = 11.sp
                            )
                        }
                        if (showExplanation) {
                            Text(
                                FileExplainer.explain(
                                    FileExplainInput(
                                        name = name,
                                        kind = kind,
                                        sizeBytes = sizeBytes,
                                        width = width,
                                        height = height,
                                        durationMs = durationMs,
                                        lastModifiedEpochMs = modifiedEpochMs
                                    )
                                ),
                                fontSize = 11.sp,
                                lineHeight = 18.sp
                            )
                        }
                        if (onFindSimilar != null) {
                            TextButton(onClick = onFindSimilar) {
                                Text("پیدا کردن مشابه", fontSize = 11.sp)
                            }
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            TextButton(
                                onClick = {
                                    val intent = FileActions.shareIntent(context, File(path), mimeType)
                                    if (intent == null) {
                                        actionMessage = "اشتراک‌گذاری ممکن نشد."
                                    } else {
                                        runCatching { context.startActivity(intent) }
                                    }
                                }
                            ) { Text("اشتراک‌گذاری", fontSize = 11.sp) }
                            TextButton(
                                onClick = {
                                    val intent = FileActions.shareIntent(
                                        context,
                                        File(path),
                                        mimeType,
                                        stripLocation = true
                                    )
                                    if (intent == null) {
                                        actionMessage = "اشتراک‌گذاری ممکن نشد."
                                    } else {
                                        runCatching { context.startActivity(intent) }
                                    }
                                }
                            ) { Text("اشتراک بدون موقعیت", fontSize = 11.sp) }
                            TextButton(
                                onClick = {
                                    val intent = FileActions.openIntent(context, File(path), mimeType)
                                    if (intent == null) {
                                        actionMessage = "برنامه‌ای برای باز کردن پیدا نشد."
                                    } else {
                                        runCatching { context.startActivity(intent) }
                                    }
                                }
                            ) { Text("باز کردن با", fontSize = 11.sp) }
                            TextButton(
                                onClick = {
                                    scope.launch {
                                        actionMessage = "در حال ساخت zip…"
                                        val dir = android.os.Environment
                                            .getExternalStoragePublicDirectory(
                                                android.os.Environment.DIRECTORY_DOWNLOADS
                                            )
                                        val destination = File(
                                            dir,
                                            FileActions.zipName(listOf(File(path)))
                                        )
                                        val ok = withContext(Dispatchers.IO) {
                                            FileActions.zip(listOf(File(path)), destination)
                                        }
                                        actionMessage = if (ok) {
                                            "zip ساخته شد: ${destination.absolutePath}"
                                        } else {
                                            "ساخت zip ممکن نشد."
                                        }
                                    }
                                }
                            ) { Text("zip", fontSize = 11.sp) }
                            if (isPhoto) {
                                TextButton(onClick = { showPixelArt = true }) {
                                    Text("پیکسل‌آرت", fontSize = 11.sp)
                                }
                            }
                            if (isVideo) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            actionMessage = "در حال ساخت کاور…"
                                            val bytes = withContext(Dispatchers.IO) {
                                                VideoSampler.frameJpeg(path)
                                            }
                                            if (bytes == null) {
                                                actionMessage = "کاور ساخته نشد."
                                                return@launch
                                            }
                                            val dir = File(
                                                Environment.getExternalStoragePublicDirectory(
                                                    Environment.DIRECTORY_PICTURES
                                                ),
                                                "Jaroo covers"
                                            )
                                            dir.mkdirs()
                                            val dest = File(
                                                dir,
                                                name.substringBeforeLast('.') + "-cover.jpg"
                                            )
                                            val ok = withContext(Dispatchers.IO) {
                                                runCatching { dest.writeBytes(bytes); true }
                                                    .getOrDefault(false)
                                            }
                                            actionMessage = if (ok) {
                                                "کاور ذخیره شد: ${dest.absolutePath}"
                                            } else {
                                                "ذخیرهٔ کاور ممکن نشد."
                                            }
                                        }
                                    }
                                ) { Text("ذخیرهٔ کاور", fontSize = 11.sp) }
                            }
                            if (isZip) {
                                TextButton(
                                    onClick = {
                                        scope.launch {
                                            actionMessage = "در حال استخراج…"
                                            val dir = File(
                                                Environment.getExternalStoragePublicDirectory(
                                                    Environment.DIRECTORY_DOWNLOADS
                                                ),
                                                name.substringBeforeLast('.')
                                            )
                                            val result = withContext(Dispatchers.IO) {
                                                ZipExtractor.extract(File(path), dir)
                                            }
                                            actionMessage = if (result.failed > 0) {
                                                "استخراج ناموفق بود."
                                            } else {
                                                "${result.extracted} فایل استخراج شد: ${dir.absolutePath}"
                                            }
                                        }
                                    }
                                ) { Text("استخراج", fontSize = 11.sp) }
                            }
                            if (isApk) {
                                TextButton(
                                    onClick = {
                                        val intent = FileActions.openIntent(
                                            context,
                                            File(path),
                                            "application/vnd.android.package-archive"
                                        )
                                        if (intent == null) {
                                            actionMessage = "نصب ممکن نشد."
                                        } else {
                                            runCatching { context.startActivity(intent) }
                                        }
                                    }
                                ) { Text("نصب", fontSize = 11.sp) }
                            }
                            if (onTogglePin != null) {
                                TextButton(onClick = onTogglePin) {
                                    Text(
                                        if (pinned) "برداشتن نشانه" else "نگه‌داشتن",
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                        actionMessage?.let { text ->
                            Text(
                                text,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        similar?.let { result ->
                            when {
                                result.loading -> Text(
                                    "در حال جست‌وجوی مشابه…",
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                result.message != null -> Text(
                                    result.message,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                result.items.isNotEmpty() -> {
                                    Text("مشابه‌ها در ایندکس:", fontSize = 11.sp)
                                    Spacer(Modifier.size(4.dp))
                                    LazyRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        items(result.items, key = { it.path }) { item ->
                                            Column(
                                                modifier = Modifier
                                                    .width(72.dp)
                                                    .clickable(enabled = onOpenSimilar != null) {
                                                        onOpenSimilar?.invoke(item)
                                                    },
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                MediaThumb(
                                                    path = item.path,
                                                    mimeType = item.mimeType,
                                                    modifier = Modifier.size(72.dp),
                                                    corner = 8.dp
                                                )
                                                Text(
                                                    "${item.percent.toPersianDigits()}٪",
                                                    fontSize = 9.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (onTrash != null) {
                            Spacer(Modifier.size(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = onTrash) { Text("انتقال به سبد") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPixelArt) {
        PixelArtDialog(
            path = path,
            name = name,
            onDismiss = { showPixelArt = false },
            onSaved = { actionMessage = it }
        )
    }
}

@Composable
private fun PixelArtDialog(
    path: String,
    name: String,
    onDismiss: () -> Unit,
    onSaved: (String) -> Unit
) {
    var size by remember { mutableStateOf(32) }
    var palette by remember { mutableStateOf(16) }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("پیکسل‌آرت") },
        text = {
            Column {
                Text("اندازه", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(16, 32, 64).forEach { option ->
                        FilterChip(
                            selected = size == option,
                            onClick = { size = option },
                            label = { Text(option.toString(), fontSize = 11.sp) }
                        )
                    }
                }
                Spacer(Modifier.size(8.dp))
                Text("تعداد رنگ", fontSize = 12.sp)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(8, 16, 32).forEach { option ->
                        FilterChip(
                            selected = palette == option,
                            onClick = { palette = option },
                            label = { Text(option.toString(), fontSize = 11.sp) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                val bitmap = BitmapFactory.decodeFile(path)
                                    ?: return@runCatching null
                                val art = PixelArt.render(bitmap, size, palette)
                                bitmap.recycle()
                                val dir = File(
                                    Environment.getExternalStoragePublicDirectory(
                                        Environment.DIRECTORY_PICTURES
                                    ),
                                    "Jaroo pixel art"
                                )
                                dir.mkdirs()
                                val dest = File(
                                    dir,
                                    name.substringBeforeLast('.') + "-pixel.png"
                                )
                                dest.outputStream().use {
                                    art.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                                }
                                art.recycle()
                                dest.absolutePath
                            }.getOrNull()
                        }
                        onSaved(
                            if (result != null) {
                                "پیکسل‌آرت ذخیره شد: $result"
                            } else {
                                "ساخت پیکسل‌آرت ممکن نشد."
                            }
                        )
                        onDismiss()
                    }
                }
            ) { Text("ذخیره") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("انصراف") }
        }
    )
}

private fun previewKindLabel(kind: String?): String = when (kind) {
    "PHOTO" -> "عکس"
    "VIDEO" -> "ویدیو"
    "AUDIO" -> "صدا"
    "DOCUMENT" -> "سند"
    "ARCHIVE" -> "آرشیو"
    "APK" -> "APK"
    else -> "فایل"
}

@Composable
private fun InfoBadge(text: String) {
    Text(
        text,
        fontSize = 10.sp,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** Documents like docx have no in-app preview; offer the system viewer. */
@Composable
private fun UnsupportedPreview(path: String) {
    val context = LocalContext.current
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("📄", fontSize = 56.sp)
        Spacer(Modifier.size(10.dp))
        Text(
            "پیش‌نمایش این نوع فایل داخل برنامه نیست.",
            color = Color.White,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.size(12.dp))
        OutlinedButton(
            onClick = {
                runCatching {
                    val uri = androidx.core.content.FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        File(path)
                    )
                    val intent = Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, "*/*")
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    context.startActivity(intent)
                }
            }
        ) { Text("باز کردن با برنامهٔ دیگر", fontSize = 12.sp) }
    }
}

@Composable
private fun AudioPreview(path: String) {
    val playing = androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(false)
    }
    val player = androidx.compose.runtime.remember { android.media.MediaPlayer() }

    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { runCatching { player.release() } }
    }

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text("🎵", fontSize = 72.sp)
        Spacer(Modifier.size(12.dp))
        Text("فایل صوتی", color = Color.White, fontSize = 16.sp)
        Spacer(Modifier.size(14.dp))
        Button(
            onClick = {
                if (playing.value) {
                    runCatching { player.pause() }
                    playing.value = false
                } else {
                    runCatching {
                        player.reset()
                        player.setDataSource(path)
                        player.setOnCompletionListener { playing.value = false }
                        player.prepare()
                        player.start()
                        playing.value = true
                    }.onFailure { playing.value = false }
                }
            }
        ) {
            Text(if (playing.value) "توقف" else "پخش نمونه")
        }
    }
}
