package dev.pankajkhannade.nexus

import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * "Explain this screen", layer 1 (5 Dec 2026): deterministic rules over the text read from a screenshot or a
 * shared message. Pure Kotlin, no Android. The scam rules are [checkMessage]'s; this adds what the parent
 * actually asks: "is this a code?", "did money go?", "when is the appointment?", and "what does it say?".
 *
 * Layer 1 always decides the verdict colour and the one action. The optional on-device model (layer 2,
 * SmartExplain.kt) may only add words under it.
 */
enum class ExplainKind(val key: String) {
    SCAM("scam"),
    CAREFUL("careful"),
    OTP("otp"),
    DEBIT("debit"),
    CREDIT("credit"),
    APPOINTMENT("appointment"),
    INFO("info"),
    NO_TEXT("no_text");

    companion object {
        fun from(key: String): ExplainKind? = entries.firstOrNull { it.key == key }
    }
}

/** The card colour. Red = likely scam, amber = ask your child first, neutral = information. Never green. */
enum class Tone { RED, AMBER, NEUTRAL }

/** The single big action on the card. */
enum class ExplainAction { CALL_CHILD, REMINDER, DONE }

/** What a date in a message is about, so the reminder can say it without keeping the message. */
enum class ReminderKind(val key: String) {
    DOCTOR("doctor"), BILL("bill"), EVENT("event");

    companion object {
        fun from(key: String): ReminderKind? = entries.firstOrNull { it.key == key }
    }
}

/** A date (and maybe a time) found in the text. [hasTime] false means only the day is known. */
data class Appointment(val at: LocalDateTime, val hasTime: Boolean, val kind: ReminderKind)

data class Explanation(
    val kind: ExplainKind,
    val verdict: Verdict,
    /** "₹2,500" for codes that approve a payment, debits and credits. */
    val amount: String? = null,
    val appointment: Appointment? = null,
    /** When the reminder would ring; null when there is nothing (or nothing future) to remind about. */
    val remindAt: LocalDateTime? = null,
    /** The first readable lines, for the "It says: …" fallback. Shown and spoken, never stored or logged. */
    val gist: String = "",
) {
    val tone: Tone
        get() = when (kind) {
            ExplainKind.SCAM -> Tone.RED
            ExplainKind.CAREFUL, ExplainKind.OTP, ExplainKind.DEBIT -> Tone.AMBER
            ExplainKind.CREDIT, ExplainKind.APPOINTMENT, ExplainKind.INFO, ExplainKind.NO_TEXT -> Tone.NEUTRAL
        }

    val action: ExplainAction
        get() = when (kind) {
            ExplainKind.SCAM, ExplainKind.CAREFUL, ExplainKind.OTP, ExplainKind.DEBIT, ExplainKind.NO_TEXT -> ExplainAction.CALL_CHILD
            ExplainKind.APPOINTMENT -> if (remindAt != null) ExplainAction.REMINDER else ExplainAction.DONE
            ExplainKind.CREDIT, ExplainKind.INFO -> ExplainAction.DONE
        }

    /** Layer 1 found something about money, codes or scams. The model may add words, never change the call. */
    val aboutMoneyOrScam: Boolean
        get() = kind in setOf(ExplainKind.SCAM, ExplainKind.CAREFUL, ExplainKind.OTP, ExplainKind.DEBIT, ExplainKind.CREDIT)
}

private const val I = "(?iu)"
private fun rx(vararg alternatives: String) = Regex(I + "(?:" + alternatives.joinToString("|") + ")")

/** ०-९ → 0-9, so Marathi and Hindi numbers go through the same rules. */
fun asciiDigits(text: String): String = buildString(text.length) {
    text.forEach { c -> append(if (c in '०'..'९') '0' + (c - '०') else c) }
}

// ---- One-time codes ----

private val OTP_WORD = rx(
    """(?<![\p{L}])(?:otp|o\.t\.p)(?![\p{L}])""", """one[\s-]?time[\s-]?(?:password|code|pin)""",
    """verification\s+code""", """security\s+code""", """login\s+code""", """auth(?:entication)?\s+code""", """\bcode\s+is\b""", """is\s+your\s+(?:\S+\s+){0,3}code""",
    """ओटीपी""", """सत्यापन\s+कोड""", """पडताळणी\s+कोड""", """वन\s+टाइम\s+पासवर्ड""",
)

/** 4 to 8 digits standing alone, not money ("Rs 5000") and not part of a longer number. */
private val CODE_NUMBER = Regex("""(?<![\d₹.,/:-])(?<!rs\.?\s?)(?<!inr\s?)\d{4,8}(?![\d,/:]|\.\d)""", RegexOption.IGNORE_CASE)

private fun isOtp(text: String): Boolean = OTP_WORD.containsMatchIn(text) && CODE_NUMBER.containsMatchIn(text)

// ---- Money ----

private val AMOUNT = Regex("""(?iu)(?:₹|\brs\.?|\binr\b|रु\.?|रुपये|रुपए)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)""")
private val DEBIT = rx(
    """debited""", """\bdebit(?:ed)?\b""", """withdrawn""", """withdrawal""", """\bspent\b""", """\bpaid\b""", """\bsent\b""", """deducted""", """purchase""",
    """डेबिट""", """कापले""", """कापण्यात""", """वजा""", """काटे\s+गए""", """कटे""", """भेजे\s+गए""", """पाठवले""", """खर्च""",
)
private val CREDIT = rx(
    """credited""", """\bcredit\b(?!\s*card)""", """received""", """deposited""", """refund(?:ed)?\s+of""",
    """क्रेडिट\s+(?:झाले|हुए|केले)""", """जमा""", """मिळाले""", """प्राप्त""",
)

/** A bank or wallet is involved: "I sent you ₹500 by mistake" from a stranger is not a bank debit. */
private val ACCOUNT = rx(
    """\ba/?c\b""", """\bacct\b""", """account""", """\bcard\b""", """\bupi\b""", """\bvpa\b""", """\bbank\b""", """wallet""", """\btxn\b""", """transaction""", """\batm\b""", """\bneft\b""", """\bimps\b""", """\brtgs\b""", """avl\.?\s*bal""",
    """खात""", """बँक""", """बैंक""", """यूपीआय""", """यूपीआई""",
)

/** "₹2,50,000" / "₹99.50": Indian digit grouping, paise only when not zero. */
fun indianAmount(raw: String): String? {
    val clean = raw.replace(",", "")
    val value = clean.toBigDecimalOrNull() ?: return null
    if (value.signum() <= 0) return null
    val rupees = value.toBigInteger().toString()
    val paise = value.remainder(java.math.BigDecimal.ONE).movePointRight(2).toInt()
    val grouped = if (rupees.length <= 3) rupees else {
        val head = rupees.dropLast(3)
        head.reversed().chunked(2).joinToString(",").reversed() + "," + rupees.takeLast(3)
    }
    return "₹" + grouped + if (paise != 0) ".%02d".format(paise) else ""
}

private fun firstAmount(text: String): String? = AMOUNT.find(text)?.groupValues?.get(1)?.let(::indianAmount)

private enum class Direction { DEBIT, CREDIT }

/** The money direction that comes first in the text ("debited from … credited to …" is a debit). */
private fun direction(text: String): Direction? {
    val d = DEBIT.find(text)?.range?.first
    val c = CREDIT.find(text)?.range?.first
    return when {
        d == null && c == null -> null
        c == null -> Direction.DEBIT
        d == null -> Direction.CREDIT
        d <= c -> Direction.DEBIT
        else -> Direction.CREDIT
    }
}

// ---- Dates and times ----

private val DOCTOR_WORDS = rx(
    """doctor""", """\bdr\.?\s""", """clinic""", """hospital""", """check-?\s?up""", """consultation""", """\blab\b""", """\btest\b""", """\bscan\b""", """x-?ray""",
    """sample""", """vaccin""", """dental""", """physio""",
    """डॉक्टर""", """डॉ\.""", """दवाखान""", """हॉस्पिटल""", """रुग्णालय""", """तपासणी""", """चाचणी""", """अस्पताल""", """जाँच""", """जांच""", """(?<!$L)टीका(?!$L)""", """(?<!$L)लस(?!$L)""", """क्लिनिक""",
)
private val BILL_WORDS = rx(
    """\bbill\b""", """\bdue\b""", """\bemi\b""", """premium""", """renewal""", """recharge""",
    """(?<!$L)बिल""", """हप्ता""", """किस्त""", """देय""", """प्रीमियम""",
)
private val EVENT_WORDS = rx(
    """appointment""", """\bappt\b""", """meeting""", """function""", """wedding""", """ceremony""", """party""", """puja""", """pooja""", """\bvisit""",
    """programme""", """\bevent\b""", """booking""", """booked""", """\bslot\b""", """reporting""", """interview""", """reminder""",
    """अपॉइंटमेंट""", """अपॉईंटमेंट""", """बैठक""", """मीटिंग""", """कार्यक्रम""", """लग्न""", """पूजा""", """(?<!$L)भेट""", """समारंभ""", """शादी""", """समारोह""", """बुकिंग""",
)

private val MONTHS: Map<String, Int> = buildMap {
    listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec").forEachIndexed { i, m -> put(m, i + 1) }
    put("sept", 9)
    listOf("जानेवारी", "फेब्रुवारी", "मार्च", "एप्रिल", "मे", "जून", "जुलै", "ऑगस्ट", "सप्टेंबर", "ऑक्टोबर", "नोव्हेंबर", "डिसेंबर").forEachIndexed { i, m -> put(m, i + 1) }
    listOf("जनवरी", "फ़रवरी", "मार्च", "अप्रैल", "मई", "जून", "जुलाई", "अगस्त", "सितंबर", "अक्टूबर", "नवंबर", "दिसंबर").forEachIndexed { i, m -> put(m, i + 1) }
    put("फरवरी", 2); put("सितम्बर", 9); put("नवम्बर", 11); put("दिसम्बर", 12); put("अक्तूबर", 10)
}
private val MONTH_ALT = MONTHS.keys.sortedByDescending { it.length }.joinToString("|") { Regex.escape(it) }
private const val L = """[\p{L}\p{M}]"""

private val DATE_NUMERIC = Regex("""(?<![\d.])(\d{1,2})[-/.](\d{1,2})[-/.](\d{4}|\d{2})(?![\d])""")
private val DATE_DAY_MONTH = Regex("""(?iu)(?<!\d)(\d{1,2})(?:st|nd|rd|th)?\s*(?:of\s+)?($MONTH_ALT)$L*\.?,?\s*(\d{4})?""")
private val DATE_MONTH_DAY = Regex("""(?iu)(?<!$L)($MONTH_ALT)$L*\.?\s+(\d{1,2})(?:st|nd|rd|th)?(?!\d)(?:,?\s*(\d{4}))?""")
private val DAY_AFTER = rx("""day\s+after\s+tomorrow""", """परवा""", """परसों""")
private val TOMORROW = rx("""tomorrow""", """\btmrw\b""", """उद्या""", """(?<!$L)कल(?!$L)""", """\bkal\b""", """\budya\b""")
private val TODAY = rx("""\btoday\b""", """\btonight\b""", """(?<!$L)आज(?!$L)""", """\baaj\b""")

private val MORNING = """सकाळी|सुबह|morning"""
private val AFTERNOON = """दुपारी|दोपहर|afternoon"""
private val EVENING = """संध्याकाळी|सायंकाळी|शाम|संध्या|evening"""
private val NIGHT = """रात्री|रात|night"""

private val TIME_AMPM = Regex("""(?iu)(?<![\d.:₹])(\d{1,2})(?:[:.](\d{2}))?\s*(a\.?\s?m\.?|p\.?\s?m\.?)(?!$L)""")
private val TIME_PERIOD = Regex("""(?iu)($MORNING|$AFTERNOON|$EVENING|$NIGHT)\s*(?:के\s+|at\s+)?(\d{1,2})(?:[:.](\d{2}))?""")
private val TIME_WORD = Regex("""(?iu)(?<![\d.:₹])(\d{1,2})(?:[:.](\d{2}))?\s*(?:वाजता|वाजून|वा\.|बजे|o'?\s?clock|hrs|hours)""")
private val TIME_COLON = Regex("""(?<![\d.:₹/-])(\d{1,2}):(\d{2})(?![\d:])""")

/** A phone's status bar in a screenshot: "9:41", "12:30 4G 85%". Its clock is not an appointment. */
private val STATUS_LINE = Regex("""(?iu)^\s*\d{1,2}:\d{2}(?:\s*(?:am|pm))?(?:[\s\p{So}|·•]*(?:\d{1,3}%|4g|5g|lte|vo\s?lte|wi-?fi|\d{1,2}:\d{2}))*\s*$""")

private fun periodOf(word: String): Int = when {
    Regex("(?iu)$MORNING").matches(word) -> 0
    Regex("(?iu)$AFTERNOON").matches(word) -> 1
    Regex("(?iu)$EVENING").matches(word) -> 2
    else -> 3
}

private fun hourFor(period: Int, h: Int): Int = when (period) {
    0 -> if (h == 12) 0 else h
    1 -> if (h in 1..6) h + 12 else h
    2 -> if (h < 12) h + 12 else h
    else -> when (h) { in 6..11 -> h + 12; 12 -> 0; else -> h }
}

/** Without am/pm, 1 to 7 o'clock is afternoon or evening: nobody books a 3 AM appointment. */
private fun guessHour(h: Int): Int = if (h in 1..7) h + 12 else h

private fun findTime(text: String): LocalTime? {
    fun valid(h: Int, m: Int) = h in 0..23 && m in 0..59
    TIME_AMPM.find(text)?.let { mt ->
        val h = mt.groupValues[1].toInt(); val m = mt.groupValues[2].ifEmpty { "0" }.toInt()
        if (h in 1..12 && m in 0..59) {
            val pm = mt.groupValues[3].lowercase().startsWith("p")
            val hour = when { pm && h != 12 -> h + 12; !pm && h == 12 -> 0; else -> h }
            return LocalTime.of(hour, m)
        }
    }
    TIME_PERIOD.find(text)?.let { mt ->
        val h = mt.groupValues[2].toInt(); val m = mt.groupValues[3].ifEmpty { "0" }.toInt()
        if (h in 1..12 && m in 0..59) return LocalTime.of(hourFor(periodOf(mt.groupValues[1]), h), m)
    }
    TIME_WORD.find(text)?.let { mt ->
        val h = mt.groupValues[1].toInt(); val m = mt.groupValues[2].ifEmpty { "0" }.toInt()
        if (valid(h, m)) return LocalTime.of(if (h <= 12) guessHour(h) else h, m)
    }
    TIME_COLON.find(text)?.let { mt ->
        val h = mt.groupValues[1].toInt(); val m = mt.groupValues[2].toInt()
        if (valid(h, m)) return LocalTime.of(guessHour(h), m)
    }
    return null
}

private fun dateOrNull(y: Int, m: Int, d: Int): LocalDate? = runCatching { LocalDate.of(y, m, d) }.getOrNull()

/** A day without a year is this year, or next year if it has already passed. */
private fun withYear(month: Int, day: Int, year: String, today: LocalDate): LocalDate? {
    if (year.isNotEmpty()) return dateOrNull(year.toInt().let { if (it < 100) 2000 + it else it }, month, day)
    val thisYear = dateOrNull(today.year, month, day) ?: return null
    return if (thisYear.isBefore(today)) thisYear.plusYears(1) else thisYear
}

private fun findDate(text: String, today: LocalDate): LocalDate? {
    DATE_NUMERIC.find(text)?.let { mt ->
        val (d, m, y) = mt.destructured
        withYear(m.toInt(), d.toInt(), y, today)?.let { return it }
    }
    DATE_DAY_MONTH.find(text)?.let { mt ->
        val month = MONTHS[mt.groupValues[2].lowercase()] ?: return@let
        withYear(month, mt.groupValues[1].toInt(), mt.groupValues[3], today)?.let { return it }
    }
    DATE_MONTH_DAY.find(text)?.let { mt ->
        val month = MONTHS[mt.groupValues[1].lowercase()] ?: return@let
        withYear(month, mt.groupValues[2].toInt(), mt.groupValues[3], today)?.let { return it }
    }
    if (DAY_AFTER.containsMatchIn(text)) return today.plusDays(2)
    if (TOMORROW.containsMatchIn(text)) return today.plusDays(1)
    if (TODAY.containsMatchIn(text)) return today
    return null
}

/**
 * A future date or time with something to attend: a time and (a date or an event word), or a date and an
 * event word. A date alone ("on 03-12-26" in a bank message) or a clock alone is not an appointment.
 */
fun findAppointment(raw: String, now: LocalDateTime): Appointment? {
    val text = asciiDigits(raw).lines().filterNot { STATUS_LINE.matches(it) }.joinToString("\n")
    val kind = when {
        DOCTOR_WORDS.containsMatchIn(text) -> ReminderKind.DOCTOR
        BILL_WORDS.containsMatchIn(text) -> ReminderKind.BILL
        EVENT_WORDS.containsMatchIn(text) -> ReminderKind.EVENT
        else -> null
    }
    val today = now.toLocalDate()
    val date = findDate(text, today)
    val time = findTime(text)
    val at = when {
        time != null && date != null -> LocalDateTime.of(date, time)
        time != null && kind != null -> LocalDateTime.of(today, time).let { if (it.isAfter(now)) it else it.plusDays(1) }
        date != null && kind != null -> date.atStartOfDay()
        else -> return null
    }
    val hasTime = time != null
    val stillAhead = if (hasTime) at.isAfter(now) else !at.toLocalDate().isBefore(today)
    if (!stillAhead) return null
    return Appointment(at, hasTime, kind ?: ReminderKind.EVENT)
}

/** Morning of the day when only the day is known. */
const val DAY_REMINDER_HOUR = 8

/**
 * When to ring: an hour before; 10 minutes before if that hour has already started; 8 AM on the day when
 * there is no time. Null when even that has passed (the card then just says when).
 */
fun reminderAt(appointment: Appointment, now: LocalDateTime): LocalDateTime? {
    val soon = now.plusMinutes(1)
    if (!appointment.hasTime) {
        val morning = appointment.at.toLocalDate().atTime(DAY_REMINDER_HOUR, 0)
        return morning.takeIf { it.isAfter(soon) }
    }
    val hourBefore = appointment.at.minusHours(1)
    if (hourBefore.isAfter(soon)) return hourBefore
    val tenBefore = appointment.at.minusMinutes(10)
    return tenBefore.takeIf { it.isAfter(soon) }
}

// ---- The fallback summary ----

private val JUNK_LINE = Regex("""(?iu)^[\s\d:.,%|·•<>@#*+()\-\p{So}\p{Sk}]*$|^(?:online|typing…?|last\s+seen.*|today|yesterday|आज|काल|कल)$""")

/** The first readable lines, up to about 110 characters, for "It says: …". */
fun gistOf(text: String, max: Int = 110): String {
    val lines = text.lines().map { it.trim() }.filter { it.length >= 3 && !JUNK_LINE.matches(it) && !STATUS_LINE.matches(it) }
    val wordy = lines.filter { it.split(Regex("\\s+")).size >= 3 }.ifEmpty { lines }
    val joined = StringBuilder()
    for (line in wordy) {
        if (joined.isNotEmpty()) joined.append(' ')
        joined.append(line)
        if (joined.length >= max) break
    }
    val s = joined.toString()
    if (s.length <= max) return s.trimEnd('.', '।', ' ', ',', ':', ';')
    val cut = s.take(max).substringBeforeLast(' ').ifBlank { s.take(max) }
    return cut.trimEnd(',', '.', ' ', ':', ';') + "…"
}

// ---- The decision ----

/**
 * Layer 1. Order matters and is the product's safety rule: scam signals first, then one-time codes (always
 * "never share", even from a real bank), then a careful verdict, then money, then dates, then "it says".
 */
fun explain(raw: String, now: LocalDateTime = LocalDateTime.now()): Explanation {
    val text = raw.replace('\u00A0', ' ').trim()
    if (text.isEmpty()) return Explanation(ExplainKind.NO_TEXT, Verdict(Level.NONE, emptyList()))
    val verdict = checkMessage(text)
    val ascii = asciiDigits(text)
    val gist = gistOf(text)
    val amount = firstAmount(ascii)
    if (verdict.level == Level.DANGER) return Explanation(ExplainKind.SCAM, verdict, amount = amount, gist = gist)
    if (isOtp(ascii)) return Explanation(ExplainKind.OTP, verdict, amount = amount, gist = gist)
    if (verdict.level == Level.CAREFUL) return Explanation(ExplainKind.CAREFUL, verdict, amount = amount, gist = gist)
    if (amount != null && ACCOUNT.containsMatchIn(ascii)) {
        when (direction(ascii)) {
            Direction.DEBIT -> return Explanation(ExplainKind.DEBIT, verdict, amount = amount, gist = gist)
            Direction.CREDIT -> return Explanation(ExplainKind.CREDIT, verdict, amount = amount, gist = gist)
            null -> Unit
        }
    }
    findAppointment(text, now)?.let { appt ->
        return Explanation(ExplainKind.APPOINTMENT, verdict, appointment = appt, remindAt = reminderAt(appt, now), gist = gist)
    }
    return Explanation(ExplainKind.INFO, verdict, gist = gist)
}
