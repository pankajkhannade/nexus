package dev.pankajkhannade.nexus

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

/**
 * One-off reminders from "Explain this screen" ("Remind me tomorrow at 9:30 in the morning"). They reuse the
 * medicine alarm plumbing: AlarmManager into [DoseRingReceiver], put back by [DoseBootReceiver] after a
 * reboot. Only the kind (doctor / bill / other) and the times are kept, never the message.
 */
const val EXTRA_REMINDER_ID = "nexus_reminder_id"
private const val REMINDER_CHANNEL = "reminders"
const val MAX_REMINDERS = 8

data class Reminder(val id: String, val kind: ReminderKind, val atMs: Long, val eventMs: Long, val hasTime: Boolean)

fun epochMs(at: LocalDateTime, zone: ZoneId = ZoneId.systemDefault()): Long = at.atZone(zone).toInstant().toEpochMilli()
fun localAt(ms: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zone)

/** Reminders still to ring, soonest first, at most [MAX_REMINDERS]. A rung one drops out by itself. */
fun upcomingReminders(reminders: List<Reminder>, nowMs: Long): List<Reminder> =
    reminders.filter { it.atMs > nowMs }.distinctBy { it.id }.sortedBy { it.atMs }.take(MAX_REMINDERS)

/** Adds one, unless the same event already has a reminder. */
fun addReminder(reminders: List<Reminder>, new: Reminder, nowMs: Long): List<Reminder> =
    upcomingReminders(reminders.filterNot { it.eventMs == new.eventMs && it.kind == new.kind } + new, nowMs)

private fun reminderRing(context: Context, id: String): PendingIntent {
    val intent = Intent(context, DoseRingReceiver::class.java).putExtra(EXTRA_REMINDER_ID, id)
    return PendingIntent.getBroadcast(context, "reminder:$id".hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

private fun openApp(context: Context, id: String): PendingIntent {
    val intent = Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    return PendingIntent.getActivity(context, "reminder-open:$id".hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
}

/**
 * Sets every upcoming reminder. Exact (alarm clock) when the phone allows it; otherwise a normal alarm that
 * may be a few minutes late, which is fine an hour before an appointment. Idempotent.
 */
fun rescheduleReminders(context: Context, reminders: List<Reminder>, nowMs: Long = System.currentTimeMillis()): Boolean {
    val app = context.applicationContext
    return runCatching {
        val alarms = app.getSystemService(AlarmManager::class.java) ?: return false
        upcomingReminders(reminders, nowMs).forEach { r ->
            val ring = reminderRing(app, r.id)
            alarms.cancel(ring)
            if (canRingDoses(app)) {
                alarms.setAlarmClock(AlarmManager.AlarmClockInfo(r.atMs, openApp(app, r.id)), ring)
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, r.atMs, ring)
            }
        }
        true
    }.getOrDefault(false)
}

/** The reminder's time has come: a heads-up notification in the parent's language. */
fun ringReminder(context: Context, id: String, saved: Saved) {
    val r = saved.reminders.firstOrNull { it.id == id } ?: return
    val app = context.applicationContext
    if (!canNotifyDoses(app)) return
    val text = app.inLanguage(saved.language)
    val manager = app.getSystemService(NotificationManager::class.java) ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        manager.createNotificationChannel(NotificationChannel(REMINDER_CHANNEL, text.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH))
    }
    val now = LocalDateTime.now()
    val notification = NotificationCompat.Builder(app, REMINDER_CHANNEL)
        .setSmallIcon(R.drawable.ic_launcher)
        .setContentTitle(text.getString(reminderTitle(r.kind)))
        .setContentText(whenPhrase(text, localAt(r.eventMs), r.hasTime, now, short = false))
        .setCategory(NotificationCompat.CATEGORY_REMINDER)
        .setPriority(NotificationCompat.PRIORITY_HIGH)
        .setContentIntent(openApp(app, r.id))
        .setAutoCancel(true)
        .build()
    runCatching { manager.notify("reminder:$id".hashCode(), notification) }
}
