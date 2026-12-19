package it.fido.app.data

import it.fido.app.domain.Card
import it.fido.app.domain.CodeError

/** Esito di [CardRepository.add]. */
sealed interface AddResult {
    /** Carta salvata. */
    data class Added(val card: Card) : AddResult

    /** Esiste già una carta con lo stesso codice normalizzato. */
    data class Duplicate(val existing: Card) : AddResult

    /** Il nome è vuoto dopo aver tolto gli spazi di contorno. */
    data object InvalidName : AddResult

    /** Il codice non è valido per il formato scelto o rilevato. */
    data class InvalidCode(val error: CodeError) : AddResult
}
