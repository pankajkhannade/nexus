package dev.pankajkhannade.nexus

import android.content.Context
import android.graphics.Bitmap
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.genai.llminference.GraphOptions
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.google.mediapipe.tasks.genai.llminference.LlmInferenceSession
import java.io.File

/**
 * Gemma 3n on the phone with MediaPipe LLM Inference (compiled only with `-PnexusGemma=true`).
 * The model file is the downloaded `.task` bundle (ModelDownload.kt). Vision is used when the bundle has it.
 */
object GemmaRuntime {
    const val INCLUDED = true

    interface Session {
        fun generate(prompt: String, image: Bitmap?): String?
        fun close()
    }

    fun open(context: Context, model: File): Session? = runCatching {
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(model.absolutePath)
            .setMaxTokens(1024)
            .setMaxNumImages(1)
            .build()
        val engine = LlmInference.createFromOptions(context, options)
        object : Session {
            override fun generate(prompt: String, image: Bitmap?): String? {
                val sessionOptions = LlmInferenceSession.LlmInferenceSessionOptions.builder()
                    .setTopK(10)
                    .setTemperature(0.2f)
                    .setGraphOptions(GraphOptions.builder().setEnableVisionModality(image != null).build())
                    .build()
                val session = LlmInferenceSession.createFromOptions(engine, sessionOptions)
                return try {
                    session.addQueryChunk(prompt)
                    if (image != null) session.addImage(BitmapImageBuilder(image).build())
                    session.generateResponse()
                } finally {
                    session.close()
                }
            }

            override fun close() = engine.close()
        }
    }.getOrNull()
}
