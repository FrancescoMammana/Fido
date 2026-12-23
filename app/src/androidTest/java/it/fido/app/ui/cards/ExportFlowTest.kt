package it.fido.app.ui.cards

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertCountEquals
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.AnrDismissRule
import it.fido.app.FocusDiagnosticRule
import it.fido.app.MainActivity
import it.fido.app.TestCards
import it.fido.app.importer.CardImportParser
import it.fido.app.waitForNode
import it.fido.app.waitUntilGone
import java.io.File
import java.util.UUID
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Esportazione dall'app: avviso con «Annulla» e «Continua», selettore simulato, file scritto,
 * esito riuscito e fallito. Le carte di prova hanno un prefisso univoco e vengono rimosse in [cleanUp].
 */
@RunWith(AndroidJUnit4::class)
class ExportFlowTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @get:Rule
    val focusDiagnostic = FocusDiagnosticRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val cards = TestCards()
    private val scenarios = mutableListOf<ActivityScenario<*>>()
    private val files = mutableListOf<File>()
    private var intentsOn = false

    @After
    fun cleanUp() {
        scenarios.forEach { it.close() }
        scenarios.clear()
        if (intentsOn) Intents.release()
        intentsOn = false
        files.forEach { it.delete() }
        files.clear()
        cards.cleanUp()
    }

    @Test
    fun cancelInWarningClosesItWithoutExporting() {
        val name = "Annulla ${UUID.randomUUID()}"
        cards.add(name, "EXP-${UUID.randomUUID()}")
        initIntents()
        launchMain()

        composeRule.openCardsMenuItem(TAG_CARDS_EXPORT_ACTION)
        composeRule.onNodeWithTag(TAG_EXPORT_WARNING).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_EXPORT_WARNING_CANCEL).performClick()

        composeRule.waitUntilGone(hasTestTag(TAG_EXPORT_WARNING))
        composeRule.onAllNodes(hasTestTag(TAG_EXPORT_RESULT)).assertCountEquals(0)
    }

    @Test
    fun exportWritesTheCardsAndReportsTheCount() {
        val name = "Esporta ${UUID.randomUUID()}"
        val card = cards.add(name, "EXP-${UUID.randomUUID()}")
        val target = targetFile()
        initIntents()
        stubCreateDocument(target)
        launchMain()

        composeRule.openCardsMenuItem(TAG_CARDS_EXPORT_ACTION)
        composeRule.onNodeWithTag(TAG_EXPORT_WARNING_CONTINUE).performClick()

        composeRule.waitForNode(hasText("esportat", substring = true))
        composeRule.onNodeWithTag(TAG_EXPORT_RESULT).assertIsDisplayed()
        val exported = CardImportParser.parse(target.readText(Charsets.UTF_8))
        assertTrue(exported.entries.any { it.name == name && it.code == card.code })
    }

    @Test
    fun exportSurvivesRecreateWhileWarningIsOpen() {
        cards.add("Ruota ${UUID.randomUUID()}", "EXP-${UUID.randomUUID()}")
        initIntents()
        val scenario = launchMain()

        composeRule.openCardsMenuItem(TAG_CARDS_EXPORT_ACTION)
        composeRule.onNodeWithTag(TAG_EXPORT_WARNING).assertIsDisplayed()
        scenario.recreate()

        composeRule.waitForNode(hasTestTag(TAG_EXPORT_WARNING))
        composeRule.onNodeWithTag(TAG_EXPORT_WARNING_CANCEL).performClick()
        composeRule.waitUntilGone(hasTestTag(TAG_EXPORT_WARNING))
    }

    @Test
    fun unwritableFileShowsAnErrorAndTheAppStaysOpen() {
        cards.add("Errore ${UUID.randomUUID()}", "EXP-${UUID.randomUUID()}")
        val missingFolder = File(context.cacheDir, "cartella-inesistente-${UUID.randomUUID()}/carte.json")
        initIntents()
        stubCreateDocument(missingFolder)
        val scenario = launchMain()

        composeRule.openCardsMenuItem(TAG_CARDS_EXPORT_ACTION)
        composeRule.onNodeWithTag(TAG_EXPORT_WARNING_CONTINUE).performClick()

        composeRule.waitForNode(hasText("Il file scelto non si può aprire per scrivere", substring = true))
        composeRule.onNodeWithTag(TAG_EXPORT_RESULT_CLOSE).performClick()
        composeRule.waitUntilGone(hasTestTag(TAG_EXPORT_RESULT))
        assertEquals(androidx.lifecycle.Lifecycle.State.RESUMED, scenario.state)
    }

    // --- helper ---

    private fun initIntents() {
        Intents.init()
        intentsOn = true
    }

    private fun launchMain(): ActivityScenario<MainActivity> =
        ActivityScenario.launch(MainActivity::class.java).also { scenarios += it }

    private fun targetFile(): File = File(context.cacheDir, "fido-test-export-${UUID.randomUUID()}.json").also { files += it }

    /** Il selettore «Salva con nome» risponde con [file] senza aprire l'interfaccia del sistema. */
    private fun stubCreateDocument(file: File) {
        intending(hasAction(Intent.ACTION_CREATE_DOCUMENT))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file))))
    }
}
