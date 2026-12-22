package it.fido.app.domain

/**
 * Logo della tessera. Con la scelta [LogoChoice.Automatic] si mostra solo con colore automatico
 * (nessun colore scelto dall'utente) e solo se la catena riconosciuta dal [BrandCatalog] ha un logo
 * incluso nell'app. Una scelta esplicita vince su nome e colore. Kotlin puro.
 */
object TileLogos {

    /** Chiave del logo da mostrare per una carta con [name], [savedColor] e [logo], o `null` se non c'è. */
    fun keyOf(name: String, savedColor: Int?, logo: LogoChoice = LogoChoice.Automatic): String? = when (logo) {
        is LogoChoice.Chain -> logo.key
        LogoChoice.None -> null
        LogoChoice.Automatic -> if (savedColor == null) BrandCatalog.match(name)?.logo else null
    }

    fun keyOf(card: Card): String? = keyOf(card.name, card.color, card.logo)

    /**
     * Vero se il logo automatico c'è per il nome ma il [savedColor] lo nasconde: la schermata di modifica
     * lo dice, perché un logo che non compare senza spiegazione sembra un guasto.
     */
    fun hiddenByColor(name: String, savedColor: Int?, logo: LogoChoice = LogoChoice.Automatic): Boolean =
        logo == LogoChoice.Automatic && savedColor != null && keyOf(name, null) != null

    /** Nome della catena con logo riconosciuta nel [name], o `null`: per l'etichetta del logo automatico. */
    fun automaticBrandName(name: String): String? = BrandCatalog.match(name)?.takeIf { it.logo != null }?.name
}
