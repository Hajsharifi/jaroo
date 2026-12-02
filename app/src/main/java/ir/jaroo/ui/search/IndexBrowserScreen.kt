package ir.jaroo.ui.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.data.db.dao.SemanticDao
import ir.jaroo.ui.components.MediaThumb
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits

/**
 * Shows what is actually inside the semantic index, with two separate actions:
 * removing a vector (file stays) and moving the file to trash.
 */
@Composable
fun IndexBrowserScreen(onBack: () -> Unit = {}) {
    val vm: IndexBrowserViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) { vm.refresh() }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text(
                "${state.total.toPersianDigits()} مورد در ایندکس",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            IndexChip("همه", state.filter == null) { vm.setFilter(null) }
            IndexChip("عکس (${state.countOf("PHOTO").toPersianDigits()})", state.filter == "PHOTO") {
                vm.setFilter("PHOTO")
            }
            IndexChip("ویدیو (${state.countOf("VIDEO").toPersianDigits()})", state.filter == "VIDEO") {
                vm.setFilter("VIDEO")
            }
            IndexChip("صدا (${state.countOf("AUDIO").toPersianDigits()})", state.filter == "AUDIO") {
                vm.setFilter("AUDIO")
            }
        }

        state.message?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(12.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(message, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = vm::clearMessage) { Text("باشه") }
                }
            }
        }

        if (state.visible.isEmpty()) {
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("ایندکس خالی است", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.size(6.dp))
                Text(
                    "در تب جست‌وجو ایندکس بساز تا اینجا محتوایش را ببینی.",
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.visible, key = { it.path }) { item ->
                    IndexRow(
                        item = item,
                        onRemove = { vm.removeFromIndex(item) },
                        onTrash = { vm.moveToTrash(item) }
                    )
                }
                if (state.hasMore) {
                    item {
                        TextButton(
                            onClick = vm::loadMore,
                            enabled = !state.loadingMore
                        ) {
                            Text(
                                if (state.loadingMore) "…" else "بیشتر",
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IndexChip(label: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label, fontSize = 10.sp) }
    )
}

@Composable
private fun IndexRow(
    item: SemanticDao.IndexItem,
    onRemove: () -> Unit,
    onTrash: () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MediaThumb(
                path = item.path,
                mimeType = item.mimeType,
                modifier = Modifier.size(56.dp),
                corner = 10.dp
            )
            Spacer(Modifier.size(10.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.name,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.size(2.dp))
                Text(
                    "${kindLabel(item.kind)} · ${item.sizeBytes.formatBytesPrecise()}",
                    fontSize = 10.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            TextButton(onClick = onRemove) { Text("حذف از ایندکس", fontSize = 10.sp) }
            TextButton(onClick = onTrash) { Text("سبد", fontSize = 10.sp) }
        }
    }
}

private fun kindLabel(kind: String): String = when (kind) {
    "PHOTO" -> "عکس"
    "VIDEO" -> "ویدیو"
    "AUDIO" -> "صدا"
    else -> kind
}
