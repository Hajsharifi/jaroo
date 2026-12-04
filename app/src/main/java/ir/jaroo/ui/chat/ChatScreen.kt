package ir.jaroo.ui.chat

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Box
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import android.speech.tts.TextToSpeech
import androidx.compose.material3.FilterChip
import ir.jaroo.ai.ChatMode
import ir.jaroo.ui.theme.StorageGradient
import ir.jaroo.util.formatBytesPrecise
import ir.jaroo.util.toPersianDigits
import java.util.Locale
import kotlin.math.roundToInt

private val suggestions = listOf(
    "گزارش حافظه",
    "نسخه‌های تکراری را مرتب کن",
    "چی بیشترین فضا رو گرفته؟",
    "سبد چطور است؟",
    "آخرین مورد را برگردان",
    "یه ایمیل کاری کوتاه برام بنویس",
    "یه جوک بگو"
)

@Composable
fun ChatScreen(onOpenLab: () -> Unit = {}) {
    val vm: ChatViewModel = viewModel()
    val state by vm.state.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val tts = remember { TextToSpeech(context) { } }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) vm.attachImage(uri)
    }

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
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp)
                .clip(RoundedCornerShape(22.dp))
                .background(Brush.horizontalGradient(StorageGradient))
                .padding(14.dp)
        ) {
            Column {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "دستیار",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.semantics { heading() }
                    )
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onOpenLab) {
                        Text("آزمایشگاه", color = Color.White, fontSize = 11.sp)
                    }
                    TextButton(onClick = vm::toggleParams) {
                        Text("پارامترها", color = Color.White, fontSize = 11.sp)
                    }
                    TextButton(onClick = vm::clearHistory) {
                        Text("پاک‌کردن", color = Color.White, fontSize = 11.sp)
                    }
                }
                Text(
                    text = when {
                        state.loadingModel -> "در حال بارگذاری مدل…"
                        state.modelReady -> "مدل: ${state.modelName}"
                        else -> "بدون مدل — پاسخ‌های قاعده‌محور"
                    },
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.9f)
                )
                Text(
                    text = when (state.mode) {
                        ChatMode.AUTO -> "حالت: خودکار"
                        ChatMode.CHAT -> "حالت: چت آزاد"
                        ChatMode.STORAGE -> "حالت: مشاور حافظه"
                    },
                    fontSize = 10.sp,
                    color = Color.White.copy(alpha = 0.7f)
                )
            }
        }

        OutlinedTextField(
            value = state.historyQuery,
            onValueChange = vm::setHistoryQuery,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
            singleLine = true,
            placeholder = { Text("جست‌وجو در گفتگو…", fontSize = 11.sp) }
        )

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
                items(
                    ChatHistory.filter(state.messages, state.historyQuery),
                    key = { it.id }
                ) { message ->
                    MessageBubble(message, onSpeak = speak)
                }
            }
        }

        if (!state.streaming) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEach { text ->
                    SuggestionChip(text) { vm.askSuggestion(text) }
                }
            }
        }

        state.pendingImage?.let { bytes ->
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AsyncImage(
                    model = bytes,
                    contentDescription = "تصویر پیوست",
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)),
                    contentScale = ContentScale.Crop
                )
                Text("تصویر پیوست شد", fontSize = 11.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = vm::clearImage) { Text("حذف", fontSize = 11.sp) }
            }
        }

        state.pendingPlan?.let { plan ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "طرح پاک‌سازی آماده است",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        "${plan.groups.toPersianDigits()} گروه · " +
                            "${plan.count.toPersianDigits()} فایل · " +
                            plan.bytes.formatBytesPrecise(),
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.size(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = vm::confirmPlan,
                            enabled = !state.planBusy
                        ) {
                            Text(
                                if (state.planBusy) "…" else "انتقال به سبد",
                                fontSize = 12.sp
                            )
                        }
                        TextButton(
                            onClick = vm::cancelPlan,
                            enabled = !state.planBusy
                        ) { Text("انصراف", fontSize = 12.sp) }
                    }
                }
            }
        }

        state.pendingRestore?.let { entry ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.tertiaryContainer
                )
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "بازگردانی از سبد",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                    Text(
                        "«${entry.name}» · ${entry.sizeBytes.formatBytesPrecise()}",
                        fontSize = 11.sp
                    )
                    Spacer(Modifier.size(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = vm::confirmRestore,
                            enabled = !state.restoreBusy
                        ) {
                            Text(
                                if (state.restoreBusy) "…" else "بازگردانی",
                                fontSize = 12.sp
                            )
                        }
                        TextButton(
                            onClick = vm::cancelRestore,
                            enabled = !state.restoreBusy
                        ) { Text("انصراف", fontSize = 12.sp) }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = {
                    picker.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                enabled = !state.streaming && !state.preparingImage
            ) {
                Text(if (state.preparingImage) "…" else "🖼", fontSize = 16.sp)
            }
            Spacer(Modifier.size(6.dp))
            OutlinedTextField(
                value = state.input,
                onValueChange = vm::onInputChange,
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(18.dp),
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
            Text("نوع پاسخ", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = state.mode == ChatMode.AUTO,
                    onClick = { vm.setMode(ChatMode.AUTO) },
                    label = { Text("خودکار", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.mode == ChatMode.CHAT,
                    onClick = { vm.setMode(ChatMode.CHAT) },
                    label = { Text("چت آزاد", fontSize = 11.sp) }
                )
                FilterChip(
                    selected = state.mode == ChatMode.STORAGE,
                    onClick = { vm.setMode(ChatMode.STORAGE) },
                    label = { Text("مشاور حافظه", fontSize = 11.sp) }
                )
            }
            Spacer(Modifier.size(4.dp))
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
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceContainerHigh
            )
        ) {
            Column(Modifier.padding(12.dp)) {
                message.image?.let { bytes ->
                    AsyncImage(
                        model = bytes,
                        contentDescription = "تصویر پیام",
                        modifier = Modifier
                            .fillMaxWidth(0.7f)
                            .clip(RoundedCornerShape(10.dp)),
                        contentScale = ContentScale.Fit
                    )
                    Spacer(Modifier.size(8.dp))
                }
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
                val note = when {
                    isUser -> null
                    message.source == ChatEntry.Source.RULE ->
                        "پاسخ قاعده‌محور — مدل پاسخی نداد"
                    message.source == ChatEntry.Source.MODEL && message.grounded ->
                        "بر پایهٔ اسکن گوشی"
                    else -> null
                }
                if (note != null && message.text.isNotBlank()) {
                    Spacer(Modifier.size(6.dp))
                    Text(
                        note,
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
