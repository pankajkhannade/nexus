package dev.pankajkhannade.nexus

import android.content.Context
import androidx.annotation.StringRes
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/** The words on the "Explain this screen" card, in the parent's language. The rules are in Explain.kt. */

fun explainIcon(kind: ExplainKind): String = when (kind) {
    ExplainKind.SCAM -> "⛔"
    ExplainKind.CAREFUL -> "⚠️"
    ExplainKind.OTP -> "🔑"
    ExplainKind.DEBIT -> "💸"
    ExplainKind.CREDIT -> "💰"
    ExplainKind.APPOINTMENT -> "📅"
    ExplainKind.INFO -> "ℹ️"
    ExplainKind.NO_TEXT -> "🖼"
}

@StringRes
fun explainTitle(kind: ExplainKind): Int = when (kind) {
    ExplainKind.SCAM -> R.string.verdict_danger
    ExplainKind.CAREFUL -> R.string.verdict_careful
    ExplainKind.OTP -> R.string.explain_title_otp
    ExplainKind.DEBIT -> R.string.explain_title_debit
    ExplainKind.CREDIT -> R.string.explain_title_credit
    ExplainKind.APPOINTMENT -> R.string.explain_title_appointment
    ExplainKind.INFO -> R.string.explain_title_info
    ExplainKind.NO_TEXT -> R.string.explain_title_no_text
}

@StringRes
fun reminderTitle(kind: ReminderKind): Int = when (kind) {
    ReminderKind.DOCTOR -> R.string.reminder_title_doctor
    ReminderKind.BILL -> R.string.reminder_title_bill
    ReminderKind.EVENT -> R.string.reminder_title_event
}

/** "10:30" or "10" (12-hour clock, no minutes when on the hour). */
private fun clock(at: LocalDateTime): String {
    val h = (at.hour % 12).let { if (it == 0) 12 else it }
    return if (at.minute == 0) "$h" else "%d:%02d".format(Locale.ROOT, h, at.minute)
}

@StringRes
private fun dayPart(hour: Int): Int = when (hour) {
    in 4..11 -> R.string.time_morning
    in 12..15 -> R.string.time_afternoon
    in 16..19 -> R.string.time_evening
    else -> R.string.time_night
}

/**
 * "tomorrow, 7 December, 10:30 in the morning" / "उद्या, 7 डिसेंबर, सकाळी 10:30 वाजता". With [short], today and
 * tomorrow drop the date ("tomorrow, 9:30 in the morning"). Times use parts of the day, not AM/PM.
 */
fun whenPhrase(ctx: Context, at: LocalDateTime, hasTime: Boolean, now: LocalDateTime, short: Boolean): String {
    val lang = ctx.resources.configuration.locales[0]?.language ?: "en"
    val date = at.toLocalDate()
    val days = java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), date)
    val dayMonth = date.format(DateTimeFormatter.ofPattern("d MMMM", Locale(lang)))
    val parts = mutableListOf<String>()
    when (days) {
        0L -> parts += ctx.getString(R.string.when_today)
        1L -> parts += ctx.getString(R.string.when_tomorrow)
    }
    if (!(short && days in 0L..1L)) parts += dayMonth
    if (hasTime) parts += ctx.getString(dayPart(at.hour), clock(at))
    return parts.joinToString(", ")
}

/** The tail that sends the parent to their child, or to "family" when no one is saved. */
private fun tail(ctx: Context, call: Boolean, child: String?): String = when {
    child == null -> ctx.getString(if (call) R.string.explain_tail_call_family else R.string.explain_tail_ask_family)
    call -> ctx.getString(R.string.explain_tail_call, child)
    else -> ctx.getString(R.string.explain_tail_ask, child)
}

/** The ask line layer 2 may add when its words touch money. */
fun askLine(ctx: Context, child: String?): String = tail(ctx, call = false, child = child)

/** English reason lines read better mid-sentence in lower case; Devanagari has no case. */
private fun midSentence(text: String): String = text.trimEnd('.', '।').replaceFirstChar { it.lowercaseChar() }

/**
 * The one sentence (two or three short ones) read aloud: what it is, what not to do, and who to ask.
 * [ctx] must already be in the parent's language ([inLanguage]).
 */
fun explainSentence(ctx: Context, e: Explanation, child: String?, now: LocalDateTime): String {
    val reason = e.verdict.shown.firstOrNull()?.let { midSentence(ctx.getString(reasonText(it))) }.orEmpty()
    val body = when (e.kind) {
        ExplainKind.SCAM -> ctx.getString(R.string.explain_scam, reason)
        ExplainKind.CAREFUL -> ctx.getString(R.string.explain_careful, reason)
        ExplainKind.OTP -> if (e.amount != null) ctx.getString(R.string.explain_otp_pay, e.amount) else ctx.getString(R.string.explain_otp)
        ExplainKind.DEBIT -> ctx.getString(R.string.explain_debit, e.amount)
        ExplainKind.CREDIT -> ctx.getString(R.string.explain_credit, e.amount)
        ExplainKind.APPOINTMENT -> {
            val appt = e.appointment!!
            val res = when (appt.kind) {
                ReminderKind.DOCTOR -> R.string.explain_appt_doctor
                ReminderKind.BILL -> R.string.explain_appt_bill
                ReminderKind.EVENT -> R.string.explain_appt_event
            }
            val line = ctx.getString(res, whenPhrase(ctx, appt.at, appt.hasTime, now, short = false))
            return if (e.remindAt != null) line + " " + ctx.getString(R.string.explain_remind_ask) else line
        }
        ExplainKind.INFO -> ctx.getString(R.string.explain_info, e.gist)
        ExplainKind.NO_TEXT -> ctx.getString(R.string.explain_no_text)
    }
    val call = e.kind in setOf(ExplainKind.SCAM, ExplainKind.OTP, ExplainKind.DEBIT)
    return body + " " + tail(ctx, call, child)
}
