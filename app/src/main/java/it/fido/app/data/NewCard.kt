package it.fido.app.data

import it.fido.app.domain.CodeFormat
import it.fido.app.domain.LogoChoice

/**
 * Dati di una carta da inserire in blocco. Con [format] nullo il formato è automatico. [color] è il
 * colore ARGB della tessera, `null` per automatico; [logo] è il logo scelto.
 */
data class NewCard(
    val name: String,
    val code: String,
    val format: CodeFormat?,
    val color: Int? = null,
    val logo: LogoChoice = LogoChoice.Automatic,
)
