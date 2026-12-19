package it.fido.app.barcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.google.zxing.common.BitMatrix
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules

/**
 * Genera la matrice di moduli del codice con ZXing. Un modulo vale un pixel,
 * la quiet zone è inclusa e le dimensioni sono quelle naturali del formato.
 */
object CodeEncoder {

    /** Quiet zone del QR, per lato, in moduli. */
    private const val QR_QUIET_ZONE = 4

    /**
     * Quiet zone dei lineari in moduli per lato. ZXing interpreta il margine dei
     * lineari come totale dei due lati, quindi il valore passato è il doppio.
     */
    private const val LINEAR_QUIET_ZONE_PER_SIDE = 11
    private const val LINEAR_MARGIN_HINT = LINEAR_QUIET_ZONE_PER_SIDE * 2

    /**
     * @throws IllegalArgumentException se [CodeRules.validate] non accetta il codice.
     */
    fun encode(code: String, format: CodeFormat): BitMatrix {
        CodeRules.validate(code, format)?.let { error ->
            throw IllegalArgumentException("Codice non valido per $format: $error")
        }
        val hints: Map<EncodeHintType, Any> = if (format.isQr) {
            mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.M,
                EncodeHintType.MARGIN to QR_QUIET_ZONE,
            )
        } else {
            mapOf(EncodeHintType.MARGIN to LINEAR_MARGIN_HINT)
        }
        return MultiFormatWriter().encode(code, zxingFormat(format), 0, 0, hints)
    }

    private fun zxingFormat(format: CodeFormat): BarcodeFormat = when (format) {
        CodeFormat.EAN_13 -> BarcodeFormat.EAN_13
        CodeFormat.EAN_8 -> BarcodeFormat.EAN_8
        CodeFormat.UPC_A -> BarcodeFormat.UPC_A
        CodeFormat.CODE_128 -> BarcodeFormat.CODE_128
        CodeFormat.CODE_39 -> BarcodeFormat.CODE_39
        CodeFormat.ITF -> BarcodeFormat.ITF
        CodeFormat.CODABAR -> BarcodeFormat.CODABAR
        CodeFormat.QR -> BarcodeFormat.QR_CODE
    }
}
