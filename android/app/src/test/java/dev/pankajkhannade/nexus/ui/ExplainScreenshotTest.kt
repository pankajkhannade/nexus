package dev.pankajkhannade.nexus.ui

import android.Manifest
import android.app.AlarmManager
import android.graphics.Bitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import dev.pankajkhannade.nexus.ExplainScreen
import dev.pankajkhannade.nexus.NexusViewModel
import dev.pankajkhannade.nexus.SettingsScreen
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowAlarmManager
import java.time.LocalDateTime

/**
 * "Explain this screen" goldens on a small phone (360x640dp): the three verdict colours in Marathi, Hindi
 * and English, a reminder set, the layer-2 line, and the Settings switch.
 * Record: ./gradlew :app:recordRoborazziDebug   Verify: ./gradlew :app:verifyRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class ExplainScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @After fun clearAlarms() {
        val manager = app.getSystemService(AlarmManager::class.java)
        shadowOf(manager).scheduledAlarms.toList().forEach { manager.cancel(it.operation!!) }
    }

    private fun shot(name: String) = compose.onRoot().captureRoboImage("src/test/roborazzi/explain/$name.png")

    private fun card(language: String, text: String, smart: String? = null, remind: Boolean = false): NexusViewModel {
        val model = newModel(people = 2)
        readyFor(model, language)
        model.clock = { LocalDateTime.of(2026, 12, 5, 10, 0) }
        model.ocr = { text }
        model.pictureForModel = { Bitmap.createBitmap(4, 4, Bitmap.Config.ARGB_8888) }
        if (smart != null) {
            model.smart = FakeSmartEngine(smart)
            model.setSmartExplain(true)
        }
        model.explainImage(android.net.Uri.parse("content://media/external/images/1"))
        idleMain()
        if (remind) {
            shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
            ShadowAlarmManager.setCanScheduleExactAlarms(true)
            model.setExplainReminder()
            idleMain()
        }
        compose.setParent { ExplainScreen(model) }
        return model
    }

    private val scamEn = "Dear customer, your SBI account will be blocked today. Update KYC now: http://sbi-kyc.top/upd"
    private val scamMr = "प्रिय ग्राहक, तुमचे वीज कनेक्शन आज रात्री 9:30 वाजता कापले जाईल. लगेच 9876543210 वर कॉल करा."
    private val scamHi = "आपका बिजली कनेक्शन आज रात 9:30 बजे काट दिया जाएगा। तुरंत 9876543210 पर कॉल करें।"

    @Config(qualifiers = "+mr") @Test fun scam_mr() { card("mr", scamMr); shot("explain_scam_360_mr") }
    @Config(qualifiers = "+hi") @Test fun scam_hi() { card("hi", scamHi); shot("explain_scam_360_hi") }
    @Test fun scam_en() { card("en", scamEn); shot("explain_scam_360_en") }

    @Config(qualifiers = "+hi") @Test fun otp_hi() { card("hi", "482913 आपका OTP है। इसे किसी के साथ साझा न करें। -SBI"); shot("explain_otp_360_hi") }
    @Config(qualifiers = "+mr") @Test fun debit_mr() { card("mr", "तुमच्या खाते XX1234 मधून ₹2,450.00 वजा झाले. - बँक ऑफ महाराष्ट्र"); shot("explain_debit_360_mr") }
    @Test fun appointment_en() { card("en", "Your appointment with Dr. Kulkarni is confirmed for 07-12-2026 at 10:30 AM. Ruby Hall Clinic"); shot("explain_appointment_360_en") }
    @Config(qualifiers = "+mr") @Test fun reminder_set_mr() {
        card("mr", "डॉ. जोशी यांच्याकडे तुमची भेट उद्या सकाळी 10 वाजता आहे.", remind = true)
        shot("explain_reminder_set_360_mr")
    }
    @Config(qualifiers = "+hi") @Test fun info_hi() { card("hi", "सोसाइटी सूचना: रविवार को टंकी की सफाई के कारण पानी बंद रहेगा।"); shot("explain_info_360_hi") }
    @Test fun smart_en() {
        card("en", "Society notice: water supply will be off on Sunday for tank cleaning.", smart = "This is a notice from your housing society. Store some water on Saturday night.")
        shot("explain_smart_360_en")
    }

    @Config(qualifiers = "+mr") @Test fun settings_smart_mr() {
        val model = newModel(people = 1)
        readyFor(model, "mr")
        model.smart = FakeSmartEngine()
        compose.setContent { dev.pankajkhannade.nexus.NexusTheme { SettingsScreen(model) } }
        idleMain()
        compose.onNodeWithTag("smart_section").performScrollTo()
        shot("settings_smart_360_mr")
    }
}
