package it.fido.app.ui.cards

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import it.fido.app.FidoApplication
import it.fido.app.importer.CardExporter
import it.fido.app.importer.ExportFailure
import it.fido.app.importer.ExportWriteResult
import it.fido.app.importer.writeExportFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Esito dell'esportazione da mostrare in una finestra. */
sealed interface ExportOutcome {
    /** Il file è completo: [count] carte scritte. */
    data class Finished(val count: Int) : ExportOutcome

    data class Failed(val failure: ExportFailure) : ExportOutcome
}

/**
 * Stato dell'esportazione. [warningOpen] è l'avviso prima del selettore; [running] vale dalla scelta
 * del file fino alla fine della scrittura. Tutto nel ViewModel: una rotazione non lo perde.
 */
data class ExportUiState(
    val warningOpen: Boolean = false,
    val running: Boolean = false,
    val outcome: ExportOutcome? = null,
)

/**
 * Esportazione delle carte in un file scelto dall'utente. La lettura dal database e la scrittura
 * girano in `applicationScope`, con IO: chiudere o ruotare la schermata non le interrompe.
 * Nessuna eccezione deve uscire da `applicationScope`.
 */
class ExportViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FidoApplication

    private val _state = MutableStateFlow(ExportUiState())
    val state: StateFlow<ExportUiState> = _state.asStateFlow()

    /** Apre l'avviso prima di scegliere il file. Ignorato durante un'esportazione. */
    fun requestExport() {
        if (_state.value.running) return
        _state.update { it.copy(warningOpen = true, outcome = null) }
    }

    /** «Annulla» nell'avviso: non si apre il selettore. */
    fun cancelWarning() {
        _state.update { it.copy(warningOpen = false) }
    }

    /** «Continua» nell'avviso: la finestra si chiude e parte il selettore di sistema. */
    fun confirmWarning() {
        _state.update { it.copy(warningOpen = false) }
    }

    /** Nessuna app sa aprire il selettore: si mostra l'errore, senza chiudersi. */
    fun pickerUnavailable() {
        _state.value = ExportUiState(outcome = ExportOutcome.Failed(ExportFailure.NO_PICKER))
    }

    /** Scrive le carte nel file [uri], letto dal database al momento della scelta. */
    fun exportTo(uri: Uri) {
        if (_state.value.running) return
        _state.value = ExportUiState(running = true)
        app.applicationScope.launch {
            val outcome = try {
                withContext(Dispatchers.IO) { readAndWrite(uri) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ExportOutcome.Failed(ExportFailure.UNEXPECTED)
            }
            _state.value = ExportUiState(running = false, outcome = outcome)
        }
    }

    fun dismissResult() {
        _state.update { it.copy(outcome = null) }
    }

    private suspend fun readAndWrite(uri: Uri): ExportOutcome {
        val cards = app.repository.cards.first()
        val json = CardExporter.toJson(cards)
        val resolver = getApplication<Application>().contentResolver
        // "wt": tronca un file che esiste già, così resta solo il contenuto nuovo.
        return when (val result = writeExportFile({ resolver.openOutputStream(uri, "wt") }, json)) {
            ExportWriteResult.Written -> ExportOutcome.Finished(cards.size)
            is ExportWriteResult.Failed -> ExportOutcome.Failed(result.failure)
        }
    }
}
