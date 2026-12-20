package it.fido.app.ui.cards

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import it.fido.app.FidoApplication
import it.fido.app.importer.CardImporter
import it.fido.app.importer.ImportFailure
import it.fido.app.importer.ImportOutcome
import it.fido.app.importer.ReadResult
import it.fido.app.importer.decodeImportText
import it.fido.app.importer.readImportFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Stato dell'importazione: in corso, oppure l'esito da mostrare finché non viene chiuso. */
data class ImportUiState(
    val running: Boolean = false,
    val outcome: ImportOutcome? = null,
)

/**
 * Importazione da file. La lettura e la scrittura girano in `applicationScope`: una rotazione
 * dello schermo non le interrompe, e l'esito resta nel ViewModel finché non viene chiuso.
 * Nessuna eccezione deve uscire da `applicationScope`: lì non c'è un gestore e l'app si chiuderebbe.
 */
class ImportViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as FidoApplication
    private val importer = CardImporter(app.repository)

    private val _state = MutableStateFlow(ImportUiState())
    val state: StateFlow<ImportUiState> = _state.asStateFlow()

    /** Avvia l'importazione del file [uri]. Ignorata se ne è già in corso una. */
    fun importFrom(uri: Uri) {
        if (_state.value.running) return
        _state.value = ImportUiState(running = true)
        app.applicationScope.launch {
            val outcome = try {
                withContext(Dispatchers.IO) { readAndImport(uri) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ImportOutcome.Failed(ImportFailure.UNEXPECTED)
            }
            _state.value = ImportUiState(running = false, outcome = outcome)
        }
    }

    fun dismissResult() {
        _state.update { it.copy(outcome = null) }
    }

    private suspend fun readAndImport(uri: Uri): ImportOutcome {
        val resolver = getApplication<Application>().contentResolver
        val read = readImportFile({ resolver.openInputStream(uri) }, MAX_IMPORT_BYTES)
        val bytes = when (read) {
            is ReadResult.Bytes -> read.bytes
            is ReadResult.Failed -> return ImportOutcome.Failed(read.failure)
        }
        return try {
            ImportOutcome.Finished(importer.importText(decodeImportText(bytes)))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            ImportOutcome.Failed(ImportFailure.SAVE_ERROR)
        }
    }

    companion object {
        /** Limite di dimensione del file letto: 5 MiB. */
        const val MAX_IMPORT_BYTES = 5 * 1024 * 1024
    }
}
