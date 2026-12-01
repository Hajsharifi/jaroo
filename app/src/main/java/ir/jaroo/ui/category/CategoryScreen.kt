package ir.jaroo.ui.category

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.ui.theme.StorageGradient
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

@Composable
fun CategoryScreen(tag: String, onBack: () -> Unit = {}) {
    val vm: CategoryViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(tag) { vm.init(tag) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            if (state.files.isNotEmpty()) {
                TextButton(onClick = vm::toggleAll) {
                    Text(
                        if (state.selectedIds.size == state.files.size) "لغو انتخاب همه"
                        else "انتخاب همه",
                        fontSize = 12.sp
                    )
                }
            }
        }

        CategoryHeader(state)

        if (state.isWarningCategory) {
            WarningBanner()
        }

        if (state.files.isEmpty()) {
            EmptyCategory()
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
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
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    message,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 3.dp,
            shadowElevation = 8.dp
        ) {
            Button(
                onClick = vm::moveSelectedToTrash,
                enabled = state.selectedIds.isNotEmpty() && !state.busy,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(12.dp)
            ) {
                Text(
                    if (state.selectedIds.isEmpty()) "موارد را انتخاب کن"
                    else "انتقال ${state.selectedIds.size.toPersianDigits()} فایل " +
                        "(${state.selectedBytes.formatBytesPrecise()}) به سبد",
                    fontSize = 13.sp
                )
            }
        }
    }
}

@Composable
private fun CategoryHeader(state: CategoryUiState) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
    ) {
        Column(
            modifier = Modifier
                .background(Brush.horizontalGradient(StorageGradient))
                .fillMaxWidth()
                .padding(18.dp)
        ) {
            Text(
                state.title,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = androidx.compose.ui.graphics.Color.White
            )
            Spacer(Modifier.size(6.dp))
            Text(
                "${state.files.size.toPersianDigits()} فایل · " +
                    "${state.files.sumOf { it.sizeBytes }.formatBytesPrecise()}",
                fontSize = 13.sp,
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f)
            )
            state.hint?.let {
                Spacer(Modifier.size(8.dp))
                Text(
                    it,
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.8f)
                )
            }
        }
    }
}

@Composable
private fun WarningBanner() {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Row(modifier = Modifier.padding(12.dp)) {
            Text("⚠", fontSize = 16.sp)
            Spacer(Modifier.size(8.dp))
            Text(
                "این فایل‌ها به اپ‌های دیگر تعلق دارند. حذفشان می‌تواند در آن اپ مشکل ایجاد کند؛ " +
                    "با احتیاط انتخاب کن.",
                fontSize = 12.sp,
                lineHeight = 19.sp,
                color = MaterialTheme.colorScheme.onTertiaryContainer
            )
        }
    }
}

@Composable
private fun EmptyCategory() {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text("✨", fontSize = 40.sp)
        Spacer(Modifier.size(10.dp))
        Text("فایلی در این دسته نیست", fontSize = 16.sp, fontWeight = FontWeight.Medium)
        Spacer(Modifier.size(6.dp))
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
    Card(
        modifier = Modifier.fillMaxWidth(),
        onClick = onToggle,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (checked) MaterialTheme.colorScheme.primaryContainer
            else MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(
                    name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    path,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                size.formatBytesPrecise(),
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }
    }
}
