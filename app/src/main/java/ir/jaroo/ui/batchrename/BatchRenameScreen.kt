package ir.jaroo.ui.batchrename

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.ui.components.MediaThumb
import ir.jaroo.util.toPersianDigits

/** Renames selected photos to a numbered prefix, e.g. `Trip-001.jpg`. */
@Composable
fun BatchRenameScreen(onBack: () -> Unit = {}) {
    val vm: BatchRenameViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text("تغییر نام گروهی", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
            Spacer(Modifier.weight(1f))
        }

        Text(
            "پیشوند را بنویس؛ هر عکس با شماره به آن تغییر نام می‌دهد (مثلاً «سفر-۰۰۱.jpg»). " +
                "فایل‌ها جابه‌جا نمی‌شوند، فقط نام‌شان عوض می‌شود.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
        )

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.prefix,
                onValueChange = vm::setPrefix,
                label = { Text("پیشوند") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.size(8.dp))
            TextButton(onClick = vm::toggleAll) {
                Text(if (state.selected.size == state.files.size) "لغو انتخاب" else "انتخاب همه")
            }
        }

        state.message?.let {
            Text(
                it,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
            )
        }

        if (state.files.isEmpty()) {
            Text(
                if (state.loading) "در حال بارگذاری…" else "عکسی برای تغییر نام نیست. اول یک اسکن انجام بده.",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(16.dp)
            )
            return@Column
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier.weight(1f),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            items(state.files, key = { it.id }) { file ->
                val selected = file.id in state.selected
                Card(
                    modifier = Modifier.clickable { vm.toggle(file.id) },
                    colors = androidx.compose.material3.CardDefaults.cardColors(
                        containerColor = if (selected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        }
                    )
                ) {
                    Column {
                        MediaThumb(
                            path = file.path,
                            mimeType = file.mimeType,
                            modifier = Modifier.fillMaxWidth().size(110.dp)
                        )
                        Text(
                            file.name,
                            fontSize = 9.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(4.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Checkbox(
                                checked = selected,
                                onCheckedChange = { vm.toggle(file.id) }
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = vm::apply,
            enabled = state.selected.isNotEmpty() && !state.busy,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Text(
                if (state.busy) "در حال تغییر نام…"
                else "تغییر نام ${state.selected.size.toPersianDigits()} فایل"
            )
        }
    }
}
