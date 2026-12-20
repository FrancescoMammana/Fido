package it.fido.app.ui.scan

import androidx.lifecycle.ViewModel
import it.fido.app.scan.MlKitFrameReader
import it.fido.app.scan.ScanAnalyzer
import it.fido.app.scan.ScanCandidate
import it.fido.app.scan.ScanProposal
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow

/** Stato del permesso e della fotocamera, da cui dipende cosa mostra la schermata. */
enum class ScanStatus {
    /** Permesso non ancora deciso: nessun messaggio, la richiesta è in corso o sta per partire. */
    ASK,
    GRANTED,

    /** Negato, ma si può chiedere di nuovo: spiegazione e «Riprova». */
    DENIED,

    /** Negato in modo permanente: spiegazione e «Apri impostazioni». */
    DENIED_PERMANENTLY,

    /** Il dispositivo non ha una fotocamera utilizzabile. */
    NO_CAMERA,

    /** La fotocamera non si avvia. */
    CAMERA_ERROR,
}

/**
 * Stato della schermata di scansione, che sopravvive alla rotazione. Possiede il riconoscitore ML Kit e
 * il suo esecutore, chiusi in [onCleared] dopo l'ultimo fotogramma in corso.
 *
 * Il codice proposto arriva da [candidates] una sola volta; dopo, la scansione resta ferma finché
 * [resetScan] non la riapre (per esempio quando l'utente annulla il modulo).
 */
class ScanViewModel(
    private val reader: MlKitFrameReader = MlKitFrameReader(),
) : ViewModel() {

    private val proposal = ScanProposal()
    private val channel = Channel<ScanCandidate>(Channel.CONFLATED)
    private val executor: ExecutorService = Executors.newSingleThreadExecutor { task ->
        Thread(task, "fido-scan").apply { isDaemon = true }
    }

    /** Analizzatore dei fotogrammi, da collegare a `ImageAnalysis` con [analysisExecutor]. */
    internal val analyzer: ScanAnalyzer = ScanAnalyzer(reader, proposal) { candidate -> channel.trySend(candidate) }
    val analysisExecutor: ExecutorService get() = executor

    /** Codice proposto, una sola volta per apertura del modulo. */
    val candidates: Flow<ScanCandidate> = channel.receiveAsFlow()

    private val _status = MutableStateFlow(ScanStatus.ASK)
    val status: StateFlow<ScanStatus> = _status.asStateFlow()

    /** `true` dopo la prima richiesta del permesso. Sopravvive alla rotazione: si chiede una sola volta. */
    var permissionAsked: Boolean = false

    private val _torchAvailable = MutableStateFlow(false)
    val torchAvailable: StateFlow<Boolean> = _torchAvailable.asStateFlow()

    private val _torchOn = MutableStateFlow(false)
    val torchOn: StateFlow<Boolean> = _torchOn.asStateFlow()

    fun setStatus(value: ScanStatus) {
        _status.value = value
    }

    fun setTorchAvailable(available: Boolean) {
        _torchAvailable.value = available
        if (!available) _torchOn.value = false
    }

    fun toggleTorch() {
        if (_torchAvailable.value) _torchOn.value = !_torchOn.value
    }

    /** Riapre la scansione dopo un annullamento del modulo: il conteggio riparte da zero. */
    fun resetScan() {
        proposal.reset()
    }

    override fun onCleared() {
        // La chiusura del client viene accodata dopo l'ultimo fotogramma già in corso.
        executor.execute { reader.close() }
        executor.shutdown()
        super.onCleared()
    }
}
