package dev.pankajkhannade.nexus

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Reads text from a shared screenshot on the phone with ML Kit's bundled Latin and Devanagari models,
 * straight from the shared picture (no copy is made).
 * No image or text leaves the phone. Returns "" when nothing readable is found.
 */
suspend fun readImageText(context: Context, uri: Uri): String {
    val image = runCatching { InputImage.fromFilePath(context, uri) }
        .onFailure { Log.w("NexusOcr", "could not open the picture: ${it.javaClass.simpleName}") }
        .getOrNull() ?: return ""
    val lines = LinkedHashSet<String>()
    for (options in listOf(TextRecognizerOptions.DEFAULT_OPTIONS, DevanagariTextRecognizerOptions.Builder().build())) {
        val client = TextRecognition.getClient(options)
        val text = suspendCancellableCoroutine { cont ->
            client.process(image)
                .addOnSuccessListener { cont.resume(it.text) }
                .addOnFailureListener {
                    Log.w("NexusOcr", "text recognition failed: ${it.javaClass.simpleName}")
                    cont.resume("")
                }
        }
        client.close()
        text.lines().map { it.trim() }.filter { it.isNotEmpty() }.forEach { lines += it }
    }
    return lines.joinToString("\n")
}

/**
 * A small in-memory copy of the picture (longest side up to [maxSide] px) for the optional on-device model.
 * Never written to disk; the caller recycles it.
 */
fun decodeForModel(context: Context, uri: Uri, maxSide: Int = 1024): Bitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= maxSide) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample }
    context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
}.getOrNull()
