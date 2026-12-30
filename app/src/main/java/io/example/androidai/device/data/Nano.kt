package io.example.androidai.device.data

import android.content.Context
import android.text.InputType
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizerOptions
import kotlinx.coroutines.guava.await
import kotlin.coroutines.cancellation.CancellationException

enum class NanoStatus(val label: String) {

    AVAILABLE("Ready on this phone"),

    DOWNLOADABLE("Supported. Downloads on first use"),

    DOWNLOADING("Supported. Downloading now"),

    UNAVAILABLE("Not supported here. Use the cloud")
}
suspend fun checkNano(context: Context): NanoStatus {

    val summarizer = Summarization.getClient(
        SummarizerOptions.builder(context)
            .setInputType(SummarizerOptions.InputType.ARTICLE)
            .setOutputType(SummarizerOptions.OutputType.ONE_BULLET)
            .setLanguage(SummarizerOptions.Language.ENGLISH)
            .build()
    )

    return try {

        when (summarizer.checkFeatureStatus().await()) {

            FeatureStatus.AVAILABLE ->
                NanoStatus.AVAILABLE

            FeatureStatus.DOWNLOADABLE ->
                NanoStatus.DOWNLOADABLE

            FeatureStatus.DOWNLOADING ->
                NanoStatus.DOWNLOADING

            else ->
                NanoStatus.UNAVAILABLE
        }

    } catch (e: CancellationException) {

        throw e

    } catch (e: Exception) {

        NanoStatus.UNAVAILABLE

    } finally {

        summarizer.close()
    }
}

