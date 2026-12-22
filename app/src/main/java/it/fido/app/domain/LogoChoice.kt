package it.fido.app.domain

/**
 * Logo scelto per una carta. [Automatic]: il logo della catena riconosciuta dal nome, solo con colore
 * automatico. [None]: nessun logo. [Chain]: il logo di una catena del [BrandCatalog], sempre visibile.
 *
 * Nel database è un testo, vedi [toStored] e [fromStored]. Kotlin puro.
 */
sealed interface LogoChoice {

    data object Automatic : LogoChoice

    data object None : LogoChoice

    /** [key] è la chiave del logo di una catena del catalogo (vedi `ui/LogoResources`). */
    data class Chain(val key: String) : LogoChoice

    /** Testo da salvare: `null` per automatico, [NONE_TEXT] per nessun logo, altrimenti la chiave. */
    fun toStored(): String? = when (this) {
        Automatic -> null
        None -> NONE_TEXT
        is Chain -> key
    }

    companion object {
        /** Valore salvato per «Nessun logo». Non è una chiave: nessuna catena ha questo nome. */
        const val NONE_TEXT = "-"

        /** Dal testo salvato. Una chiave che non è nel catalogo, o `null`, vale [Automatic]. */
        fun fromStored(text: String?): LogoChoice = when {
            text == null -> Automatic
            text == NONE_TEXT -> None
            BrandCatalog.brandForLogo(text) != null -> Chain(text)
            else -> Automatic
        }
    }
}
