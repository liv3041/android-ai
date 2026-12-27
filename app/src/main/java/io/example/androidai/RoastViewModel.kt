package io.example.androidai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend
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
    return Firebase
        .ai(backend = GenerativeBackend.googleAI())
        .generativeModel(
            modelName = "gemini-3.5-flash-lite",
            systemInstruction = instruction?.let { content { text(it) } },
        )
}

data class RoastUiState(
    val code: String = "",
    val style: Style = Style.EXAMPLES,
    val memory: Memory = Memory.LAST_3,
    /** The code that was sent, so later edits do not change the card. */
    val roastedCode: String = "",
    val reply: String = "",
    /** Null while streaming, or when the reply does not have all three labels. */
    val roast: Roast? = null,
    val isStreaming: Boolean = false,
    val error: String? = null,
    /** Tokens for the latest request, and how many past roasts it carried. */
    val lastUsage: Usage? = null,
    val roastsSent: Int = 0,
    /** Every request since the app was opened. */
    val totalUsage: Usage = Usage(),
    val history: List<SavedRoast> = emptyList(),
    val averageScore: Double? = null,
    /** Kept apart from [error], so a database problem does not hide the roast. */
    val memoryError: String? = null,
)

class RoastViewModel(application: Application) : AndroidViewModel(application) {
    private val dao = (application as AppController).roastDatabase.roastDao()
    private val models = Style.entries.associateWith { modelFor(it) }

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
        val current = _uiState.value
        if (current.code.isBlank() || current.isStreaming) return

        _uiState.update {
            it.copy(
                roastedCode = current.code.trim(),
                reply = "",
                roast = null,
                isStreaming = true,
                error = null,
                memoryError = null,
                lastUsage = null,
            )
        }
        viewModelScope.launch {
            // Each chunk reports the totals so far, so only the last one counts.
            var usage: Usage? = null
            try {
                val pastRoasts = pastRoastsFor(current)
                _uiState.update { it.copy(roastsSent = pastRoasts.size) }
                models.getValue(current.style)
                    .startChat(chatHistory(pastRoasts))
                    .sendMessageStream(current.code.trim())
                    .collect { chunk ->
                        chunk.usageMetadata?.let { usage = it.toUsage() }
                        _uiState.update { it.copy(reply = it.reply + chunk.text.orEmpty()) }
                    }
                _uiState.update {
                    it.copy(
                        roast = parseRoast(it.reply),
                        error = if (it.reply.isBlank()) "The model sent an empty reply. Try again." else null,
                    )
                }
                _uiState.value.roast?.let { save(current.code.trim(), it) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(error = "Error: ${e.message ?: "Unknown error"}") }
            } finally {
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        lastUsage = usage,
                        totalUsage = it.totalUsage + (usage ?: Usage()),
                    )
                }
            }
        }
    }

    /** Plain stays without memory, so it is still a fair baseline to compare with. */
    private suspend fun pastRoastsFor(state: RoastUiState): List<SavedRoast> {
        if (state.style == Style.PLAIN) return emptyList()
        return try {
            dao.latest(state.memory.turns)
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
