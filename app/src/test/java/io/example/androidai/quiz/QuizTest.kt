package io.example.androidai.quiz

import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class QuizTest {
    private fun quizJson(
        count: Int = prizes.size,
        options: List<String> = listOf("a", "b", "c", "d"),
        correctIndex: Int = 2,
    ): String = JSONArray(
        List(count) {
            JSONObject()
                .put("question", "Q$it")
                .put("options", JSONArray(options))
                .put("correctIndex", correctIndex)
                .put("explanation", "Because.")
                .put("hint", "Think.")
        },
    ).toString()

    @Test
    fun parsesACompleteQuiz() {
        val quiz = parseQuiz(quizJson())
        assertNotNull(quiz)
        assertEquals(Question("Q0", listOf("a", "b", "c", "d"), 2, "Because.", "Think."), quiz!!.first())
    }

    @Test
    fun rejectsUnplayableQuizzes() {
        assertNull(parseQuiz(""))
        assertNull(parseQuiz("[{\"question\":\"Q\"}]"))
        assertNull(parseQuiz(quizJson(count = 9)))
        assertNull(parseQuiz(quizJson(options = listOf("a", "b", "c"))))
        assertNull(parseQuiz(quizJson(options = listOf("a", "A", "c", "d"))))
        assertNull(parseQuiz(quizJson(correctIndex = 4)))
    }

    @Test
    fun shufflingKeepsTheRightAnswer() {
        val question = Question("Q", listOf("a", "b", "c", "d"), 2, "", "")
        repeat(50) {
            val shuffled = question.shuffled()
            assertEquals("c", shuffled.options[shuffled.correctIndex])
            assertEquals(question.options.toSet(), shuffled.options.toSet())
        }
    }

    @Test
    fun safePrizeOnlyCountsPassedSteps() {
        assertEquals(0, safePrize(2))
        assertEquals(10_000, safePrize(3))
        assertEquals(10_000, safePrize(5))
        assertEquals(3_20_000, safePrize(9))
    }

    @Test
    fun formatsPrizesTheIndianWay() {
        assertEquals("₹0", formatPrize(0))
        assertEquals("₹1,000", formatPrize(1_000))
        assertEquals("₹3,20,000", formatPrize(320_000))
        assertEquals("₹1,00,00,000", formatPrize(10_000_000))
    }
}
