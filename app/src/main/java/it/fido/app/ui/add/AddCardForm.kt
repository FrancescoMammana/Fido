package it.fido.app.ui.add

import it.fido.app.domain.CodeError
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import it.fido.app.domain.TileLogos

/** Campi del modulo che possono ricevere il focus. */
enum class AddCardField { NAME, CODE }

/**
 * Ciò che l'utente ha scritto. [format] `null` vuol dire «codice a barre (automatico)».
 * [color] è il colore della tessera in ARGB, `null` per quello automatico.
 */
data class AddCardInput(
    val name: String = "",
    val code: String = "",
    val format: CodeFormat? = null,
    val color: Int? = null,
)

/**
 * Valutazione dell'input: codice normalizzato (quello che verrà salvato), formato reale,
 * errori e avvisi. Nessun errore visibile: decide [AddCardPresentation].
 */
data class AddCardCheck(
    val normalizedCode: String,
    val resolvedFormat: CodeFormat,
    val nameError: Boolean,
    val codeError: CodeError?,
    val checksumWarning: Boolean,
) {
    val isValid: Boolean get() = !nameError && codeError == null

    /** Primo campo sbagliato, nell'ordine in cui compaiono nel modulo. */
    val firstInvalid: AddCardField? = when {
        nameError -> AddCardField.NAME
        codeError != null -> AddCardField.CODE
        else -> null
    }
}

/** Regole pure del modulo di aggiunta. */
object AddCardForm {

    /** Formati sempre proposti. `null` è il codice a barre automatico. */
    private val standardChoices: List<CodeFormat?> = listOf(null, CodeFormat.EAN_13, CodeFormat.CODE_128, CodeFormat.QR)

    /**
     * Voci del selettore. Un formato iniziale fuori dalle quattro scelte (per esempio Code 39
     * dalla fotocamera) viene aggiunto in fondo, così resta visibile e salvabile.
     */
    fun formatChoices(initial: CodeFormat?): List<CodeFormat?> =
        if (initial == null || initial in standardChoices) standardChoices else standardChoices + initial

    /**
     * Colore da salvare. Il colore preso dalla foto è solo una proposta: se l'utente non ha scelto un colore
     * ([chosen] falso) e il nome è di una catena con logo, la carta si salva col colore automatico, così il
     * logo si vede. Negli altri casi vale [color]. Il nome cambia mentre si scrive: la regola vale ogni volta.
     */
    fun colorToSave(name: String, color: Int?, photoColor: Int?, chosen: Boolean): Int? {
        val proposal = !chosen && color != null && color == photoColor
        return if (proposal && TileLogos.keyOf(name, null) != null) null else color
    }

    /** Toglie gli a capo incollati nel campo del codice. */
    fun cleanCodeInput(raw: String): String = raw.filterNot { it == '\n' || it == '\r' }

    /** Valuta [input] con le stesse regole che usa il repository al salvataggio. */
    fun check(input: AddCardInput): AddCardCheck {
        val normalized = CodeRules.normalize(cleanCodeInput(input.code), input.format)
        val resolved = input.format ?: CodeRules.detectLinear(normalized)
        val automaticThirteenDigits = input.format == null && normalized.length == 13 && normalized.all { it in '0'..'9' }
        return AddCardCheck(
            normalizedCode = normalized,
            resolvedFormat = resolved,
            nameError = input.name.trim().isEmpty(),
            codeError = CodeRules.validate(normalized, resolved),
            // Automatico, 13 cifre, ma non è un EAN-13 valido: diventa Code 128, con un avviso.
            checksumWarning = automaticThirteenDigits && resolved == CodeFormat.CODE_128,
        )
    }
}
