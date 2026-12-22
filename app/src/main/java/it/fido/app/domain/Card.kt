package it.fido.app.domain

/**
 * Una carta fedeltà. [color] è il colore della tessera scelto dall'utente o preso da una foto,
 * in ARGB; `null` vuol dire automatico (vedi [TileColors.backgroundOf]). [logo] è il logo scelto,
 * automatico di default (vedi [TileLogos.keyOf]).
 */
data class Card(
    val id: Long = 0,
    val name: String,
    val code: String,
    val format: CodeFormat,
    val color: Int? = null,
    val logo: LogoChoice = LogoChoice.Automatic,
)
