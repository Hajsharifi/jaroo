package ir.jaroo.ui.chat

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import android.speech.tts.TextToSpeech
import ir.jaroo.util.toPersianDigits
import java.util.Locale
import kotlin.math.roundToInt

private val suggestions = listOf(
    "چی بیشترین فضا رو گرفته؟",
    "عکس‌های تکراری چقدر فضا می‌گیرند؟",
    "چه چیزهایی بدون ریسک قابل بررسی است؟",
    "توی سبد بازیافت چی دارم؟"
)

@Composable
fun ChatScreen(onOpenLab: () -> Unit = {}) {
    val vm: ChatViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val tts = remember { TextToSpeech(context) { } }

    DisposableEffect(Unit) {
        onDispose {
            runCatching { tts.stop() }
            runCatching { tts.shutdown() }
        }
    }

    val speak: (String) -> Unit = { text ->
        runCatching {
            val persian = Locale.forLanguageTag("fa-IR")
            if (tts.isLanguageAvailable(persian) >= TextToSpeech.LANG_AVAILABLE) {
                tts.language = persian
            }
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jaroo")
        }
    }

    LaunchedEffect(Unit) { vm.refreshModel() }

    LaunchedEffect(state.messages.size, state.messages.lastOrNull()?.text) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.lastIndex)
        }
    }

    Column(modifier = Modifier.fillMaxSize().imePadding()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = when {
                        state.loadingModel -> "در حال بارگذاری مدل…"
                        state.modelReady -> "مدل: ${state.modelName}"
                        else -> "بدون مدل — پاسخ‌های قاعده‌محور"
                    },
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (!state.modelReady && !state.loadingModel) {
                    Text(
                        "برای گفتگوی آزاد، از تب «مدل‌ها» یک مدل دانلود کن.",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            TextButton(onClick = onOpenLab) { Text("آزمایشگاه", fontSize = 12.sp) }
            TextButton(onClick = vm::toggleParams) { Text("پارامترها", fontSize = 12.sp) }
            TextButton(onClick = vm::clearHistory) { Text("پاک‌کردن", fontSize = 12.sp) }
        }

        if (state.showParams) {
            ParamsPanel(state, vm)
        }

        state.error?.let { error ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer
                )
            ) {
                Column(Modifier.padding(10.dp)) {
                    Text(
                        "مدل فعال نیست",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        error,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(1f).padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(state.messages, key = { it.id }) { message ->
                    MessageBubble(message, onSpeak = speak)
                }
            }
        }

        if (state.messages.size <= 1) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.take(2).forEach { text ->
                    SuggestionChip(text) { vm.askSuggestion(text) }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = state.input,
                onValueChange = vm::onInputChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("سؤالت را بنویس…", fontSize = 13.sp) },
                enabled = !state.streaming,
                maxLines = 3
            )
            Spacer(Modifier.size(8.dp))
            if (state.streaming) {
                OutlinedButton(onClick = vm::stop) { Text("توقف") }
            } else {
                Button(
                    onClick = vm::send,
                    enabled = state.input.isNotBlank()
                ) {
                    Text("ارسال")
                }
            }
        }
    }
}

@Composable
private fun ParamsPanel(state: ChatUiState, vm: ChatViewModel) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(Modifier.padding(12.dp)) {
            ParamRow(
                label = "دمای پاسخ",
                value = state.params.temperature.roundToInt().toString().toPersianDigits(),
                slider = {
                    Slider(
                        value = state.params.temperature,
                        onValueChange = vm::setTemperature,
                        valueRange = 0f..1.5f
                    )
                }
            )
            ParamRow(
                label = "topK",
                value = state.params.topK.toString().toPersianDigits(),
                slider = {
                    Slider(
                        value = state.params.topK.toFloat(),
                        onValueChange = { vm.setTopK(it.roundToInt()) },
                        valueRange = 1f..100f
                    )
                }
            )
            ParamRow(
                label = "حداکثر توکن",
                value = state.params.maxTokens.toString().toPersianDigits(),
                slider = {
                    Slider(
                        value = state.params.maxTokens.toFloat(),
                        onValueChange = { vm.setMaxTokens(it.roundToInt()) },
                        valueRange = 128f..2048f
                    )
                }
            )
        }
    }
}

@Composable
private fun ParamRow(label: String, value: String, slider: @Composable () -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(label, fontSize = 12.sp, modifier = Modifier.weight(1f))
            Text(value, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        }
        slider()
    }
}

@Composable
private fun MessageBubble(message: ChatEntry, onSpeak: (String) -> Unit) {
    val isUser = message.role == ChatEntry.Role.USER
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(0.85f),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
        ) {
            Column(Modifier.padding(12.dp)) {
                Text(
                    text = message.text.ifEmpty { if (message.pending) "…" else "" },
                    fontSize = 14.sp,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant
                )
                message.stats?.let { stats ->
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "‏${stats.tokensPerSecond.roundToInt().toString().toPersianDigits()} توکن/ثانیه · " +
                            "شروع ${stats.ttftMs.toString().toPersianDigits()} میلی‌ثانیه · " +
                            "${stats.tokenCount.toString().toPersianDigits()} توکن",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (message.fallback && !isUser) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        "پاسخ قاعده‌محور — مدل فعال نیست",
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
                if (!isUser && message.text.isNotBlank()) {
                    TextButton(
                        onClick = { onSpeak(message.text) },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("🔊 خواندن", fontSize = 10.sp) }
                }
            }
        }
    }
}

@Composable
private fun SuggestionChip(text: String, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}
