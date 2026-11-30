package ir.jaroo.ui.category

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun CategoryScreen(tag: String, onBack: () -> Unit = {}) {
    val vm: CategoryViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(tag) { vm.init(tag) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
        }
        CategoryHeader(state, onToggleAll = vm::toggleAll)

        if (state.isWarningCategory) {
            WarningBanner()
        }

        if (state.files.isEmpty()) {
            EmptyCategory()
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                items(state.files, key = { it.id }) { file ->
                    FileRow(
                        name = file.name,
                        size = file.sizeBytes,
                        path = file.path,
                        checked = file.id in state.selectedIds,
                        onToggle = { vm.toggle(file.id) }
                    )
                }
            }
        }

        state.message?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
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

        Button(
            onClick = vm::moveSelectedToTrash,
            enabled = state.selectedIds.isNotEmpty() && !state.busy,
            modifier = Modifier.fillMaxWidth().padding(12.dp)
        ) {
            Text(
                if (state.selectedIds.isEmpty()) "موارد را انتخاب کن"
                else "انتقال ${state.selectedIds.size.toPersianDigits()} فایل (${state.selectedBytes.formatBytesPrecise()}) به سبد"
            )
        }
    }
}

@Composable
private fun CategoryHeader(state: CategoryUiState, onToggleAll: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(12.dp),
        elevation = CardDefaults.cardElevation(1.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(state.title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    "${state.files.size.toPersianDigits()} فایل · ${state.files.sumOf { it.sizeBytes }.formatBytesPrecise()}",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (state.files.isNotEmpty()) {
                    TextButton(onClick = onToggleAll) {
                        Text(
                            if (state.selectedIds.size == state.files.size) "لغو انتخاب همه"
                            else "انتخاب همه"
                        )
                    }
                }
            }
            state.hint?.let {
                Text(it, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun WarningBanner() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
    ) {
        Text(
            "⚠ این فایل‌ها به اپ‌های دیگر تعلق دارند. حذفشان می‌تواند در آن اپ مشکل ایجاد کند.",
            modifier = Modifier.padding(12.dp),
            fontSize = 12.sp,
            color = MaterialTheme.colorScheme.onTertiaryContainer
        )
    }
}

@Composable
private fun EmptyCategory() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("فایلی در این دسته نیست", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        androidx.compose.foundation.layout.Spacer(Modifier.size(6.dp))
        Text(
            "شاید همه را قبلاً حذف کرده‌ای یا اسکن تازه‌ای لازم است.",
            fontSize = 13.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun FileRow(
    name: String,
    size: Long,
    path: String,
    checked: Boolean,
    onToggle: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth(), onClick = onToggle) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f).padding(horizontal = 8.dp)) {
                Text(name, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "${size.formatBytesPrecise()} · ${path.substringAfterLast('/')}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}