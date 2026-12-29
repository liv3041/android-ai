package io.example.androidai

import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.UnknownException
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeTest {
    private var calls = 0

    /** The SDK's constructors are internal in Kotlin, so tests have to use reflection. */
    private inline fun <reified T : Throwable> sdkError(cause: Throwable? = null): T =
        T::class.java.getConstructor(String::class.java, Throwable::class.java).newInstance("test", cause)

    private fun run(canRetry: () -> Boolean = { true }, block: () -> String): Result<String> = runBlocking {
        runCatching {
            withRetry(firstDelayMs = 1, canRetry = canRetry) {
                calls++
                block()
            }
        }
    }

    @Test
    fun temporaryErrorIsRetriedUntilItWorks() {
        val result = run { if (calls < 3) throw sdkError<ServerException>() else "ok" }
        assertEquals("ok", result.getOrNull())
        assertEquals(3, calls)
    }

    @Test
    fun givesUpAfterThreeAttempts() {
        val result = run { throw sdkError<UnknownException>(IOException("no route")) }
        assertTrue(result.exceptionOrNull() is Temporary)
        assertEquals(3, calls)
    }

    @Test
    fun permanentErrorIsNotRetried() {
        val result = run { throw sdkError<QuotaExceededException>() }
        assertTrue(result.exceptionOrNull() is Permanent)
        assertEquals(1, calls)
    }

    @Test
    fun streamIsNotRetriedOnceTextHasArrived() {
        var hasText = false
        val result = run(canRetry = { !hasText }) {
            hasText = true
            throw sdkError<ServerException>()
        }
        assertTrue(result.exceptionOrNull() is Temporary)
        assertEquals(1, calls)
    }

    @Test
    fun cancellationIsPassedOn() {
        val result = run { throw CancellationException("cancelled") }
        assertTrue(result.exceptionOrNull() is CancellationException)
        assertEquals(1, calls)
    }
}
