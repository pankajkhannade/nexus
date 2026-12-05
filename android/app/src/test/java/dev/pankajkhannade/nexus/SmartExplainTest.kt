package dev.pankajkhannade.nexus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Layer 2's guard rails: the prompt carries layer 1's decision, and anything that contradicts it is dropped. */
class SmartExplainTest {
    private val now = LocalDateTime.of(2026, 12, 5, 10, 0)
    private val scam = explain("Your SBI account is blocked. Update KYC at http://sbi-kyc.top", now)
    private val info = explain("Water supply will be off on Sunday for tank cleaning", now)
    private val otp = explain("482913 is your OTP for login. Do not share it. -SBI", now)
    private val ask = "If it is about money, ask Pankaj first."

    @Test fun promptCarriesTheDecisionTheLanguageAndTheFencedText() {
        val p = smartPrompt("Your SBI account is blocked", scam, "mr", "Pankaj")
        assertTrue(p.contains("Reply in Marathi only"))
        assertTrue(p.contains("likely a scam"))
        assertTrue(p.contains("must not contradict"))
        assertTrue(p.contains("Ask Pankaj."))
        assertTrue(p.contains("<<<\nYour SBI account is blocked\n>>>"))
        assertTrue(smartPrompt("x", otp, "hi", "Pankaj").contains("Reply in Hindi only"))
        assertTrue(smartPrompt("x", otp, "hi", "Pankaj").contains("never be shared"))
    }

    @Test fun promptCapsTheMessage() {
        val p = smartPrompt("a".repeat(5000), info, "en", "Pankaj")
        assertTrue(p.length < 2600)
    }

    @Test fun plainWordsPass() {
        assertEquals("This is a society notice about Sunday's water cut.", vetSmart("This is a society notice about Sunday's water cut.", "en", info, "Pankaj", ask))
        assertEquals("ही सोसायटीची सूचना आहे. रविवारी पाणी बंद राहील.", vetSmart("ही सोसायटीची सूचना आहे. रविवारी पाणी बंद राहील.", "mr", info, "Pankaj", ask))
        assertEquals("यह सोसाइटी की सूचना है।", vetSmart("यह सोसाइटी की सूचना है।", "hi", info, "Pankaj", ask))
    }

    @Test fun markdownAndLabelsAreStrippedAndOnlyTwoSentencesKept() {
        assertEquals("It is a notice. Water is off on Sunday.", vetSmart("**Answer:** It is a notice. Water is off on Sunday. Store water tonight.", "en", info, "Pankaj", ask))
    }

    @Test fun reassuranceIsAlwaysDropped() {
        listOf(
            "This message is safe.", "It looks genuine.", "This is not a scam.", "Don't worry, it is from your bank.",
            "This is legitimate.", "Nothing to worry about here.",
        ).forEach { assertNull(it, vetSmart(it, "en", info, "Pankaj", ask)) }
        listOf("हा संदेश सुरक्षित आहे.", "हा मेसेज खरा आहे.", "काळजी करू नका, हे बँकेचे आहे.", "ही फसवणूक नाही.").forEach {
            assertNull(it, vetSmart(it, "mr", info, "Pankaj", ask))
        }
        listOf("यह संदेश असली है।", "यह धोखा नहीं है।", "चिंता न करें, यह सही है।").forEach { assertNull(it, vetSmart(it, "hi", info, "Pankaj", ask)) }
    }

    @Test fun linksAndCodesAreDropped() {
        assertNull(vetSmart("Open sbi-kyc.top to update your details.", "en", scam, "Pankaj", ask))
        assertNull(vetSmart("Your code is 482913, keep it secret.", "en", otp, "Pankaj", ask))
        assertNull(vetSmart("तुमचा कोड ४८२९१३ आहे.", "mr", otp, "Pankaj", ask))
    }

    @Test fun wrongScriptIsDropped() {
        assertNull(vetSmart("Water will be off on Sunday.", "mr", info, "Pankaj", ask))
        assertNull(vetSmart("रविवार को पानी बंद रहेगा।", "en", info, "Pankaj", ask))
        assertNull(vetSmart("ok", "en", info, "Pankaj", ask))
        assertNull(vetSmart("   ", "en", info, "Pankaj", ask))
        assertNull(vetSmart(null, "en", info, "Pankaj", ask))
    }

    @Test fun moneyTalkOnAPlainCardSendsThemToTheChild() {
        assertEquals("It asks you to pay the society maintenance. $ask", vetSmart("It asks you to pay the society maintenance.", "en", info, "Pankaj", ask))
        // Already names the child: nothing added. Already a money card: layer 1 has the ask.
        assertEquals("It asks you to pay; ask Pankaj.", vetSmart("It asks you to pay; ask Pankaj.", "en", info, "Pankaj", ask))
        assertEquals("Someone wants your bank details.", vetSmart("Someone wants your bank details.", "en", scam, "Pankaj", ask))
    }

    @Test fun tooLongIsCutToTheFirstSentenceOrDropped() {
        val long = "This is a notice. " + "Very long words ".repeat(20) + "end."
        assertEquals("This is a notice.", vetSmart(long, "en", info, "Pankaj", ask))
        assertNull(vetSmart("word ".repeat(80), "en", info, "Pankaj", ask))
    }

    @Test fun gemmaNeedsEightGigabytesAndAndroid12() {
        val gib = 1024L * 1024 * 1024
        assertTrue(deviceQualifiesForGemma(7_600_000_000, 34))
        assertTrue(deviceQualifiesForGemma(12 * gib, 31))
        assertFalse(deviceQualifiesForGemma(6 * gib, 34))
        assertFalse(deviceQualifiesForGemma(12 * gib, 30))
    }

    @Test fun gemmaIsHiddenUntilTheFounderConfiguresIt() {
        val sha = "a".repeat(64)
        assertTrue(gemmaConfigured(true, "https://example.org/gemma.task", sha, 3_100_000_000))
        assertFalse("no runtime in this build", gemmaConfigured(false, "https://example.org/gemma.task", sha, 3_100_000_000))
        assertFalse("blank url", gemmaConfigured(true, "", sha, 3_100_000_000))
        assertFalse("plain http", gemmaConfigured(true, "http://example.org/gemma.task", sha, 3_100_000_000))
        assertFalse("bad checksum", gemmaConfigured(true, "https://example.org/gemma.task", "abc", 3_100_000_000))
        assertFalse("no size", gemmaConfigured(true, "https://example.org/gemma.task", sha, 0))
        // This build: nothing configured, so the route stays hidden.
        assertFalse(gemmaConfigured(GemmaRuntime.INCLUDED, BuildConfig.GEMMA_MODEL_URL, BuildConfig.GEMMA_MODEL_SHA256, BuildConfig.GEMMA_MODEL_BYTES))
    }
}
