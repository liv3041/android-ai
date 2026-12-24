package io.example.androidai

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class WordBar(
    val word: String,
    val probability: Double,
    val kept: Boolean,
    val count: Int = 0,
)

data class SamplerUiState(
    val temperature: Float = 1.0f,
    val topK: Int = 6,
    val topP: Float = 1.0f,
    val bars: List<WordBar> = emptyList(),
    val counts: Map<String, Int> = emptyMap(),
)

class SamplerViewModel(
    private val sampler: Sampler = Sampler(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(SamplerUiState())
    val uiState: StateFlow<SamplerUiState> = _uiState.asStateFlow()

    init {
        _uiState.update(::buildState)
    }

    fun onTemperatureChange(value: Float) {
        _uiState.update { state -> buildState(state.copy(temperature = value)) }
    }

    fun onTopKChange(value: Int) {
        _uiState.update { state -> buildState(state.copy(topK = value)) }
    }

    fun onTopPChange(value: Float) {
        _uiState.update { state -> buildState(state.copy(topP = value)) }
    }

    fun pick20() {
        val state = _uiState.value
        val (_, words) = distribution(state)
        val counts = List(20) { sampler.pick(words) }
            .groupingBy { it }
            .eachCount()
        _uiState.update { current -> buildState(current.copy(counts = counts)) }
    }

    private fun distribution(
        state: SamplerUiState,
    ): Pair<List<Pair<String, Double>>, List<Pair<String, Double>>> {
        val probabilities = sampler.probabilities(sampler.scores, state.temperature.toDouble())
        return probabilities to sampler.shortlist(probabilities, state.topK, state.topP.toDouble())
    }

    private fun buildState(state: SamplerUiState): SamplerUiState {
        val (probabilities, words) = distribution(state)
        val kept = words.toMap()
        return state.copy(
            bars = probabilities.map { (word, probability) ->
                WordBar(
                    word = word,
                    probability = kept[word] ?: probability,
                    kept = word in kept,
                    count = state.counts[word] ?: 0,
                )
            },
        )
    }
}
