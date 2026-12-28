package io.example.androidai.quiz

import org.json.JSONArray
import org.json.JSONException

data class Question(
    val question: String,
    val options: List<String>,
    val correctIndex: Int,
    val explanation: String,
    val hint: String,
)

/** The prize for each question, in rupees. There is one question per step. */
val prizes = listOf(
    1_000, 5_000, 10_000, 40_000, 80_000,
    3_20_000, 6_40_000, 12_50_000, 50_00_000, 1_00_00_000,
)

/** Steps whose prize is kept after a later wrong answer (zero-based). */
val safeSteps = setOf(2, 5)

/** What a player goes home with after answering [step] wrong. */
fun safePrize(step: Int): Int =
    safeSteps.filter { it < step }.maxOrNull()?.let { prizes[it] } ?: 0

/** Uses Indian digit grouping: 1,00,00,000 rather than 10,000,000. */
fun formatPrize(amount: Int): String {
    val digits = amount.toString()
    val head = digits.dropLast(3)
    if (head.isEmpty()) return "₹$digits"
    val groups = head.reversed().chunked(2).joinToString(",").reversed()
    return "₹$groups,${digits.takeLast(3)}"
}

/** Returns null unless the reply is a full, playable quiz. */
fun parseQuiz(json: String): List<Question>? {
    val questions = try {
        val array = JSONArray(json)
        List(array.length()) { i ->
            val item = array.getJSONObject(i)
            val options = item.getJSONArray("options")
            Question(
                question = item.getString("question").trim(),
                options = List(options.length()) { options.getString(it).trim() },
                correctIndex = item.getInt("correctIndex"),
                explanation = item.getString("explanation").trim(),
                hint = item.getString("hint").trim(),
            )
        }
    } catch (_: JSONException) {
        return null
    }
    return questions.takeIf { it.size == prizes.size && it.all(Question::isPlayable) }
}

private fun Question.isPlayable(): Boolean =
    question.isNotEmpty() &&
        options.size == 4 &&
        options.none { it.isEmpty() } &&
        options.distinctBy { it.lowercase() }.size == 4 &&
        correctIndex in options.indices

/** Models tend to favour one position for the right answer, so the app picks the order. */
fun Question.shuffled(): Question {
    val order = options.indices.shuffled()
    return copy(options = order.map { options[it] }, correctIndex = order.indexOf(correctIndex))
}
