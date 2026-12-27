package io.example.androidai

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlin.math.roundToInt

@Composable
fun SamplerScreen(
    modifier: Modifier = Modifier,
    viewModel: SamplerViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsState()
    val maxProbability = state.bars.maxOfOrNull { it.probability } ?: 1.0
    val hasPicked = state.counts.isNotEmpty()

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Sampling", style = MaterialTheme.typography.headlineSmall)

        Text("Temperature: %.1f".format(state.temperature))
        Slider(
            value = state.temperature,
            onValueChange = viewModel::onTemperatureChange,
            valueRange = 0.1f..2.0f,
            steps = 18,
        )

        Text("Top-K: ${state.topK}")
        Slider(
            value = state.topK.toFloat(),
            onValueChange = { viewModel.onTopKChange(it.roundToInt()) },
            valueRange = 1f..6f,
            steps = 4,
        )

        Text("20 picks at temperature %.1f: %d different words"
            .format(state.temperature, state.counts.size))

        Text("Top-P: %.1f".format(state.topP))
        Slider(
            value = state.topP,
            onValueChange = viewModel::onTopPChange,
            valueRange = 0.1f..1.0f,
            steps = 8,
        )

        Button(onClick = viewModel::pick20) {
            Text("Pick 20 words")
        }

        if (hasPicked) {
            Text("Picked: ${state.counts.values.sum()} words")
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Word", modifier = Modifier.weight(1.2f), style = MaterialTheme.typography.labelMedium)
            Text("Probability", modifier = Modifier.weight(2f), style = MaterialTheme.typography.labelMedium)
            Text(
                "Count",
                modifier = Modifier.widthIn(min = 52.dp),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.End,
            )
            Text(
                "Picks",
                modifier = Modifier.widthIn(min = 28.dp),
                style = MaterialTheme.typography.labelMedium,
                textAlign = TextAlign.End,
            )
        }

        state.bars.forEach { bar ->
            WordBarRow(bar, maxProbability, hasPicked)
        }
    }
}

@Composable
private fun WordBarRow(
    bar: WordBar,
    maxProbability: Double,
    hasPicked: Boolean,
    modifier: Modifier = Modifier,
) {
    val fraction = (bar.probability / maxProbability).toFloat().coerceIn(0f, 1f)
    val contentColor = if (bar.kept) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    }
    val fillColor = if (bar.kept) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
    }

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = bar.word,
            color = contentColor,
            maxLines = 1,
            modifier = Modifier.weight(1.2f),
        )
        Box(
            modifier = Modifier
                .weight(2f)
                .height(22.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction)
                    .background(fillColor),
            )
        }
        Text(
            text = "%.1f%%".format(bar.probability * 100),
            color = contentColor,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 52.dp),
        )
        Text(
            text = if (hasPicked) "${bar.count}" else "-",
            color = contentColor,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 28.dp),
        )
    }
}
