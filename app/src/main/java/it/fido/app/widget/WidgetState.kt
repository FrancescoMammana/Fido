package it.fido.app.widget

import it.fido.app.domain.Card
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart

/** Cosa mostra il widget. Kotlin puro, così la logica si prova senza emulatore. */
sealed interface WidgetState {
    /** Primo caricamento in corso: non si mostra né l'elenco né lo stato vuoto. */
    data object Loading : WidgetState

    /** Lettura riuscita, nessuna carta. */
    data object Empty : WidgetState

    /** Lettura non riuscita: il widget lo dice invece di restare in caricamento. */
    data object Failed : WidgetState

    data class Ready(val cards: List<Card>) : WidgetState
}

fun widgetStateOf(cards: List<Card>): WidgetState =
    if (cards.isEmpty()) WidgetState.Empty else WidgetState.Ready(cards)

/**
 * Stati del widget a partire dall'elenco delle carte. Parte da [WidgetState.Loading] e, se la
 * lettura fallisce, passa a [WidgetState.Failed]. La cancellazione non viene inghiottita.
 */
fun widgetStates(cards: Flow<List<Card>>): Flow<WidgetState> = cards
    .map<List<Card>, WidgetState> { widgetStateOf(it) }
    .onStart { emit(WidgetState.Loading) }
    .catch { error ->
        if (error is CancellationException) throw error
        emit(WidgetState.Failed)
    }
