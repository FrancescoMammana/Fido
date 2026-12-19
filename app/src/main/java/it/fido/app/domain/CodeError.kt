package it.fido.app.domain

enum class CodeError {
    EMPTY,
    WRONG_LENGTH,
    INVALID_CHARACTERS,
    WRONG_CHECKSUM,
    TOO_LONG,
}
