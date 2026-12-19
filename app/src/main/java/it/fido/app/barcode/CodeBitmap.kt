package it.fido.app.barcode

import android.graphics.Bitmap
import com.google.zxing.common.BitMatrix

/**
 * Converte la matrice in bitmap bianco e nero, ingrandita di un fattore intero
 * per restare nitida.
 */
object CodeBitmap {

    const val BLACK = 0xFF000000.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()

    /**
     * Fattore intero più grande con cui una matrice di [moduleWidth] x [moduleHeight]
     * sta in [maxWidth] x [maxHeight]. Restituisce 0 se non ci sta nemmeno a un pixel per modulo.
     */
    fun integerScale(moduleWidth: Int, moduleHeight: Int, maxWidth: Int, maxHeight: Int): Int {
        require(moduleWidth > 0 && moduleHeight > 0) { "La matrice deve avere dimensioni positive" }
        require(maxWidth > 0 && maxHeight > 0) { "I massimi devono essere positivi" }
        return minOf(maxWidth / moduleWidth, maxHeight / moduleHeight)
    }

    /** Pixel ARGB della matrice ingrandita di [scale], riga per riga. */
    fun argbPixels(matrix: BitMatrix, scale: Int): IntArray {
        require(scale >= 1) { "Il fattore di scala deve essere almeno 1" }
        val width = matrix.width * scale
        val height = matrix.height * scale
        val pixels = IntArray(width * height)
        for (y in 0 until height) {
            for (x in 0 until width) {
                pixels[y * width + x] = if (matrix.get(x / scale, y / scale)) BLACK else WHITE
            }
        }
        return pixels
    }

    /**
     * @throws IllegalArgumentException se la matrice non sta nei massimi nemmeno a un pixel per modulo.
     */
    fun toBitmap(matrix: BitMatrix, maxWidth: Int, maxHeight: Int): Bitmap {
        val scale = integerScale(matrix.width, matrix.height, maxWidth, maxHeight)
        require(scale >= 1) { "La matrice non entra in ${maxWidth}x$maxHeight" }
        return Bitmap.createBitmap(
            argbPixels(matrix, scale),
            matrix.width * scale,
            matrix.height * scale,
            Bitmap.Config.ARGB_8888,
        )
    }
}
