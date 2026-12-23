package io.example.androidai

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

data class UiState(
    val prompt: String = "एंड्रॉइड में एक छोटा अभिवादन लिखें",
    val response: String = "",
    val isStreaming: Boolean = false,
    val ttftMs: Long? = null,
    val totalSec: Double? = null,
    val tokenCount: String = "Tokens: -"
)

class MainViewModel(
    private val generativeModel: GenerativeModel = GenerativeModel()
) : ViewModel() {

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var generateJob: Job? = null

    fun onPromptChange(value: String) {
        _uiState.update { it.copy(prompt = value) }
    }

    fun generate() {
        val prompt = _uiState.value.prompt
        if (prompt.isBlank() || _uiState.value.isStreaming) return

        generateJob = viewModelScope.launch {
            val mark = TimeSource.Monotonic.markNow()
            var firstToken = true
            _uiState.update {
                it.copy(isStreaming = true, response = "", ttftMs = null, totalSec = null)
            }

            generativeModel.generateContentStream(prompt)
                .catch { e ->
                    _uiState.update {
                        it.copy(response = (it.response + "\nError: ${e.message ?: "Unknown error"}").trim())
                    }
                }
                .onCompletion {
                    val totalSec = mark.elapsedNow().inWholeMilliseconds / 1000.0
                    _uiState.update { it.copy(isStreaming = false, totalSec = totalSec) }
                }
                .collect { chunk ->
                    val text = chunk.text.orEmpty()
                    if (text.isEmpty()) return@collect
                    val ttft = if (firstToken) {
                        firstToken = false
                        mark.elapsedNow().inWholeMilliseconds
                    } else {
                        null
                    }
                    val usage = chunk.usageMetadata
                    _uiState.update { state ->
                        state.copy(
                            response = state.response + text,
                            ttftMs = ttft ?: state.ttftMs,
                            tokenCount = usage?.let {
                                "Tokens: prompt=${it.promptTokenCount}, response=${it.candidatesTokenCount}, total=${it.totalTokenCount}"
                            } ?: state.tokenCount
                        )
                    }
                }
        }
    }

    fun cancel() {
        generateJob?.cancel()
        generateJob = null
        _uiState.update { it.copy(isStreaming = false) }
    }
}
