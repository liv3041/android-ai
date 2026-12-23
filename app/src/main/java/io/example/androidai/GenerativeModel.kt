package io.example.androidai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerateContentResponse
import com.google.firebase.ai.type.GenerativeBackend
import com.google.firebase.ai.type.UsageMetadata
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onEach

class GenerativeModel {
    private val model = Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(ModelName.Gemini)

    fun generateContentStream(prompt: String): Flow<GenerateContentResponse> =
        model.generateContentStream(prompt).onEach { response ->
            response.usageMetadata?.let { usage -> logUsage(usage) }
        }

    private fun logUsage(usage: UsageMetadata) {
        Log.d(
            "CountToken",
            "prompt=${usage.promptTokenCount}, response=${usage.candidatesTokenCount}, thoughts=${usage.thoughtsTokenCount}, total=${usage.totalTokenCount}"
        )
    }
}
