package it.fido.app.domain

/**
 * Regole sul codice della carta: normalizzazione, riconoscimento del formato
 * lineare e validazione. Kotlin puro, nessuna dipendenza da Android o ZXing.
 *
 * Invariante: se [validate] restituisce `null`, `barcode.CodeEncoder.encode`
 * deve poter codificare il codice senza eccezioni.
 */
object CodeRules {

    /** Massimo per i formati lineari e Codabar, in caratteri. */
    const val LINEAR_MAX_LENGTH = 48

    /** Massimo per il QR, in caratteri. */
    const val QR_MAX_LENGTH = 1000

    /**
     * Massimo per il QR in byte UTF-8. Con correzione M, la modalità byte a
     * versione 40 contiene 2331 byte; si lascia margine per l'intestazione ECI.
     */
    const val QR_MAX_UTF8_BYTES = 2300

    private const val CODE39_CHARS = "ABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789-. $/+%"
    private const val CODABAR_BODY_CHARS = "0123456789-$:/.+"
    private const val CODABAR_START_STOP = "ABCD"

    /**
     * Formati in cui spazi e trattini sono solo impaginazione del numero stampato.
     * Negli altri (Code 128, Code 39, Codabar, QR) sono dati codificati nelle barre.
     */
    private val SEPARATORS_ARE_LAYOUT = setOf(
        CodeFormat.EAN_13,
        CodeFormat.EAN_8,
        CodeFormat.UPC_A,
        CodeFormat.ITF,
    )

    /**
     * Toglie spazi di contorno. Per `null` (automatico) e per EAN-13, EAN-8, UPC-A
     * e ITF, se tolti spazi e trattini restano solo cifre, restituisce solo le cifre.
     * Per Code 128, Code 39, Codabar e QR fa solo il trim: spazi e trattini interni
     * fanno parte del codice.
     */
    fun normalize(raw: String, format: CodeFormat?): String {
        val trimmed = raw.trim()
        val separatorsAreLayout = format == null || format in SEPARATORS_ARE_LAYOUT
        if (!separatorsAreLayout) return trimmed
        val compact = trimmed.filterNot { it.isWhitespace() || it == '-' }
        return if (compact.isNotEmpty() && compact.all(::isAsciiDigit)) compact else trimmed
    }

    /**
     * Formato automatico per un codice lineare: EAN-13 con 13 cifre, UPC-A con 12, EAN-8 con 8,
     * ciascuno solo se la cifra di controllo è corretta. Altrimenti Code 128.
     */
    fun detectLinear(code: String): CodeFormat = when (code.length) {
        13 -> if (validateGs1Digits(code, 13) == null) CodeFormat.EAN_13 else CodeFormat.CODE_128
        12 -> if (validateGs1Digits(code, 12) == null) CodeFormat.UPC_A else CodeFormat.CODE_128
        8 -> if (validateGs1Digits(code, 8) == null) CodeFormat.EAN_8 else CodeFormat.CODE_128
        else -> CodeFormat.CODE_128
    }

    /** Restituisce `null` se il codice è valido per il formato, altrimenti il motivo. */
    fun validate(code: String, format: CodeFormat): CodeError? {
        if (code.isEmpty()) return CodeError.EMPTY
        return when (format) {
            CodeFormat.EAN_13 -> validateGs1Digits(code, 13)
            CodeFormat.EAN_8 -> validateGs1Digits(code, 8)
            CodeFormat.UPC_A -> validateGs1Digits(code, 12)
            CodeFormat.CODE_128 -> validateCharset(code, LINEAR_MAX_LENGTH) { it.code in 32..126 }
            CodeFormat.CODE_39 -> validateCharset(code, LINEAR_MAX_LENGTH) { it in CODE39_CHARS }
            CodeFormat.ITF -> validateItf(code)
            CodeFormat.CODABAR -> validateCodabar(code)
            CodeFormat.QR -> validateQr(code)
        }
    }

    private fun validateGs1Digits(code: String, length: Int): CodeError? {
        if (code.length != length) return CodeError.WRONG_LENGTH
        if (!code.all(::isAsciiDigit)) return CodeError.INVALID_CHARACTERS
        val expected = gs1CheckDigit(code.dropLast(1))
        return if (code.last() - '0' == expected) null else CodeError.WRONG_CHECKSUM
    }

    private fun validateCharset(code: String, maxLength: Int, allowed: (Char) -> Boolean): CodeError? {
        if (code.length > maxLength) return CodeError.TOO_LONG
        if (!code.all(allowed)) return CodeError.INVALID_CHARACTERS
        return null
    }

    private fun validateItf(code: String): CodeError? {
        if (code.length > LINEAR_MAX_LENGTH) return CodeError.TOO_LONG
        if (!code.all(::isAsciiDigit)) return CodeError.INVALID_CHARACTERS
        if (code.length % 2 != 0) return CodeError.WRONG_LENGTH
        return null
    }

    private fun validateCodabar(code: String): CodeError? {
        if (code.length > LINEAR_MAX_LENGTH) return CodeError.TOO_LONG
        val body = codabarBody(code)
        if (body.isEmpty()) return CodeError.WRONG_LENGTH
        if (!body.all { it in CODABAR_BODY_CHARS }) return CodeError.INVALID_CHARACTERS
        return null
    }

    private fun validateQr(code: String): CodeError? {
        if (code.length > QR_MAX_LENGTH) return CodeError.TOO_LONG
        if (code.toByteArray(Charsets.UTF_8).size > QR_MAX_UTF8_BYTES) return CodeError.TOO_LONG
        return null
    }

    /**
     * Corpo del Codabar senza i caratteri di inizio e fine A–D. Vale solo se
     * il codice inizia e finisce entrambi con A–D; altrimenti è il codice intero.
     */
    fun codabarBody(code: String): String =
        if (code.length >= 2 && code.first() in CODABAR_START_STOP && code.last() in CODABAR_START_STOP) {
            code.substring(1, code.length - 1)
        } else {
            code
        }

    /** Cifra di controllo GS1 (EAN-13, EAN-8, UPC-A): pesi 3 e 1 alternati da destra. */
    private fun gs1CheckDigit(payload: String): Int {
        var sum = 0
        for ((index, char) in payload.reversed().withIndex()) {
            val weight = if (index % 2 == 0) 3 else 1
            sum += (char - '0') * weight
        }
        return (10 - sum % 10) % 10
    }

    private fun isAsciiDigit(c: Char): Boolean = c in '0'..'9'
}
