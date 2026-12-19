package it.fido.app.domain

/**
 * Simbologia reale del codice della carta. Una carta letta come Code 39
 * viene mostrata come Code 39, non convertita in un altro formato.
 */
enum class CodeFormat {
    EAN_13,
    EAN_8,
    UPC_A,
    CODE_128,
    CODE_39,
    ITF,
    CODABAR,
    QR;

    val isQr: Boolean
        get() = this == QR
}
