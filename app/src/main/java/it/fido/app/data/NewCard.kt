package it.fido.app.data

import it.fido.app.domain.CodeFormat

/** Dati di una carta da inserire in blocco. Con [format] nullo il formato è automatico. */
data class NewCard(
    val name: String,
    val code: String,
    val format: CodeFormat?,
)
