package it.fido.app.importer

import it.fido.app.domain.CodeFormat
import it.fido.app.domain.LogoChoice

/** Esito del parsing di un file di importazione. */
data class ParseResult(
    val entries: List<ParsedCard>,
    val problems: List<ImportProblem>,
)

/**
 * Carta letta dal file. [code] è normalizzato e valido per [format]. Con [format] nullo
 * il formato è automatico: lo decide il repository con `CodeRules.detectLinear`.
 * [color] è il colore ARGB della tessera, `null` per automatico. [logo] è il logo scelto,
 * automatico se il file non ne indica uno valido. [position] parte da 1 e segue l'ordine
 * delle voci nel file.
 */
data class ParsedCard(
    val position: Int,
    val name: String,
    val code: String,
    val format: CodeFormat?,
    val color: Int? = null,
    val logo: LogoChoice = LogoChoice.Automatic,
)

/**
 * Voce che non è stata importata. [position] parte da 1; vale 0 solo per
 * [ImportReason.UNRECOGNIZED_FILE], che riguarda l'intero file.
 */
data class ImportProblem(
    val position: Int,
    val reason: ImportReason,
    val name: String?,
)

enum class ImportReason {
    MISSING_NAME,
    MISSING_CODE,
    INVALID_CODE,
    MALFORMED,
    UNRECOGNIZED_FILE,
}
