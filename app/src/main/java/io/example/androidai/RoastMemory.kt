package io.example.androidai

import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.UsageMetadata
import com.google.firebase.ai.type.content

/** How many past roasts the model sees. One turn is the code plus the roast it got. */
enum class Memory(val turns: Int) { LAST_3(3), FULL(Int.MAX_VALUE) }

/** Rebuilds the chat history from saved roasts. The model itself remembers nothing. */
fun chatHistory(newestFirst: List<SavedRoast>): List<Content> =
    newestFirst.asReversed().flatMap {
        listOf(
            content("user") { text(it.code) },
            content("model") { text("Roast: ${it.roast}\nFix: ${it.fix}\nScore: ${it.score}/10") },
        )
    }

/** Prices are for gemini-3.5-flash-lite, paid tier, December 2026. Check them before relying on this. */
data class Usage(val input: Int = 0, val output: Int = 0) {
    val usd: Double get() = (input * 0.30 + output * 2.50) / 1_000_000

    operator fun plus(other: Usage) = Usage(input + other.input, output + other.output)
}

/** Thinking tokens are billed as output. */
fun UsageMetadata.toUsage() = Usage(
    input = promptTokenCount,
    output = (candidatesTokenCount ?: 0) + thoughtsTokenCount,
)
