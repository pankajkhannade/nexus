package dev.pankajkhannade.nexus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/**
 * "Explain this screen", layer 1: realistic Indian messages (English, Hinglish, Hindi, Marathi) as they come
 * out of a screenshot. Numbers, names and links are made up. "Now" is Sat 5 Dec 2026, 10:00.
 */
class ExplainTest {
    private val now = LocalDateTime.of(2026, 12, 5, 10, 0)
    private fun e(text: String) = explain(text, now)
    private fun at(day: Int, h: Int, m: Int = 0) = LocalDateTime.of(2026, 12, day, h, m)

    private fun assertKind(kind: ExplainKind, text: String): Explanation {
        val result = e(text)
        assertEquals(text, kind, result.kind)
        return result
    }

    // ---- Scams: red, call the child ----

    @Test fun sbiBlockedWithLookalikeLinkIsScam() {
        val r = assertKind(ExplainKind.SCAM, "Dear customer, your SBI YONO account will be blocked today. Update PAN immediately: http://sbi-kyc-update.xyz")
        assertEquals(Tone.RED, r.tone)
        assertEquals(ExplainAction.CALL_CHILD, r.action)
    }

    @Test fun hinglishOtpBataoIsScam() = assertKind(ExplainKind.SCAM, "Beta main bank se bol raha hu, OTP batao warna account band ho jayega").let { }

    @Test fun marathiElectricityCutWithATimeIsScamNotAnAppointment() {
        assertKind(ExplainKind.SCAM, "प्रिय ग्राहक, तुमचे वीज कनेक्शन आज रात्री 9:30 वाजता खंडित होईल. लगेच 9876543210 वर संपर्क करा")
    }

    @Test fun marathiElectricityCutTonightIsScam() =
        assertKind(ExplainKind.SCAM, "प्रिय ग्राहक, तुमचे वीज कनेक्शन आज रात्री 9:30 वाजता कापले जाईल. लगेच 9876543210 वर कॉल करा.").let { }

    @Test fun hindiElectricityCutTonightIsScam() =
        assertKind(ExplainKind.SCAM, "आपका बिजली कनेक्शन आज रात 9:30 बजे काट दिया जाएगा। तुरंत 9876543210 पर कॉल करें।").let { }

    @Test fun plannedPowerOutageNoticeIsNotAScam() {
        val e = explain("महावितरण: देखभालीसाठी उद्या सकाळी 10 ते दुपारी 2 वीज पुरवठा खंडित राहील.", now)
        assertTrue(e.kind.name, e.kind != ExplainKind.SCAM)
    }

    @Test fun hindiLotteryIsScam() = assertKind(ExplainKind.SCAM, "बधाई हो! आपने KBC लॉटरी में 25 लाख जीते हैं। इनाम पाने के लिए यहाँ क्लिक करें http://kbc-lottery-winner.top").let { }

    @Test fun upiPinToReceiveIsScamEvenWithAnAmount() {
        val r = assertKind(ExplainKind.SCAM, "You have received a payment request of Rs 5,000. Enter your UPI PIN to receive the money.")
        assertTrue(Reason.UPI_COLLECT in r.verdict.reasons)
    }

    @Test fun anyDeskForRefundIsScam() = assertKind(ExplainKind.SCAM, "To process your refund please install AnyDesk app and share the code shown").let { }

    @Test fun indiaPostParcelLinkIsScam() {
        val r = assertKind(ExplainKind.SCAM, "India Post: Your package could not be delivered due to incomplete address. Update within 24 hours: https://indiapost-redelivery.top/in")
        assertTrue(Reason.PARCEL in r.verdict.reasons)
    }

    @Test fun hindiParcelShortLinkIsScam() {
        val r = assertKind(ExplainKind.SCAM, "आपका पार्सल अधूरा पता होने के कारण रुका है। पता अपडेट करें: bit.ly/ip-upd")
        assertTrue(Reason.PARCEL in r.verdict.reasons)
    }

    @Test fun sentByMistakePleaseReturnIsScamNotACredit() {
        val r = assertKind(ExplainKind.SCAM, "Hello, I sent Rs 2000 to your GPay by mistake. Please return it urgently, I am in hospital")
        assertTrue(Reason.RETURN_MONEY in r.verdict.reasons)
    }

    @Test fun marathiChukunPaiseParatKaraIsFlagged() {
        val r = e("काका, मी चुकून तुमच्या नंबरवर ₹1500 पाठवले, कृपया परत करा")
        assertTrue(r.kind == ExplainKind.SCAM || r.kind == ExplainKind.CAREFUL)
        assertNotEquals(Tone.NEUTRAL, r.tone)
    }

    @Test fun digitalArrestIsScam() = assertKind(ExplainKind.SCAM, "This is CBI officer. Your Aadhaar is linked to money laundering. You are under digital arrest.").let { }

    @Test fun marathiOtpSangaIsScam() = assertKind(ExplainKind.SCAM, "तुमच्या मोबाईलवर आलेला OTP सांगा, नाहीतर तुमचं खातं बंद होईल").let { }

    @Test fun shareTheOtpForCashbackIsScamNotAnOtpCard() = assertKind(ExplainKind.SCAM, "Share the OTP sent to your phone to get your cashback").let { }

    // ---- One-time codes: amber, never share, even when real ----

    @Test fun genuineHdfcPaymentOtpStillSaysNeverShareAndNamesTheAmount() {
        val r = assertKind(ExplainKind.OTP, "123456 is your OTP for txn of Rs 2,499.00 at AMAZON on HDFC Bank card xx1234. Valid for 10 mins. Do not share OTP with anyone.")
        assertEquals("₹2,499", r.amount)
        assertEquals(Tone.AMBER, r.tone)
        assertEquals(ExplainAction.CALL_CHILD, r.action)
    }

    @Test fun genuineSbiLoginOtp() {
        val r = assertKind(ExplainKind.OTP, "OTP for login to YONO SBI is 482913. Do not share it with anyone. -SBI")
        assertNull(r.amount)
    }

    @Test fun hindiOtp() = assertKind(ExplainKind.OTP, "आपका ओटीपी 739201 है। इसे किसी के साथ साझा न करें। - PNB").let { }

    @Test fun marathiOtpWithDevanagariDigits() = assertKind(ExplainKind.OTP, "तुमचा OTP ५८२०१४ आहे. तो कोणालाही सांगू नका.").let { }

    @Test fun deliveryOtpIsStillTreatedAsACode() = assertKind(ExplainKind.OTP, "Your Swiggy delivery OTP is 4821. Share it with the delivery partner only.").let { }

    @Test fun verificationCodeWording() = assertKind(ExplainKind.OTP, "Your verification code is 391204. Don't share this code.").let { }

    // ---- Be careful: amber, ask the child ----

    @Test fun kycAloneIsCareful() {
        val r = assertKind(ExplainKind.CAREFUL, "Your KYC is pending. Please visit the nearest branch.")
        assertEquals(Tone.AMBER, r.tone)
    }

    @Test fun unknownLinkAloneIsCarefulEvenWithAnEventWord() = assertKind(ExplainKind.CAREFUL, "Check out the photos from the function at http://myphotos-share.net/album").let { }

    @Test fun parcelOnHoldWithoutLinkIsCareful() = assertKind(ExplainKind.CAREFUL, "Your parcel is on hold due to incomplete address.").let { }

    // ---- Money out / in ----

    @Test fun hdfcUpiDebit() {
        val r = assertKind(ExplainKind.DEBIT, "Rs.500.00 debited from a/c **1234 on 03-12-26 to VPA ramesh@ybl (UPI Ref No 433712345678). Not you? Call 18002586161")
        assertEquals("₹500", r.amount)
        assertEquals(Tone.AMBER, r.tone)
        assertEquals(ExplainAction.CALL_CHILD, r.action)
    }

    @Test fun atmWithdrawalUsesTheFirstAmountNotTheBalance() {
        val r = assertKind(ExplainKind.DEBIT, "Dear Customer, Rs 10,000 withdrawn at ATM from A/c XX5678 on 04Dec26. Avl Bal Rs 45,210.50")
        assertEquals("₹10,000", r.amount)
    }

    @Test fun hindiDebit() = assertEquals("₹1,250", assertKind(ExplainKind.DEBIT, "आपके खाते XX1234 से रु 1,250 काटे गए हैं। - SBI").amount)

    @Test fun marathiDebitWithDevanagariDigits() = assertEquals("₹750", assertKind(ExplainKind.DEBIT, "तुमच्या खात्यातून ₹७५० वजा झाले. - बँक ऑफ महाराष्ट्र").amount)

    @Test fun creditCardSpendIsADebit() = assertEquals("₹1,200", assertKind(ExplainKind.DEBIT, "Rs 1,200 spent on HDFC Bank Credit Card xx4321 at DMART on 2026-12-04").amount)

    @Test fun lakhsUseIndianGrouping() = assertEquals("₹2,50,000", assertKind(ExplainKind.DEBIT, "INR 2,50,000.00 debited from your account XX9012 towards NEFT").amount)

    @Test fun pensionCredit() {
        val r = assertKind(ExplainKind.CREDIT, "Rs.15,000.00 credited to a/c XX1234 on 01-12-26 by NEFT from PENSION DEPT.")
        assertEquals("₹15,000", r.amount)
        assertEquals(Tone.NEUTRAL, r.tone)
        assertEquals(ExplainAction.DONE, r.action)
    }

    @Test fun hindiCredit() = assertEquals("₹3,000", assertKind(ExplainKind.CREDIT, "आपके खाते में ₹3,000 जमा हुए हैं।").amount)

    @Test fun marathiCredit() = assertEquals("₹2,000", assertKind(ExplainKind.CREDIT, "तुमच्या खात्यात रु. 2000 जमा झाले आहेत.").amount)

    @Test fun moneyFromAStrangerWithoutABankIsNotADebit() {
        assertNotEquals(ExplainKind.DEBIT, e("Bhai maine tumhe 500 rs bheje the, mil gaye kya? paid yesterday").kind)
    }

    // ---- Dates and times: offer a reminder ----

    @Test fun doctorAppointmentWithNumericDate() {
        val r = assertKind(ExplainKind.APPOINTMENT, "Your appointment with Dr. Kulkarni is confirmed for 07-12-2026 at 10:30 AM. Ruby Hall Clinic.")
        assertEquals(Appointment(at(7, 10, 30), true, ReminderKind.DOCTOR), r.appointment)
        assertEquals(at(7, 9, 30), r.remindAt)
        assertEquals(ExplainAction.REMINDER, r.action)
        assertEquals(Tone.NEUTRAL, r.tone)
    }

    @Test fun bloodTestTomorrowMorning() {
        val r = assertKind(ExplainKind.APPOINTMENT, "Reminder: blood test tomorrow at 8 am. Come fasting.")
        assertEquals(at(6, 8), r.appointment!!.at)
        assertEquals(ReminderKind.DOCTOR, r.appointment!!.kind)
        assertEquals(at(6, 7), r.remindAt)
    }

    @Test fun marathiUdyaSakaliDoctor() {
        val r = assertKind(ExplainKind.APPOINTMENT, "उद्या सकाळी १० वाजता डॉक्टरांकडे तपासणी आहे")
        assertEquals(Appointment(at(6, 10), true, ReminderKind.DOCTOR), r.appointment)
    }

    @Test fun hindiKalShaamMeeting() {
        val r = assertKind(ExplainKind.APPOINTMENT, "कल शाम 5 बजे मीटिंग है")
        assertEquals(Appointment(at(6, 17), true, ReminderKind.EVENT), r.appointment)
    }

    @Test fun billDueDateOnlyRemindsAt8OnTheDay() {
        val r = assertKind(ExplainKind.APPOINTMENT, "Your electricity bill of Rs 1,340 is due on 12 Dec 2026. Pay on time to avoid late fee.")
        assertEquals(Appointment(at(12, 0), false, ReminderKind.BILL), r.appointment)
        assertEquals(at(12, 8), r.remindAt)
    }

    @Test fun marathiWeddingEvening() {
        val r = assertKind(ExplainKind.APPOINTMENT, "लग्न समारंभ १४ डिसेंबर, संध्याकाळी ७ वाजता")
        assertEquals(Appointment(at(14, 19), true, ReminderKind.EVENT), r.appointment)
    }

    @Test fun englishMonthFirstDate() {
        val r = assertKind(ExplainKind.APPOINTMENT, "Pooja on Dec 20, 2026 at 6 pm at our home. Please come.")
        assertEquals(at(20, 18), r.appointment!!.at)
    }

    @Test fun timeOnlyWithADoctorWordIsToday() {
        val r = assertKind(ExplainKind.APPOINTMENT, "Doctor visit at 5:30")
        assertEquals(at(5, 17, 30), r.appointment!!.at)
    }

    @Test fun appointmentWithinTheHourRemindsTenMinutesBefore() {
        val r = assertKind(ExplainKind.APPOINTMENT, "Your OPD appointment today at 10:30 AM, Dr. Shah")
        assertEquals(at(5, 10, 20), r.remindAt)
    }

    @Test fun appointmentInFiveMinutesHasNoReminderButStillSaysWhen() {
        val r = assertKind(ExplainKind.APPOINTMENT, "Doctor appointment today at 10:05 am")
        assertNull(r.remindAt)
        assertEquals(ExplainAction.DONE, r.action)
    }

    @Test fun pastAppointmentIsJustInformation() = assertKind(ExplainKind.INFO, "Your appointment was on 01-12-2026 at 11 AM. Thank you for visiting.").let { }

    @Test fun statusBarClockIsNotAnAppointmentTime() = assertKind(ExplainKind.INFO, "9:41\nDr. Mehta Clinic\nPlease bring your old reports and the file.").let { }

    @Test fun dayWithoutYearThatHasPassedMeansNextYear() {
        val r = assertKind(ExplainKind.APPOINTMENT, "Vaccination camp on 3 Jan, 9 am")
        assertEquals(LocalDateTime.of(2027, 1, 3, 9, 0), r.appointment!!.at)
    }

    // ---- What it says ----

    @Test fun lunchPlanWithoutAClockTimeIsInfo() {
        val r = assertKind(ExplainKind.INFO, "Lunch at 1 tomorrow? Bring the photos.")
        assertEquals("Lunch at 1 tomorrow? Bring the photos", r.gist)
        assertEquals(ExplainAction.DONE, r.action)
        assertEquals(Tone.NEUTRAL, r.tone)
    }

    @Test fun marathiSocietyNoticeIsInfo() = assertKind(ExplainKind.INFO, "सोसायटीतील पाणीपुरवठा दुरुस्तीमुळे आज बंद राहील").let { }

    @Test fun hindiGoodMorningForwardIsInfo() = assertKind(ExplainKind.INFO, "सुप्रभात! आपका दिन शुभ हो 🌸").let { }

    @Test fun creditCardAdvertIsNotMoneyIn() = assertNotEquals(ExplainKind.CREDIT, e("Get a lifetime free credit card with Rs 500 welcome voucher").kind)

    @Test fun emptyTextIsNoText() {
        val r = assertKind(ExplainKind.NO_TEXT, "   ")
        assertEquals(ExplainAction.CALL_CHILD, r.action)
        assertEquals(Tone.NEUTRAL, r.tone)
    }

    @Test fun nothingIsEverGreen() {
        // The card has three colours and none of them means "safe".
        assertEquals(setOf(Tone.RED, Tone.AMBER, Tone.NEUTRAL), Tone.entries.toSet())
    }

    @Test fun moneyAndScamKindsLockTheVerdictForLayer2() {
        assertTrue(e("Rs.500.00 debited from a/c **1234").aboutMoneyOrScam)
        assertTrue(e("OTP for login is 482913. Do not share it.").aboutMoneyOrScam)
        assertTrue(!e("Lunch at 1 tomorrow?").aboutMoneyOrScam)
    }

    // ---- Helpers ----

    @Test fun indianAmounts() {
        assertEquals("₹500", indianAmount("500.00"))
        assertEquals("₹99.50", indianAmount("99.5"))
        assertEquals("₹1,00,000", indianAmount("100000"))
        assertEquals("₹12,34,56,789", indianAmount("123456789"))
        assertNull(indianAmount("0"))
    }

    @Test fun devanagariDigits() = assertEquals("582014 and 10", asciiDigits("५८२०१४ and १०"))

    @Test fun gistDropsStatusBarAndChatChrome() {
        val text = "9:41  4G 85%\nPankaj\nonline\nThe water tank cleaning is on Sunday, please keep the tap closed\n10:02"
        assertEquals("The water tank cleaning is on Sunday, please keep the tap closed", gistOf(text))
    }

    @Test fun longGistIsCutAtAWord() {
        val g = gistOf("word ".repeat(60).trim())
        assertTrue(g, g.endsWith("…") && g.length <= 111)
    }

    @Test fun dayOnlyReminderAfter8IsNull() {
        val appt = Appointment(at(5, 0), false, ReminderKind.BILL)
        assertNull(reminderAt(appt, now))
        assertEquals(at(6, 8), reminderAt(appt.copy(at = at(6, 0)), now))
    }
}
