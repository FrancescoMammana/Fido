package it.fido.app.ui.code

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.R
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.theme.FidoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Carta il cui codice non si può codificare: il messaggio «codice troppo grande» compare subito, con il numero
 * e i pulsanti visibili e senza sovrapposizioni. La carta non viene salvata: la schermata riceve un [Card] diretto.
 */
@RunWith(AndroidJUnit4::class)
class CodeScreenMessageTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun uncodableCodeShowsTheMessageNumberAndButtons() {
        // Lettere in un EAN-13: non codificabile, quindi nessun Fit.
        val card = Card(id = 1, name = "Prova", code = "ABCDEFGHIJKLM", format = CodeFormat.EAN_13)
        val message = InstrumentationRegistry.getInstrumentation().targetContext.getString(R.string.code_too_large)
        composeRule.setContent {
            FidoTheme {
                CodeScreen(card = card, onClose = {}, onDelete = {})
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithText(message).assertIsDisplayed()
        composeRule.onNodeWithText(card.code).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_FORMAT).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_EDIT).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_DELETE).assertIsDisplayed()
    }
}
