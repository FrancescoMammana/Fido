package it.fido.app.barcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.LuminanceSource
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.Result
import com.google.zxing.common.BitMatrix
import com.google.zxing.common.GlobalHistogramBinarizer

/**
 * Rilettura della matrice con il reader ZXing. Il formato è limitato a quello
 * atteso, così un UPC-A non può essere letto come EAN-13.
 *
 * La matrice viene ingrandita di [scale] pixel per modulo prima della lettura:
 * con un pixel per modulo il rilevatore QR di ZXing fatica, mentre una foto
 * reale ha moduli di più pixel. Il contenuto letto resta quello di CodeEncoder.
 */
object ZxingTestReader {

    fun read(matrix: BitMatrix, format: BarcodeFormat, itfLength: Int? = null, scale: Int = 4): Result =
        decode(MatrixLuminanceSource(matrix, scale), format, itfLength)

    /** Rilettura di pixel ARGB già ridimensionati (es. dal bitmap prodotto da CodeBitmap). */
    fun readPixels(pixels: IntArray, width: Int, height: Int, format: BarcodeFormat, itfLength: Int? = null): Result =
        decode(RGBLuminanceSource(width, height, pixels), format, itfLength)

    private fun decode(source: LuminanceSource, format: BarcodeFormat, itfLength: Int?): Result {
        val hints = mutableMapOf<DecodeHintType, Any>(
            DecodeHintType.POSSIBLE_FORMATS to listOf(format),
            DecodeHintType.CHARACTER_SET to "UTF-8",
            DecodeHintType.TRY_HARDER to true,
        )
        if (itfLength != null) {
            hints[DecodeHintType.ALLOWED_LENGTHS] = intArrayOf(itfLength)
        }
        val bitmap = BinaryBitmap(GlobalHistogramBinarizer(source))
        return MultiFormatReader().apply { setHints(hints) }.decode(bitmap)
    }

    private class MatrixLuminanceSource(private val matrix: BitMatrix, private val scale: Int) :
        LuminanceSource(matrix.width * scale, matrix.height * scale) {

        private fun isBlack(x: Int, y: Int): Boolean = matrix.get(x / scale, y / scale)

        override fun getRow(y: Int, row: ByteArray?): ByteArray {
            val out = if (row == null || row.size < width) ByteArray(width) else row
            for (x in 0 until width) {
                out[x] = if (isBlack(x, y)) BLACK else WHITE
            }
            return out
        }

        override fun getMatrix(): ByteArray =
            ByteArray(width * height) { i -> if (isBlack(i % width, i / width)) BLACK else WHITE }

        private companion object {
            val BLACK: Byte = 0x00
            val WHITE: Byte = 0xFF.toByte()
        }
    }
}
