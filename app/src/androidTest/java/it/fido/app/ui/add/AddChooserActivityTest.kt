package it.fido.app.ui.add

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.AnrDismissRule
import it.fido.app.R
import it.fido.app.waitForNode
import it.fido.app.ui.scan.ScanActivity
import it.fido.app.waitUntilClosed
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Scelta del modo di aggiunta: le due possibilità, la fotocamera disabilitata, il passaggio al modulo
 * a mano e l'annullamento. Il modulo non si apre davvero: l'intent verso [AddCardActivity] viene simulato.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class AddChooserActivityTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val scenarios = mutableListOf<ActivityScenario<*>>()
    private var intentsOn = false

    @After
    fun cleanUp() {
        scenarios.forEach { it.close() }
        scenarios.clear()
        if (intentsOn) Intents.release()
        intentsOn = false
    }

    @Test
    fun showsBothWaysWithTheCameraEnabled() {
        launchChooser()
        composeRule.waitForNode(hasTestTag(AddChooserActivity.TAG_MANUAL))

        composeRule.onNodeWithTag(AddChooserActivity.TAG_CAMERA).assertIsEnabled()
        composeRule.onNodeWithTag(AddChooserActivity.TAG_MANUAL).assertIsEnabled()
        composeRule.onNodeWithTag(AddChooserActivity.TAG_PHOTO).assertIsEnabled()
        composeRule.onNodeWithText(context.getString(R.string.chooser_camera)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.chooser_photo)).assertIsDisplayed()
    }

    @Test
    fun cameraChoiceOpensTheScanAndClosesTheChooser() {
        initIntents()
        intending(hasComponent(ScanActivity::class.java.name))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        val scenario = launchChooser()
        composeRule.waitForNode(hasTestTag(AddChooserActivity.TAG_CAMERA))

        composeRule.onNodeWithTag(AddChooserActivity.TAG_CAMERA).performClick()

        intended(hasComponent(ScanActivity::class.java.name))
        composeRule.waitUntilClosed(scenario)
    }

    @Test
    fun photoChoiceOpensThePhotoReaderAndClosesTheChooser() {
        initIntents()
        intending(hasComponent(PhotoAddActivity::class.java.name))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        val scenario = launchChooser()
        composeRule.waitForNode(hasTestTag(AddChooserActivity.TAG_PHOTO))

        composeRule.onNodeWithTag(AddChooserActivity.TAG_PHOTO).performClick()

        intended(hasComponent(PhotoAddActivity::class.java.name))
        composeRule.waitUntilClosed(scenario)
    }

    @Test
    fun manualChoiceOpensTheFormAndClosesTheChooser() {
        initIntents()
        intending(hasComponent(AddCardActivity::class.java.name))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        val scenario = launchChooser()
        composeRule.waitForNode(hasTestTag(AddChooserActivity.TAG_MANUAL))

        composeRule.onNodeWithTag(AddChooserActivity.TAG_MANUAL).performClick()

        intended(hasComponent(AddCardActivity::class.java.name))
        composeRule.waitUntilClosed(scenario)
    }

    @Test
    fun cancelClosesTheChooserWithoutOpeningTheForm() {
        initIntents()
        intending(hasComponent(AddCardActivity::class.java.name))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        val scenario = launchChooser()
        composeRule.waitForNode(hasTestTag(AddChooserActivity.TAG_MANUAL))

        composeRule.onNodeWithText(context.getString(R.string.add_cancel)).performClick()

        composeRule.waitUntilClosed(scenario)
        val formOpened = Intents.getIntents().any { it.component?.className == AddCardActivity::class.java.name }
        check(!formOpened) { "Il modulo non doveva aprirsi" }
    }

    private fun initIntents() {
        Intents.init()
        intentsOn = true
    }

    private fun launchChooser(): ActivityScenario<AddChooserActivity> =
        ActivityScenario.launch<AddChooserActivity>(AddChooserActivity.intent(context)).also { scenarios += it }
}
