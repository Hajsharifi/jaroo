package ir.jaroo.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.jaroo.data.db.entity.ScannedFile
import ir.jaroo.ui.components.MediaThumb
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits
import kotlin.math.roundToInt

/**
 * Side-by-side review of one duplicate cluster. The advisor's choice is marked
 * but never locked: the user can select any copy, including the kept one.
 */
@Composable
fun DuplicateCompareDialog(
    group: DuplicateGroupView,
    onTrashIds: (Set<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    var selected by remember(group) { mutableStateOf(emptySet<Long>()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(14.dp)
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "مقایسهٔ ${group.members.size.toPersianDigits()} نسخه",
                        color = Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text("بستن", color = Color.White) }
                }

                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(group.members, key = { it.id }) { file ->
                        CompareCard(
                            file = file,
                            isKeep = file.id == group.keepId,
                            selected = file.id in selected,
                            onToggle = {
                                selected = if (file.id in selected) {
                                    selected - file.id
                                } else {
                                    selected + file.id
                                }
                            }
                        )
                    }
                }

                Spacer(Modifier.size(10.dp))
                Button(
                    onClick = {
                        if (selected.isNotEmpty()) {
                            onTrashIds(selected)
                            onDismiss()
                        }
                    },
                    enabled = selected.isNotEmpty(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        if (selected.isEmpty()) {
                            "یک نسخه را برای حذف انتخاب کن"
                        } else {
                            "انتقال ${selected.size.toPersianDigits()} نسخه به سبد"
                        },
                        fontSize = 13.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun CompareCard(
    file: ScannedFile,
    isKeep: Boolean,
    selected: Boolean,
    onToggle: () -> Unit
) {
    Card(
        modifier = Modifier.width(260.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
    ) {
        Column(Modifier.padding(10.dp)) {
            MediaThumb(
                path = file.path,
                mimeType = file.mimeType,
                modifier = Modifier.fillMaxWidth().height(230.dp),
                corner = 12.dp
            )
            Spacer(Modifier.size(8.dp))
            Text(
                file.name,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.size(4.dp))
            Text(
                file.sizeBytes.formatBytesPrecise() +
                    (if (file.width != null && file.height != null) {
                        " · ${file.width}×${file.height}"
                    } else {
                        ""
                    }),
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.size(8.dp))
            if (isKeep) {
                Text(
                    "پیشنهاد ما برای نگه‌داشتن",
                    fontSize = 10.sp,
                    color = Color(0xFF1B5E20),
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.size(4.dp))
            }
            FilterChip(
                selected = selected,
                onClick = onToggle,
                label = {
                    Text(if (selected) "برای حذف انتخاب شد" else "انتخاب برای حذف", fontSize = 10.sp)
                }
            )
        }
    }
}

/**
 * One-by-one swipe review.
 *
 * Swipe left marks the current file for trash, swipe right keeps it. Nothing is
 * moved until the final confirmation button, and the copy the advisor suggests
 * keeping stays visible as a reference.
 */
@Composable
fun ReviewDialog(
    files: List<ScannedFile>,
    reference: ScannedFile?,
    onTrashIds: (Set<Long>) -> Unit,
    onDismiss: () -> Unit
) {
    var index by remember(files) { mutableStateOf(0) }
    var marked by remember(files) { mutableStateOf(emptySet<Long>()) }
    var offsetX by remember(index) { mutableStateOf(0f) }
    var finished by remember(files) { mutableStateOf(files.isEmpty()) }
    val threshold = 140f

    fun advance() {
        offsetX = 0f
        index += 1
        if (index >= files.size) finished = true
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(16.dp)
        ) {
            Column(Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "مرور سریع",
                        color = Color.White,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.weight(1f))
                    if (!finished) {
                        Text(
                            "${(index + 1).toPersianDigits()} از ${files.size.toPersianDigits()}",
                            color = Color.White.copy(alpha = 0.8f),
                            fontSize = 12.sp
                        )
                    }
                    TextButton(onClick = onDismiss) { Text("بستن", color = Color.White) }
                }

                if (finished) {
                    Summary(
                        marked = marked,
                        onConfirm = {
                            onTrashIds(marked)
                            onDismiss()
                        }
                    )
                } else {
                    val current = files[index]
                    reference?.let {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MediaThumb(
                                path = it.path,
                                mimeType = it.mimeType,
                                modifier = Modifier.size(40.dp),
                                corner = 8.dp
                            )
                            Spacer(Modifier.size(8.dp))
                            Text(
                                "نسخهٔ پیشنهادی برای نگه‌داشتن: ${it.name}",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 10.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .offset { IntOffset(offsetX.roundToInt(), 0) }
                            .pointerInput(current.id) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        when {
                                            offsetX <= -threshold -> {
                                                marked = marked + current.id
                                                advance()
                                            }
                                            offsetX >= threshold -> advance()
                                            else -> offsetX = 0f
                                        }
                                    },
                                    onHorizontalDrag = { _, dragAmount ->
                                        offsetX += dragAmount
                                    }
                                )
                            }
                    ) {
                        Card(modifier = Modifier.fillMaxSize()) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                MediaThumb(
                                    path = current.path,
                                    mimeType = current.mimeType,
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    corner = 14.dp
                                )
                                Spacer(Modifier.size(8.dp))
                                Text(
                                    current.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    current.sizeBytes.formatBytesPrecise(),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (current.id in marked) {
                                    Spacer(Modifier.size(4.dp))
                                    Text(
                                        "برای حذف علامت خورد",
                                        fontSize = 10.sp,
                                        color = Color(0xFF8D2F00),
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.size(10.dp))
                    Text(
                        "به چپ بکش = به سبد · به راست بکش = نگه دار",
                        color = Color.White.copy(alpha = 0.75f),
                        fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center
                    )
                    Spacer(Modifier.size(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                marked = marked + current.id
                                advance()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("به سبد", fontSize = 12.sp) }
                        OutlinedButton(
                            onClick = { advance() },
                            modifier = Modifier.weight(1f)
                        ) { Text("نگه دار", fontSize = 12.sp) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ColumnScope.Summary(marked: Set<Long>, onConfirm: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().weight(1f),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            if (marked.isEmpty()) "چیزی برای حذف انتخاب نکردی" else
                "${marked.size.toPersianDigits()} مورد برای حذف انتخاب شد",
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.size(8.dp))
        Text(
            "هیچ فایلی تا زدن دکمهٔ زیر جابه‌جا نمی‌شود.",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.size(16.dp))
        Button(
            onClick = onConfirm,
            enabled = marked.isNotEmpty(),
            modifier = Modifier.fillMaxWidth(0.8f)
        ) {
            Text("انتقال به سبد", fontSize = 13.sp)
        }
    }
}
