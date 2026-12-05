package dev.pankajkhannade.nexus

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/**
 * The optional Gemma model download (layer 2 of "Explain this screen"). Wi-Fi only (unmetered), resumable
 * (HTTP Range onto a .part file), SHA-256 checked before use, deletable from Family settings.
 * The URL, checksum and size come from the build (`-PnexusGemmaUrl= -PnexusGemmaSha256= -PnexusGemmaBytes=`);
 * with no URL the route is hidden. Nothing is uploaded: this is a plain file GET.
 */
object ModelDownload {
    const val WORK = "nexus-gemma-model"
    const val PROGRESS = "percent"
    private const val FILE = "gemma.task"

    fun dir(context: Context) = File(context.noBackupFilesDir, "models")
    fun modelFile(context: Context) = File(dir(context), FILE)
    fun partFile(context: Context) = File(dir(context), "$FILE.part")

    /** The verified model, or null. A file only gets this name after its checksum matched. */
    fun readyFile(context: Context): File? = modelFile(context).takeIf { it.isFile && it.length() > 0 }

    fun enqueue(context: Context) {
        val request = OneTimeWorkRequestBuilder<ModelDownloadWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.UNMETERED)
                    .setRequiresStorageNotLow(true)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 1, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(WORK, ExistingWorkPolicy.KEEP, request)
    }

    fun delete(context: Context) {
        runCatching { WorkManager.getInstance(context).cancelUniqueWork(WORK) }
        modelFile(context).delete()
        partFile(context).delete()
    }

    /** For Family settings: what the download is doing, and how far along it is. */
    fun state(context: Context): Pair<ModelState, Int> {
        if (readyFile(context) != null) return ModelState.READY to 100
        val info = runCatching { WorkManager.getInstance(context).getWorkInfosForUniqueWork(WORK).get().lastOrNull() }.getOrNull()
            ?: return ModelState.NOT_DOWNLOADED to 0
        val expected = BuildConfig.GEMMA_MODEL_BYTES
        val have = partFile(context).length()
        val percent = info.progress.getInt(PROGRESS, if (expected > 0) (have * 100 / expected).toInt() else 0)
        return when (info.state) {
            WorkInfo.State.RUNNING -> ModelState.DOWNLOADING to percent
            WorkInfo.State.ENQUEUED, WorkInfo.State.BLOCKED -> ModelState.WAITING_FOR_WIFI to percent
            WorkInfo.State.FAILED -> ModelState.FAILED to percent
            WorkInfo.State.SUCCEEDED -> (if (readyFile(context) != null) ModelState.READY else ModelState.FAILED) to percent
            WorkInfo.State.CANCELLED -> ModelState.NOT_DOWNLOADED to 0
        }
    }
}

enum class DownloadResult { DONE, BAD_CHECKSUM, RETRY }

fun sha256Hex(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(1 shl 16)
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            digest.update(buffer, 0, n)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/**
 * Downloads into [part], resuming from its current length, then checks SHA-256 and renames it to [target].
 * [open] returns the stream starting at the given byte offset (an HTTP Range request in the app; a byte array
 * in tests), and whether the server honoured the offset (false means it sent the whole file). A checksum mismatch deletes the part: the next try starts clean.
 */
fun downloadModel(
    part: File,
    target: File,
    sha256: String,
    expectedBytes: Long,
    open: (offset: Long) -> Pair<InputStream, Boolean>,
    onProgress: (Int) -> Unit = {},
): DownloadResult {
    part.parentFile?.mkdirs()
    val offset = if (part.exists()) part.length() else 0L
    val result = runCatching {
        val (stream, resumed) = open(offset)
        // The server ignored Range (200 instead of 206): start the file again.
        val append = resumed && offset > 0
        stream.use { input ->
            java.io.FileOutputStream(part, append).use { out ->
                val buffer = ByteArray(1 shl 16)
                var written = if (append) offset else 0L
                var lastPercent = -1
                while (true) {
                    val n = input.read(buffer)
                    if (n < 0) break
                    out.write(buffer, 0, n)
                    written += n
                    if (expectedBytes > 0) {
                        val pct = (written * 100 / expectedBytes).toInt().coerceIn(0, 100)
                        if (pct != lastPercent) { lastPercent = pct; onProgress(pct) }
                    }
                }
            }
        }
    }
    if (result.isFailure) return DownloadResult.RETRY
    if (expectedBytes > 0 && part.length() < expectedBytes) return DownloadResult.RETRY
    if (!sha256Hex(part).equals(sha256, ignoreCase = true)) {
        part.delete()
        return DownloadResult.BAD_CHECKSUM
    }
    target.delete()
    return if (part.renameTo(target)) DownloadResult.DONE else DownloadResult.RETRY
}

/** Runs only on Wi-Fi (WorkManager constraint). Retries with backoff; a bad checksum fails for good. */
class ModelDownloadWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val url = BuildConfig.GEMMA_MODEL_URL
        val sha = BuildConfig.GEMMA_MODEL_SHA256
        if (!gemmaConfigured(GemmaRuntime.INCLUDED, url, sha, BuildConfig.GEMMA_MODEL_BYTES)) return@withContext Result.failure()
        val ctx = applicationContext
        val outcome = downloadModel(
            ModelDownload.partFile(ctx), ModelDownload.modelFile(ctx), sha, BuildConfig.GEMMA_MODEL_BYTES,
            open = { offset ->
                val conn = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 20_000
                    readTimeout = 60_000
                    if (offset > 0) setRequestProperty("Range", "bytes=$offset-")
                }
                val code = conn.responseCode
                if (code !in 200..299) throw IOException("HTTP $code")
                conn.inputStream to (code == 206)
            },
            onProgress = { pct -> setProgressAsync(workDataOf(ModelDownload.PROGRESS to pct)) },
        )
        when (outcome) {
            DownloadResult.DONE -> Result.success()
            DownloadResult.BAD_CHECKSUM -> Result.failure()
            DownloadResult.RETRY -> if (runAttemptCount < 20) Result.retry() else Result.failure()
        }
    }
}
