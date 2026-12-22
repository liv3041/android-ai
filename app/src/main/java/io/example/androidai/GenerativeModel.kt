package io.example.androidai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.GenerativeBackend

class GenerativeModel {
    private val model = Firebase.ai(backend = GenerativeBackend.googleAI())
        .generativeModel(ModelName.Gemini)

    suspend fun generate(prompt: String): String {
        val response = model.generateContent(prompt)
        response.usageMetadata?.let { usage ->
            Log.d(
                "CountToken",
                "prompt=${usage.promptTokenCount}, response=${usage.candidatesTokenCount}, thoughts=${usage.thoughtsTokenCount}, total=${usage.totalTokenCount}"
            )
        }
        return response.text.orEmpty()
    }
}
