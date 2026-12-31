package io.example.androidai.summarizer.data

import android.content.Context
import android.text.InputType
import com.google.mlkit.genai.common.DownloadCallback
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.common.GenAiException
import com.google.mlkit.genai.summarization.Summarization
import com.google.mlkit.genai.summarization.SummarizationRequest
import com.google.mlkit.genai.summarization.SummarizerOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.guava.await

class NanoSummarizer(context: Context) {

    private val client = Summarization.getClient(
        SummarizerOptions.builder(context)
            .setInputType(SummarizerOptions.InputType.ARTICLE)
            .setOutputType(SummarizerOptions.OutputType.THREE_BULLETS)
            .setLanguage(SummarizerOptions.Language.ENGLISH)
            .build()
    )

    suspend fun ensureReady(
        onProgress: (Float) -> Unit
    ): Boolean {

        when (client.checkFeatureStatus().await()) {

            FeatureStatus.AVAILABLE -> {
                // Model is already available
            }

            FeatureStatus.DOWNLOADABLE,
            FeatureStatus.DOWNLOADING -> {
                download(onProgress)
            }

            else -> return false
        }

        client.prepareInferenceEngine().await()

        return true
    }

    private suspend fun download(
        onProgress: (Float) -> Unit
    ) {
        var total = 0L

        client.downloadFeature(object : DownloadCallback {

            override fun onDownloadStarted(
                bytesToDownload: Long
            ) {
                total = bytesToDownload
            }

            override fun onDownloadProgress(
                totalBytesDownloaded: Long
            ) {
                if (total > 0) {
                    onProgress(
                        totalBytesDownloaded.toFloat() / total
                    )
                }
            }

            override fun onDownloadCompleted() {
                onProgress(1f)
            }

            override fun onDownloadFailed(
                e: GenAiException
            ) {
                // await() below will propagate the failure.
            }

        }).await()
    }

    fun summarize(text: String): Flow<String> =
        callbackFlow {

            val request =
                SummarizationRequest.builder(text).build()

            val future = client.runInference(request) { piece ->
                trySend(piece)
            }

            future.addListener({

                try {
                    future.get()
                    close()

                } catch (e: Exception) {
                    close(e.cause ?: e)
                }

            }, Runnable::run)

            awaitClose {
                val cancel = future.cancel(true)
                cancel
            }
        }

    fun close() {
        client.close()
    }

}