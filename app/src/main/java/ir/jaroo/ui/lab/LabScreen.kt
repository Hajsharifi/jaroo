package ir.jaroo.ui.lab

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import kotlin.math.roundToInt

@Composable
fun LabScreen(onBack: () -> Unit = {}) {
    val vm: LabViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("آزمایشگاه", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onBack) { Text("بازگشت") }
            }
        }

        item {
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("Prompt Lab", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "یک پرامپت بنویس، ذخیره کن و با مدل فعال اجرا کن.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(10.dp))
                    OutlinedTextField(
                        value = state.prompt,
                        onValueChange = vm::onPromptChange,
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3,
                        maxLines = 6,
                        enabled = !state.running
                    )
                    Spacer(Modifier.size(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (state.running) {
                            OutlinedButton(onClick = vm::stop) { Text("توقف") }
                        } else {
                            Button(
                                onClick = vm::run,
                                enabled = state.prompt.isNotBlank()
                            ) { Text("اجرا") }
                        }
                        OutlinedButton(
                            onClick = vm::savePrompt,
                            enabled = state.prompt.isNotBlank() && !state.running
                        ) { Text("ذخیرهٔ پرامپت") }
                    }
                    if (state.savedPrompts.isNotEmpty()) {
                        Spacer(Modifier.size(8.dp))
                        state.savedPrompts.take(5).forEach { saved ->
                            TextButton(onClick = { vm.usePrompt(saved) }) {
                                Text(
                                    saved.take(60),
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }

        if (state.output.isNotBlank() || state.running || state.error != null) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("خروجی", fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.size(6.dp))
                        Text(
                            state.output.ifBlank { if (state.running) "در حال تولید…" else "—" },
                            fontSize = 14.sp,
                            lineHeight = 22.sp
                        )
                        state.stats?.let { stats ->
                            Spacer(Modifier.size(8.dp))
                            Text(
                                "‏${stats.tokensPerSecond.roundToInt().toPersianDigits()} توکن/ثانیه · " +
                                    "شروع ${stats.ttftMs.toPersianDigits()} میلی‌ثانیه · " +
                                    "${stats.tokenCount.toPersianDigits()} توکن",
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        state.error?.let { error ->
                            Spacer(Modifier.size(6.dp))
                            Text(
                                error,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }

        item {
            Card {
                Column(Modifier.padding(16.dp)) {
                    Text("Benchmark", fontSize = 16.sp, fontWeight = FontWeight.Medium)
                    Text(
                        "همان پرامپت را روی همهٔ مدل‌های نصب‌شده اجرا می‌کند و سرعت‌ها را مقایسه می‌کند.",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.size(10.dp))
                    Button(
                        onClick = vm::runBenchmark,
                        enabled = !state.benchmarking && !state.running
                    ) {
                        Text(if (state.benchmarking) "در حال اجرا…" else "اجرای بنچمارک")
                    }
                }
            }
        }

        state.benchmark.forEach { result ->
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text(result.modelName, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.size(4.dp))
                        if (result.error != null) {
                            Text(
                                result.error,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.error
                            )
                        } else {
                            Text(
                                "شروع ${(result.ttftMs ?: 0).toPersianDigits()} م‌ث · " +
                                    "${(result.tokensPerSecond ?: 0.0).roundToInt().toPersianDigits()} توکن/ثانیه · " +
                                    "${result.tokens.toPersianDigits()} توکن",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.size(24.dp)) }
    }
}
