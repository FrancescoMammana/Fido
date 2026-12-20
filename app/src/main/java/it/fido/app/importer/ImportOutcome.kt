package it.fido.app.importer

/** Esito completo dell'importazione da file, letto e salvato. */
sealed interface ImportOutcome {
    data class Finished(val summary: ImportSummary) : ImportOutcome

    data class Failed(val failure: ImportFailure) : ImportOutcome
}

/** Motivo per cui il file non è stato letto o le carte non sono state salvate. */
enum class ImportFailure {
    TOO_LARGE,
    DENIED,
    READ_ERROR,
    NO_STREAM,
    SAVE_ERROR,
    UNEXPECTED,
}
