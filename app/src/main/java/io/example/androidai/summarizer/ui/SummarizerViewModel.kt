package io.example.androidai.summarizer.ui

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.mlkit.genai.common.GenAiException
import io.example.androidai.summarizer.data.Event
import io.example.androidai.summarizer.data.NanoSummarizer
import io.example.androidai.summarizer.data.Route
import io.example.androidai.summarizer.data.chooseRoute
import io.example.androidai.summarizer.data.summarizeInCloud
import io.example.androidai.summarizer.data.summarizeWithFallback
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SummarizerUiState(
    val input: String = "",
    val nanoReady: Boolean = false,
    val downloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val cloudAllowed: Boolean = true,
    val isRunning: Boolean = false,
    val summary: String = "",
    val sourceLabel: String = "",
    val error: String? = null,
    val firstWordsMs: Long? = null,
    val totalTimeMs: Long? = null
)

class SummarizerViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val nano = NanoSummarizer(application)

    private val _state =
        MutableStateFlow(SummarizerUiState())

    val state: StateFlow<SummarizerUiState> =
        _state.asStateFlow()

    private var summarizationJob: Job? = null

    init {
        prepareNano()
    }

    private fun prepareNano() {

        viewModelScope.launch {

            _state.value = _state.value.copy(
                downloading = true
            )

            try {

                val ready = withContext(Dispatchers.IO) {
                    nano.ensureReady { progress ->

                        _state.value = _state.value.copy(
                            downloading = true,
                            downloadProgress = progress
                        )
                    }
                }

                _state.value = _state.value.copy(
                    nanoReady = ready,
                    downloading = false,
                    downloadProgress = if (ready) 1f else 0f
                )

            } catch (e: Exception) {

                _state.value = _state.value.copy(
                    nanoReady = false,
                    downloading = false,
                    error = e.message ?: "Could not prepare Gemini Nano."
                )
            }
        }
    }

    fun updateInput(text: String) {
        _state.value = _state.value.copy(
            input = text,
            error = null
        )
    }

    fun updateCloudAllowed(allowed: Boolean) {
        _state.value = _state.value.copy(
            cloudAllowed = allowed
        )
    }

    fun summarize() {

        val current = _state.value
        val text = current.input

        val route = chooseRoute(
            text = text,
            nanoReady = current.nanoReady,
            cloudAllowed = current.cloudAllowed
        )

        when (route) {

            is Route.Blocked -> {
                _state.value = current.copy(
                    error = route.why,
                    summary = "",
                    sourceLabel = ""
                )
                return
            }

            else -> Unit
        }

        summarizationJob?.cancel()

        summarizationJob = viewModelScope.launch {

            val startTime = SystemClock.elapsedRealtime()
            var firstPieceRecorded = false

            _state.value = _state.value.copy(
                isRunning = true,
                summary = "",
                sourceLabel = "",
                error = null,
                firstWordsMs = null,
                totalTimeMs = null
            )

            try {

                when (route) {

                    is Route.OnDevice -> {

                        summarizeWithFallback(
                            text = text,
                            nano = nano,
                            cloudAllowed = current.cloudAllowed
                        ).collect { event ->

                            when (event) {

                                is Event.Source -> {
                                    _state.value =
                                        _state.value.copy(
                                            sourceLabel = event.label
                                        )
                                }

                                is Event.Piece -> {

                                    if (!firstPieceRecorded) {
                                        firstPieceRecorded = true

                                        _state.value =
                                            _state.value.copy(
                                                firstWordsMs =
                                                    SystemClock.elapsedRealtime() -
                                                            startTime
                                            )
                                    }

                                    _state.value =
                                        _state.value.copy(
                                            summary =
                                                _state.value.summary +
                                                        event.text
                                        )
                                }

                                Event.Reset -> {
                                    _state.value =
                                        _state.value.copy(
                                            summary = "",
                                            firstWordsMs = null
                                        )
                                }
                            }
                        }
                    }

                    is Route.Cloud -> {

                        _state.value = _state.value.copy(
                            sourceLabel = "Cloud · ${route.why}"
                        )

                        summarizeInCloud(text).collect { piece ->

                            if (!firstPieceRecorded) {
                                firstPieceRecorded = true

                                _state.value =
                                    _state.value.copy(
                                        firstWordsMs =
                                            SystemClock.elapsedRealtime() -
                                                    startTime
                                    )
                            }

                            _state.value =
                                _state.value.copy(
                                    summary =
                                        _state.value.summary + piece
                                )
                        }
                    }

                    is Route.Blocked -> Unit
                }

                _state.value = _state.value.copy(
                    isRunning = false,
                    totalTimeMs =
                        SystemClock.elapsedRealtime() - startTime
                )

            } catch (e: Exception) {

                _state.value = _state.value.copy(
                    isRunning = false,
                    error = e.message ?: "Summarisation failed."
                )
            }
        }
    }

    fun cancel() {
        summarizationJob?.cancel()

        _state.value = _state.value.copy(
            isRunning = false
        )
    }

    override fun onCleared() {
        summarizationJob?.cancel()
        nano.close()
        super.onCleared()
    }
}