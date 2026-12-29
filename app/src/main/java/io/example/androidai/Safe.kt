package io.example.androidai

import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.GenerationConfig
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.PromptBlockedException
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestOptions
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseStoppedException
import com.google.firebase.ai.type.ServerException
import java.io.IOException
import kotlin.random.Random
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

private const val TIMEOUT_MS = 30_000L

/** A failed AI request. [message] is safe to show to the user, and [cause] has the details. */
sealed class AiError(override val message: String, cause: Throwable?) : Exception(message, cause)

/** Worth sending again after a short wait. */
class Temporary(message: String, cause: Throwable? = null) : AiError(message, cause)

/** Sending the same request again right away would fail the same way. */
class Permanent(message: String, cause: Throwable? = null) : AiError(message, cause)

fun Throwable.toAiError(): AiError = when {
    this is AiError -> this
    this is RequestTimeoutException -> Temporary("The AI took too long to answer. Try again.", this)
    // A used-up quota does not come back within the few seconds that withRetry waits.
    this is QuotaExceededException -> Permanent("The AI request limit is reached. Try again later.", this)
    this is PromptBlockedException || this is ResponseStoppedException ->
        Permanent("The AI could not finish this answer. Try changing your text.", this)
    // The SDK reports a rejected App Check token as a plain ServerException.
    this is ServerException && message.orEmpty().contains("App Check", ignoreCase = true) ->
        Permanent("This app could not be verified.", this)
    this is ServerException -> Temporary("The AI service has a problem. Try again in a moment.", this)
    // The SDK wraps network failures in an UnknownException.
    generateSequence(this) { it.cause }.take(5).any { it is IOException } ->
        Temporary("Connection problem. Check your internet and try again.", this)
    else -> Permanent("Something went wrong with the AI request.", this)
}

/**
 * Runs [block] up to [attempts] times, waiting longer each time, and throws an [AiError] in the end.
 * Only [Temporary] errors are retried. For streams, [canRetry] must return false once text has arrived.
 */
suspend fun <T> withRetry(
    attempts: Int = 3,
    firstDelayMs: Long = 1_000,
    canRetry: () -> Boolean = { true },
    block: suspend () -> T,
): T {
    var attempt = 1
    while (true) {
        try {
            return block()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val error = e.toAiError()
            if (error is Permanent || attempt >= attempts || !canRetry()) throw error
        }
        // The random part keeps many phones from retrying at the same moment.
        delay((firstDelayMs shl (attempt - 1)) + Random.nextLong(firstDelayMs / 2 + 1))
        attempt++
    }
}

/** Every model in the app is made here, so none is left without a timeout. */
fun safeModel(
    modelName: String,
    generationConfig: GenerationConfig? = null,
    systemInstruction: Content? = null,
): GenerativeModel = Firebase.ai(backend = GenerativeBackend.googleAI()).generativeModel(
    modelName = modelName,
    generationConfig = generationConfig,
    systemInstruction = systemInstruction,
    requestOptions = RequestOptions(timeoutInMillis = TIMEOUT_MS),
)
