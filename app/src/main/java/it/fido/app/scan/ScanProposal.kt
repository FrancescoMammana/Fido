package it.fido.app.scan

import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules

/**
 * Un codice a barre letto in un fotogramma. [format] `null` vuol dire formato non previsto da
 * [CodeFormat]: il codice viene ignorato. [distanceToCenter] è la distanza dal centro del
 * fotogramma, normalizzata (0 al centro, 1 all'angolo); serve a scegliere tra più codici.
 */
data class ScanBarcode(
    val value: String,
    val format: CodeFormat?,
    val distanceToCenter: Double,
)

/** Ciò che il riconoscimento ha letto in un fotogramma: barcode e righe di testo, nell'ordine di lettura. */
data class ScanFrame(
    val barcodes: List<ScanBarcode> = emptyList(),
    val textLines: List<String> = emptyList(),
)

/**
 * Codice proposto al modulo di aggiunta. [format] `null` vuol dire «automatico», come per il
 * numero stampato letto dal testo.
 */
data class ScanCandidate(val code: String, val format: CodeFormat?)

/**
 * Sceglie il codice da proporre a partire dai fotogrammi letti. Kotlin puro: nessuna classe Android
 * o ML Kit.
 *
 * Regole:
 * - Il codice a barre vince sempre sul testo, e viene proposto subito, dal primo fotogramma in cui
 *   ce n'è uno valido. Un barcode il cui valore o formato non passa [CodeRules] viene scartato senza
 *   bloccare la scansione. Un formato non previsto da [CodeFormat] viene ignorato.
 * - Più barcode validi nello stesso fotogramma: vince quello più vicino al centro del fotogramma; a
 *   parità di distanza, il valore in ordine alfabetico. Non dipende dall'ordine in cui arrivano.
 * - Il numero stampato viene proposto solo dopo [requiredFrames] fotogrammi consecutivi con lo stesso
 *   valore. Un fotogramma con un valore diverso o senza numero azzera il conteggio.
 * - Più numeri in un fotogramma: vince il più lungo, a parità il primo nell'ordine di lettura.
 * - Un numero è valido se, tolti spazi e trattini, resta solo cifre (almeno [MIN_TEXT_DIGITS]), passa
 *   [CodeRules] e non ha l'aspetto di una data. Non copre prezzi o numeri di telefono senza simboli.
 * - Dopo la prima proposta non ne arrivano altre finché [reset] non riporta il conteggio a zero.
 *
 * Gli stessi metodi sono sincronizzati: l'analisi gira su un thread, l'annullamento sul thread principale.
 */
class ScanProposal(private val requiredFrames: Int = REQUIRED_FRAMES) {

    init {
        require(requiredFrames >= 1) { "Servono almeno un fotogramma" }
    }

    private var finished = false
    private var lastText: String? = null
    private var textFrames = 0
    private var pendingBarcode: ScanCandidate? = null

    /** `true` dopo la prima proposta, finché non si chiama [reset]. */
    @get:Synchronized
    val isFinished: Boolean
        get() = finished

    /**
     * Esamina un fotogramma. Restituisce la proposta la prima volta che è pronta, poi `null`.
     *
     * - Barcode valido in formato senza cifra di controllo obbligatoria ([TWO_FRAME_FORMATS]): serve lo
     *   stesso valore e formato in due fotogrammi consecutivi.
     * - Altri barcode validi: proposta immediata.
     * - Un fotogramma con un barcode letto ma scartato non fa avanzare il conteggio del testo.
     */
    @Synchronized
    fun offer(frame: ScanFrame): ScanCandidate? {
        if (finished) return null
        acceptedBarcode(frame)?.let { barcode ->
            if (barcode.format !in TWO_FRAME_FORMATS) {
                finished = true
                return barcode
            }
            if (barcode == pendingBarcode) {
                finished = true
                return barcode
            }
            pendingBarcode = barcode
            resetText()
            return null
        }
        pendingBarcode = null
        if (frame.barcodes.isNotEmpty()) {
            resetText()
            return null
        }
        val text = printedNumber(frame)
        if (text == null) {
            resetText()
            return null
        }
        if (text == lastText) {
            textFrames++
        } else {
            lastText = text
            textFrames = 1
        }
        if (textFrames < requiredFrames) return null
        finished = true
        return ScanCandidate(code = text, format = null)
    }

    /** Riporta il conteggio a zero e riapre la scansione (per esempio dopo un annullamento). */
    @Synchronized
    fun reset() {
        finished = false
        pendingBarcode = null
        resetText()
    }

    private fun resetText() {
        lastText = null
        textFrames = 0
    }

    private class Accepted(val candidate: ScanCandidate, val distance: Double)

    /** Il barcode valido più vicino al centro del fotogramma, o `null`. */
    private fun acceptedBarcode(frame: ScanFrame): ScanCandidate? =
        frame.barcodes
            .mapNotNull { accept(it) }
            .minWithOrNull(compareBy<Accepted>({ it.distance }, { it.candidate.code }))
            ?.candidate

    private fun accept(barcode: ScanBarcode): Accepted? {
        val reported = barcode.format ?: return null
        val format = validFormat(barcode.value, reported) ?: return null
        // Il valore non viene modificato: spazi e zeri iniziali restano come sono stati letti.
        return Accepted(ScanCandidate(barcode.value, format), barcode.distanceToCenter)
    }

    /**
     * Il formato dichiarato se [CodeRules] accetta il valore. Altrimenti, per EAN-13 e UPC-A
     * (stesse barre, con o senza zero iniziale), l'altro formato della stessa lunghezza, se accetta
     * il valore. `null` se nessuno dei due lo accetta.
     */
    private fun validFormat(value: String, reported: CodeFormat): CodeFormat? {
        if (CodeRules.validate(value, reported) == null) return reported
        val alternative = when (value.length) {
            13 -> CodeFormat.EAN_13
            12 -> CodeFormat.UPC_A
            else -> null
        }
        return alternative?.takeIf { it != reported && CodeRules.validate(value, it) == null }
    }

    /** Il numero stampato del fotogramma, o `null`. */
    private fun printedNumber(frame: ScanFrame): String? =
        frame.textLines
            .mapNotNull { printedNumberOf(it) }
            .maxByOrNull { it.length }

    private fun printedNumberOf(line: String): String? {
        val compact = line.filterNot { it.isWhitespace() || it == '-' }
        if (compact.length < MIN_TEXT_DIGITS || compact.length > CodeRules.LINEAR_MAX_LENGTH) return null
        if (!compact.all { it in '0'..'9' }) return null
        if (looksLikeDate(compact)) return null
        if (CodeRules.validate(compact, CodeRules.detectLinear(compact)) != null) return null
        return compact
    }

    /** Otto cifre che sembrano una data, gg/mm/aaaa o aaaa/mm/gg, anche senza separatori. */
    private fun looksLikeDate(digits: String): Boolean {
        if (digits.length != MIN_TEXT_DIGITS) return false
        val dayFirst = digits.substring(0, 2).toInt() in 1..31 && digits.substring(2, 4).toInt() in 1..12 &&
            digits.substring(4).toInt() in YEAR_RANGE
        val yearFirst = digits.substring(0, 4).toInt() in YEAR_RANGE && digits.substring(4, 6).toInt() in 1..12 &&
            digits.substring(6).toInt() in 1..31
        return dayFirst || yearFirst
    }

    companion object {
        /**
         * Fotogrammi consecutivi con lo stesso numero stampato prima di proporlo. Alto di proposito:
         * un barcode ancora sfocato non deve perdere contro il numero stampato, che spesso è diverso.
         */
        const val REQUIRED_FRAMES = 10

        /** Formati senza cifra di controllo obbligatoria: una lettura parziale darebbe un codice sbagliato ma valido. */
        val TWO_FRAME_FORMATS: Set<CodeFormat?> = setOf(CodeFormat.ITF, CodeFormat.CODE_39, CodeFormat.CODABAR)

        /** Cifre minime del numero stampato. */
        const val MIN_TEXT_DIGITS = 8

        private val YEAR_RANGE = 1900..2099
    }
}
