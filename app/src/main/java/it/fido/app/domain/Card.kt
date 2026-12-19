package it.fido.app.domain

data class Card(
    val id: Long = 0,
    val name: String,
    val code: String,
    val format: CodeFormat,
)
