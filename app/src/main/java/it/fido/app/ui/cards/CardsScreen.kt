package it.fido.app.ui.cards

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import it.fido.app.R
import it.fido.app.domain.Card
import kotlinx.coroutines.launch

internal const val TAG_CARDS_EMPTY = "cards_empty"
internal const val TAG_CARDS_IMPORT_BUTTON = "cards_import_button"
internal const val TAG_CARDS_MENU = "cards_menu"
internal const val TAG_CARDS_IMPORT_ACTION = "cards_import_action"
internal const val TAG_CARDS_EXPORT_ACTION = "cards_export_action"
internal const val TAG_CARDS_LIST = "cards_list"
internal const val TAG_CARDS_IMPORTING = "cards_importing"
internal const val TAG_CARDS_EXPORTING = "cards_exporting"
internal const val TAG_CARDS_ADD_FAB = "cards_add_fab"
internal const val TAG_CARDS_ADD_BUTTON = "cards_add_button"

/**
 * Schermata principale senza ViewModel: riceve lo stato già pronto, così lo stato vuoto si
 * può provare senza dipendere dai dati del dispositivo.
 *
 * Importazione e esportazione non partono insieme: mentre una è in corso, le voci del menu sono
 * disattivate. Il menu aperto e l'avviso di esportazione restano aperti anche dopo una rotazione.
 *
 * @param cards `null` finché il primo caricamento non è finito: in quel caso non si mostra
 *   né l'elenco né lo stato vuoto, per non far lampeggiare la schermata.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CardsScreen(
    cards: List<Card>?,
    importState: ImportUiState,
    onImport: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Card) -> Unit,
    onDelete: (Card) -> Unit,
    onDismissResult: () -> Unit,
    onReorder: (List<Long>) -> Unit = {},
    exportState: ExportUiState = ExportUiState(),
    onRequestExport: () -> Unit = {},
    onExportCancel: () -> Unit = {},
    onExportContinue: () -> Unit = {},
    onDismissExportResult: () -> Unit = {},
) {
    val busy = importState.running || exportState.running
    var menuOpen by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            // Con l'elenco vuoto c'è già il pulsante nello stato vuoto: il pulsante fisso serve solo dopo.
            if (cards != null && cards.isNotEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onAdd,
                    modifier = Modifier.testTag(TAG_CARDS_ADD_FAB),
                    icon = { Icon(painter = painterResource(R.drawable.ic_add), contentDescription = null) },
                    text = { Text(stringResource(R.string.cards_add)) },
                )
            }
        },
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.cards_title)) },
                actions = {
                    Box {
                        IconButton(
                            onClick = { menuOpen = true },
                            modifier = Modifier.testTag(TAG_CARDS_MENU),
                        ) {
                            Icon(
                                painter = painterResource(R.drawable.ic_more_vert),
                                contentDescription = stringResource(R.string.cards_menu),
                            )
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.cards_import_menu)) },
                                enabled = !busy,
                                onClick = {
                                    menuOpen = false
                                    onImport()
                                },
                                modifier = Modifier.testTag(TAG_CARDS_IMPORT_ACTION),
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.cards_export)) },
                                enabled = !busy && cards?.isNotEmpty() == true,
                                onClick = {
                                    menuOpen = false
                                    onRequestExport()
                                },
                                modifier = Modifier.testTag(TAG_CARDS_EXPORT_ACTION),
                            )
                        }
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                if (busy) {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag(if (importState.running) TAG_CARDS_IMPORTING else TAG_CARDS_EXPORTING),
                    )
                }
                when {
                    cards == null -> Unit
                    cards.isEmpty() -> EmptyCards(
                        importing = busy,
                        onAdd = onAdd,
                        onImport = onImport,
                    )
                    else -> CardList(cards = cards, onOpen = onOpen, onDelete = onDelete, onReorder = onReorder)
                }
            }
        }
    }

    importState.outcome?.let { outcome ->
        ImportResultDialog(outcome = outcome, onDismiss = onDismissResult)
    }
    if (exportState.warningOpen) {
        ExportWarningDialog(onCancel = onExportCancel, onContinue = onExportContinue)
    }
    exportState.outcome?.let { outcome ->
        ExportResultDialog(outcome = outcome, onDismiss = onDismissExportResult)
    }
}

/**
 * Elenco riordinabile. Trascinando la maniglia di una riga la carta segue il dito e scambia il posto
 * con quelle che attraversa; l'elenco scorre da solo vicino ai bordi. Al rilascio il nuovo ordine
 * va a [onReorder], che lo salva: il widget lo segue. Chi usa un lettore dello schermo ha le azioni
 * «Sposta su», «Sposta giù» e «Sposta in cima» su ogni riga.
 */
@Composable
private fun CardList(
    cards: List<Card>,
    onOpen: (Card) -> Unit,
    onDelete: (Card) -> Unit,
    onReorder: (List<Long>) -> Unit,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val latestCards by rememberUpdatedState(cards)
    val latestOnReorder by rememberUpdatedState(onReorder)
    // Ordine mostrato: segue il database, tranne mentre una carta è trascinata.
    var order by remember { mutableStateOf(cards) }
    var draggingId by remember { mutableStateOf<Long?>(null) }
    var dragDelta by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(cards) {
        if (draggingId == null) order = cards
    }

    fun commit(newOrder: List<Card>) {
        order = newOrder
        val ids = newOrder.map { it.id }
        if (ids != latestCards.map { it.id }) latestOnReorder(ids)
    }

    fun dragBy(id: Long, dy: Float) {
        dragDelta += dy
        val layout = listState.layoutInfo
        val current = layout.visibleItemsInfo.firstOrNull { it.key == id } ?: return

        // Vicino ai bordi l'elenco scorre; la carta resta sotto il dito.
        val top = current.offset + dragDelta
        val bottom = top + current.size
        val overflow = when {
            dy > 0 && bottom > layout.viewportEndOffset - layout.afterContentPadding -> dy
            dy < 0 && top < layout.viewportStartOffset -> dy
            else -> 0f
        }
        if (overflow != 0f) {
            scope.launch { dragDelta += listState.scrollBy(overflow) }
        }

        val center = top + current.size / 2f
        val target = layout.visibleItemsInfo.firstOrNull { item ->
            item.key != id && center >= item.offset && center <= item.offset + item.size
        } ?: return
        val from = order.indexOfFirst { it.id == id }
        val to = order.indexOfFirst { it.id == target.key }
        if (from < 0 || to < 0) return
        // La prima riga visibile fa da àncora allo scorrimento: va tenuta ferma quando si scambia con essa.
        val firstVisible = listState.firstVisibleItemIndex
        val firstOffset = listState.firstVisibleItemScrollOffset
        order = order.toMutableList().apply { add(to, removeAt(from)) }
        dragDelta -= (target.offset - current.offset)
        if (from == firstVisible || to == firstVisible) {
            scope.launch { listState.scrollToItem(firstVisible, firstOffset) }
        }
    }

    fun endDrag() {
        draggingId = null
        dragDelta = 0f
        commit(order)
    }

    val moveUp = stringResource(R.string.cards_move_up)
    val moveDown = stringResource(R.string.cards_move_down)
    val moveTop = stringResource(R.string.cards_move_top)

    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize().testTag(TAG_CARDS_LIST),
        // Spazio in fondo: l'ultima riga, col suo cestino, resta sopra il pulsante «Aggiungi» e la barra di navigazione.
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        itemsIndexed(items = order, key = { _, card -> card.id }, contentType = { _, _ -> "card" }) { index, card ->
            val dragging = card.id == draggingId
            val moves = buildList {
                if (index > 0) {
                    add(CustomAccessibilityAction(moveUp) { commit(order.moved(index, index - 1)); true })
                    add(CustomAccessibilityAction(moveTop) { commit(order.moved(index, 0)); true })
                }
                if (index < order.lastIndex) {
                    add(CustomAccessibilityAction(moveDown) { commit(order.moved(index, index + 1)); true })
                }
            }
            CardRow(
                card = card,
                onOpen = { onOpen(card) },
                onDelete = { onDelete(card) },
                modifier = Modifier
                    .then(
                        if (dragging) {
                            Modifier
                                .zIndex(1f)
                                .graphicsLayer { translationY = dragDelta }
                                .shadow(8.dp)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        } else {
                            Modifier.animateItem()
                        },
                    )
                    .semantics { customActions = moves },
                dragHandle = Modifier.pointerInput(card.id) {
                    detectVerticalDragGestures(
                        onDragStart = {
                            draggingId = card.id
                            dragDelta = 0f
                        },
                        onDragEnd = ::endDrag,
                        onDragCancel = ::endDrag,
                        onVerticalDrag = { change, amount ->
                            change.consume()
                            dragBy(card.id, amount)
                        },
                    )
                },
            )
        }
    }
}

/** La stessa lista con l'elemento in [from] spostato in [to]. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices) return this
    return toMutableList().apply { add(to.coerceIn(0, lastIndex), removeAt(from)) }
}

@Composable
private fun EmptyCards(importing: Boolean, onAdd: () -> Unit, onImport: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp)
            .testTag(TAG_CARDS_EMPTY),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = stringResource(R.string.cards_empty_title),
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.cards_empty_message),
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onAdd,
            modifier = Modifier
                .testTag(TAG_CARDS_ADD_BUTTON)
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.cards_add_first))
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(
            onClick = onImport,
            enabled = !importing,
            modifier = Modifier
                .testTag(TAG_CARDS_IMPORT_BUTTON)
                .fillMaxWidth()
                .heightIn(min = 56.dp),
        ) {
            Text(stringResource(R.string.cards_import))
        }
    }
}
