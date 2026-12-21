package it.fido.app.ui.scan

import android.Manifest
import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.os.Build
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.AnrDismissRule
import it.fido.app.TEST_POLL_MS
import it.fido.app.TEST_TIMEOUT_MS
import it.fido.app.shellCommand
import it.fido.app.ui.add.AddCardActivity
import it.fido.app.waitForNode
import it.fido.app.waitUntilClosed
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Schermata di scansione con il permesso concesso. La fotocamera può essere presente o no nell'emulatore:
 * i test non dipendono dall'immagine, solo dai controlli sempre disponibili (modulo a mano, chiusura).
 */
@RunWith(AndroidJUnit4::class)
class ScanActivityTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val scenarios = mutableListOf<ActivityScenario<*>>()
    private var intentsOn = false

    @Before
    fun grantCamera() {
        // Concesso direttamente, senza finestra di sistema e senza revocare nulla.
        // Da API 28 con UiAutomation; prima con `pm grant` dalla shell.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.CAMERA)
        } else {
            shellCommand("pm grant ${context.packageName} ${Manifest.permission.CAMERA}")
        }
    }

    @After
    fun cleanUp() {
        scenarios.forEach { it.close() }
        scenarios.clear()
        if (intentsOn) Intents.release()
        intentsOn = false
    }

    @Test
    fun manualButtonOpensTheFormAndCancelKeepsTheScanOpen() {
        initIntents()
        intending(hasComponent(AddCardActivity::class.java.name))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        val scenario = launchScan()
        composeRule.waitForNode(hasTestTag(TAG_SCAN_MANUAL))

        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).performClick()

        intended(hasComponent(AddCardActivity::class.java.name))
        // Annullando il modulo si torna alla scansione, non si esce.
        composeRule.waitForNode(hasTestTag(TAG_SCAN_MANUAL))
        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).assertIsDisplayed()
        check(scenario.state != Lifecycle.State.DESTROYED) { "La scansione si è chiusa dopo l'annullamento" }
    }

    @Test
    fun closeButtonFinishesTheScan() {
        val scenario = launchScan()
        composeRule.waitForNode(hasTestTag(TAG_SCAN_CLOSE))

        composeRule.onNodeWithTag(TAG_SCAN_CLOSE).performClick()

        composeRule.waitUntilClosed(scenario)
    }

    @Test
    fun repeatedRecreateEndsOnTheLiveScanAndNotOnAnError() {
        val scenario = launchScan()
        awaitCameraBound(scenario)

        // Rotazioni di seguito, senza attendere in mezzo: i listener di CameraX arrivano dopo la distruzione.
        repeat(3) { scenario.recreate() }

        awaitCameraBound(scenario)
        composeRule.waitForNode(hasTestTag(TAG_SCAN_GUIDE))
        composeRule.onNodeWithTag(TAG_SCAN_GUIDE).assertIsDisplayed()
        composeRule.onAllNodesWithTag(TAG_SCAN_PANEL).assertCountEquals(0)
    }

    @Test
    fun manualThenCancelReturnsToTheScanWithOneModuleOpened() {
        initIntents()
        intending(hasComponent(AddCardActivity::class.java.name))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        val scenario = launchScan()
        composeRule.waitForNode(hasTestTag(TAG_SCAN_MANUAL))

        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).performClick()

        composeRule.waitForNode(hasTestTag(TAG_SCAN_MANUAL))
        check(scenario.state != Lifecycle.State.DESTROYED) { "La scansione si è chiusa dopo l'annullamento" }
        assertEquals(1, formsOpened())
    }

    private fun formsOpened(): Int =
        Intents.getIntents().count { it.component?.className == AddCardActivity::class.java.name }

    /** Attende che la fotocamera sia agganciata nell'Activity corrente. Fallisce se non lo è in tempo. */
    private fun awaitCameraBound(scenario: ActivityScenario<ScanActivity>) {
        val deadline = System.currentTimeMillis() + TEST_TIMEOUT_MS
        while (!cameraBound(scenario)) {
            check(System.currentTimeMillis() < deadline) { "La fotocamera non si è agganciata in tempo" }
            composeRule.waitForIdle()
            Thread.sleep(TEST_POLL_MS)
        }
    }

    private fun cameraBound(scenario: ActivityScenario<ScanActivity>): Boolean {
        var bound = false
        scenario.onActivity { bound = it.cameraBound }
        return bound
    }

    private fun initIntents() {
        Intents.init()
        intentsOn = true
    }

    private fun launchScan(): ActivityScenario<ScanActivity> =
        ActivityScenario.launch<ScanActivity>(ScanActivity.intent(context)).also { scenarios += it }
}
