package io.example.androidai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val HISTORY_SIZE = 20

enum class Style { PLAIN, PERSONA, EXAMPLES }

fun modelFor(style: Style): GenerativeModel {
    val instruction = when (style) {
        Style.PLAIN -> null
        Style.PERSONA -> persona + "\n\n" + memoryRules
        Style.EXAMPLES -> persona + "\n\n" + examples + "\n\n" + memoryRules
    }
    return safeModel(
        modelName = "gemini-3.5-flash-lite",
        systemInstruction = instruction?.let { content { text(it) } },
    )
}

/** Everything one request needs, so that Retry can send exactly the same one. */
private data class RoastRequest(val code: String, val style: Style, val memory: Memory)

data class RoastUiState(
    val code: String = "",
    val style: Style = Style.EXAMPLES,
    val memory: Memory = Memory.LAST_3,
    /** The code that was sent, so later edits do not change the card. */
    val roastedCode: String = "",
    val reply: String = "",
    /** Null while streaming, or when the reply does not have all three labels. */
    val roast: Roast? = null,
    val request: RequestState = RequestState.Idle,
    /** Tokens for the latest request, and how many past roasts it carried. */
    val lastUsage: Usage? = null,
    val roastsSent: Int = 0,
    /** Every request since the app was opened. */
    val totalUsage: Usage = Usage(),
    val history: List<SavedRoast> = emptyList(),
    val averageScore: Double? = null,
    /** Kept apart from [request], so a database problem does not hide the roast. */
    val memoryError: String? = null,
) {
    val isStreaming: Boolean get() = request is RequestState.Running
}

class RoastViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = (application as AppController).roastDatabase.roastDao()
    private val models = Style.entries.associateWith { modelFor(it) }

    private var lastRequest: RoastRequest? = null

    private val _uiState = MutableStateFlow(RoastUiState())
    val uiState: StateFlow<RoastUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(dao.observeLatest(HISTORY_SIZE), dao.observeAverageScore(), ::Pair)
                .catch { e -> showMemoryError("load past roasts", e) }
                .collect { (history, average) ->
                    _uiState.update { it.copy(history = history, averageScore = average) }
                }
        }
    }

    fun onCodeChange(value: String) = _uiState.update { it.copy(code = value) }

    fun onStyleChange(value: Style) = _uiState.update { it.copy(style = value) }

    fun onMemoryChange(value: Memory) = _uiState.update { it.copy(memory = value) }

    fun roast() {
        val state = _uiState.value
        if (state.code.isNotBlank()) send(RoastRequest(state.code.trim(), state.style, state.memory))
    }

    /** Repeats the last request, even if the code or the chips have changed since. */
    fun retry() {
        lastRequest?.let(::send)
    }

    private fun send(request: RoastRequest) {
        if (_uiState.value.isStreaming) return
        lastRequest = request
        if (!getApplication<Application>().isOnline()) {
            _uiState.update { it.copy(request = OfflineError) }
            return
        }

        _uiState.update {
            it.copy(
                roastedCode = request.code,
                reply = "",
                roast = null,
                request = RequestState.Running,
                memoryError = null,
                lastUsage = null,
            )
        }
        viewModelScope.launch {
            // Each chunk reports the totals so far, so only the last one counts.
            var usage: Usage? = null
            var result: RequestState = RequestState.Idle
            try {
                val pastRoasts = pastRoastsFor(request)
                _uiState.update { it.copy(roastsSent = pastRoasts.size) }
                withRetry(canRetry = { _uiState.value.reply.isEmpty() }) {
                    // A new chat each time, so a failed attempt leaves nothing in the history.
                    models.getValue(request.style)
                        .startChat(chatHistory(pastRoasts))
                        .sendMessageStream(request.code)
                        .collect { chunk ->
                            chunk.usageMetadata?.let { usage = it.toUsage() }
                            _uiState.update { it.copy(reply = it.reply + chunk.text.orEmpty()) }
                        }
                }
                if (_uiState.value.reply.isBlank()) {
                    result = RequestState.Error("The model sent an empty reply. Try again.")
                }
                _uiState.update { it.copy(roast = parseRoast(it.reply)) }
                _uiState.value.roast?.let { save(request.code, it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                result = e.toRequestError()
            } finally {
                _uiState.update {
                    it.copy(
                        request = result,
                        lastUsage = usage,
                        totalUsage = it.totalUsage + (usage ?: Usage()),
                    )
                }
            }
        }
    }

    /** Plain stays without memory, so it is still a fair baseline to compare with. */
    private suspend fun pastRoastsFor(request: RoastRequest): List<SavedRoast> {
        if (request.style == Style.PLAIN) return emptyList()
        return try {
            dao.latest(request.memory.turns)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            showMemoryError("load past roasts", e)
            emptyList()
        }
    }

    private suspend fun save(code: String, roast: Roast) {
        try {
            dao.insert(SavedRoast(code = code, roast = roast.roast, fix = roast.fix, score = roast.score))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            showMemoryError("save this roast", e)
        }
    }

    private fun showMemoryError(action: String, e: Throwable) {
        _uiState.update { it.copy(memoryError = "Could not $action: ${e.message ?: "Unknown error"}") }
    }
}
