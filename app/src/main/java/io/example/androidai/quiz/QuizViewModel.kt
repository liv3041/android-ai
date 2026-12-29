package io.example.androidai.quiz

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.example.androidai.OfflineError
import io.example.androidai.RequestState
import io.example.androidai.toRequestError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Enough to avoid repeats without letting the prompt grow forever. */
private const val REMEMBERED_QUESTIONS = 50

enum class QuizStage { TOPIC, QUESTION, RESULT }

data class QuizUiState(
    val stage: QuizStage = QuizStage.TOPIC,
    val topic: String = "",
    val request: RequestState = RequestState.Idle,
    val questions: List<Question> = emptyList(),
    val step: Int = 0,
    /** Null until the player answers. The answer is final. */
    val selectedIndex: Int? = null,
    val removedOptions: Set<Int> = emptySet(),
    val usedFiftyFifty: Boolean = false,
    val usedHint: Boolean = false,
    val isHintVisible: Boolean = false,
    val prizeWon: Int = 0,
) {
    val isLoading: Boolean get() = request is RequestState.Running
    val question: Question? get() = questions.getOrNull(step)
    val isAnswered: Boolean get() = selectedIndex != null
    val isCorrect: Boolean get() = selectedIndex != null && selectedIndex == question?.correctIndex
    val isLastStep: Boolean get() = step == prizes.lastIndex

    /** The prize already earned, which the player keeps by walking away now. */
    val bankedPrize: Int get() = if (step == 0) 0 else prizes[step - 1]
}

class QuizViewModel(
    private val isOnline: () -> Boolean,
    private val generate: suspend (topic: String, alreadyAsked: List<String>) -> List<Question>? =
        QuizGenerator()::generate,
) : ViewModel() {

    private val _uiState = MutableStateFlow(QuizUiState())
    val uiState: StateFlow<QuizUiState> = _uiState.asStateFlow()

    private var alreadyAsked = emptyList<String>()

    /** Also clears an old error, so Retry always repeats the topic that failed. */
    fun onTopicChange(value: String) = _uiState.update {
        if (it.isLoading) it else it.copy(topic = value, request = RequestState.Idle)
    }

    /** Used by both Start and Retry. */
    fun start() {
        val current = _uiState.value
        val topic = current.topic.trim()
        if (topic.isEmpty() || current.isLoading) return

        if (!isOnline()) {
            showError(OfflineError)
            return
        }

        _uiState.update { it.copy(request = RequestState.Running) }
        viewModelScope.launch {
            try {
                val questions = generate(topic, alreadyAsked)
                if (questions == null) {
                    showError(RequestState.Error("The AI sent an incomplete quiz. Try again."))
                } else {
                    alreadyAsked = (alreadyAsked + questions.map { it.question })
                        .takeLast(REMEMBERED_QUESTIONS)
                    _uiState.value = QuizUiState(
                        stage = QuizStage.QUESTION,
                        topic = topic,
                        questions = questions,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                showError(e.toRequestError())
            }
        }
    }

    fun answer(index: Int) = _uiState.update {
        if (it.isAnswered || index in it.removedOptions) it else it.copy(selectedIndex = index)
    }

    /** Moves on from an answered question: to the next one, or to the result. */
    fun next() = _uiState.update {
        when {
            !it.isAnswered -> it
            !it.isCorrect -> it.copy(stage = QuizStage.RESULT, prizeWon = safePrize(it.step))
            it.isLastStep -> it.copy(stage = QuizStage.RESULT, prizeWon = prizes.last())
            else -> it.copy(
                step = it.step + 1,
                selectedIndex = null,
                removedOptions = emptySet(),
                isHintVisible = false,
            )
        }
    }

    fun walkAway() = _uiState.update {
        if (it.isAnswered) it else it.copy(stage = QuizStage.RESULT, prizeWon = it.bankedPrize)
    }

    fun fiftyFifty() = _uiState.update {
        val question = it.question
        if (question == null || it.usedFiftyFifty || it.isAnswered) return@update it
        val wrong = question.options.indices - question.correctIndex
        it.copy(usedFiftyFifty = true, removedOptions = wrong.shuffled().take(2).toSet())
    }

    fun showHint() = _uiState.update {
        if (it.usedHint || it.isAnswered) it else it.copy(usedHint = true, isHintVisible = true)
    }

    /** Keeps the topic, so another game is one tap away. */
    fun playAgain() = _uiState.update { QuizUiState(topic = it.topic) }

    private fun showError(error: RequestState.Error) = _uiState.update { it.copy(request = error) }
}
