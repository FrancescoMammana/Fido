package it.fido.app.scan

/**
 * Proposta con il numero di sessione (token) del fotogramma che l'ha prodotta.
 */
data class ScanOffer(val token: Long, val candidate: ScanCandidate)

/**
 * Stato della scansione: quando analizzare, quando è sospesa, quando un solo modulo è aperto. Kotlin puro.
 *
 * - Ogni fotogramma prende il token [token] prima di essere letto. Un reset o l'apertura di un modulo
 *   cambiano il token: una proposta calcolata da un fotogramma iniziato prima non passa più ([offer],
 *   [openFor]).
 * - [openModule] sospende la scansione e blocca l'apertura di un secondo modulo, anche con doppio tocco.
 *   Vale sia per «Inserisci a mano» sia per una proposta dalla fotocamera.
 * - [moduleClosed] con `saved = false` riapre la scansione da zero. Con `saved = true` la schermata si chiude.
 *
 * Tutti i metodi sono sincronizzati: l'analisi gira su un thread, i pulsanti sul thread principale.
 */
class ScanSession(private val proposal: ScanProposal = ScanProposal()) {

    private var generation = 0L
    private var suspended = false
    private var moduleOpen = false

    /** Token del fotogramma che sta per essere letto. */
    @Synchronized
    fun token(): Long = generation

    /** `true` se l'analisi deve leggere i fotogrammi: non sospesa, nessun modulo aperto, nessuna proposta ancora. */
    @Synchronized
    fun canScan(): Boolean = !suspended && !moduleOpen && !proposal.isFinished

    @Synchronized
    fun isModuleOpen(): Boolean = moduleOpen

    /** Esamina un fotogramma letto a partire da [token]. Restituisce la proposta solo se il token è ancora valido. */
    @Synchronized
    fun offer(token: Long, frame: ScanFrame): ScanOffer? {
        if (token != generation || suspended || moduleOpen) return null
        val candidate = proposal.offer(frame) ?: return null
        return ScanOffer(token, candidate)
    }

    /** Apre il modulo per una proposta. `false` se la proposta è vecchia o un modulo è già aperto. */
    @Synchronized
    fun openFor(offer: ScanOffer): Boolean {
        if (offer.token != generation) return false
        return openModule()
    }

    /** Apre il modulo a mano o per una proposta. `false` se un modulo è già aperto (doppio tocco). */
    @Synchronized
    fun openModule(): Boolean {
        if (moduleOpen) return false
        moduleOpen = true
        suspended = true
        generation++
        return true
    }

    /** Il modulo si è chiuso. Se non è stato salvato, la scansione riparte da zero. */
    @Synchronized
    fun moduleClosed(saved: Boolean) {
        moduleOpen = false
        if (!saved) resetLocked()
    }

    /** Riapre la scansione da zero: le proposte in volo diventano vecchie. */
    @Synchronized
    fun resetScan() = resetLocked()

    private fun resetLocked() {
        generation++
        suspended = false
        proposal.reset()
    }
}
