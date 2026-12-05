package dev.pankajkhannade.nexus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 5 Dec 2026, Pankaj's mom's phone: "she said a name and it said not found, though the person is in her
 * phone book". Each test is one way a real phone book broke the lookup (probe run on 523b3e7).
 */
class ContactsRealPhoneTest {
    private val saved = Saved(setupDone = true, dial = "+91")

    private fun said(text: String, book: List<PhoneContact>): ContactLookup {
        val command = RuleIntentParser.parse(text, saved)
        val name = (command as? Command.FindContact)?.name ?: error("$text -> $command")
        return findContact(name, book, "+91")
    }

    private fun nameOf(found: ContactLookup): String? = when (found) {
        is ContactLookup.Clear -> found.match.person.name
        is ContactLookup.Choose -> found.options.singleOrNull()?.person?.name
        ContactLookup.NotFound -> null
    }

    // ---- Numbers the phone book stores that the matcher used to throw away (whole contact lost) ----

    @Test fun aNumberWithAPauseOrExtensionStillCalls() {
        val book = listOf(PhoneContact("1", "Vijay", listOf("+91 98220 16161,1")), PhoneContact("2", "Neha", listOf("98220 15151;")))
        assertEquals("+919822016161", (said("विजयला फोन लाव", book) as ContactLookup.Clear).match.person.phone)
        assertEquals("+919822015151", (said("नेहाला फोन लाव", book) as ContactLookup.Clear).match.person.phone)
    }

    @Test fun aSlashBetweenDigitsOrTwoNumbersInOneFieldStillCalls() {
        assertEquals("+919822014141", contactNumber("98220/14141", "+91"))
        assertEquals(listOf("+919822014141", "+919822099999"), contactNumbers("98220 14141 / 98220 99999", "+91"))
        val book = listOf(PhoneContact("1", "Rekha", listOf("98220/14141")))
        assertEquals("Rekha", nameOf(said("रेखाला फोन लाव", book)))
    }

    @Test fun devanagariDigitsBecomeANormalNumber() {
        assertEquals("+919822012121", contactNumber("९८२२० १२१२१", "+91"))
        assertEquals("+919822012121", normalizePhone("९८२२०१२१२१", "+91"))
        assertNull(phoneProblem("+९१ ९८२२० १२१२१", "+91", strict = true))
    }

    @Test fun aHiddenCallerIdPrefixIsDropped() {
        assertEquals("+919822012121", contactNumber("#31#9822012121", "+91"))
        assertNull(contactNumber("*99#", "+91"))
    }

    // ---- Marathi respect endings left a stray anusvara, so the name didn't match ----

    @Test fun respectfulEndingsMatch() {
        val book = listOf(
            PhoneContact("1", "Sunil Kaka Pune", listOf("98220 33333")),
            PhoneContact("2", "Sunita", listOf("98220 44444")),
            PhoneContact("3", "S. Kulkarni", listOf("98220 55555")),
            PhoneContact("4", "Vaishali Vahini", listOf("98220 99999")),
        )
        assertEquals("Sunil Kaka Pune", (said("सुनील काकांना फोन लाव", book) as ContactLookup.Clear).match.person.name)
        assertEquals("Sunil Kaka Pune", (said("सुनील यांना फोन लावा", book) as ContactLookup.Clear).match.person.name)
        assertEquals("S. Kulkarni", (said("कुलकर्णींना फोन लाव", book) as ContactLookup.Clear).match.person.name)
        assertEquals("Vaishali Vahini", (said("वैशाली वहिनींना फोन लाव", book) as ContactLookup.Clear).match.person.name)
    }

    // ---- A relation word instead of a name ----

    @Test fun sonOrDaughterFindsTheContactSavedThatWay() {
        val book = listOf(
            PhoneContact("1", "Pankaj Son", listOf("98220 22222")),
            PhoneContact("2", "Chinu Mulgi", listOf("98220 23232")),
            PhoneContact("3", "Sunil", listOf("98220 33333")),
        )
        val son = said("मुलाला फोन लाव", book)
        assertTrue("$son", son is ContactLookup.Clear)
        son as ContactLookup.Clear
        assertEquals("Pankaj Son", son.match.person.name)
        assertFalse("a relation word is never an exact name: the parent confirms", son.exact)
        assertEquals("Chinu Mulgi", nameOf(said("मुलीला फोन लाव", book)))
    }

    @Test fun aRelationWordWithNoSuchContactIsStillNotFound() {
        assertEquals(ContactLookup.NotFound, said("मुलाला फोन लाव", listOf(PhoneContact("1", "Sunil", listOf("98220 33333")))))
    }

    // ---- Ruled out: these already worked on 523b3e7 and must keep working ----

    @Test fun crossScriptAndNoisyNamesStillMatch() {
        val book = listOf(
            PhoneContact("1", "Aai", listOf("98220 11111")),
            PhoneContact("2", "Sunita 😊", listOf("98220 44444")),
            PhoneContact("3", "Ajit (Pune)", listOf("98220 88888")),
            PhoneContact("4", "पंकज", listOf("98220 17171")),
            PhoneContact("5", "Shubhangi Tai", listOf("98220 66666")),
        )
        assertEquals("Aai", nameOf(said("आईला फोन लाव", book)))
        assertEquals("Sunita 😊", nameOf(said("सुनीताला फोन लाव", book)))
        assertEquals("Ajit (Pune)", nameOf(said("Ajit la phone lav", book)))
        assertEquals("पंकज", nameOf(said("call Pankaj", book)))
        assertEquals("Shubhangi Tai", nameOf(said("शुभांगीला फोन लाव", book)))
    }
}
