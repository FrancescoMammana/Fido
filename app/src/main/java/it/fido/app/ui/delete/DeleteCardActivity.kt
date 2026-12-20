package it.fido.app.ui.delete

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fido.app.FidoApplication
import it.fido.app.R
import it.fido.app.domain.Card
import it.fido.app.domain.CardLinks
import it.fido.app.ui.theme.FidoTheme
import kotlinx.coroutines.launch

/**
 * Conferma di cancellazione con l'aspetto di una finestra di dialogo: la schermata sotto
 * resta visibile. Elimina solo con il pulsante «Elimina»; annulla con «Annulla», con il
 * tocco fuori dalla finestra o con Indietro.
 *
 * La cancellazione gira nell'ambito dell'applicazione: non si interrompe se l'Activity
 * viene chiusa o ruotata a metà.
 */
class DeleteCardActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as FidoApplication
        val cardId = intent?.getLongExtra(EXTRA_CARD_ID, NO_CARD_ID) ?: NO_CARD_ID

        setContent {
            FidoTheme {
                val cards by app.repository.cards.collectAsStateWithLifecycle<List<Card>?>(initialValue = null)
                val card = cards?.firstOrNull { it.id == cardId }
                // Carta sparita (per esempio già cancellata altrove): non c'è nulla da confermare.
                LaunchedEffect(cards, card) {
                    if (cards != null && card == null) finish()
                }
                // Salvato: il doppio tocco su «Elimina» non deve avviare due cancellazioni.
                var deleting by rememberSaveable { mutableStateOf(false) }

                if (card != null) {
                    AlertDialog(
                        onDismissRequest = { if (!deleting) finish() },
                        title = { Text(stringResource(R.string.delete_title)) },
                        text = { Text(stringResource(R.string.delete_message, card.name)) },
                        confirmButton = {
                            TextButton(
                                enabled = !deleting,
                                modifier = Modifier.testTag(TAG_CONFIRM),
                                onClick = {
                                    if (!deleting) {
                                        deleting = true
                                        app.applicationScope.launch { app.repository.delete(card.id) }
                                        finish()
                                    }
                                },
                            ) {
                                Text(stringResource(R.string.delete_confirm))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { finish() }, modifier = Modifier.testTag(TAG_CANCEL)) {
                                Text(stringResource(R.string.delete_cancel))
                            }
                        },
                    )
                }
            }
        }
    }

    companion object {
        private const val EXTRA_CARD_ID = "card_id"
        private const val NO_CARD_ID = -1L
        const val TAG_CONFIRM = "conferma_eliminazione"
        const val TAG_CANCEL = "annulla_eliminazione"

        /**
         * Intent per confermare la cancellazione di [cardId]. Dalla schermata del codice si
         * avvia senza `FLAG_ACTIVITY_NEW_TASK`, così resta nello stesso task; dal widget va aggiunto.
         */
        fun intent(context: Context, cardId: Long): Intent =
            Intent(context, DeleteCardActivity::class.java)
                .setData(Uri.parse(CardLinks.deleteLink(cardId)))
                .putExtra(EXTRA_CARD_ID, cardId)
    }
}
