package it.fido.app.widget

import it.fido.app.domain.Card
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen

/**
 * Cosa mostra il widget. Il primo stato viene letto prima della composizione, quindi non esiste
 * uno stato di caricamento che faccia lampeggiare il widget.
 */
sealed interface WidgetState {
    /** Lettura riuscita, nessuna carta. */
    data object Empty : WidgetState

    /** Lettura non riuscita: il widget lo dice e riprova (vedi [widgetStates]). */
    data object Failed : WidgetState

    data class Ready(val cards: List<Card>) : WidgetState
}

fun widgetStateOf(cards: List<Card>): WidgetState =
    if (cards.isEmpty()) WidgetState.Empty else WidgetState.Ready(cards)

/** Nuovi tentativi dopo un errore di lettura, e attesa tra due tentativi. */
const val WIDGET_READ_RETRIES = 3L
const val WIDGET_RETRY_DELAY_MS = 2_000L

/**
 * Stati del widget a partire dall'elenco delle carte. Dopo un errore emette [WidgetState.Failed],
 * poi riprova a leggere fino a [retries] volte, con [retryDelayMs] di attesa. Se una lettura
 * riesce, il flusso torna a [WidgetState.Ready] o [WidgetState.Empty]. Esaurite le prove il flusso
 * si chiude: il widget si aggiorna di nuovo all'apertura dell'app. La cancellazione non viene inghiottita.
 */
fun widgetStates(
    cards: Flow<List<Card>>,
    retries: Long = WIDGET_READ_RETRIES,
    retryDelayMs: Long = WIDGET_RETRY_DELAY_MS,
): Flow<WidgetState> = cards
    .map<List<Card>, WidgetState> { widgetStateOf(it) }
    .retryWhen { cause, attempt ->
        if (cause is CancellationException) throw cause
        emit(WidgetState.Failed)
        if (attempt >= retries) return@retryWhen false
        delay(retryDelayMs)
        true
    }
    // Esaurite le prove il flusso finisce senza eccezione; la cancellazione passa sempre.
    .catch { error -> if (error is CancellationException) throw error }
