package it.fido.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import it.fido.app.domain.Card
import it.fido.app.ui.add.AddChooserActivity
import it.fido.app.ui.cards.CardsScreen
import it.fido.app.ui.cards.ImportViewModel
import it.fido.app.ui.code.CodeActivity
import it.fido.app.ui.delete.DeleteCardActivity
import it.fido.app.ui.theme.FidoTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Aggiorna il widget all'apertura: dopo un errore di lettura ritenta anche così.
        (application as FidoApplication).refreshWidget()
        val app = application as FidoApplication
        val repository = app.repository
        setContent {
            FidoTheme {
                // null finché il primo caricamento non è finito.
                val cards by repository.cards.collectAsStateWithLifecycle<List<Card>?>(initialValue = null)
                val importViewModel: ImportViewModel = viewModel()
                val importState by importViewModel.state.collectAsStateWithLifecycle()
                // OpenDocument accetta `*/*`: JSON e XML spesso arrivano con un MIME type sbagliato.
                val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
                    if (uri != null) importViewModel.importFrom(uri)
                }
                CardsScreen(
                    cards = cards,
                    importState = importState,
                    onImport = { picker.launch(arrayOf("*/*")) },
                    onAdd = { startActivity(AddChooserActivity.intent(this)) },
                    onOpen = { startActivity(CodeActivity.intent(this, it.id)) },
                    onDelete = { startActivity(DeleteCardActivity.intent(this, it.id)) },
                    onDismissResult = importViewModel::dismissResult,
                    onReorder = { ids -> app.saveOrder(ids) },
                )
            }
        }
    }
}
