package it.fido.app.domain

/**
 * Indirizzi distinti per le azioni su ogni carta. Due intent con lo stesso indirizzo sono uguali
 * per il sistema: i `PendingIntent` del widget si sovrascriverebbero e si aprirebbe la carta sbagliata.
 */
object CardLinks {

    private const val SCHEME = "fido"

    /** Indirizzo che apre il codice della carta [cardId]. */
    fun codeLink(cardId: Long): String = "$SCHEME://card/$cardId/code"

    /** Indirizzo che chiede la cancellazione della carta [cardId]. */
    fun deleteLink(cardId: Long): String = "$SCHEME://card/$cardId/delete"
}
