package dev.pankajkhannade.nexus

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import android.util.Log
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale

/**
 * "Explain this screen", layer 2 (5 Dec 2026): an optional on-device model that adds one or two plain
 * sentences under layer 1's card. Off by default; Family settings shows the switch only on a phone that can
 * run it. It never changes the colour or the action, never says "safe", and never repeats a code or link.
 *
 * Routes, best first:
 *  1. Gemini Nano through ML Kit GenAI (AICore). Built into supported phones; no download by Nexus.
 *  2. Gemma 3n downloaded once on Wi-Fi (ModelDownload.kt) and run with the optional runtime (GemmaRuntime).
 *     Hidden until a model URL and checksum are configured at build time; see docs/decisions.md.
 */
enum class ModelState { NOT_DOWNLOADED, WAITING_FOR_WIFI, DOWNLOADING, READY, FAILED }

sealed interface SmartAvailability {
    /** This phone can't run either route. The switch is not shown. */
    data object Unavailable : SmartAvailability
    /** Gemini Nano. [needsDownload]: AICore fetches it once (the phone's own download, not Nexus's). */
    data class Nano(val needsDownload: Boolean) : SmartAvailability
    data class Gemma(val bytes: Long, val state: ModelState, val percent: Int = 0) : SmartAvailability
}

/** The seam the ViewModel talks to. Tests use a fake; nothing here runs on the JVM. */
interface SmartEngine {
    suspend fun availability(): SmartAvailability
    /** Starts the route's one-time download, if it has one. Safe to call again. */
    fun prepare()
    /** Removes Nexus's own download (Gemma). Gemini Nano belongs to the phone and is left alone. */
    fun delete()
    /** One or two sentences, or null (not ready, timed out, failed). Never throws. */
    suspend fun generate(prompt: String, image: Bitmap?): String?
}

/** No route on this phone. */
object NoSmartEngine : SmartEngine {
    override suspend fun availability() = SmartAvailability.Unavailable
    override fun prepare() = Unit
    override fun delete() = Unit
    override suspend fun generate(prompt: String, image: Bitmap?): String? = null
}

/** How long the card waits for the model. Layer 1 is already on screen and speaking. */
const val SMART_TIMEOUT_MS = 8_000L

/** Gemma 3n needs about 8 GB of RAM (phones with 8 GB report a little under 7.5 GiB) and Android 12+. */
fun deviceQualifiesForGemma(totalRamBytes: Long, sdk: Int): Boolean =
    totalRamBytes >= 7L * 1024 * 1024 * 1024 && sdk >= 31

/** The Gemma route exists in this build: the runtime is compiled in and a model URL, checksum and size are set. */
fun gemmaConfigured(runtime: Boolean, url: String, sha256: String, bytes: Long): Boolean =
    runtime && url.startsWith("https://") && Regex("^[0-9a-f]{64}$").matches(sha256) && bytes > 0

/** The real engine: Gemini Nano first, then Gemma. All failures become "not available" or null. */
class DeviceSmartEngine(context: Context) : SmartEngine {
    private val app = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var nano: GenerativeModel? = null
    private var gemma: GemmaRuntime.Session? = null

    private fun nanoClient(): GenerativeModel? = nano ?: runCatching { Generation.getClient() }.getOrNull()?.also { nano = it }

    private suspend fun nanoStatus(): Int = runCatching {
        withTimeoutOrNull(3_000) { nanoClient()?.checkStatus() } ?: FeatureStatus.UNAVAILABLE
    }.getOrDefault(FeatureStatus.UNAVAILABLE)

    private fun gemmaRoute(): Boolean {
        if (!gemmaConfigured(GemmaRuntime.INCLUDED, BuildConfig.GEMMA_MODEL_URL, BuildConfig.GEMMA_MODEL_SHA256, BuildConfig.GEMMA_MODEL_BYTES)) return false
        val ram = runCatching {
            ActivityManager.MemoryInfo().also { app.getSystemService(ActivityManager::class.java).getMemoryInfo(it) }.totalMem
        }.getOrDefault(0L)
        return deviceQualifiesForGemma(ram, Build.VERSION.SDK_INT)
    }

    override suspend fun availability(): SmartAvailability {
        when (nanoStatus()) {
            FeatureStatus.AVAILABLE -> return SmartAvailability.Nano(needsDownload = false)
            FeatureStatus.DOWNLOADABLE, FeatureStatus.DOWNLOADING -> return SmartAvailability.Nano(needsDownload = true)
        }
        if (!gemmaRoute()) return SmartAvailability.Unavailable
        val (state, percent) = withContext(Dispatchers.IO) { ModelDownload.state(app) }
        return SmartAvailability.Gemma(BuildConfig.GEMMA_MODEL_BYTES, state, percent)
    }

    override fun prepare() {
        scope.launch {
            when (nanoStatus()) {
                FeatureStatus.DOWNLOADABLE -> runCatching { nanoClient()?.download()?.collect { } }
                    .onFailure { Log.w("NexusSmart", "nano download failed: ${it.javaClass.simpleName}") }
                FeatureStatus.AVAILABLE, FeatureStatus.DOWNLOADING -> Unit
                else -> if (gemmaRoute()) ModelDownload.enqueue(app)
            }
        }
    }

    override fun delete() {
        gemma?.close()
        gemma = null
        ModelDownload.delete(app)
    }

    override suspend fun generate(prompt: String, image: Bitmap?): String? = runCatching {
        withTimeoutOrNull(SMART_TIMEOUT_MS) {
            if (nanoStatus() == FeatureStatus.AVAILABLE) {
                val client = nanoClient() ?: return@withTimeoutOrNull null
                val request = if (image != null) {
                    generateContentRequest(ImagePart(image), TextPart(prompt)) { temperature = 0.2f; topK = 10; maxOutputTokens = 160 }
                } else {
                    generateContentRequest(TextPart(prompt)) { temperature = 0.2f; topK = 10; maxOutputTokens = 160 }
                }
                client.generateContent(request).candidates.firstOrNull()?.text
            } else if (gemmaRoute()) {
                withContext(Dispatchers.Default) {
                    val file = ModelDownload.readyFile(app) ?: return@withContext null
                    val session = gemma ?: GemmaRuntime.open(app, file)?.also { gemma = it } ?: return@withContext null
                    session.generate(prompt, image)
                }
            } else {
                null
            }
        }
    }.onFailure { Log.w("NexusSmart", "generate failed: ${it.javaClass.simpleName}") }.getOrNull()
}

// ---- The prompt and the guard on what comes back (pure, unit-tested) ----

private fun englishName(code: String): String = Locale(code).getDisplayLanguage(Locale.ENGLISH).ifBlank { "English" }

/** What layer 1 already decided, in words the model can't argue with. */
private fun decided(e: Explanation): String = when (e.kind) {
    ExplainKind.SCAM -> "This is likely a scam (" + e.verdict.shown.joinToString(", ") { it.name.lowercase().replace('_', ' ') } + "). The person must not tap links or share any code."
    ExplainKind.CAREFUL -> "This needs care (" + e.verdict.shown.joinToString(", ") { it.name.lowercase().replace('_', ' ') } + ")."
    ExplainKind.OTP -> "This is a one-time code (OTP). It must never be shared with anyone."
    ExplainKind.DEBIT -> "Money (${e.amount}) went out of their bank account."
    ExplainKind.CREDIT -> "Money (${e.amount}) came into their bank account. Anyone asking for it back is a trick."
    ExplainKind.APPOINTMENT -> "It mentions a date or time to remember."
    ExplainKind.INFO -> "No warning signs were found, which does not mean it is safe."
    ExplainKind.NO_TEXT -> "No words could be read in the picture."
}

/** Strict instructions; the message text is fenced and capped. */
fun smartPrompt(text: String, e: Explanation, language: String, child: String): String {
    val lang = englishName(language)
    return """
        You help a 65-year-old parent in India understand something on their phone.
        Reply in $lang only, in one or two short, simple sentences (under 40 words).
        Say what it is about and what it wants them to do.
        Never say it is safe, genuine or real. Never repeat any number, code or link from it.
        If it is about money, a bank, a payment, a code or a link, end with: "Ask $child."
        Nexus's own check already decided this, and you must not contradict it: ${decided(e)}
        The text on the screen:
        <<<
        ${text.take(1500)}
        >>>
    """.trimIndent()
}

private val REASSURING = Regex(
    "(?iu)\\b(?:safe|safely|genuine|legit(?:imate)?|authentic|trustworthy|trusted|nothing\\s+to\\s+worry|no\\s+need\\s+to\\s+worry|don'?t\\s+worry|not\\s+(?:a\\s+)?(?:scam|fraud|fake))\\b" +
        "|सुरक्षित|खरा\\s+आहे|खरं\\s+आहे|खरी\\s+आहे|अस्सल|काळजी\\s+करू\\s+नका|फसवणूक\\s+नाही|असली\\s+है|सही\\s+है|भरोसेमंद|चिंता\\s+न|धोखा\\s+नहीं|फ़र्ज़ी\\s+नहीं|फर्जी\\s+नहीं",
)
private val LINKISH = Regex("(?i)https?://|www\\.|\\b[a-z0-9-]+\\.(?:com|in|net|org|ly|xyz|top|me|io|app)\\b")
private val LONG_NUMBER = Regex("[0-9०-९]{4,}")
private val MONEY_TALK = Regex(
    "(?iu)\\b(?:otp|pin|bank|pay|payment|upi|link|money|loan|card|fraud|scam|refund|rupees?)\\b|₹|पैसे|पैसा|बँक|बैंक|लिंक|फसवणूक|धोखा|ठगी|पेमेंट|कोड|ओटीपी",
)

/**
 * Cleans the model's words, or throws them away. Rejected: wrong script for the language, anything reassuring
 * ("safe", "genuine", "not a scam"), any link, any 4+ digit number (a code read out loud). Kept to two
 * sentences. If the words touch money and layer 1 had not already sent the parent to [child], [askLine] is added.
 */
fun vetSmart(raw: String?, language: String, e: Explanation, child: String, askLine: String): String? {
    if (raw.isNullOrBlank()) return null
    var text = raw.replace(Regex("[*#_`>\"“”]"), " ").replace(Regex("(?i)^\\s*(answer|reply|उत्तर)\\s*:"), " ")
        .replace(Regex("\\s+"), " ").trim()
    if (text.isEmpty()) return null
    val sentences = Regex("(?<=[.!?।])\\s+").split(text).filter { it.isNotBlank() }
    text = sentences.take(2).joinToString(" ")
    if (text.length > 240) {
        val first = sentences.first()
        text = if (first.length <= 240) first else return null
    }
    val letters = text.filter { it.isLetter() }
    if (letters.length < 6) return null
    val devanagari = letters.count { it in '\u0900'..'\u097F' }.toDouble() / letters.length
    val ok = if (parentLanguage(language).script == Script.DEVANAGARI) devanagari >= 0.6 else devanagari <= 0.1
    if (!ok) return null
    if (REASSURING.containsMatchIn(text) || LINKISH.containsMatchIn(text) || LONG_NUMBER.containsMatchIn(text)) return null
    val needsAsk = !e.aboutMoneyOrScam && MONEY_TALK.containsMatchIn(text) && child.isNotBlank() && !text.contains(child, ignoreCase = true)
    return if (needsAsk) "$text $askLine" else text
}
