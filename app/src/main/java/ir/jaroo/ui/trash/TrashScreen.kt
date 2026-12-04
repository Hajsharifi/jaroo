package ir.jaroo.ui.trash

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.ui.theme.StorageGradientWarm
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun TrashScreen() {
    val vm: TrashViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refresh() }

    Column(modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
        Spacer(Modifier.size(8.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent)
        ) {
            Column(
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            if (state.entries.isEmpty()) listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.secondary
                            ) else StorageGradientWarm
                        )
                    )
                    .border(
                        1.dp,
                        Color.White.copy(alpha = 0.18f),
                        RoundedCornerShape(22.dp)
                    )
                    .fillMaxWidth()
                    .padding(18.dp)
            ) {
                Text(
                    "سبد بازیافت",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    state.totalBytes.formatBytesPrecise(),
                    fontSize = 30.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Spacer(Modifier.size(4.dp))
                Text(
                    if (state.entries.isEmpty()) {
                        "سبد خالی است — هر چیزی که حذف کنی اول اینجا می‌آید."
                    } else {
                        "${state.entries.size.toPersianDigits()} فایل منتظر تصمیم تو · تا خالی نکردن سبد، فضا آزاد نمی‌شود."
                    },
                    fontSize = 12.sp,
                    lineHeight = 18.sp,
                    color = Color.White.copy(alpha = 0.85f)
                )
            }
        }

        if (state.entries.isNotEmpty()) {
            Button(
                onClick = vm::requestEmpty,
                enabled = !state.busy,
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError
                )
            ) {
                Text("خالی کردن سبد و آزادسازی فضا", fontSize = 13.sp)
            }
        }

        state.message?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Text(
                    message,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }

        if (state.entries.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("🗑", fontSize = 40.sp)
                Spacer(Modifier.size(10.dp))
                Text("سبد خالی است", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.size(6.dp))
                Text(
                    "فایل‌هایی که برای حذف انتخاب می‌کنی اول اینجا می‌آیند و همیشه قابل بازگردانی‌اند.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.entries, key = { it.id }) { entry ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("🗂", fontSize = 20.sp)
                            Spacer(Modifier.size(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    entry.name,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    entry.sizeBytes.formatBytesPrecise(),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (entry.originalPath.isBlank()) {
                                    Text(
                                        "مسیر اصلی نامشخص؛ فقط پاک‌کردن ممکن است",
                                        fontSize = 10.sp,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                            TextButton(
                                onClick = { vm.restore(entry.id) },
                                enabled = entry.originalPath.isNotBlank() && !state.busy
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = "بازگردانی",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.size(4.dp))
                                Text("بازگردانی", fontSize = 12.sp)
                            }
                        }
                    }
                }
                item { Spacer(Modifier.size(12.dp)) }
            }
        }
    }

    if (state.showEmptyConfirmation) {
        AlertDialog(
            onDismissRequest = vm::dismissEmptyConfirmation,
            title = { Text("خالی کردن سبد؟") },
            text = {
                Text(
                    "${state.entries.size.toPersianDigits()} فایل برای همیشه حذف می‌شود و " +
                        "${state.totalBytes.formatBytesPrecise()} فضا آزاد می‌شود. " +
                        "این کار برگشت‌پذیر نیست."
                )
            },
            confirmButton = {
                TextButton(onClick = vm::confirmEmpty) { Text("بله، پاک کن") }
            },
            dismissButton = {
                TextButton(onClick = vm::dismissEmptyConfirmation) { Text("انصراف") }
            }
        )
    }
}
