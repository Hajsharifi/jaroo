package ir.jaroo.ui.components

import android.content.Context
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
import ir.jaroo.util.formatBytesPrecise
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
    onDismiss: () -> Unit,
    onTrash: (() -> Unit)? = null
) {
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
