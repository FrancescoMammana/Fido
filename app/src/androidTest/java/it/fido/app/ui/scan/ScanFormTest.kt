package it.fido.app.ui.scan

import android.app.Activity
import android.content.Context
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.AnrDismissRule
import it.fido.app.appRepository
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.add.AddCardActivity
import it.fido.app.ui.add.TAG_ADD_CODE
import it.fido.app.ui.add.TAG_ADD_NAME
import it.fido.app.ui.add.TAG_ADD_SAVE
import it.fido.app.ui.add.formatTag
import it.fido.app.waitForNode
import it.fido.app.waitUntilClosed
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Modulo di aggiunta aperto con il codice letto dalla fotocamera: codice e formato sono precompilati,
 * il nome lo scrive l'utente e il salvataggio chiude il modulo con `RESULT_OK`.
 */
@RunWith(AndroidJUnit4::class)
class ScanFormTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = appRepository()
    private val suffix = UUID.randomUUID().toString().take(8)

    @After
    fun cleanUp() {
        runBlocking {
            repository.cards.first()
                .filter { it.name.contains(suffix) }
                .forEach { repository.delete(it.id) }
        }
    }

    @Test
    fun scannedBarcodeIsPrefilledWithItsFormatAndSaved() {
        val code = "4006381333931"
        val name = "Scan EAN $suffix"
        val scenario = ActivityScenario.launchActivityForResult<AddCardActivity>(
            AddCardActivity.intent(context, code = code, format = CodeFormat.EAN_13),
        )
        composeRule.waitForNode(hasText(code))
        composeRule.onNodeWithTag(formatTag(CodeFormat.EAN_13)).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_ADD_CODE).assert(hasText(code))

        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput(name)
        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitUntilClosed(scenario)
        assertEquals(Activity.RESULT_OK, scenario.result.resultCode)
        val saved = savedCards(name).single()
        assertEquals(code, saved.code)
        assertEquals(CodeFormat.EAN_13, saved.format)
    }

    @Test
    fun printedNumberIsPrefilledWithAutomaticFormatAndSaved() {
        val number = "9081726354"
        val name = "Scan numero $suffix"
        val scenario = ActivityScenario.launchActivityForResult<AddCardActivity>(
            AddCardActivity.intent(context, code = number, format = null),
        )
        composeRule.waitForNode(hasText(number))
        composeRule.onNodeWithTag(TAG_ADD_NAME).performTextInput(name)
        composeRule.onNodeWithTag(TAG_ADD_SAVE).performClick()

        composeRule.waitUntilClosed(scenario)
        assertEquals(CodeFormat.CODE_128, savedCards(name).single().format)
    }

    private fun savedCards(name: String) = runBlocking {
        repository.cards.first().filter { it.name == name }
    }
}
