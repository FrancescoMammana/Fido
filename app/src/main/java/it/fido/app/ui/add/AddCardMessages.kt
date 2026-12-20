package it.fido.app.ui.add

import it.fido.app.domain.CodeError
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules

/**
 * Testi del modulo di aggiunta, in italiano. Funzioni pure, senza dipendenze da Android:
 * il testo di ogni errore dipende dal codice di errore, dal formato e dalla lunghezza.
 */
object AddCardMessages {

    const val NAME_EMPTY = "Inserisci il nome della carta"
    const val CODE_EMPTY = "Inserisci il codice della carta"
    const val CHECKSUM_WARNING = "Sembra un EAN-13 con una cifra sbagliata: controlla il numero"
    const val SAVE_FAILED = "Salvataggio non riuscito. Riprova."

    /** Nome della scelta «automatico», cioè formato `null`. */
    const val AUTOMATIC_LABEL = "Codice a barre (automatico)"

    /** Nome leggibile di un formato da mostrare nel selettore. */
    fun formatLabel(format: CodeFormat?): String = when (format) {
        null -> AUTOMATIC_LABEL
        CodeFormat.EAN_13 -> "EAN-13"
        CodeFormat.EAN_8 -> "EAN-8"
        CodeFormat.UPC_A -> "UPC-A"
        CodeFormat.CODE_128 -> "Code 128"
        CodeFormat.CODE_39 -> "Code 39"
        CodeFormat.ITF -> "ITF"
        CodeFormat.CODABAR -> "Codabar"
        CodeFormat.QR -> "QR code"
    }

    /** Testo dell'errore sul codice. [code] è il codice normalizzato, [format] il formato reale. */
    fun codeError(error: CodeError, format: CodeFormat, code: String): String = when (error) {
        CodeError.EMPTY -> CODE_EMPTY
        CodeError.WRONG_LENGTH -> wrongLength(format, code.length)
        CodeError.INVALID_CHARACTERS -> invalidCharacters(format)
        CodeError.WRONG_CHECKSUM -> "L'ultima cifra non torna: controlla il numero"
        CodeError.TOO_LONG -> if (format.isQr) {
            "Il testo è troppo lungo per un QR code: accorcialo"
        } else {
            "Il codice è troppo lungo: massimo ${CodeRules.LINEAR_MAX_LENGTH} caratteri"
        }
    }

    /** Testo dell'errore «già presente», con il nome della carta esistente. */
    fun duplicate(existingName: String): String = "Questo codice è già salvato come «$existingName»"

    private fun wrongLength(format: CodeFormat, length: Int): String = when (format) {
        CodeFormat.EAN_13 -> "Un codice EAN-13 ha 13 cifre, qui sono $length"
        CodeFormat.EAN_8 -> "Un codice EAN-8 ha 8 cifre, qui sono $length"
        CodeFormat.UPC_A -> "Un codice UPC-A ha 12 cifre, qui sono $length"
        CodeFormat.ITF -> "Un codice ITF ha un numero pari di cifre, qui sono $length"
        CodeFormat.CODABAR -> "Il Codabar deve avere almeno un carattere tra le lettere A–D di inizio e fine"
        else -> "Lunghezza non valida per ${formatLabel(format)}"
    }

    private fun invalidCharacters(format: CodeFormat): String = when (format) {
        CodeFormat.EAN_13, CodeFormat.EAN_8, CodeFormat.UPC_A, CodeFormat.ITF ->
            "Per ${formatLabel(format)} sono ammesse solo cifre"
        CodeFormat.CODE_128 -> "Il Code 128 accetta solo caratteri ASCII stampabili, senza accenti"
        CodeFormat.CODE_39 ->
            "Il Code 39 accetta solo lettere maiuscole, cifre e i simboli - . $ / + % e lo spazio"
        CodeFormat.CODABAR ->
            "Il Codabar accetta solo cifre e i simboli - \$ : / . +, con A–D solo all'inizio e alla fine"
        CodeFormat.QR -> "Caratteri non ammessi per il QR code"
    }
}
