package it.fido.app.domain

/**
 * Logo della tessera: si mostra solo con il colore automatico (nessun colore scelto dall'utente) e
 * solo se la catena riconosciuta dal [BrandCatalog] ha un logo con licenza libera. Kotlin puro.
 */
object TileLogos {

    /** Chiave del logo da mostrare per una carta con [name] e [savedColor], o `null` se non c'è. */
    fun keyOf(name: String, savedColor: Int?): String? =
        if (savedColor == null) BrandCatalog.match(name)?.logo else null

    fun keyOf(card: Card): String? = keyOf(card.name, card.color)
}
