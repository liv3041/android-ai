package io.example.androidai

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RoastTest {
    @Test
    fun parsesWrappedRoastAndMultiLineFix() {
        val reply = "Roast: Line one,\nline two.\nFix: data class A(\n    score: Int,\n)\nScore: 3/10"
        assertEquals(
            Roast("Line one, line two.", "data class A(\n    score: Int,\n)", 3),
            parseRoast(reply),
        )
    }

    @Test
    fun parsesMarkdownReply() {
        val reply = "**Roast:** Ouch.\n\n**Fix:**\n```kotlin\nval a = 1\nval b = 2\n```\n\n**Score:** 10/10"
        assertEquals(Roast("Ouch.", "val a = 1\nval b = 2", 10), parseRoast(reply))
    }

    @Test
    fun returnsNullWhenALabelIsMissing() {
        assertNull(parseRoast("Roast: Ouch.\nFix: val a = 1"))
        assertNull(parseRoast("Roast: Ouch.\nScore: 2/10"))
        assertNull(parseRoast("Fix: val a = 1\nScore: 2/10"))
        assertNull(parseRoast("Roast: Ouch.\nFix: val a = 1\nScore: none"))
        assertNull(parseRoast(""))
    }
}
