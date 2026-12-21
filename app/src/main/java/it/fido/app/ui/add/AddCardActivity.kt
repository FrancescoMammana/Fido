package it.fido.app.ui.add

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import it.fido.app.FidoApplication
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.theme.FidoTheme

/**
 * Aggiunta manuale di una carta. Si chiude con `RESULT_OK` dopo il salvataggio.
 *
 * Può essere aperta dall'app o dal widget: dal widget serve `FLAG_ACTIVITY_NEW_TASK`, e la
 * schermata funziona anche senza l'app in primo piano (taskAffinity vuoto nel manifest).
 */
class AddCardActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FidoApplication
        // Il valore iniziale viene letto una sola volta: la rotazione riusa il ViewModel.
        val initial = inputFrom(intent)
        val viewModel = ViewModelProvider(
            this,
            viewModelFactory {
                initializer {
                    AddCardViewModel(
                        repository = app.repository,
                        saveScope = app.applicationScope,
                        initial = initial,
                        handle = createSavedStateHandle(),
                    )
                }
            },
        )[AddCardViewModel::class.java]

        setContent {
            FidoTheme {
                AddCardScreen(
                    viewModel = viewModel,
                    onClose = ::finish,
                    onSaved = {
                        setResult(RESULT_OK)
                        finish()
                    },
                )
            }
        }
    }

    companion object {
        private const val EXTRA_CODE = "code"
        private const val EXTRA_FORMAT = "format"
        private const val EXTRA_COLOR = "color"

        /**
         * Intent per il modulo. [code] e [format] sono facoltativi: servono quando il codice arriva
         * già letto (per esempio dalla fotocamera). Un formato fuori dalle quattro scelte viene
         * mostrato e conservato. [color] è il colore letto da una foto della carta.
         */
        fun intent(context: Context, code: String? = null, format: CodeFormat? = null, color: Int? = null): Intent =
            Intent(context, AddCardActivity::class.java).apply {
                code?.let { putExtra(EXTRA_CODE, it) }
                format?.let { putExtra(EXTRA_FORMAT, it.name) }
                color?.let { putExtra(EXTRA_COLOR, it) }
            }

        /** Valori iniziali dall'intent. Un formato sconosciuto viene ignorato: resta l'automatico. */
        internal fun inputFrom(intent: Intent?): AddCardInput = AddCardInput(
            code = intent?.getStringExtra(EXTRA_CODE).orEmpty(),
            format = intent?.getStringExtra(EXTRA_FORMAT)?.let { name ->
                CodeFormat.entries.firstOrNull { it.name == name }
            },
            color = intent?.takeIf { it.hasExtra(EXTRA_COLOR) }?.getIntExtra(EXTRA_COLOR, 0),
        )
    }
}
