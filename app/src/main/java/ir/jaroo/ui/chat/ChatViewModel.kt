package ir.jaroo.ui.chat

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import ir.jaroo.ai.AnswerComposer
import ir.jaroo.ai.ChatAdvisor
import ir.jaroo.ai.ScanContextBuilder
import ir.jaroo.ai.UnavailableLlmEngine
import ir.jaroo.data.db.JarooDatabase
import ir.jaroo.data.repo.FileRepository
import ir.jaroo.data.repo.ScanRepository
import ir.jaroo.data.repo.TrashRepository
import ir.jaroo.di.DatabaseModule
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ChatEntry(
    val role: Role,
    val text: String,
    val id: Long = counter++
) {
    enum class Role { USER, ASSISTANT }

    companion object {
        private var counter = 0L
    }
}

data class ChatUiState(
    val messages: List<ChatEntry> = listOf(
        ChatEntry(
            role = ChatEntry.Role.ASSISTANT,
            text = "سلام! من جارو هستم. دربارهٔ نتیجهٔ اسکن از من بپرس؛ همهٔ پاسخ‌ها از دادهٔ همین گوشی می‌آید."
        )
    ),
    val input: String = "",
    val streaming: Boolean = false,
    val modelReady: Boolean = false,
    val scanAvailable: Boolean = true
)

class ChatViewModel(application: Application) : AndroidViewModel(application) {

    private val db: JarooDatabase by lazy { DatabaseModule.provideDatabase(application) }
    private val advisor by lazy {
        ChatAdvisor(
            contextBuilder = ScanContextBuilder(
                fileRepository = FileRepository(db),
                scanRepository = ScanRepository(db),
                trashRepository = TrashRepository(db)
            ),
            engine = UnavailableLlmEngine()
        )
    }

    private val _state = MutableStateFlow(ChatUiState())
    val state: StateFlow<ChatUiState> = _state.asStateFlow()

    fun onInputChange(value: String) {
        _state.value = _state.value.copy(input = value)
    }

    fun send() {
        val question = _state.value.input.trim()
        if (question.isEmpty() || _state.value.streaming) return

        val userEntry = ChatEntry(ChatEntry.Role.USER, question)
        val assistantId = ChatEntry.Role.ASSISTANT.hashCode().toLong() + System.nanoTime()
        val assistantEntry = ChatEntry(ChatEntry.Role.ASSISTANT, "", assistantId)

        _state.value = _state.value.copy(
            messages = _state.value.messages + userEntry + assistantEntry,
            input = "",
            streaming = true
        )

        viewModelScope.launch {
            try {
                advisor.ask(question).collect { chunk ->
                    val updated = _state.value.messages.map {
                        if (it.id == assistantId) it.copy(text = it.text + chunk) else it
                    }
                    _state.value = _state.value.copy(messages = updated)
                }
            } catch (t: Throwable) {
                val updated = _state.value.messages.map {
                    if (it.id == assistantId) it.copy(text = "خطا در تولید پاسخ: ${t.message}") else it
                }
                _state.value = _state.value.copy(messages = updated)
            } finally {
                _state.value = _state.value.copy(streaming = false)
            }
        }
    }

    fun askSuggestion(text: String) {
        _state.value = _state.value.copy(input = text)
        send()
    }
}