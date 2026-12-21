package it.fido.app.ui.color

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fido.app.FidoApplication
import it.fido.app.R
import it.fido.app.domain.Card
import it.fido.app.ui.theme.FidoTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Colore della tessera di una carta già salvata: automatico, dalla tavolozza o da una foto.
 * Si apre dalla schermata del codice. «Salva» scrive il colore e chiude; il widget si aggiorna.
 * Se la carta non esiste più la schermata si chiude.
 */
class CardColorActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FidoApplication
        val cardId = intent.getLongExtra(EXTRA_CARD_ID, NO_CARD_ID)

        setContent {
            FidoTheme {
                val cards by app.repository.cards.collectAsStateWithLifecycle<List<Card>?>(initialValue = null)
                val card = cards?.firstOrNull { it.id == cardId }
                LaunchedEffect(cards, card) {
                    if (cards != null && card == null) finish()
                }
                if (card != null) ColorScreen(app, card)
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun ColorScreen(app: FidoApplication, card: Card) {
        // Scelta in corso: parte dal colore salvato e sopravvive alla rotazione.
        var chosen by rememberSaveable(card.id) { mutableStateOf(card.color) }
        var photoColor by rememberSaveable(card.id) { mutableStateOf<Int?>(null) }

        Scaffold(
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(R.string.color_title, card.name),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        TextButton(onClick = ::finish) { Text(stringResource(R.string.color_cancel)) }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                save(app, card.id, chosen)
                                finish()
                            },
                            modifier = Modifier.testTag(TAG_SAVE),
                        ) {
                            Text(stringResource(R.string.color_save))
                        }
                    },
                )
            },
        ) { padding ->
            TileColorPicker(
                name = card.name,
                selected = chosen,
                photoColor = photoColor,
                onSelect = { chosen = it },
                onPhotoColor = {
                    photoColor = it
                    chosen = it
                },
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
            )
        }
    }

    /** Nell'ambito dell'applicazione: il salvataggio finisce anche se la schermata si chiude. */
    private fun save(app: FidoApplication, cardId: Long, color: Int?) {
        app.applicationScope.launch {
            try {
                app.repository.setColor(cardId, color)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // La carta resta col colore di prima: nessun dato perso.
            }
        }
    }

    companion object {
        const val TAG_SAVE = "colore_salva"
        private const val EXTRA_CARD_ID = "card_id"
        private const val NO_CARD_ID = -1L

        /** Intent per la carta [cardId], con un indirizzo proprio per carta. */
        fun intent(context: Context, cardId: Long): Intent =
            Intent(context, CardColorActivity::class.java)
                .setData(Uri.parse("fido://color/$cardId"))
                .putExtra(EXTRA_CARD_ID, cardId)
    }
}
