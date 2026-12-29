package io.example.androidai.quiz

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import io.example.androidai.ErrorCard
import io.example.androidai.RequestState
import io.example.androidai.isOnline
import io.example.androidai.ui.theme.AndroidAITheme

private val suggestedTopics = listOf("Cricket", "Bollywood", "Indian history", "Science", "Geography", "Android")

private val CorrectColor = Color(0xFF2E9E4F)

@Composable
fun CrorepatiTab(modifier: Modifier = Modifier) {
    // The view model outlives the activity, so it only gets the application.
    val app = LocalContext.current.applicationContext
    val viewModel: QuizViewModel = viewModel { QuizViewModel(isOnline = { app.isOnline() }) }
    val state by viewModel.uiState.collectAsState()

    // The key gives every question a fresh scroll position.
    key(state.stage, state.step) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            when (state.stage) {
                QuizStage.TOPIC -> TopicStage(state, viewModel::onTopicChange, viewModel::start)
                QuizStage.QUESTION -> QuestionStage(
                    state = state,
                    onAnswer = viewModel::answer,
                    onFiftyFifty = viewModel::fiftyFifty,
                    onHint = viewModel::showHint,
                    onNext = viewModel::next,
                    onWalkAway = viewModel::walkAway,
                )
                QuizStage.RESULT -> ResultStage(state, viewModel::playAgain)
            }
        }
    }
}

@Composable
private fun TopicStage(state: QuizUiState, onTopicChange: (String) -> Unit, onStart: () -> Unit) {
    val focusManager = LocalFocusManager.current
    val start = {
        focusManager.clearFocus()
        onStart()
    }

    Text("Pick a topic", style = MaterialTheme.typography.headlineSmall)
    Text("AI writes ${prizes.size} questions. Get them all right to win ${formatPrize(prizes.last())}.")
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestedTopics.forEach { topic ->
            FilterChip(
                selected = state.topic == topic,
                onClick = { onTopicChange(topic) },
                label = { Text(topic) },
                enabled = !state.isLoading,
            )
        }
    }
    OutlinedTextField(
        value = state.topic,
        onValueChange = onTopicChange,
        label = { Text("Or type any topic") },
        singleLine = true,
        enabled = !state.isLoading,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
        keyboardActions = KeyboardActions(onGo = { start() }),
        modifier = Modifier.fillMaxWidth(),
    )
    Button(
        onClick = start,
        enabled = state.topic.isNotBlank() && !state.isLoading,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
    ) {
        if (state.isLoading) {
            CircularProgressIndicator(
                modifier = Modifier
                    .padding(end = 12.dp)
                    .size(20.dp),
                strokeWidth = 2.dp,
            )
            Text("Writing questions...")
        } else {
            Text("Start quiz")
        }
    }
    (state.request as? RequestState.Error)?.let { ErrorCard(it.message, onRetry = start) }
}

@Composable
private fun QuestionStage(
    state: QuizUiState,
    onAnswer: (Int) -> Unit,
    onFiftyFifty: () -> Unit,
    onHint: () -> Unit,
    onNext: () -> Unit,
    onWalkAway: () -> Unit,
) {
    val question = state.question ?: return

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Question ${state.step + 1} of ${prizes.size}")
        Text(
            formatPrize(prizes[state.step]),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary,
        )
    }
    LinearProgressIndicator(
        progress = { (state.step + 1f) / prizes.size },
        modifier = Modifier.fillMaxWidth(),
    )
    Text(
        "If you get it wrong, you leave with ${formatPrize(safePrize(state.step))}.",
        style = MaterialTheme.typography.bodySmall,
    )

    Text(
        question.question,
        style = MaterialTheme.typography.headlineSmall,
        modifier = Modifier.padding(vertical = 8.dp),
    )
    question.options.forEachIndexed { index, option ->
        OptionCard(
            letter = 'A' + index,
            text = option,
            isRemoved = index in state.removedOptions,
            isRight = state.isAnswered && index == question.correctIndex,
            isWrongPick = index == state.selectedIndex && !state.isCorrect,
            enabled = !state.isAnswered && index !in state.removedOptions,
            onClick = { onAnswer(index) },
        )
    }

    if (state.isHintVisible) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Text("AI hint: ${question.hint}", modifier = Modifier.padding(16.dp))
        }
    }

    if (state.isAnswered) {
        Text(
            if (state.isCorrect) "Correct!" else "Wrong answer",
            style = MaterialTheme.typography.titleLarge,
            color = if (state.isCorrect) CorrectColor else MaterialTheme.colorScheme.error,
        )
        Text(question.explanation)
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth()) {
            Text(if (state.isCorrect && !state.isLastStep) "Next question" else "See result")
        }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = onFiftyFifty,
                enabled = !state.usedFiftyFifty,
                modifier = Modifier.weight(1f),
            ) { Text("50:50") }
            OutlinedButton(
                onClick = onHint,
                enabled = !state.usedHint,
                modifier = Modifier.weight(1f),
            ) { Text("Ask AI") }
        }
        TextButton(onClick = onWalkAway, modifier = Modifier.fillMaxWidth()) {
            Text("Walk away with ${formatPrize(state.bankedPrize)}")
        }
    }
}

@Composable
private fun OptionCard(
    letter: Char,
    text: String,
    isRemoved: Boolean,
    isRight: Boolean,
    isWrongPick: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val highlight = when {
        isRight -> CorrectColor
        isWrongPick -> MaterialTheme.colorScheme.error
        else -> null
    }
    val content: @Composable () -> Unit = {
        Row(
            modifier = Modifier.padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("$letter", fontWeight = FontWeight.Bold, color = highlight ?: MaterialTheme.colorScheme.primary)
            Text(text, modifier = Modifier.weight(1f))
            // Colour alone would not be readable for everyone.
            if (isRight) Text("✓", color = CorrectColor, fontWeight = FontWeight.Bold)
            if (isWrongPick) Text("✗", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
        }
    }
    val border = BorderStroke(
        width = if (highlight != null) 2.dp else 1.dp,
        color = highlight ?: MaterialTheme.colorScheme.outlineVariant,
    )
    val cardModifier = Modifier
        .fillMaxWidth()
        .alpha(if (isRemoved) 0.3f else 1f)
    if (enabled) {
        OutlinedCard(onClick = onClick, modifier = cardModifier, border = border) { content() }
    } else {
        OutlinedCard(modifier = cardModifier, border = border) { content() }
    }
}

@Composable
private fun ResultStage(state: QuizUiState, onPlayAgain: () -> Unit) {
    val wonEverything = state.prizeWon == prizes.last()
    Text(
        if (wonEverything) "You are a Crorepati!" else "You take home",
        style = MaterialTheme.typography.headlineSmall,
    )
    Text(
        formatPrize(state.prizeWon),
        style = MaterialTheme.typography.displayMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
    val correctAnswers = if (state.isCorrect) state.step + 1 else state.step
    Text("$correctAnswers of ${prizes.size} correct · ${state.topic}")
    Button(onClick = onPlayAgain, modifier = Modifier.fillMaxWidth()) { Text("Play again") }
}

@Preview(showBackground = true)
@Composable
private fun QuestionStagePreview() {
    val question = Question(
        question = "Which team won the first men's Cricket World Cup in 1975?",
        options = listOf("Australia", "West Indies", "England", "India"),
        correctIndex = 1,
        explanation = "West Indies beat Australia in the final at Lord's.",
        hint = "Think of a team that represents many islands.",
    )
    AndroidAITheme(dynamicColor = false) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            QuestionStage(
                state = QuizUiState(
                    stage = QuizStage.QUESTION,
                    questions = List(prizes.size) { question },
                    step = 3,
                    selectedIndex = 0,
                ),
                onAnswer = {}, onFiftyFifty = {}, onHint = {}, onNext = {}, onWalkAway = {},
            )
        }
    }
}
