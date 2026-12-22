package it.fido.app.ui.code

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.SystemBarStyle
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import it.fido.app.FidoApplication
import it.fido.app.domain.CardLinks
import it.fido.app.domain.Card
import kotlinx.coroutines.launch
import it.fido.app.ui.color.CardColorActivity
import it.fido.app.ui.delete.DeleteCardActivity

/**
 * Mostra il codice di una carta a schermo pieno, con luminosità massima e schermo acceso
 * finché è aperta. Si chiude da sola se la carta non esiste più.
 *
 * Una sola istanza (`singleTask`): un nuovo intent per un'altra carta arriva in [onNewIntent].
 * Per aprirla da fuori dell'app usare `FLAG_ACTIVITY_NEW_TASK`.
 */
class CodeActivity : ComponentActivity() {

    private var cardId by mutableLongStateOf(NO_CARD_ID)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Sfondo bianco e icone di sistema scure, anche con il tema scuro.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(WHITE, WHITE),
            navigationBarStyle = SystemBarStyle.light(WHITE, WHITE),
        )
        // Solo questa finestra: la luminosità e lo schermo acceso non sopravvivono alla chiusura.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }

        cardId = cardIdFrom(intent)
        val repository = (application as FidoApplication).repository
        setContent {
            // null finché il primo caricamento non è finito: non si chiude prima di allora.
            val cards by repository.cards.collectAsStateWithLifecycle<List<Card>?>(initialValue = null)
            val id = cardId
            val card = cards?.firstOrNull { it.id == id }

            LaunchedEffect(cards, card) {
                if (cards != null && card == null) finish()
            }
            if (card != null) {
                CodeScreen(
                    card = card,
                    onClose = ::finish,
                    onDelete = { startActivity(DeleteCardActivity.intent(this, card.id)) },
                    onColor = { startActivity(CardColorActivity.intent(this, card.id)) },
                    onFormat = { format ->
                        lifecycleScope.launch { repository.setFormat(card.id, format) }
                    },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        cardId = cardIdFrom(intent)
    }

    companion object {
        private const val EXTRA_CARD_ID = "card_id"
        private const val NO_CARD_ID = -1L
        private const val WHITE = 0xFFFFFFFF.toInt()

        /**
         * Intent per mostrare la carta [cardId]. Ha un indirizzo proprio per carta, così due intent
         * per carte diverse non risultano uguali. Dal widget aggiungere `FLAG_ACTIVITY_NEW_TASK`.
         */
        fun intent(context: Context, cardId: Long): Intent =
            Intent(context, CodeActivity::class.java)
                .setData(Uri.parse(CardLinks.codeLink(cardId)))
                .putExtra(EXTRA_CARD_ID, cardId)

        private fun cardIdFrom(intent: Intent?): Long =
            intent?.getLongExtra(EXTRA_CARD_ID, NO_CARD_ID) ?: NO_CARD_ID
    }
}
