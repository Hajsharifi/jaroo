package ir.jaroo.ui.tools

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ir.jaroo.util.toPersianDigits

@Composable
fun PhotoInsightsScreen(onBack: () -> Unit = {}) {
    val vm: PhotoInsightsViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) { Text("← بازگشت") }
            Spacer(Modifier.weight(1f))
            Text("تحلیل عکس‌ها", fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(
                    "این تحلیل یک‌بار اجرا می‌شود و رنگ غالب، موقعیت GPS، نوع عکس " +
                        "(دوربین/اسکرین‌شات/دانلود) و امتیاز کیفیت را ذخیره می‌کند. " +
                        "هیچ عکسی تغییر نمی‌کند.",
                    fontSize = 12.sp,
                    lineHeight = 19.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.size(10.dp))
                Text(
                    "${state.analyzed.toPersianDigits()} از ${state.totalPhotos.toPersianDigits()} عکس تحلیل شده",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium
                )
                Spacer(Modifier.size(6.dp))
                Text(
                    "دوربین: ${state.camera.toPersianDigits()} · " +
                        "اسکرین‌شات: ${state.screenshots.toPersianDigits()} · " +
                        "با موقعیت: ${state.withLocation.toPersianDigits()}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (state.running) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp)) {
                    val percent = (state.progress.fraction * 100).toInt()
                    Text(
                        "در حال تحلیل — ${percent.toPersianDigits()}٪",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Spacer(Modifier.size(8.dp))
                    LinearProgressIndicator(
                        progress = { state.progress.fraction },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "${state.progress.done.toPersianDigits()} از " +
                            "${state.progress.total.toPersianDigits()} مورد" +
                            (state.progress.currentName?.let { " · $it" } ?: ""),
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Spacer(Modifier.size(8.dp))
                    OutlinedButton(onClick = vm::stop) { Text("توقف") }
                }
            }
        } else {
            Button(
                onClick = vm::start,
                modifier = Modifier.fillMaxWidth(),
                enabled = state.totalPhotos > 0
            ) {
                Text(
                    if (state.analyzed >= state.totalPhotos && state.totalPhotos > 0) {
                        "به‌روزرسانی تحلیل"
                    } else {
                        "شروع تحلیل"
                    }
                )
            }
        }

        state.message?.let { message ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Text(
                    message,
                    modifier = Modifier.padding(12.dp),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
        }

        Text(
            "بعد از تحلیل می‌توانی از «جست‌وجو با رنگ» و «جست‌وجو با مکان» استفاده کنی.",
            fontSize = 11.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.size(20.dp))
    }
}
