package it.fido.app.ui.cards

import android.app.Activity
import android.app.Instrumentation
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.test.core.app.ActivityScenario
import it.fido.app.AnrDismissRule
import it.fido.app.FocusDiagnosticRule
import it.fido.app.TestCards
import it.fido.app.appRepository
import it.fido.app.waitForNode
import it.fido.app.waitUntilGone
import it.fido.app.waitUntilClosed
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.Intents.intended
import androidx.test.espresso.intent.Intents.intending
import androidx.test.espresso.intent.matcher.IntentMatchers.hasAction
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.FidoApplication
import it.fido.app.MainActivity
import it.fido.app.data.AddResult
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.add.AddChooserActivity
import it.fido.app.ui.code.CodeActivity
import it.fido.app.ui.delete.DeleteCardActivity
import java.io.File
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Elenco nella schermata principale: cancellazione con conferma, apertura del codice e
 * importazione con esito. Usano il repository vero: ogni carta creata viene rimossa in [cleanUp].
 * La scelta del file è simulata con espresso-intents.
 */
@RunWith(AndroidJUnit4::class)
class CardsListFlowTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @get:Rule
    val focusDiagnostic = FocusDiagnosticRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = appRepository()
    private val cards = TestCards(repository)
    private val scenarios = mutableListOf<ActivityScenario<*>>()
    private val importFiles = mutableListOf<File>()
    private var intentsOn = false

    /** Attiva espresso-intents solo nei test che li usano: gli altri lanciano le activity davvero. */
    private fun initIntents() {
        Intents.init()
        intentsOn = true
    }

    @After
    fun cleanUp() {
        scenarios.forEach { it.close() }
        scenarios.clear()
        if (intentsOn) Intents.release()
        intentsOn = false
        importFiles.forEach { it.delete() }
        importFiles.clear()
        // Solo le carte create da questi test: per id e per codice univoco.
        cards.cleanUp()
    }

    @Test
    fun cardAddedToRepositoryAppearsInTheList() {
        val card = addCard("Elenco ${uuid()}")

        launchMain()

        composeRule.waitForNode(hasText(card.name))
        composeRule.onNodeWithText(card.name).assertIsDisplayed()
    }

    @Test
    fun tapOnCardOpensItsCode() {
        initIntents()
        intending(hasComponent(CodeActivity::class.java.name))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        val card = addCard("Apri ${uuid()}")
        launchMain()
        composeRule.waitForNode(hasText(card.name))

        composeRule.onNodeWithText(card.name).performClick()

        intended(hasComponent(CodeActivity::class.java.name))
    }

    @Test
    fun addButtonOpensTheAddChooser() {
        initIntents()
        intending(hasComponent(AddChooserActivity::class.java.name))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null))
        addCard("Aggiungi ${uuid()}")
        launchMain()
        composeRule.waitForNode(hasTestTag(TAG_CARDS_ADD_FAB))

        composeRule.onNodeWithTag(TAG_CARDS_ADD_FAB).performClick()

        intended(hasComponent(AddChooserActivity::class.java.name))
    }

    @Test
    fun deleteFromListIsConfirmedBeforeRemoving() {
        val card = addCard("Elimina ${uuid()}")
        launchMain()
        composeRule.waitForNode(hasText(card.name))

        composeRule.onNodeWithContentDescription("Elimina ${card.name}").performClick()
        composeRule.waitForNode(hasTestTag(DeleteCardActivity.TAG_CONFIRM))
        composeRule.onNodeWithTag(DeleteCardActivity.TAG_CANCEL).performClick()

        composeRule.waitForNode(hasText(card.name))
        assertEquals(card.name, runBlocking { repository.get(card.id)?.name })
    }

    @Test
    fun confirmedDeleteRemovesTheCardFromListAndRepository() {
        val card = addCard("Cancella ${uuid()}")
        launchMain()
        composeRule.waitForNode(hasText(card.name))

        composeRule.onNodeWithContentDescription("Elimina ${card.name}").performClick()
        composeRule.waitForNode(hasTestTag(DeleteCardActivity.TAG_CONFIRM))
        composeRule.onNodeWithTag(DeleteCardActivity.TAG_CONFIRM).performClick()

        composeRule.waitUntilGone(hasText(card.name))
        assertNull(runBlocking { repository.get(card.id) })
    }

    @Test
    fun importFromFileShowsTheResultWithCountsAndProblems() {
        val suffix = uuid()
        val prefix = cards.newPrefix("IMP")
        val codeA = "${prefix}A"
        val codeB = "${prefix}B"
        val file = writeImportFile(
            """[
                {"name":"Import A $suffix","code":"$codeA"},
                {"name":"Import B $suffix","code":"$codeB"},
                {"name":"Senza codice $suffix"}
            ]""",
        )
        initIntents()
        stubFilePicker(file)
        launchMain()

        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_ACTION).performClick()

        composeRule.waitForNode(hasText("2 carte importate"))
        composeRule.onNodeWithText("1 voce non importata").assertIsDisplayed()
        composeRule.onNodeWithText("Voce 3 (Senza codice $suffix): manca il codice").assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_IMPORT_RESULT_CLOSE).performClick()
        composeRule.waitUntilGone(hasTestTag(TAG_IMPORT_RESULT))
    }

    // --- helper ---

    private fun uuid(): String = UUID.randomUUID().toString()

    private fun addCard(name: String): Card = cards.add(name, "LISTA-${uuid()}")

    private fun launchMain() {
        scenarios += ActivityScenario.launch(MainActivity::class.java)
    }

    /** Il selettore di file risponde con [file] senza aprire l'interfaccia del sistema. */
    private fun stubFilePicker(file: File) {
        val data = Intent().setData(Uri.fromFile(file))
        intending(hasAction(Intent.ACTION_OPEN_DOCUMENT))
            .respondWith(Instrumentation.ActivityResult(Activity.RESULT_OK, data))
    }

    private fun writeImportFile(json: String): File {
        val file = File(context.cacheDir, "fido-test-import-${uuid()}.json")
        file.writeText(json, Charsets.UTF_8)
        importFiles += file
        return file
    }

    /** Attende un nodo facendo avanzare il dispatcher di Compose, come negli altri test. */
}
