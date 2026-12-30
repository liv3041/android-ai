package io.example.androidai.device

import io.example.androidai.device.data.DeviceFacts
import io.example.androidai.device.data.ModelResult
import io.example.androidai.device.data.NanoStatus

data class DeviceUiState(
    val isLoading: Boolean = true,
    val device: DeviceFacts? = null,
    val nanoStatus: NanoStatus = NanoStatus.UNAVAILABLE,
    val models: List<ModelResult> = emptyList(),
    val error: String? = null
)