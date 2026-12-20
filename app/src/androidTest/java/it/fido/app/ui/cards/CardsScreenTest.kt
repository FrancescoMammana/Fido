package it.fido.app.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.theme.FidoTheme
import org.junit.Rule
import org.junit.Test

/**
 * Schermata principale senza ViewModel: lo stato viene passato direttamente, così lo stato
 * vuoto non dipende dalle carte presenti sull'emulatore.
 */
class CardsScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val esselunga = Card(id = 1, name = "Esselunga", code = "4006381333931", format = CodeFormat.EAN_13)

    @Test
    fun emptyStateIsShownWithImportButtonWhenThereAreNoCards() {
        composeRule.setContent {
            FidoTheme { screen(cards = emptyList()) }
        }

        composeRule.onNodeWithTag(TAG_CARDS_EMPTY).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithText("Importa da file").assertIsDisplayed()
    }

    @Test
    fun emptyStateOffersAddCardAndImport() {
        var added = false
        composeRule.setContent {
            FidoTheme { screen(cards = emptyList(), onAdd = { added = true }) }
        }

        composeRule.onNodeWithTag(TAG_CARDS_ADD_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_BUTTON).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_CARDS_ADD_BUTTON).performClick()
        check(added) { "Il pulsante «Aggiungi una carta» non chiama onAdd" }
    }

    @Test
    fun addButtonIsShownNextToTheListWhenThereAreCards() {
        var added = false
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga), onAdd = { added = true }) }
        }

        composeRule.onNodeWithTag(TAG_CARDS_ADD_FAB).assertIsDisplayed()
        composeRule.onAllNodes(hasTestTag(TAG_CARDS_ADD_BUTTON)).assertCountEquals(0)
        composeRule.onNodeWithTag(TAG_CARDS_ADD_FAB).performClick()
        check(added) { "Il pulsante «Aggiungi» non chiama onAdd" }
    }

    @Test
    fun nothingIsShownBeforeTheFirstLoadEnds() {
        composeRule.setContent {
            FidoTheme { screen(cards = null) }
        }

        composeRule.onAllNodes(hasTestTag(TAG_CARDS_EMPTY)).assertCountEquals(0)
        composeRule.onAllNodes(hasTestTag(TAG_CARDS_LIST)).assertCountEquals(0)
    }

    @Test
    fun importButtonIsDisabledWhileImporting() {
        composeRule.setContent {
            FidoTheme { screen(cards = emptyList(), importState = ImportUiState(running = true)) }
        }

        composeRule.onNodeWithTag(TAG_CARDS_IMPORTING).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_BUTTON).assertIsNotEnabled()
        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_ACTION).assertIsNotEnabled()
    }

    @Test
    fun rowShowsNameCodeAndDescriptiveDeleteButton() {
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga)) }
        }

        composeRule.onNodeWithText("Esselunga").assertIsDisplayed()
        composeRule.onNodeWithText("4006381333931").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Elimina Esselunga").assertIsDisplayed()
    }

    @Test
    fun deleteButtonAndRowReportTheRightCard() {
        var deleted: Card? = null
        var opened: Card? = null
        composeRule.setContent {
            FidoTheme {
                screen(
                    cards = listOf(esselunga),
                    onOpen = { opened = it },
                    onDelete = { deleted = it },
                )
            }
        }

        composeRule.onNodeWithContentDescription("Elimina Esselunga").performClick()
        composeRule.onNodeWithTag(TAG_CARD_ROW).performClick()

        check(deleted == esselunga) { "Cancellazione riferita alla carta sbagliata: $deleted" }
        check(opened == esselunga) { "Apertura riferita alla carta sbagliata: $opened" }
    }

    @Composable
    private fun screen(
        cards: List<Card>?,
        importState: ImportUiState = ImportUiState(),
        onAdd: () -> Unit = {},
        onOpen: (Card) -> Unit = {},
        onDelete: (Card) -> Unit = {},
    ) = CardsScreen(
        cards = cards,
        importState = importState,
        onImport = {},
        onAdd = onAdd,
        onOpen = onOpen,
        onDelete = onDelete,
        onDismissResult = {},
    )
}
