package io.example.androidai.device

import android.app.Application
import androidx.compose.remote.creation.second
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.example.androidai.device.data.ModelResult
import io.example.androidai.device.data.catalogue
import io.example.androidai.device.data.checkNano
import io.example.androidai.device.data.fitOf
import io.example.androidai.device.data.readDeviceFacts
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException

class DeviceViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(DeviceUiState())

    val uiState = _uiState.asStateFlow()

    init {
        loadDeviceInfo()
    }

    private fun loadDeviceInfo() {
        viewModelScope.launch {
            try {
                // Run device and Nano checks away from the main thread.
                val result = withContext(Dispatchers.IO) {

                    val context = getApplication<Application>()

                    // 1. Read phone specifications.
                    val device = readDeviceFacts(context)

                    // 2. Check Gemini Nano availability.
                    val nanoStatus = checkNano(context)

                    // 3. Calculate compatibility for each model.
                    val modelResults = catalogue.map { model ->
                        ModelResult(
                            model = model,
                            fit = fitOf(model, device)
                        )
                    }

                    Triple(device, nanoStatus, modelResults)
                }

                // 4. Publish the result to the UI.
                _uiState.value = DeviceUiState(
                    isLoading = false,
                    device = result.first,
                    nanoStatus = result.second,
                    models = result.third
                )

            } catch (e: CancellationException) {
                throw e

            } catch (e: Exception) {
                _uiState.value = DeviceUiState(
                    isLoading = false,
                    error = e.message ?: "Something went wrong"
                )
            }
        }
    }
}