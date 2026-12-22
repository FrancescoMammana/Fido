package it.fido.app.barcode

import it.fido.app.domain.CodeFormat

/**
 * Forma standard di EAN-13, EAN-8 e UPC-A: quali moduli delle barre scendono più in basso
 * (guardie e moduli centrali) e in quali gruppi stanno le cifre stampate sotto il codice.
 *
 * Kotlin puro, senza Android. Le posizioni sono in moduli, contati da sinistra senza la quiet
 * zone: il modulo 0 è la prima barra del codice. Le cifre esterne hanno posizione negativa
 * (a sinistra) o oltre la fine (a destra), dentro la quiet zone.
 */
object LinearStandard {

    /** Di quanti moduli le barre di guardia scendono oltre le barre normali. */
    const val GUARD_EXTENSION_MODULES = 5

    /**
     * Altezza della fascia delle cifre sotto le barre normali, in moduli: un modulo di margine sopra,
     * poi cifre alte circa 8 moduli che sporgono sotto le guardie.
     */
    const val DIGITS_BAND_MODULES = 9

    /** Margine tra le barre normali e le cifre, in moduli. */
    const val DIGITS_MARGIN_MODULES = 1

    /** Quiet zone per lato, in moduli, come in [CodeEncoder]. */
    const val QUIET_ZONE_MODULES = 11

    /** Un gruppo di cifre: [text] occupa i moduli da [firstModule] per [moduleCount] moduli. */
    data class DigitGroup(val text: String, val firstModule: Int, val moduleCount: Int)

    /** Riquadro in pixel di un gruppo di cifre: sotto le barre normali, tra le guardie. */
    data class DigitBox(val text: String, val left: Int, val right: Int, val top: Int, val bottom: Int)

    /** Moduli del codice senza quiet zone, o `null` se il formato non ha la forma standard. */
    fun codeModules(format: CodeFormat): Int? = when (format) {
        CodeFormat.EAN_13, CodeFormat.UPC_A -> 95
        CodeFormat.EAN_8 -> 67
        else -> null
    }

    /** Moduli delle barre che si allungano (senza quiet zone), in ordine. Vuoto se non ce ne sono. */
    fun longModules(format: CodeFormat): List<IntRange> = when (format) {
        CodeFormat.EAN_13 -> listOf(0..2, 45..49, 92..94)
        CodeFormat.EAN_8 -> listOf(0..2, 31..35, 64..66)
        CodeFormat.UPC_A -> listOf(0..9, 45..49, 85..94)
        else -> emptyList()
    }

    /**
     * Gruppi di cifre del codice. Vuoto se il formato non ha cifre stampate (Code 128, QR, …)
     * o se [code] non ha il numero di cifre del formato.
     */
    fun digitGroups(format: CodeFormat, code: String): List<DigitGroup> {
        if (!code.all { it in '0'..'9' }) return emptyList()
        return when (format) {
            CodeFormat.EAN_13 -> if (code.length == 13) {
                listOf(
                    DigitGroup(code.substring(0, 1), -QUIET_ZONE_MODULES, QUIET_ZONE_MODULES),
                    DigitGroup(code.substring(1, 7), 3, 42),
                    DigitGroup(code.substring(7, 13), 50, 42),
                )
            } else {
                emptyList()
            }
            CodeFormat.EAN_8 -> if (code.length == 8) {
                listOf(
                    DigitGroup(code.substring(0, 4), 3, 28),
                    DigitGroup(code.substring(4, 8), 36, 28),
                )
            } else {
                emptyList()
            }
            CodeFormat.UPC_A -> if (code.length == 12) {
                listOf(
                    DigitGroup(code.substring(0, 1), -QUIET_ZONE_MODULES, QUIET_ZONE_MODULES),
                    DigitGroup(code.substring(1, 6), 10, 35),
                    DigitGroup(code.substring(6, 11), 50, 35),
                    DigitGroup(code.substring(11, 12), 95, QUIET_ZONE_MODULES),
                )
            } else {
                emptyList()
            }
            else -> emptyList()
        }
    }

    /**
     * Quiet zone per lato, in moduli, di una matrice di [totalModules] moduli del formato.
     * Per i formati senza forma standard è zero.
     */
    fun quietModules(format: CodeFormat, totalModules: Int): Int =
        codeModules(format)?.let { (totalModules - it) / 2 } ?: 0

    /**
     * Riquadri in pixel delle cifre. Ogni gruppo sta nei suoi moduli, quindi tra le guardie, nella
     * fascia sotto le barre normali [barHeight] che va fino a [bandPx] pixel sotto di esse, con il
     * margine di [DIGITS_MARGIN_MODULES] sopra. Le cifre esterne stanno nella quiet zone.
     *
     * Vuoto se la fascia non ha spazio per le cifre.
     */
    fun digitBoxes(
        format: CodeFormat,
        code: String,
        factor: Int,
        quietModules: Int,
        barHeight: Int,
        bandPx: Int,
    ): List<DigitBox> {
        if (factor < 1) return emptyList()
        val top = barHeight + DIGITS_MARGIN_MODULES * factor
        val bottom = barHeight + bandPx
        if (bottom <= top) return emptyList()
        return digitGroups(format, code).map { group ->
            val left = (quietModules + group.firstModule) * factor
            DigitBox(group.text, left, left + group.moduleCount * factor, top, bottom)
        }
    }
}
