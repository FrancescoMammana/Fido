package it.fido.app.barcode

import android.graphics.Bitmap
import com.google.zxing.common.BitMatrix

/**
 * Converte la matrice in bitmap bianco e nero.
 *
 * - QR (matrice quadrata): ingrandimento di un fattore intero in entrambe le direzioni.
 * - Lineari (matrice alta un modulo): ingrandimento intero in larghezza, e le barre
 *   occupano tutta l'altezza massima. Un fattore intero in altezza darebbe una striscia sottile.
 */
object CodeBitmap {

    const val BLACK = 0xFF000000.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()

    data class PixelSize(val width: Int, val height: Int)

    /**
     * Dimensioni in pixel del bitmap finale, entro [maxWidth] x [maxHeight].
     *
     * @throws IllegalArgumentException se la matrice non entra nei massimi a un pixel per modulo.
     */
    fun outputSize(moduleWidth: Int, moduleHeight: Int, maxWidth: Int, maxHeight: Int): PixelSize {
        require(moduleWidth > 0 && moduleHeight > 0) { "La matrice deve avere dimensioni positive" }
        require(maxWidth > 0 && maxHeight > 0) { "I massimi devono essere positivi" }
        return if (moduleHeight == 1) {
            val scale = maxWidth / moduleWidth
            require(scale >= 1) { "Il codice non entra in larghezza ($maxWidth px)" }
            PixelSize(moduleWidth * scale, maxHeight)
        } else {
            val scale = minOf(maxWidth / moduleWidth, maxHeight / moduleHeight)
            require(scale >= 1) { "Il codice non entra in ${maxWidth}x$maxHeight" }
            PixelSize(moduleWidth * scale, moduleHeight * scale)
        }
    }

    /** Pixel ARGB, riga per riga, della matrice ridimensionata a [size]. */
    fun argbPixels(matrix: BitMatrix, size: PixelSize): IntArray {
        require(size.width > 0 && size.height > 0) { "Dimensioni non valide" }
        val pixels = IntArray(size.width * size.height)
        for (y in 0 until size.height) {
            val moduleY = y * matrix.height / size.height
            for (x in 0 until size.width) {
                val moduleX = x * matrix.width / size.width
                pixels[y * size.width + x] = if (matrix.get(moduleX, moduleY)) BLACK else WHITE
            }
        }
        return pixels
    }

    /**
     * @throws IllegalArgumentException se la matrice non entra nei massimi a un pixel per modulo.
     */
    fun toBitmap(matrix: BitMatrix, maxWidth: Int, maxHeight: Int): Bitmap {
        val size = outputSize(matrix.width, matrix.height, maxWidth, maxHeight)
        return Bitmap.createBitmap(argbPixels(matrix, size), size.width, size.height, Bitmap.Config.ARGB_8888)
    }
}
