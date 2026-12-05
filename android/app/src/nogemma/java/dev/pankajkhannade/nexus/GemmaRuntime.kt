package dev.pankajkhannade.nexus

import android.content.Context
import android.graphics.Bitmap
import java.io.File

/**
 * The default build has no Gemma runtime: its native library (~10 MB compressed per ABI) would push the
 * sideload APK past the 25 MB attachment limit for a route that is hidden until a model is hosted.
 * Build with `-PnexusGemma=true` to compile src/gemma/ instead (docs/decisions.md, 5 Dec 2026).
 */
object GemmaRuntime {
    const val INCLUDED = false

    interface Session {
        fun generate(prompt: String, image: Bitmap?): String?
        fun close()
    }

    @Suppress("UNUSED_PARAMETER")
    fun open(context: Context, model: File): Session? = null
}
