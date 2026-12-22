package it.fido.app.ui.cards

import androidx.compose.runtime.Composable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performCustomAccessibilityActionWithLabel
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import it.fido.app.AnrDismissRule
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.importer.ExportFailure
import it.fido.app.ui.logoTag
import it.fido.app.ui.theme.FidoTheme
import org.junit.Rule
import org.junit.Test

/**
 * Schermata principale senza ViewModel: lo stato viene passato direttamente, così lo stato
 * vuoto non dipende dalle carte presenti sull'emulatore.
 */
@OptIn(ExperimentalTestApi::class)
class CardsScreenTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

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
        composeRule.onNodeWithTag(TAG_CARDS_MENU).performClick()
        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_ACTION).assertIsNotEnabled()
        composeRule.onNodeWithTag(TAG_CARDS_EXPORT_ACTION).assertIsNotEnabled()
    }

    @Test
    fun exportIsDisabledWithoutCards() {
        composeRule.setContent {
            FidoTheme { screen(cards = emptyList()) }
        }

        composeRule.onNodeWithTag(TAG_CARDS_MENU).performClick()
        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_ACTION).assertIsEnabled()
        composeRule.onNodeWithTag(TAG_CARDS_EXPORT_ACTION).assertIsNotEnabled()
    }

    @Test
    fun exportIsEnabledWithCardsAndStartsTheWarning() {
        var requested = false
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga), onRequestExport = { requested = true }) }
        }

        composeRule.onNodeWithTag(TAG_CARDS_MENU).performClick()
        composeRule.onNodeWithTag(TAG_CARDS_EXPORT_ACTION).assertIsEnabled().performClick()
        check(requested) { "La voce «Esporta carte» non chiama onRequestExport" }
    }

    @Test
    fun menuItemsAreDisabledWhileExporting() {
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga), exportState = ExportUiState(running = true)) }
        }

        composeRule.onNodeWithTag(TAG_CARDS_EXPORTING).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_CARDS_MENU).performClick()
        composeRule.onNodeWithTag(TAG_CARDS_IMPORT_ACTION).assertIsNotEnabled()
        composeRule.onNodeWithTag(TAG_CARDS_EXPORT_ACTION).assertIsNotEnabled()
    }

    @Test
    fun exportWarningOffersCancelAndContinue() {
        var cancelled = false
        var continued = false
        composeRule.setContent {
            FidoTheme {
                screen(
                    cards = listOf(esselunga),
                    exportState = ExportUiState(warningOpen = true),
                    onExportCancel = { cancelled = true },
                    onExportContinue = { continued = true },
                )
            }
        }

        composeRule.onNodeWithTag(TAG_EXPORT_WARNING).assertIsDisplayed()
        composeRule.onNodeWithText("non è protetto da password", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_EXPORT_WARNING_CANCEL).performClick()
        check(cancelled) { "«Annulla» non chiama onExportCancel" }
        composeRule.onNodeWithTag(TAG_EXPORT_WARNING_CONTINUE).performClick()
        check(continued) { "«Continua» non chiama onExportContinue" }
    }

    @Test
    fun exportSuccessShowsTheNumberOfCards() {
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga), exportState = ExportUiState(outcome = ExportOutcome.Finished(3))) }
        }

        composeRule.onNodeWithTag(TAG_EXPORT_RESULT).assertIsDisplayed()
        composeRule.onNodeWithText("3 carte esportate").assertIsDisplayed()
    }

    @Test
    fun exportFailureSaysTheFileIsIncomplete() {
        var dismissed = false
        composeRule.setContent {
            FidoTheme {
                screen(
                    cards = listOf(esselunga),
                    exportState = ExportUiState(outcome = ExportOutcome.Failed(ExportFailure.WRITE_ERROR)),
                    onDismissExportResult = { dismissed = true },
                )
            }
        }

        composeRule.onNodeWithText("Il file non è completo", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_EXPORT_RESULT_CLOSE).performClick()
        check(dismissed) { "«Chiudi» non chiama onDismissExportResult" }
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

    // --- logo: la miniatura mostra il logo con colore automatico ---

    @Test
    fun rowOfChainWithLogoShowsTheLogo() {
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga)) }
        }

        composeRule.onNodeWithTag(logoTag("esselunga"), useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun rowOfChainWithoutLogoShowsNoLogo() {
        val palestra = Card(id = 4, name = "Palestra Sole", code = "PALESTRA-4", format = CodeFormat.CODE_128)
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(palestra)) }
        }

        composeRule.onAllNodes(
            SemanticsMatcher("tessera con logo") {
                it.config.getOrNull(SemanticsProperties.TestTag)?.startsWith("logo_") == true
            },
            useUnmergedTree = true,
        ).assertCountEquals(0)
    }

    // --- ordine: azioni di spostamento e trascinamento ---

    private val bravo = Card(id = 2, name = "Bravo", code = "BRAVO-2", format = CodeFormat.CODE_128)
    private val charlie = Card(id = 3, name = "Charlie", code = "CHARLIE-3", format = CodeFormat.CODE_128)

    @Test
    fun moveActionsReportTheNewOrder() {
        val reorders = mutableListOf<List<Long>>()
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga, bravo, charlie), onReorder = { reorders += it }) }
        }

        composeRule.onAllNodesWithTag(TAG_CARD_ROW)[2].performCustomAccessibilityActionWithLabel("Sposta in cima")
        composeRule.waitForIdle()

        check(reorders.firstOrNull() == listOf(3L, 1L, 2L)) { "Ordine riportato: $reorders" }
    }

    @Test
    fun firstRowCannotMoveUpAndLastCannotMoveDown() {
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga, bravo)) }
        }

        val rows = composeRule.onAllNodesWithTag(TAG_CARD_ROW)
        val firstActions = rows[0].fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        val lastActions = rows[1].fetchSemanticsNode().config.getOrNull(SemanticsActions.CustomActions).orEmpty().map { it.label }
        check(firstActions == listOf("Sposta giù")) { "Azioni della prima riga: $firstActions" }
        check("Sposta giù" !in lastActions && "Sposta su" in lastActions) { "Azioni dell'ultima riga: $lastActions" }
    }

    @Test
    fun draggingTheHandleDownReportsTheNewOrder() {
        val reorders = mutableListOf<List<Long>>()
        composeRule.setContent {
            FidoTheme { screen(cards = listOf(esselunga, bravo, charlie), onReorder = { reorders += it }) }
        }

        // Trascina la prima maniglia di due righe e mezzo verso il basso: Esselunga finisce in fondo.
        val rowHeight = composeRule.onAllNodesWithTag(TAG_CARD_ROW)[0].fetchSemanticsNode().size.height.toFloat()
        // La maniglia sta dentro la riga, che unisce i nodi figli: serve l'albero non unito.
        composeRule.onAllNodesWithTag(TAG_CARD_DRAG, useUnmergedTree = true)[0].performTouchInput {
            down(center)
            repeat(DRAG_STEPS) { moveBy(Offset(0f, rowHeight * 2.5f / DRAG_STEPS)) }
            up()
        }
        composeRule.waitForIdle()

        check(reorders.lastOrNull() == listOf(2L, 3L, 1L)) { "Ordine riportato: $reorders" }
    }

    @Composable
    private fun screen(
        cards: List<Card>?,
        importState: ImportUiState = ImportUiState(),
        onAdd: () -> Unit = {},
        onOpen: (Card) -> Unit = {},
        onDelete: (Card) -> Unit = {},
        onReorder: (List<Long>) -> Unit = {},
        exportState: ExportUiState = ExportUiState(),
        onRequestExport: () -> Unit = {},
        onExportCancel: () -> Unit = {},
        onExportContinue: () -> Unit = {},
        onDismissExportResult: () -> Unit = {},
    ) = CardsScreen(
        cards = cards,
        importState = importState,
        onImport = {},
        onAdd = onAdd,
        onOpen = onOpen,
        onDelete = onDelete,
        onDismissResult = {},
        onReorder = onReorder,
        exportState = exportState,
        onRequestExport = onRequestExport,
        onExportCancel = onExportCancel,
        onExportContinue = onExportContinue,
        onDismissExportResult = onDismissExportResult,
    )

    private companion object {
        const val DRAG_STEPS = 20
    }
}
