package it.fido.app.importer

/**
 * Esito di un'importazione: carte salvate, carte già presenti (nel file o nell'app) e le voci
 * non importate, in ordine di posizione.
 */
data class ImportSummary(
    val added: Int,
    val duplicates: Int,
    val problems: List<ImportProblem>,
)
