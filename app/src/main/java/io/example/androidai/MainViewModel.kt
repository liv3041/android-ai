package io.example.androidai

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

data class UiState(
    val prompt: String = "Hi Android!",
    val response: String = "",
    val request: RequestState = RequestState.Idle,
    val ttftMs: Long? = null,
    val totalSec: Double? = null,
    val tokenCount: String = "Tokens: -",
) {
    val isStreaming: Boolean get() = request is RequestState.Running
}

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val generativeModel = GenerativeModel()

    private val _uiState = MutableStateFlow(UiState())
    val uiState: StateFlow<UiState> = _uiState.asStateFlow()

    private var generateJob: Job? = null
    private var lastPrompt = ""

    fun onPromptChange(value: String) {
        _uiState.update { it.copy(prompt = value) }
    }

    fun generate() = send(_uiState.value.prompt)

    /** Repeats the last request, even if the text field has changed since. */
    fun retry() = send(lastPrompt)

    private fun send(prompt: String) {
        if (prompt.isBlank() || _uiState.value.isStreaming) return
        lastPrompt = prompt
        if (!getApplication<Application>().isOnline()) {
            _uiState.update { it.copy(request = OfflineError) }
            return
        }

        _uiState.update {
            it.copy(
                request = RequestState.Running,
                response = "",
                ttftMs = null,
                totalSec = null,
                tokenCount = "Tokens: -",
            )
        }
        generateJob = viewModelScope.launch {
            val mark = TimeSource.Monotonic.markNow()
            var hasText = false
            val result = try {
                withRetry(canRetry = { !hasText }) {
                    generativeModel.generateContentStream(prompt).collect { chunk ->
                        val text = chunk.text.orEmpty()
                        if (text.isEmpty()) return@collect
                        val ttft = if (hasText) null else mark.elapsedNow().inWholeMilliseconds
                        hasText = true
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
                if (hasText) RequestState.Idle else RequestState.Error("The model sent an empty reply. Try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.toRequestError()
            }
            val totalSec = mark.elapsedNow().inWholeMilliseconds / 1000.0
            _uiState.update { it.copy(request = result, totalSec = totalSec) }
        }
    }

    fun cancel() {
        generateJob?.cancel()
        generateJob = null
        _uiState.update { it.copy(request = RequestState.Idle) }
    }
}
