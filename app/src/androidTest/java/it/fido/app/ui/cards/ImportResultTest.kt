package it.fido.app.ui.cards

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import it.fido.app.FidoApplication
import it.fido.app.MainActivity
import it.fido.app.data.AddResult
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.code.TAG_CODE
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Esito dell'importazione che sopravvive alla ricreazione dell'Activity, ritorno dall'apertura
 * di una carta e finestra con molti problemi. Le carte create sono rimosse in [cleanUp]
 * per codice, con un prefisso univoco per ogni test.
 */
@RunWith(AndroidJUnit4::class)
class ImportResultTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = (context.applicationContext as FidoApplication).repository
    private val scenarios = mutableListOf<ActivityScenario<*>>()
    private val importFiles = mutableListOf<File>()
    private val codePrefixes = mutableListOf<String>()
    private var intentsOn = false

    @After
    fun cleanUp() {
        scenarios.forEach { it.close() }
        scenarios.clear()
        if (intentsOn) Intents.release()
        intentsOn = false
        importFiles.forEach { it.delete() }
        importFiles.clear()
        runBlocking {
            val mine = repository.cards.first().filter { card -> codePrefixes.any { card.code.startsWith(it) } }
            mine.forEach { repository.delete(it.id) }
        }
        codePrefixes.clear()
    }

    @Test
    fun resultStaysVisibleAfterRecreate() {
        val prefix = newPrefix()
        val file = writeImportFile(
            """[{"name":"Ric A","code":"${prefix}A"},{"name":"Ric B","code":"${prefix}B"},{"name":"Senza codice"}]""",
        )
        initIntents()
        stubFilePicker(file)
        val scenario = launchMain()

        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_ACTION).performClick()
        waitForNode(hasText("2 carte importate"))
        scenario.recreate()

        waitForNode(hasText("2 carte importate"))
        composeRule.onNodeWithTag(TAG_IMPORT_RESULT).assertIsDisplayed()
    }

    @Test
    fun importCompletesWhenActivityIsRecreatedDuringIt() {
        val prefix = newPrefix()
        val entries = (1..2_000).joinToString(prefix = "[", postfix = "]") {
            """{"name":"Lungo $it","code":"${prefix}$it"}"""
        }
        val file = writeImportFile(entries)
        initIntents()
        stubFilePicker(file)
        val scenario = launchMain()

        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_ACTION).performClick()
        // La ricreazione arriva mentre il file è in lavorazione.
        scenario.recreate()

        waitForNode(hasText("2000 carte importate"), timeoutMs = 60_000)
    }

    @Test
    fun backFromOpenedCardReturnsToTheList() {
        val name = "Indietro ${newPrefix()}"
        addCard(name)
        launchMain()
        waitForNode(hasText(name))

        composeRule.onNodeWithText(name).performClick()
        waitForNode(hasTestTag(TAG_CODE))
        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressBack()

        // Dall'elenco, Indietro deve riportare all'elenco, non alla home. Il nome compare anche nella
        // schermata del codice: si controllano il contenitore dell'elenco e l'assenza del codice.
        waitUntilGone(hasTestTag(TAG_CODE))
        waitForNode(hasTestTag(TAG_CARDS_LIST))
        composeRule.onNodeWithText(name).assertIsDisplayed()
    }

    @Test
    fun importWithFiveHundredProblemsScrollsAndCloses() {
        val json = (1..500).joinToString(prefix = "[", postfix = "]") { """{"name":"Voce $it"}""" }
        val file = writeImportFile(json)
        initIntents()
        stubFilePicker(file)
        launchMain()

        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_ACTION).performClick()
        waitForNode(hasText("500 voci non importate"))
        composeRule.onNodeWithTag(TAG_IMPORT_PROBLEMS).performScrollToIndex(499)
        composeRule.onNodeWithText("Voce 500 (Voce 500): manca il codice").assertIsDisplayed()

        composeRule.onNodeWithTag(TAG_IMPORT_RESULT_CLOSE).performClick()
        waitUntilGone(hasTestTag(TAG_IMPORT_RESULT))
    }

    // --- helper ---

    private fun newPrefix(): String {
        val prefix = "RIS-${UUID.randomUUID().toString().take(8)}-"
        codePrefixes += prefix
        return prefix
    }

    private fun addCard(name: String) {
        val code = "${newPrefix()}X"
        val result = runBlocking { repository.add(name, code, CodeFormat.CODE_128) }
        check(result is AddResult.Added) { "Carta di test non creata: $result" }
    }

    private fun initIntents() {
        Intents.init()
        intentsOn = true
    }

    private fun launchMain(): ActivityScenario<MainActivity> =
        ActivityScenario.launch(MainActivity::class.java).also { scenarios += it }

    private fun stubFilePicker(file: File) {
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().setData(Uri.fromFile(file))))
    }

    private fun writeImportFile(json: String): File {
        val file = File(context.cacheDir, "fido-test-result-${UUID.randomUUID()}.json")
        file.writeText(json, Charsets.UTF_8)
        importFiles += file
        return file
    }

    private fun waitForNode(matcher: SemanticsMatcher, timeoutMs: Long = TIMEOUT_MS) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (composeRule.onAllNodes(matcher).fetchSemanticsNodes().isEmpty()) {
            check(System.currentTimeMillis() < deadline) { "Nodo non comparso in tempo: $matcher" }
            composeRule.waitForIdle()
            Thread.sleep(POLL_MS)
        }
    }

    private fun waitUntilGone(matcher: SemanticsMatcher) {
        val deadline = System.currentTimeMillis() + TIMEOUT_MS
        while (composeRule.onAllNodes(matcher).fetchSemanticsNodes().isNotEmpty()) {
            check(System.currentTimeMillis() < deadline) { "Nodo ancora presente: $matcher" }
            composeRule.waitForIdle()
            Thread.sleep(POLL_MS)
        }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
        const val POLL_MS = 100L
    }
}
