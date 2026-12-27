package io.example.androidai

import com.google.firebase.ai.type.TextPart
import org.junit.Assert.assertEquals
import org.junit.Test

class RoastMemoryTest {
    @Test
    fun historyIsOldestFirstWithAUserAndModelMessagePerRoast() {
        val history = chatHistory(
            listOf(
                SavedRoast(code = "new", roast = "Sleepy.", fix = "z", score = 5),
                SavedRoast(code = "old!!", roast = "Trust issues.", fix = "x?", score = 2),
            ),
        )
        assertEquals(listOf("user", "model", "user", "model"), history.map { it.role })
        assertEquals(
            listOf(
                "old!!",
                "Roast: Trust issues.\nFix: x?\nScore: 2/10",
                "new",
                "Roast: Sleepy.\nFix: z\nScore: 5/10",
            ),
            history.map { (it.parts.single() as TextPart).text },
        )
    }

    @Test
    fun costCountsInputAndOutputAtTheirOwnPrice() {
        assertEquals(2.80, Usage(input = 1_000_000, output = 1_000_000).usd, 1e-9)
        assertEquals(Usage(4, 6), Usage(1, 2) + Usage(3, 4))
    }
}
