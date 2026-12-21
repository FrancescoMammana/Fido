package it.fido.app.ui.color

import android.content.Intent
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.AnrDismissRule
import it.fido.app.TEST_TIMEOUT_MS
import it.fido.app.TestCards
import it.fido.app.appRepository
import it.fido.app.domain.TileColors
import it.fido.app.ui.code.CodeActivity
import it.fido.app.ui.code.TAG_COLOR
import it.fido.app.waitForNode
import it.fido.app.waitUntilClosed
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Colore di una carta salvata: dalla schermata del codice si apre la scelta, «Salva» scrive il colore,
 * «Automatico» lo toglie. Carte con nomi univoci, cancellate alla fine.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CardColorActivityTest {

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
    fun colorButtonOnTheCodeScreenOpensTheChoice() {
        val card = cards.add(name = "Colore ${cards.newPrefix()}", code = cards.newPrefix("COL") + "01")
        launch(CodeActivity.intent(context, card.id))

        composeRule.waitForNode(hasTestTag(TAG_COLOR))
        composeRule.onNodeWithTag(TAG_COLOR).performClick()

        composeRule.waitForNode(hasTestTag(TAG_COLOR_PREVIEW))
    }

    @Test
    fun chosenColorIsSavedAndAutomaticRemovesIt() {
        val card = cards.add(name = "Colore ${cards.newPrefix()}", code = cards.newPrefix("COL") + "02")
        val red = TileColors.PALETTE[3]

        val first = launch(CardColorActivity.intent(context, card.id))
        composeRule.waitForNode(hasTestTag(colorTag(red)))
        composeRule.onNodeWithTag(colorTag(red)).performClick()
        composeRule.onNodeWithTag(CardColorActivity.TAG_SAVE).performClick()
        composeRule.waitUntilClosed(first)
        waitForColor(card.id, red)

        val second = launch(CardColorActivity.intent(context, card.id))
        composeRule.waitForNode(hasTestTag(TAG_COLOR_AUTO))
        composeRule.onNodeWithTag(TAG_COLOR_AUTO).performClick()
        composeRule.onNodeWithTag(CardColorActivity.TAG_SAVE).performClick()
        composeRule.waitUntilClosed(second)
        waitForColor(card.id, null)
        assertNull(runBlocking { repository.get(card.id) }?.color)
    }

    private fun launch(intent: Intent): ActivityScenario<*> =
        ActivityScenario.launch<android.app.Activity>(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)).also { scenarios += it }

    /** Il salvataggio gira in background: si attende che il repository lo mostri. */
    private fun waitForColor(cardId: Long, expected: Int?) {
        composeRule.waitUntil(TEST_TIMEOUT_MS) { runBlocking { repository.get(cardId) }?.color == expected }
        assertEquals(expected, runBlocking { repository.get(cardId) }?.color)
    }
}
