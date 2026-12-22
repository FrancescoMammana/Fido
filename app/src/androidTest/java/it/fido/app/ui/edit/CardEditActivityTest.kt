package it.fido.app.ui.edit

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.AnrDismissRule
import it.fido.app.TEST_TIMEOUT_MS
import it.fido.app.TestCards
import it.fido.app.appRepository
import it.fido.app.domain.LogoChoice
import it.fido.app.domain.TileColors
import it.fido.app.ui.code.CodeActivity
import it.fido.app.ui.code.TAG_EDIT
import it.fido.app.ui.color.TAG_COLOR_AUTO
import it.fido.app.ui.color.TAG_COLOR_PREVIEW
import it.fido.app.ui.color.colorTag
import it.fido.app.waitForNode
import it.fido.app.waitUntilClosed
import it.fido.app.waitUntilGone
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Modifica di una carta salvata: dalla schermata del codice si apre «Modifica», «Salva» scrive nome,
 * logo e colore, «Automatico» toglie il colore. Carte con nomi univoci, cancellate alla fine.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardEditActivityTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = appRepository()
    private val cards = TestCards(repository)
    private val scenarios = mutableListOf<ActivityScenario<*>>()

    @After
    fun cleanUp() {
        scenarios.forEach { it.close() }
        scenarios.clear()
        cards.cleanUp()
    }

    @Test
    fun editButtonOnTheCodeScreenOpensTheEditScreen() {
        val card = cards.add(name = "Modifica ${cards.newPrefix()}", code = cards.newPrefix("MOD") + "01")
        launch(CodeActivity.intent(context, card.id))

        composeRule.waitForNode(hasTestTag(TAG_EDIT))
        composeRule.onNodeWithTag(TAG_EDIT).performClick()

        composeRule.waitForNode(hasTestTag(TAG_COLOR_PREVIEW))
    }

    @Test
    fun chosenColorIsSavedAndAutomaticRemovesIt() {
        val card = cards.add(name = "Colore ${cards.newPrefix()}", code = cards.newPrefix("COL") + "02")
        val red = TileColors.PALETTE[3]

        val first = launch(CardEditActivity.intent(context, card.id))
        composeRule.waitForNode(hasTestTag(colorTag(red)))
        composeRule.onNodeWithTag(colorTag(red)).performScrollTo().performClick()
        composeRule.onNodeWithTag(CardEditActivity.TAG_SAVE).performClick()
        composeRule.waitUntilClosed(first)
        waitFor { runBlocking { repository.get(card.id) }?.color == red }

        val second = launch(CardEditActivity.intent(context, card.id))
        composeRule.waitForNode(hasTestTag(TAG_COLOR_AUTO))
        composeRule.onNodeWithTag(TAG_COLOR_AUTO).performScrollTo().performClick()
        composeRule.onNodeWithTag(CardEditActivity.TAG_SAVE).performClick()
        composeRule.waitUntilClosed(second)
        waitFor { runBlocking { repository.get(card.id) }?.color == null }
        assertNull(runBlocking { repository.get(card.id) }?.color)
    }

    @Test
    fun nameAndChosenLogoAreSaved() {
        val card = cards.add(name = "Modifica ${cards.newPrefix()}", code = cards.newPrefix("MOD") + "03")
        val newName = "Spesa ${cards.newPrefix()}"
        val coop = logoOptionTag(LogoChoice.Chain("coop"))

        val scenario = launch(CardEditActivity.intent(context, card.id))
        composeRule.waitForNode(hasTestTag(CardEditActivity.TAG_NAME))
        composeRule.onNodeWithTag(CardEditActivity.TAG_NAME).performTextClearance()
        composeRule.onNodeWithTag(CardEditActivity.TAG_NAME).performTextInput(newName)
        composeRule.onNodeWithTag(CardEditActivity.TAG_LOGO).performScrollTo().performClick()
        composeRule.waitForNode(hasTestTag(TAG_LOGO_SEARCH))
        // L'elenco è pigro: si cerca la catena, poi si tocca la voce che compare.
        composeRule.onNodeWithTag(TAG_LOGO_SEARCH).performTextInput("coop")
        composeRule.waitForNode(hasTestTag(coop))
        composeRule.onNodeWithTag(coop).performClick()
        composeRule.onNodeWithTag(CardEditActivity.TAG_SAVE).performClick()
        composeRule.waitUntilClosed(scenario)

        waitFor {
            val saved = runBlocking { repository.get(card.id) }
            saved?.name == newName && saved.logo == LogoChoice.Chain("coop")
        }
    }

    @Test
    fun emptyNameDisablesSave() {
        val card = cards.add(name = "Modifica ${cards.newPrefix()}", code = cards.newPrefix("MOD") + "04")
        launch(CardEditActivity.intent(context, card.id))

        composeRule.waitForNode(hasTestTag(CardEditActivity.TAG_NAME))
        composeRule.onNodeWithTag(CardEditActivity.TAG_NAME).performTextClearance()

        composeRule.onNodeWithTag(CardEditActivity.TAG_SAVE).assertIsNotEnabled()
        assertEquals(card.name, runBlocking { repository.get(card.id) }?.name)
    }

    @Test
    fun hiddenLogoNoteFollowsTheColorAndGoesAwayWithAutomaticColor() {
        // Catena riconosciuta con colore salvato: il logo automatico è nascosto e la schermata lo dice.
        val card = cards.add(name = "Esselunga ${cards.newPrefix()}", code = cards.newPrefix("MOD") + "05")
        runBlocking { repository.updateAppearance(card.id, card.name, TileColors.PALETTE[3], LogoChoice.Automatic) }

        launch(CardEditActivity.intent(context, card.id))
        composeRule.waitForNode(hasTestTag(CardEditActivity.TAG_LOGO_HIDDEN))

        composeRule.onNodeWithTag(TAG_COLOR_AUTO).performScrollTo().performClick()
        composeRule.waitUntilGone(hasTestTag(CardEditActivity.TAG_LOGO_HIDDEN))
        composeRule.onNodeWithTag(CardEditActivity.TAG_SAVE).performClick()

        waitFor { runBlocking { repository.get(card.id) }?.color == null }
        assertNull(runBlocking { repository.get(card.id) }?.color)
    }

    private fun launch(intent: Intent): ActivityScenario<*> =
        ActivityScenario.launch<android.app.Activity>(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).also { scenarios += it }

    /** Il salvataggio gira in background: si attende che il repository lo mostri. */
    private fun waitFor(condition: () -> Boolean) {
        composeRule.waitUntil(TEST_TIMEOUT_MS) { condition() }
    }
}
