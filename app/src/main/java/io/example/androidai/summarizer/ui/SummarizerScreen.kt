package io.example.androidai.summarizer.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun SummarizerScreen(
    viewModel: SummarizerViewModel = viewModel()
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    val tokenCount = state.input.length / 4

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {

        Text(
            text = "Offline Summariser",
            style = MaterialTheme.typography.headlineMedium
        )

        // Gemini Nano status
        Card(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {

                when {
                    state.downloading -> {
                        Text("Downloading Gemini Nano…")

                        LinearProgressIndicator(
                            progress = {
                                state.downloadProgress
                            },
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            "${(state.downloadProgress * 100).toInt()}%"
                        )
                    }

                    state.nanoReady -> {
                        Text("Gemini Nano ready")
                    }

                    else -> {
                        Text("No Gemini Nano on this phone")
                    }
                }
            }
        }

        // Cloud fallback switch
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Allow cloud when needed")

            Switch(
                checked = state.cloudAllowed,
                onCheckedChange = viewModel::updateCloudAllowed
            )
        }

        // Text input
        OutlinedTextField(
            value = state.input,
            onValueChange = viewModel::updateInput,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 180.dp),
            label = {
                Text("Paste an article")
            },
            placeholder = {
                Text("Enter at least 400 characters...")
            }
        )

        // Character and token counter
        Text(
            text = "${state.input.length} characters · ≈ $tokenCount tokens",
            color = if (tokenCount > 3500) {
                Color.Red
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
        )

        if (tokenCount > 3500) {
            Text(
                text = "Will use the cloud",
                color = Color.Red
            )
        }

        // Summarise / Cancel
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            Button(
                onClick = viewModel::summarize,
                enabled = !state.isRunning &&
                        !state.downloading &&
                        state.input.isNotBlank(),
                modifier = Modifier.weight(1f)
            ) {
                Text("Summarise")
            }

            if (state.isRunning) {
                OutlinedButton(
                    onClick = viewModel::cancel
                ) {
                    Text("Cancel")
                }
            }
        }

        // Errors
        state.error?.let { message ->
            Text(
                text = message,
                color = MaterialTheme.colorScheme.error
            )
        }

        // Summary card
        if (state.summary.isNotEmpty() ||
            state.sourceLabel.isNotEmpty()
        ) {
            Card(
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {

                    Text(
                        text = state.sourceLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (
                            state.sourceLabel.startsWith("Cloud")
                        ) {
                            Color(0xFF2196F3)
                        } else {
                            Color(0xFF4CAF50)
                        }
                    )

                    HorizontalDivider()

                    Text(
                        text = state.summary,
                        style = MaterialTheme.typography.bodyLarge
                    )

                    if (state.firstWordsMs != null &&
                        state.totalTimeMs != null
                    ) {
                        Text(
                            text = "First words in ${state.firstWordsMs} ms · " +
                                    "done in ${state.totalTimeMs} ms",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }
}