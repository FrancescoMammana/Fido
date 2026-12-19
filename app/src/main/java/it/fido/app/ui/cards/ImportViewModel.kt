package it.fido.app.ui.cards

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import it.fido.app.FidoApplication
import it.fido.app.importer.CardImporter
import it.fido.app.importer.ImportFailure
import it.fido.app.importer.ImportOutcome
import it.fido.app.importer.decodeImportText
import it.fido.app.importer.readAtMost
import java.io.IOException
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
            val outcome = withContext(Dispatchers.IO) { readAndImport(uri) }
            _state.value = ImportUiState(running = false, outcome = outcome)
        }
    }

    fun dismissResult() {
        _state.update { it.copy(outcome = null) }
    }

    private suspend fun readAndImport(uri: Uri): ImportOutcome {
        val resolver = getApplication<Application>().contentResolver
        val stream = try {
            resolver.openInputStream(uri)
        } catch (e: SecurityException) {
            return ImportOutcome.Failed(ImportFailure.DENIED)
        } catch (e: IOException) {
            return ImportOutcome.Failed(ImportFailure.READ_ERROR)
        } ?: return ImportOutcome.Failed(ImportFailure.NO_STREAM)

        val bytes = try {
            stream.use { readAtMost(it, MAX_IMPORT_BYTES) }
        } catch (e: SecurityException) {
            return ImportOutcome.Failed(ImportFailure.DENIED)
        } catch (e: IOException) {
            return ImportOutcome.Failed(ImportFailure.READ_ERROR)
        }
        if (bytes == null) return ImportOutcome.Failed(ImportFailure.TOO_LARGE)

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
