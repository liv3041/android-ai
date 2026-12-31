package io.example.androidai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.example.androidai.device.DeviceScreen
import io.example.androidai.quiz.CrorepatiTab
import io.example.androidai.summarizer.ui.SummarizerScreen
import io.example.androidai.ui.theme.AndroidAITheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AndroidAITheme {
                AppScreen()
            }
        }
    }
}

@Composable
fun AppScreen() {
    var selectedTab by remember { mutableIntStateOf(0) }

    Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
        Column(modifier = Modifier.padding(innerPadding)) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Prompt") },
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Sampler") },
                )
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = { Text("Roast Me") },
                    )
                    Tab(
                        selected = selectedTab == 3,
                        onClick = { selectedTab = 3 },
                        text = { Text("Crorepati") },
                    )
                Tab(
                    selected = selectedTab == 4,
                    onClick = { selectedTab = 4 },
                    text = { Text("Device Info") },
                )
                Tab(
                    selected = selectedTab == 5,
                    onClick = { selectedTab = 5 },
                    text = { Text("AI Summarizer") },
                )
                }
            if (selectedTab == 0) {
                PromptScreen()
            } else if (selectedTab == 1) {
                SamplerScreen()
            } else if (selectedTab == 2) {
                RoastScreen()
            }else if (selectedTab == 3){
                CrorepatiTab()
            }else if( selectedTab == 4){
                DeviceScreen()
            }else{
                SummarizerScreen()
            }
        }
    }
}

@Composable
fun PromptScreen(
    modifier: Modifier = Modifier,
    viewModel: MainViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        OutlinedTextField(
            value = uiState.prompt,
            onValueChange = viewModel::onPromptChange,
            label = { Text("Prompt") },
            modifier = Modifier.fillMaxWidth()
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = viewModel::generate,
                enabled = !uiState.isStreaming && uiState.prompt.isNotBlank()
            ) {
                Text(if (uiState.isStreaming) "Streaming..." else "Send")
            }
            if (uiState.isStreaming) {
                OutlinedButton(onClick = viewModel::cancel) { Text("Cancel") }
            }
        }

        (uiState.request as? RequestState.Error)?.let { ErrorCard(it.message, onRetry = viewModel::retry) }
        Text(text = uiState.response)
        Text(
            text = "TTFT: ${uiState.ttftMs?.let { "$it ms" } ?: "-"} · " +
                "Total: ${uiState.totalSec?.let { "%.2f s".format(it) } ?: "-"}"
        )
        Text(text = uiState.tokenCount)
    }
}