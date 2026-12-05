package dev.pankajkhannade.nexus.ui

import android.Manifest
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import dev.pankajkhannade.nexus.FakeContacts
import dev.pankajkhannade.nexus.Need
import dev.pankajkhannade.nexus.NexusTheme
import dev.pankajkhannade.nexus.NexusViewModel
import dev.pankajkhannade.nexus.PhoneContact
import dev.pankajkhannade.nexus.Relation
import dev.pankajkhannade.nexus.SetupFlow
import dev.pankajkhannade.nexus.SetupPage
import dev.pankajkhannade.nexus.UiMode
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

/**
 * 5 Dec 2026, real-phone setup on Pankaj's mom's phone: setup didn't suggest her family from the phone book,
 * and never showed which Near home apps it had picked. Driven the way the child does it.
 */
@RunWith(RobolectricTestRunner::class)
class SetupGuideUiTest {
    @get:Rule val compose = createComposeRule()

    private val book = FakeContacts(
        contacts = listOf(
            PhoneContact("1", "Pankaj Son", listOf("98220 22222")),
            PhoneContact("2", "Priya", listOf("98220 33333"), starred = true),
            PhoneContact("3", "Aai", listOf("98220 11111")),
            PhoneContact("4", "Kamal", listOf("98220 88888")),
        ),
    )

    private fun model(page: SetupPage, people: Int = 0): NexusViewModel = newModel(people = people).also {
        it.contacts = book
        it.io = Dispatchers.Unconfined
        it.setupPeople = it.saved.people
        it.planSetup(micGranted = true, callGranted = true)
        it.setupStep = it.setupPlan.indexOf(page)
    }

    private fun child(model: NexusViewModel) = compose.setContent { NexusTheme(mode = UiMode.Child) { SetupFlow(model) } }

    // ---- Family from the phone book ----

    @Test fun withoutThePhoneBookTheFamilyStepAsksFirstWithTheReason() {
        book.granted = false
        child(model(SetupPage.FAMILY))
        compose.onNodeWithTag("phone_book_ask").assertIsDisplayed()
        compose.onNodeWithText("Nexus suggests people saved here, and they can call anyone by name. Contacts stay on this phone and are never uploaded.").assertIsDisplayed()
        compose.onNodeWithText("Add a person").performScrollTo().assertIsDisplayed()
    }

    @Test fun withThePhoneBookItSuggestsFamilyAndOneTapAddsThem() {
        shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        val model = model(SetupPage.FAMILY)
        child(model)
        compose.waitUntil(3_000) { model.familySuggestions != null }
        compose.onNodeWithText("From the phone book: tap to add").performScrollTo().assertIsDisplayed()
        // Starred first, then saved-as-family; a contact with no signal is not guessed at.
        compose.onNodeWithTag("suggest_2").assertTextContains("Priya")
        compose.onNodeWithTag("suggest_1").assertExists()
        compose.onNodeWithTag("suggest_3").assertExists()
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("suggest_4")).fetchSemanticsNodes().isEmpty())

        compose.onNodeWithTag("suggest_1").performScrollTo().performClick()
        compose.onNodeWithText("Save").performScrollTo().performClick()
        compose.waitForIdle()
        val pankaj = model.setupPeople.single()
        assertEquals("the name as she says it, without the relation word", "Pankaj", pankaj.name)
        assertEquals("+919822022222", pankaj.phone)
        assertEquals(Relation.SON, pankaj.relation)
        assertTrue("the first person gets Is-this-real questions", pankaj.askFamily)
        // Added: no longer offered.
        assertTrue(compose.onAllNodes(androidx.compose.ui.test.hasTestTag("suggest_1")).fetchSemanticsNodes().isEmpty())
    }

    @Test fun grantingThePhoneBookInSetupDropsAnyOldIndex() {
        book.granted = true
        val model = model(SetupPage.FAMILY)
        model.phoneBookAnswered(true)
        idleMain()
        assertEquals(3, model.familySuggestions!!.size)
        val loads = book.loads
        model.phoneBookAnswered(true)
        idleMain()
        assertEquals("a fresh grant re-reads the phone book", loads + 1, book.loads)
    }

    // ---- Check these apps ----

    @Test fun appsPageComesJustBeforeAllSetAndShowsEveryPick() {
        fakeInstall("com.grofers.customerapp") // Blinkit
        fakeInstall("com.olacabs.customer")
        val model = model(SetupPage.APPS, people = 1)
        assertEquals(SetupPage.HANDOVER, model.setupPlan[model.setupPlan.indexOf(SetupPage.APPS) + 1])
        child(model)
        compose.waitForIdle()
        compose.onNodeWithText("Check these apps").assertIsDisplayed()
        compose.onNodeWithTag("apps_status_grocery").assertTextContains("✓ Blinkit")
        // Nothing installed for medicines: says what will happen, and offers the top app.
        compose.onNodeWithTag("apps_status_medicine").assertTextContains("No app on this phone. Nexus will search nearby on Maps.")
        compose.onNodeWithTag("apps_install_medicine").performScrollTo().assertTextContains("Install Tata 1mg")
        compose.onNodeWithTag("apps_status_home_service").assertTextContains("No app on this phone, so this button stays hidden.")
        compose.onNodeWithTag("apps_install_home_service").performScrollTo().performClick()
        val play = nextStartedIntent()!!
        assertEquals(Intent.ACTION_VIEW, play.action)
        assertTrue(play.dataString!!.contains("com.urbanclap.urbanclap"))
    }

    @Test fun changeUsesTheSamePickerAndLooksRightSavesThePicks() {
        fakeInstall("com.grofers.customerapp")
        fakeInstall("com.zeptoconsumerapp")
        val model = model(SetupPage.APPS, people = 1)
        child(model)
        compose.waitForIdle()
        assertEquals("com.grofers.customerapp", model.setupServices[Need.GROCERY.key])
        compose.onNodeWithTag("apps_change_grocery").performScrollTo().performClick()
        compose.onNodeWithTag("picker_grocery").performScrollTo().performClick()
        compose.onNodeWithText("Zepto").performClick()
        compose.waitForIdle()
        assertEquals("com.zeptoconsumerapp", model.setupServices[Need.GROCERY.key])
        compose.onNodeWithTag("apps_status_grocery").assertTextContains("✓ Zepto")

        compose.onNodeWithTag("apps_ok").performScrollTo().performClick()
        compose.onNodeWithText("All set").assertIsDisplayed()
        model.setupLanguage = "en"
        model.finishSetup(dev.pankajkhannade.nexus.COUNTRIES.first { it.code == "IN" })
        idleMain()
        assertEquals("com.zeptoconsumerapp", model.saved.services[Need.GROCERY.key])
        assertEquals("", model.saved.services[Need.MEDICINE.key])
    }

    @Test fun anAppInstalledFromThePageIsPickedWhenTheChildComesBack() {
        val model = model(SetupPage.APPS, people = 1)
        model.ensureSetupPicks { false }
        assertEquals("", model.setupServices[Need.GROCERY.key])
        model.pickSetupService(Need.DOCTOR, "com.apollo.patientapp")
        model.ensureSetupPicks { it == "com.grofers.customerapp" || it == "com.practo.fabric" }
        assertEquals("com.grofers.customerapp", model.setupServices[Need.GROCERY.key])
        assertEquals("the child's own pick is kept", "com.apollo.patientapp", model.setupServices[Need.DOCTOR.key])
        assertNull(model.setupServices["emergency"])
    }
}
