package io.example.androidai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SamplerViewModelTest {
    @Test
    fun barsFollowSliderValues() {
        val viewModel = SamplerViewModel()
        viewModel.onTemperatureChange(0.5f)
        viewModel.onTopKChange(2)
        viewModel.onTopPChange(0.9f)

        val state = viewModel.uiState.value
        assertEquals(0.5f, state.temperature)
        assertEquals(2, state.topK)
        assertEquals(0.9f, state.topP)
        assertEquals(6, state.bars.size)
        assertEquals(listOf("flexible", "open"), state.bars.filter { it.kept }.map { it.word })
        assertEquals(4, state.bars.count { !it.kept })
        assertEquals(1.0, state.bars.filter { it.kept }.sumOf { it.probability }, 1e-9)
    }

    @Test
    fun pick20CountsOnlyShortlistedWords() {
        val viewModel = SamplerViewModel()
        viewModel.onTopKChange(2)
        viewModel.onTopPChange(1.0f)
        viewModel.pick20()

        val counts = viewModel.uiState.value.counts
        assertEquals(20, counts.values.sum())
        assertTrue(counts.keys.all { it == "flexible" || it == "open" })
        assertEquals(0, viewModel.uiState.value.bars.filter { !it.kept }.sumOf { it.count })
    }
}
