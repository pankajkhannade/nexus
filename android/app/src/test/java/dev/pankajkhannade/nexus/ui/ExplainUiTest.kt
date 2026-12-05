package dev.pankajkhannade.nexus.ui

import android.Manifest
import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationManager
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.pankajkhannade.nexus.EXTRA_REMINDER_ID
import dev.pankajkhannade.nexus.EventType
import dev.pankajkhannade.nexus.ExplainKind
import dev.pankajkhannade.nexus.ExplainScreen
import dev.pankajkhannade.nexus.NexusViewModel
import dev.pankajkhannade.nexus.ReminderKind
import dev.pankajkhannade.nexus.Screen
import dev.pankajkhannade.nexus.SmartAvailability
import dev.pankajkhannade.nexus.SmartEngine
import dev.pankajkhannade.nexus.dailyCounts
import dev.pankajkhannade.nexus.dayOf
import dev.pankajkhannade.nexus.ringReminder
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDateTime
import java.time.ZoneOffset

/** A layer-2 model for tests: answers [reply] (or nothing), and remembers what it was asked. */
class FakeSmartEngine(var reply: String? = null) : SmartEngine {
    val prompts = mutableListOf<String>()
    var images = 0
    var prepared = 0
    var deleted = 0
    override suspend fun availability(): SmartAvailability = SmartAvailability.Nano(needsDownload = false)
    override fun prepare() { prepared += 1 }
    override fun delete() { deleted += 1 }
    override suspend fun generate(prompt: String, image: Bitmap?): String? {
        prompts += prompt
        if (image != null) images += 1
        return reply
    }
}

/**
 * Explain this screen, end to end on the JVM: Share → Nexus with a screenshot (OCR faked), the card, the
 * spoken sentence, the one action, layer 2 through a fake, and what the usage log keeps.
 */
@RunWith(RobolectricTestRunner::class)
class ExplainUiTest {
    @get:Rule val compose = createComposeRule()

    private val now = LocalDateTime.of(2026, 12, 5, 10, 0)
    private val alarms: ShadowAlarmManager get() = shadowOf(app.getSystemService(AlarmManager::class.java))

    @Before fun allow() = ShadowAlarmManager.setCanScheduleExactAlarms(true)

    @After fun clearAlarms() {
        val manager = app.getSystemService(AlarmManager::class.java)
        alarms.scheduledAlarms.toList().forEach { manager.cancel(it.operation!!) }
    }

    private fun ready(language: String = "en", ocrText: String = ""): NexusViewModel {
        val model = newModel(people = 1)
        readyFor(model, language)
        model.clock = { now }
        model.ocr = { ocrText }
        model.pictureForModel = { Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888) }
        return model
    }

    private fun shareImage(model: NexusViewModel) {
        val intent = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, Uri.parse("content://media/external/images/1"))
        model.handleShare(intent)
        idleMain()
    }

    @Test fun sharedScreenshotOfAScamShowsTheRedCardSpeaksAndOffersOneCall() {
        val model = ready(ocrText = "Dear customer your SBI account will be blocked today. Update KYC: http://sbi-kyc.top/upd")
        shareImage(model)
        assertEquals(Screen.Explain, model.screen)
        assertEquals(ExplainKind.SCAM, model.explanation!!.kind)
        assertTrue(model.spoken.last(), model.spoken.last().startsWith("This looks like a scam"))
        assertTrue(model.spoken.last().endsWith("Call Pankaj."))

        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithTag("explain_tone_red").assertExists()
        compose.onNodeWithText("Stop! This could be a scam").assertExists()
        compose.onNodeWithText("📞 Call Pankaj").assertIsDisplayed().performClick()
        assertTrue(model.screen is Screen.Calling)
    }

    @Test fun whileReadingThePictureTheCardSaysSo() {
        val model = ready()
        model.ocr = { kotlinx.coroutines.awaitCancellation() }
        shareImage(model)
        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithText("Reading the picture…").assertExists()
        model.closeExplain()
        assertEquals(Screen.Home, model.screen)
    }

    @Test fun aStuckRecogniserBecomesTheNoWordsCardAfter20Seconds() {
        val model = ready()
        model.ocr = { kotlinx.coroutines.awaitCancellation() }
        shareImage(model)
        assertTrue(model.explaining)
        shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(NexusViewModel.OCR_TIMEOUT_MS + 100))
        assertFalse(model.explaining)
        assertEquals(ExplainKind.NO_TEXT, model.explanation!!.kind)
    }

    @Test fun sharedTextAlsoGetsTheCard() {
        val model = ready()
        model.handleShare(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, "OTP for login to YONO SBI is 482913. Do not share it with anyone."))
        idleMain()
        assertEquals(ExplainKind.OTP, model.explanation!!.kind)
        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithTag("explain_tone_amber").assertExists()
        compose.onNodeWithText("A one-time code: never share it").assertExists()
    }

    @Test fun genuineOtpNeverReadsTheCodeAloud() {
        val model = ready(ocrText = "482913 is your OTP for login. Do not share it. -SBI")
        shareImage(model)
        assertFalse(model.spoken.joinToString().contains("482913"))
        assertFalse(model.explainLine.contains("482913"))
    }

    @Test fun appointmentOffersAReminderThatIsSavedAndRings() {
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val model = ready(ocrText = "Your appointment with Dr. Kulkarni is confirmed for 07-12-2026 at 10:30 AM.")
        shareImage(model)
        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithTag("explain_tone_neutral").assertExists()
        compose.onNodeWithText("⏰ Remind me 7 December, 9:30 in the morning").assertIsDisplayed().performClick()
        idleMain()

        val reminder = model.saved.reminders.single()
        assertEquals(ReminderKind.DOCTOR, reminder.kind)
        assertEquals(model.reminderSet, reminder)
        compose.onNodeWithTag("explain_reminder_set").assertExists()
        assertTrue(model.spoken.last(), model.spoken.last().startsWith("✓ I'll remind you"))
        val ring = alarms.scheduledAlarms.single { shadowOf(it.operation).savedIntent.hasExtra(EXTRA_REMINDER_ID) }
        assertEquals(reminder.atMs, ring.triggerAtTime)

        ringReminder(app, reminder.id, model.saved)
        val n = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications.single()
        assertEquals("⏰ Doctor's appointment", n.extras.getString(Notification.EXTRA_TITLE))
        // The notification says when, never the message.
        assertFalse(n.extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("Kulkarni"))
    }

    @Test fun withoutNotificationsTheReminderIsNotSavedAndTheParentIsToldWhy() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val model = ready(ocrText = "Blood test tomorrow at 8 am at Metropolis lab")
        shareImage(model)
        model.setExplainReminder()
        assertTrue(model.saved.reminders.isEmpty())
        assertTrue(model.reminderBlocked)
        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithText("Reminders need notifications", substring = true).assertExists()
    }

    @Test fun informationCardHasOnlyOkAndRepeat() {
        val model = ready(ocrText = "9:41\nSociety notice\nWater supply will be off on Sunday for tank cleaning")
        shareImage(model)
        assertEquals(ExplainKind.INFO, model.explanation!!.kind)
        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithText("No warning signs found", substring = true).assertExists()
        compose.onNodeWithText("Safe", substring = false).assertDoesNotExist()
        compose.onNodeWithTag("explain_why").assertDoesNotExist()
        compose.onNodeWithText("🔁 Say it again").performScrollTo().performClick()
        assertTrue(model.spoken.last().startsWith("It says:"))
        compose.onNodeWithTag("explain_action").performClick()
        assertEquals(Screen.Home, model.screen)
    }

    @Test fun whyOpensTheWarningSignsWithTheMessageWords() {
        val model = ready(ocrText = "Your KYC is pending. Update now at http://kyc-update.top")
        shareImage(model)
        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithTag("explain_why").performScrollTo().performClick()
        assertEquals(Screen.Safety, model.screen)
        assertEquals(model.explanation!!.verdict, model.verdict)
        assertTrue(model.checkText.contains("KYC"))
    }

    @Test fun pictureWithNoWordsAsksTheChild() {
        val model = ready(ocrText = "")
        shareImage(model)
        assertEquals(ExplainKind.NO_TEXT, model.explanation!!.kind)
        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithText("📞 Call Pankaj").assertExists()
    }

    @Test fun marathiCardIsInMarathi() {
        val model = ready(language = "mr", ocrText = "तुमच्या खात्यातून ₹७५० वजा झाले. - बँक ऑफ महाराष्ट्र")
        shareImage(model)
        assertEquals("तुमच्या खात्यातून ₹750 गेले. हे पैसे तुम्ही दिले नाहीत? पंकज ला फोन करा.".replace("पंकज", model.nameOf(model.saved.people[0])), model.explainLine)
    }

    // ---- Layer 2 ----

    @Test fun layer2IsOffByDefaultAndNeverCalled() {
        val fake = FakeSmartEngine("This is a notice from your housing society.")
        val model = ready(ocrText = "Water supply will be off on Sunday")
        model.smart = fake
        shareImage(model)
        assertTrue(fake.prompts.isEmpty())
        assertNull(model.smartLine)
    }

    @Test fun layer2AddsWordsUnderTheCardAndSaysThemAfter() {
        val fake = FakeSmartEngine("This is a notice from your housing society about Sunday's water cut.")
        val model = ready(ocrText = "Water supply will be off on Sunday for tank cleaning")
        model.smart = fake
        model.setSmartExplain(true)
        assertEquals(1, fake.prepared)
        shareImage(model)
        assertEquals("This is a notice from your housing society about Sunday's water cut.", model.smartLine)
        assertEquals(1, fake.images)
        assertTrue(fake.prompts.single().contains("Reply in English only"))
        compose.setParent { ExplainScreen(model) }
        compose.onNodeWithTag("explain_smart").assertExists()
        assertEquals(model.smartLine, model.spoken.last())
    }

    @Test fun layer2CannotTurnAScamIntoSafe() {
        val fake = FakeSmartEngine("This is a genuine message from SBI and it is safe.")
        val model = ready(ocrText = "Your SBI account will be blocked. Share OTP now to unblock.")
        model.smart = fake
        model.setSmartExplain(true)
        shareImage(model)
        assertEquals(ExplainKind.SCAM, model.explanation!!.kind)
        assertNull("reassuring words are thrown away", model.smartLine)
        assertTrue(fake.prompts.single().contains("likely a scam"))
        val logged = model.events.all().last { it.type == EventType.EXPLAIN_SMART }
        assertEquals(false, logged.ok)
    }

    @Test fun layer2TimeoutLeavesLayer1Alone() {
        val model = ready(ocrText = "Rs.500.00 debited from a/c **1234 to VPA x@ybl")
        model.smart = FakeSmartEngine(null)
        model.setSmartExplain(true)
        shareImage(model)
        assertEquals(ExplainKind.DEBIT, model.explanation!!.kind)
        assertNull(model.smartLine)
        assertFalse(model.smartBusy)
        assertTrue(model.explainLine.startsWith("₹500 has gone out"))
    }

    @Test fun layer2InTheWrongLanguageIsDropped() {
        val model = ready(language = "mr", ocrText = "उद्या पाणीपुरवठा बंद राहील")
        model.smart = FakeSmartEngine("Water will be off tomorrow.")
        model.setSmartExplain(true)
        shareImage(model)
        assertNull(model.smartLine)
    }

    // ---- What is kept ----

    @Test fun theLogKeepsOnlyTheKindNeverTheWords() {
        val model = ready(ocrText = "Your appointment with Dr. Kulkarni is on 07-12-2026 at 10:30 AM at Ruby Hall")
        shareImage(model)
        val shown = model.events.all().single { it.type == EventType.EXPLAIN_SHOWN }
        assertEquals(ExplainKind.APPOINTMENT, shown.explain)
        val all = model.events.all().joinToString("\n") { it.toJson() }
        listOf("Kulkarni", "Ruby", "10:30", "2026-12-07").forEach { assertFalse("'$it' leaked", all.contains(it)) }
        val day = dayOf(shown.t, ZoneOffset.UTC)
        val counts = dailyCounts(model.events.all(), day, ZoneOffset.UTC)
        assertEquals(1, counts["explain_shown"])
        assertEquals(1, counts["explain_appointment"])
    }

    @Test fun deletingTheModelTurnsTheSwitchOff() {
        val fake = FakeSmartEngine()
        val model = ready()
        model.smart = fake
        model.setSmartExplain(true)
        model.deleteSmartModel()
        assertEquals(1, fake.deleted)
        assertFalse(model.saved.smartExplain)
    }
}
