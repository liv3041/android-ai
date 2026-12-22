package io.example.androidai

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.launch

class MainViewModel(
    private val generativeModel: GenerativeModel = GenerativeModel()
) : ViewModel() {

//    var prompt by mutableStateOf("Write a short greeting for Android.")
    var prompt by mutableStateOf("एंड्रॉइड में एक छोटा अभिवादन लिखें")
        private set

    var response by mutableStateOf("")
        private set

    var isLoading by mutableStateOf(false)
        private set

    fun onPromptChange(value: String) {
        prompt = value
    }

    fun generate() {
        if (prompt.isBlank() || isLoading) return
        viewModelScope.launch {
            isLoading = true
            response = try {
                generativeModel.generate(prompt).ifBlank { "No response text." }
            } catch (e: Exception) {
                "Error: ${e.message ?: "Unknown error"}"
            } finally {
                isLoading = false
            }
        }
    }
}
