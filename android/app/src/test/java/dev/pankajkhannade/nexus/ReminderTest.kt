package dev.pankajkhannade.nexus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Reminders from the explain card: what is kept (kind and times only), and the list never grows forever. */
@RunWith(RobolectricTestRunner::class)
class ReminderTest {
    private val now = 1_000_000_000_000L
    private fun r(id: String, at: Long, kind: ReminderKind = ReminderKind.DOCTOR, event: Long = at + 3_600_000) = Reminder(id, kind, at, event, true)

    @Test fun savedAndReadBackWithTheSwitch() {
        val saved = Saved(reminders = listOf(r("a", now + 10_000), r("b", now + 20_000, ReminderKind.BILL)), smartExplain = true)
        val back = decode(encode(saved))
        assertEquals(saved.reminders, back.reminders)
        assertTrue(back.smartExplain)
        assertFalse(decode(encode(Saved())).smartExplain)
        assertTrue(decode(encode(Saved())).reminders.isEmpty())
    }

    @Test fun onlyKindAndTimesAreStored() {
        val json = encode(Saved(reminders = listOf(r("a", now + 10_000))))
        val stored = org.json.JSONObject(json).getJSONArray("reminders").getJSONObject(0)
        assertEquals(setOf("id", "kind", "at", "event", "hasTime"), stored.keys().asSequence().toSet())
    }

    @Test fun pastOnesDropOutAndTheSoonestComeFirst() {
        val list = listOf(r("late", now + 50_000), r("gone", now - 1), r("soon", now + 10_000))
        assertEquals(listOf("soon", "late"), upcomingReminders(list, now).map { it.id })
    }

    @Test fun sameEventTwiceKeepsOne() {
        val first = r("a", now + 10_000, event = now + 99_000)
        val again = r("b", now + 10_000, event = now + 99_000)
        assertEquals(listOf("b"), addReminder(listOf(first), again, now).map { it.id })
    }

    @Test fun atMostEight() {
        var list = emptyList<Reminder>()
        repeat(12) { list = addReminder(list, r("r$it", now + 1_000L * (it + 1)), now) }
        assertEquals(MAX_REMINDERS, list.size)
        assertEquals("r0", list.first().id)
    }
}
