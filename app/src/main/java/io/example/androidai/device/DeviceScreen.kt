package io.example.androidai.device

import io.example.androidai.device.data.Fit
import io.example.androidai.device.data.ModelResult
import io.example.androidai.device.data.NanoStatus


import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun DeviceScreen(
    viewModel: DeviceViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    when {
        uiState.isLoading -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }

        uiState.error != null -> {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text("Error: ${uiState.error}")
            }
        }

        uiState.device != null -> {
            DeviceContent(uiState)
        }
    }
}

@Composable
private fun DeviceHeader(
    name: String,
    chip: String,
    android: Int
) {
    Card(
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(name, style = MaterialTheme.typography.titleLarge)
            Text("Chip: $chip")
            Text("Android API: $android")
        }
    }
}
@Composable
private fun StatTile(
    title: String,
    value: Double,
    modifier: Modifier = Modifier
) {
    Card(modifier = modifier) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelSmall
            )

            Text(
                text = "%.1f GB".format(value),
                style = MaterialTheme.typography.titleMedium
            )
        }
    }
}
@Composable
private fun NanoBadge(status: NanoStatus) {
    val badgeColor = when (status) {
        NanoStatus.AVAILABLE -> MaterialTheme.colorScheme.primary
        NanoStatus.DOWNLOADABLE,
        NanoStatus.DOWNLOADING -> MaterialTheme.colorScheme.tertiary
        NanoStatus.UNAVAILABLE -> MaterialTheme.colorScheme.outline
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Gemini Nano",
                style = MaterialTheme.typography.titleLarge
            )

            Spacer(Modifier.height(8.dp))

            Surface(
                color = badgeColor,
                shape = MaterialTheme.shapes.large
            ) {
                Text(
                    text = status.name,
                    modifier = Modifier.padding(
                        horizontal = 18.dp,
                        vertical = 8.dp
                    ),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }

            Spacer(Modifier.height(6.dp))

            Text(
                text = status.label,
                style = MaterialTheme.typography.bodyMedium
            )
        }
    }
}

@Composable
private fun DeviceContent(state: DeviceUiState) {
    val device = state.device ?: return

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = "Can my phone run AI?",
                style = MaterialTheme.typography.headlineSmall
            )
        }

        item {
            DeviceHeader(
                name = device.name,
                chip = device.chip,
                android = device.android
            )
        }

        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatTile(
                    title = "Total RAM",
                    value = device.totalRamGb,
                    modifier = Modifier.weight(1f)
                )

                StatTile(
                    title = "Free RAM",
                    value = device.freeRamGb,
                    modifier = Modifier.weight(1f)
                )

                StatTile(
                    title = "Free storage",
                    value = device.freeStorageGb,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        item {
            NanoBadge(status = state.nanoStatus)
        }

        item {
            Text(
                text = "Model compatibility",
                style = MaterialTheme.typography.titleLarge
            )
        }

        items(state.models) { result ->
            ModelRow(result)
        }

        item {
            Text(
                text = "Rule of thumb: model + KV cache ≈ 1.3 × " +
                        "file size; one app should use at most about " +
                        "a third of RAM.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
@Composable
private fun ModelRow(result: ModelResult) {
    val (label, color) = when (result.fit) {
        Fit.FITS -> "Fits" to MaterialTheme.colorScheme.primary
        Fit.TIGHT -> "Tight" to MaterialTheme.colorScheme.tertiary
        Fit.NO_ROOM -> "No room" to MaterialTheme.colorScheme.error
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    result.model.name,
                    style = MaterialTheme.typography.titleMedium
                )

                Surface(
                    color = color,
                    shape = MaterialTheme.shapes.small
                ) {
                    Text(
                        text = label,
                        modifier = Modifier.padding(
                            horizontal = 10.dp,
                            vertical = 5.dp
                        ),
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                }
            }

            Text(
                "File size: ${result.model.fileGb} GB",
                style = MaterialTheme.typography.bodySmall
            )

            Text(
                "Measured speed: ${result.model.measured}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}