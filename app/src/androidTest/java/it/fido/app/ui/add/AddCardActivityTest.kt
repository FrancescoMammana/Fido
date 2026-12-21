package it.fido.app.ui.add

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.doubleClick
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.AnrDismissRule
import it.fido.app.MainActivity
import it.fido.app.TestCards
import it.fido.app.appRepository
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.cards.TAG_CARDS_LIST
import it.fido.app.waitForNode
import it.fido.app.waitUntilClosed
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Aggiunta manuale dalla schermata vera. Ogni carta creata dal test ha il nome con il suffisso del
 * test e viene rimossa in [cleanUp]: non tocca le carte dell'utente.
 */
@RunWith(AndroidJUnit4::class)
class AddCardActivityTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = appRepository()
    private val cards = TestCards(repository)
    private val scenarios = mutableListOf<ActivityScenario<*>>()
    private val suffix = UUID.randomUUID().toString().take(8)

    @After
    fun cleanUp() {
        scenarios.forEach { it.close() }
        scenarios.clear()
        runBlocking {
            repository.cards.first()
                .filter { it.name.contains(suffix) }
                .forEach { repository.delete(it.id) }
        }
        cards.cleanUp()
    }

    @Test
    fun validCardIsSavedWithResultOkAndShownInTheList() {
        val name = "Carta $suffix"
        val scenario = launchAdd()
        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput(name)
        composeRule.onNodeWithTag(TAG_ADD_CODE).performTextInput("CODE-$suffix")

        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitUntilClosed(scenario)
        assertEquals(Activity.RESULT_OK, scenario.result.resultCode)
        assertEquals("CODE_128", savedCards(name).single().format.name)

        scenarios += ActivityScenario.launch(MainActivity::class.java)
        composeRule.onNodeWithTag(TAG_CARDS_LIST).performScrollToNode(hasText(name))
        composeRule.onNodeWithText(name).assertIsDisplayed()
    }

    @Test
    fun eanWithWrongCheckDigitIsNotSaved() {
        val name = "Errore $suffix"
        val scenario = launchAdd()
        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput(name)
        composeRule.onNodeWithTag(formatTag(CodeFormat.EAN_13)).performClick()
        composeRule.onNodeWithTag(TAG_ADD_CODE).performTextInput("4006381333932")

        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitForNode(hasText("L'ultima cifra non torna: controlla il numero"))
        composeRule.onAllNodes(hasTestTag(TAG_ADD_PREVIEW)).assertCountEquals(0)
        composeRule.onNodeWithTag(TAG_ADD_SAVE).assertIsDisplayed()
        assertTrue(scenario.state != Lifecycle.State.DESTROYED)
        assertTrue(savedCards(name).isEmpty())
    }

    @Test
    fun emptyNameShowsAnErrorOnlyAfterSaveAndNothingIsSaved() {
        val code = "NOME-$suffix"
        launchAdd()
        composeRule.onAllNodes(hasText(NAME_EMPTY)).assertCountEquals(0)
        composeRule.onNodeWithTag(TAG_ADD_CODE).performTextInput(code)

        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitForNode(hasText(NAME_EMPTY))
        assertTrue(runBlocking { repository.cards.first().none { it.code == code } })
    }

    @Test
    fun duplicateCodeShowsTheNameOfTheExistingCard() {
        val existing = cards.add("Esistente $suffix", "DUP-$suffix")
        launchAdd()
        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput("Nuova $suffix")
        composeRule.onNodeWithTag(TAG_ADD_CODE).performTextInput("DUP-$suffix")

        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitForNode(hasText("Questo codice è già salvato come «${existing.name}»"))
        assertEquals(1, runBlocking { repository.cards.first().count { it.code == "DUP-$suffix" } })
    }

    @Test
    fun qrCodeIsShownInThePreviewAndSavedAsQr() {
        val name = "QR $suffix"
        val scenario = launchAdd()
        composeRule.onNodeWithTag(formatTag(CodeFormat.QR)).performClick()
        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput(name)
        composeRule.onNodeWithTag(TAG_ADD_CODE).performTextInput("FIDO-QR-$suffix")

        composeRule.waitForNode(hasTestTag(TAG_ADD_PREVIEW))
        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitUntilClosed(scenario)
        assertEquals(CodeFormat.QR.name, savedCards(name).single().format.name)
    }

    @Test
    fun codeAndUnknownFormatFromIntentAreShownAndKept() {
        val code = "C39${suffix.uppercase()}"
        val intent = AddCardActivity.intent(context, code = code, format = CodeFormat.CODE_39)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val scenario = launchAdd(intent)
        composeRule.waitForNode(hasTestTag(formatTag(CodeFormat.CODE_39)))
        composeRule.onNodeWithText("Code 39").assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_ADD_CODE).assert(hasText(code))

        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput("Negozio $suffix")
        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitUntilClosed(scenario)
        assertEquals(CodeFormat.CODE_39.name, savedCards("Negozio $suffix").single().format.name)
    }

    @Test
    fun doubleTapOnSaveWritesOneCard() {
        val name = "Doppio $suffix"
        val scenario = launchAdd()
        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput(name)
        composeRule.onNodeWithTag(TAG_ADD_CODE).performTextInput("DBL-$suffix")

        // Due tocchi nello stesso gesto: il secondo arriva prima che il salvataggio finisca.
        composeRule.onNodeWithTag(TAG_ADD_SAVE).performTouchInput { doubleClick() }

        composeRule.waitUntilClosed(scenario)
        assertEquals(1, savedCards(name).size)
    }

    @Test
    fun valuesSurviveRecreateAndSaveWritesOneCard() {
        val name = "Ricrea $suffix"
        val code = "QR-RICREA-$suffix"
        val scenario = launchAdd()
        composeRule.onNodeWithTag(formatTag(CodeFormat.QR)).performClick()
        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput(name)
        composeRule.onNodeWithTag(TAG_ADD_CODE).performTextInput(code)
        composeRule.waitForNode(hasTestTag(TAG_ADD_PREVIEW))

        scenario.recreate()

        composeRule.waitForNode(hasTestTag(TAG_ADD_NAME))
        composeRule.onNodeWithTag(TAG_ADD_NAME).assert(hasText(name))
        composeRule.onNodeWithTag(TAG_ADD_CODE).assert(hasText(code))
        composeRule.onNodeWithTag(formatTag(CodeFormat.QR)).assertIsSelected()

        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitUntilClosed(scenario)
        assertEquals(1, savedCards(name).size)
        assertEquals(CodeFormat.QR, savedCards(name).single().format)
    }

    // --- helper ---

    private fun launchAdd(intent: Intent = AddCardActivity.intent(context)): ActivityScenario<AddCardActivity> {
        val scenario = ActivityScenario.launchActivityForResult<AddCardActivity>(intent)
        scenarios += scenario
        composeRule.waitForNode(hasTestTag(TAG_ADD_NAME))
        return scenario
    }

    private fun savedCards(name: String): List<Card> = runBlocking {
        repository.cards.first().filter { it.name == name }
    }

    private companion object {
        const val NAME_EMPTY = "Inserisci il nome della carta"
    }
}
