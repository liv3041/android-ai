package io.example.androidai.summarizer.data

import com.google.mlkit.genai.common.GenAiException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.flow

sealed interface Route {

    data object OnDevice : Route

    data class Cloud(
        val why: String
    ) : Route

    data class Blocked(
        val why: String
    ) : Route
}

fun estimateTokens(text: String): Int {
    return text.length / 4
}

fun chooseRoute(
    text: String,
    nanoReady: Boolean,
    cloudAllowed: Boolean
): Route {

    if (text.length < 400) {
        return Route.Blocked("Too short. Paste more text.")
    }

    val why = when {

        !nanoReady ->
            "No Gemini Nano on this phone"

        estimateTokens(text) > 3500 ->
            "Too long for on-device"

        else ->
            return Route.OnDevice
    }

    return if (cloudAllowed) {
        Route.Cloud(why)
    } else {
        Route.Blocked("$why, and the cloud is off.")
    }
}

sealed interface Event {

    data class Source(
        val label: String
    ) : Event

    data class Piece(
        val text: String
    ) : Event

    data object Reset : Event
}

fun fallbackReason(
    e: GenAiException
): String? {

    return when (e.errorCode) {


        GenAiException.ErrorCode.BUSY ->
            "Gemini Nano was busy"


        GenAiException.ErrorCode.REQUEST_TOO_LARGE ->
            "Too long for on-device"

        else ->
            "On-device error ${e.errorCode}"
    }
}

fun summarizeWithFallback(
    text: String,
    nano: NanoSummarizer,
    cloudAllowed: Boolean
): Flow<Event> = flow {

    emit(
        Event.Source("On this phone · Gemini Nano")
    )

    try {

        nano.summarize(text).collect { piece ->
            emit(Event.Piece(piece))
        }

    } catch (e: GenAiException) {

        val why = fallbackReason(e)

        if (why == null || !cloudAllowed) {
            throw e
        }

        // Clear incomplete Nano output.
        emit(Event.Reset)

        // Tell the user the cloud is answering.
        emit(Event.Source("Cloud · $why"))

        summarizeInCloud(text).collect { piece ->
            emit(Event.Piece(piece))
        }
    }
}