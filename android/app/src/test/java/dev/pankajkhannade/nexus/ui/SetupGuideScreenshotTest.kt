package dev.pankajkhannade.nexus.ui

import android.Manifest
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollTo
import com.github.takahirom.roborazzi.captureRoboImage
import dev.pankajkhannade.nexus.ContactNotFoundScreen
import dev.pankajkhannade.nexus.FakeContacts
import dev.pankajkhannade.nexus.NexusTheme
import dev.pankajkhannade.nexus.NexusViewModel
import dev.pankajkhannade.nexus.PhoneContact
import dev.pankajkhannade.nexus.SetupFlow
import dev.pankajkhannade.nexus.SetupPage
import dev.pankajkhannade.nexus.UiMode
import kotlinx.coroutines.Dispatchers
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 5 Dec 2026 setup guide goldens (small phone, Marathi first): phone-book suggestions on the Family step,
 * the "Check these apps" page, and the phone-book-refused screen.
 * Record: ./gradlew :app:recordRoborazziDebug   Verify: ./gradlew :app:verifyRoborazziDebug
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w360dp-h640dp-xhdpi")
class SetupGuideScreenshotTest {
    @get:Rule val compose = createComposeRule()

    @After fun resetFont() = RuntimeEnvironment.setFontScale(1f)

    private fun shot(name: String) = compose.onRoot().captureRoboImage("src/test/roborazzi/setup5dec/$name.png")

    private val book = FakeContacts(
        contacts = listOf(
            PhoneContact("1", "Pankaj Son", listOf("98220 22222")),
            PhoneContact("2", "प्रिया", listOf("98220 33333"), starred = true),
            PhoneContact("3", "Aai", listOf("98220 11111")),
            PhoneContact("4", "Sunil Kaka Pune", listOf("98220 44444")),
            PhoneContact("5", "Kamal", listOf("98220 88888")),
        ),
    )

    private fun setup(page: SetupPage, granted: Boolean = true, scale: Float = 1f): NexusViewModel {
        RuntimeEnvironment.setFontScale(scale)
        if (granted) shadowOf(app).grantPermissions(Manifest.permission.READ_CONTACTS)
        book.granted = granted
        val model = newModel(people = 0, home = "Shivaji Nagar, Pune")
        model.contacts = book
        model.io = Dispatchers.Unconfined
        model.setupHome = "Shivaji Nagar, Pune 411005"
        model.planSetup(micGranted = false, callGranted = false)
        model.setupStep = model.setupPlan.indexOf(page)
        compose.setContent { NexusTheme(mode = UiMode.Child) { SetupFlow(model) } }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        return model
    }

    @Config(qualifiers = "+mr") @Test fun family_ask_mr() { setup(SetupPage.FAMILY, granted = false); shot("setup_family_phone_book_ask_360_mr") }

    @Config(qualifiers = "+mr") @Test fun family_suggestions_mr() {
        setup(SetupPage.FAMILY)
        compose.onNodeWithTag("suggest_1").performScrollTo()
        shot("setup_family_suggestions_360_mr")
    }

    @Config(qualifiers = "+hi") @Test fun family_suggestions_hi() {
        setup(SetupPage.FAMILY)
        compose.onNodeWithTag("suggest_1").performScrollTo()
        shot("setup_family_suggestions_360_hi")
    }

    private fun apps(name: String, scale: Float = 1f, scrollTo: String? = null) {
        fakeInstall("com.grofers.customerapp")
        fakeInstall("com.olacabs.customer")
        fakeInstall("com.practo.fabric")
        setup(SetupPage.APPS, scale = scale)
        scrollTo?.let { compose.onNodeWithTag(it).performScrollTo() }
        shot(name)
    }

    @Config(qualifiers = "+mr") @Test fun apps_mr() = apps("setup_apps_360_mr")
    @Config(qualifiers = "+mr") @Test fun apps_mr_bottom() = apps("setup_apps_360_mr_bottom", scrollTo = "apps_ok")
    @Config(qualifiers = "+hi") @Test fun apps_hi() = apps("setup_apps_360_hi")
    @Test fun apps_en() = apps("setup_apps_360_en")
    @Config(qualifiers = "+mr") @Test fun apps_mr_fs20() = apps("setup_apps_360_mr_fs20", 2f)

    @Config(qualifiers = "+mr") @Test fun no_access_mr() {
        val model = newModel(people = 1)
        compose.setParent { ContactNotFoundScreen(model, "सुनील", onSpeak = {}, noAccess = true) }
        shot("contacts_no_access_360_mr")
    }
}
