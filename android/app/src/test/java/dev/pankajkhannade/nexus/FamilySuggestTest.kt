package dev.pankajkhannade.nexus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Setup's Family step offers people from the phone book (5 Dec 2026, Pankaj: "setup didn't suggest her family"). */
class FamilySuggestTest {
    private val book = listOf(
        PhoneContact("1", "Pankaj Son", listOf("98220 22222")),
        PhoneContact("2", "Priya", listOf("98220 33333"), starred = true),
        PhoneContact("3", "Aai", listOf("98220 11111")),
        PhoneContact("4", "Sunil Kaka Pune", listOf("98220 44444")),
        PhoneContact("5", "Blinkit Delivery", listOf("98220 55555")),
        PhoneContact("6", "Ghar", listOf("020 2543 1234")),
        PhoneContact("7", "Chinu मुलगी", listOf("+91 98220 66666")),
        PhoneContact("8", "Ramesh", listOf("98220 77777"), timesContacted = 30),
        PhoneContact("9", "Kamal", listOf("98220 88888")),
    )

    @Test fun ranksStarredThenRelationThenFamilyWordsThenCalls() {
        val names = suggestFamily(book, "+91").map { it.name }
        assertEquals(listOf("Priya", "Chinu मुलगी", "Pankaj Son", "Aai", "Sunil Kaka Pune", "Ramesh"), names)
    }

    @Test fun noSignalNoGuessAndLandlinesAreLeftOut() {
        val names = suggestFamily(book, "+91", limit = 20).map { it.name }
        assertTrue("no signal: not guessed", "Kamal" !in names && "Blinkit Delivery" !in names)
        assertTrue("landline can't be saved as family", "Ghar" !in names)
    }

    @Test fun relationIsReadFromTheNameAndNumbersAreE164() {
        val son = suggestFamily(book, "+91").first { it.name == "Pankaj Son" }
        assertEquals(Relation.SON, son.relation)
        assertEquals("+919822022222", son.phone)
        assertEquals(Relation.DAUGHTER, suggestFamily(book, "+91").first { it.name == "Chinu मुलगी" }.relation)
        assertEquals("", suggestFamily(book, "+91").first { it.name == "Aai" }.relation)
    }

    @Test fun theNameToSayDropsTheRelationWord() {
        val all = suggestFamily(book, "+91")
        assertEquals("Pankaj", all.first { it.name == "Pankaj Son" }.sayName)
        assertEquals("Chinu", all.first { it.name == "Chinu मुलगी" }.sayName)
        assertEquals("Aai", all.first { it.name == "Aai" }.sayName)
        assertEquals("Sunil Kaka Pune", all.first { it.name == "Sunil Kaka Pune" }.sayName)
        assertEquals("Son", withoutRelationWords("Son"))
    }

    @Test fun alreadyAddedPeopleAreSkippedAndAtMostSix() {
        val skip = setOf("+919822033333")
        assertTrue(suggestFamily(book, "+91", skipPhones = skip).none { it.name == "Priya" })
        val many = (1..20).map { PhoneContact("s$it", "Friend $it", listOf("98221 ${10000 + it}"), starred = true) }
        assertEquals(6, suggestFamily(many, "+91").size)
    }

    @Test fun setupStepOrderPutsAppsBeforeAllSet() {
        assertTrue(setupRank(SetupPage.APPS.ordinal) < setupRank(SetupPage.HANDOVER.ordinal))
        assertEquals(6, SetupPage.APPS.ordinal)
        assertEquals(5, SetupPage.HANDOVER.ordinal)
    }
}
