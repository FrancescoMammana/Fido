package it.fido.app.ui.cards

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.fido.app.R
import it.fido.app.domain.Card
import it.fido.app.importer.ImportOutcome

internal const val TAG_CARDS_EMPTY = "cards_empty"
internal const val TAG_CARDS_IMPORT_BUTTON = "cards_import_button"
internal const val TAG_CARDS_IMPORT_ACTION = "cards_import_action"
internal const val TAG_CARDS_LIST = "cards_list"
internal const val TAG_CARDS_IMPORTING = "cards_importing"
internal const val TAG_CARDS_ADD_FAB = "cards_add_fab"
internal const val TAG_CARDS_ADD_BUTTON = "cards_add_button"

/**
 * Schermata principale senza ViewModel: riceve lo stato già pronto, così lo stato vuoto si
 * può provare senza dipendere dai dati del dispositivo.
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
) {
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
                    IconButton(
                        onClick = onImport,
                        enabled = !importState.running,
                        modifier = Modifier.testTag(TAG_CARDS_IMPORT_ACTION),
                    ) {
                        Icon(
                            painter = painterResource(R.drawable.ic_file_upload),
                            contentDescription = stringResource(R.string.cards_import),
                        )
                    }
                },
            )
        },
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            Column(Modifier.fillMaxSize()) {
                if (importState.running) {
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().testTag(TAG_CARDS_IMPORTING),
                    )
                }
                when {
                    cards == null -> Unit
                    cards.isEmpty() -> EmptyCards(
                        importing = importState.running,
                        onAdd = onAdd,
                        onImport = onImport,
                    )
                    else -> CardList(cards = cards, onOpen = onOpen, onDelete = onDelete)
                }
            }
        }
    }

    importState.outcome?.let { outcome ->
        ImportResultDialog(outcome = outcome, onDismiss = onDismissResult)
    }
}

@Composable
private fun CardList(cards: List<Card>, onOpen: (Card) -> Unit, onDelete: (Card) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag(TAG_CARDS_LIST),
        // Spazio in fondo: l'ultima riga, col suo cestino, resta sopra il pulsante «Aggiungi» e la barra di navigazione.
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        items(items = cards, key = { it.id }, contentType = { "card" }) { card ->
            CardRow(
                card = card,
                onOpen = { onOpen(card) },
                onDelete = { onDelete(card) },
            )
        }
    }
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
