package it.fido.app.barcode

import android.graphics.Bitmap
import com.google.zxing.common.BitMatrix

/**
 * Converte la matrice in bitmap bianco e nero.
 *
 * - QR (matrice quadrata): ingrandimento di un fattore intero in entrambe le direzioni.
 * - Lineari orizzontali (matrice alta un modulo): ingrandimento intero in larghezza. Le barre
 *   sono alte al più il 60% della larghezza del riquadro, centrate in verticale.
 *   Un'altezza piena darebbe barre troppo alte per essere lette con comodità.
 * - Lineari ruotati di 90°: le barre sono orizzontali, la lunghezza del codice segue
 *   l'altezza disponibile con il fattore intero più grande.
 */
object CodeBitmap {

    const val BLACK = 0xFF000000.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()

    /**
     * Sotto questo fattore intero in larghezza un lineare orizzontale è troppo stretto per essere
     * letto bene: a 2 px per modulo su uno schermo denso sono circa 0,12 mm.
     */
    private const val MIN_HORIZONTAL_FACTOR = 3

    data class PixelSize(val width: Int, val height: Int)

    /** Disposizione di un codice lineare nel riquadro. */
    enum class Orientation { HORIZONTAL, ROTATED }

    /** Disposizione scelta e dimensioni del bitmap risultante. */
    data class Fit(val orientation: Orientation, val size: PixelSize)

    /**
     * Sceglie la disposizione di un lineare di [moduleCount] moduli in un riquadro
     * [maxWidth] x [maxHeight], confrontando i fattori interi che ciascuna consente.
     *
     * - Orizzontale se il fattore in larghezza è almeno 3.
     * - Altrimenti ruotato, se ruotando il fattore in altezza è maggiore.
     * - Altrimenti orizzontale, se entra almeno con fattore 1.
     * - `null` se non entra in nessuna delle due disposizioni.
     */
    fun chooseLinearOrientation(moduleCount: Int, maxWidth: Int, maxHeight: Int): Orientation? {
        require(moduleCount > 0) { "Il codice deve avere almeno un modulo" }
        require(maxWidth > 0 && maxHeight > 0) { "I massimi devono essere positivi" }
        val horizontalFactor = maxWidth / moduleCount
        val rotatedFactor = maxHeight / moduleCount
        return when {
            horizontalFactor >= MIN_HORIZONTAL_FACTOR -> Orientation.HORIZONTAL
            rotatedFactor > horizontalFactor -> Orientation.ROTATED
            horizontalFactor >= 1 -> Orientation.HORIZONTAL
            else -> null
        }
    }

    /**
     * Altezza in pixel delle barre orizzontali: il 60% della larghezza del riquadro,
     * al più l'altezza disponibile, e almeno 1 pixel.
     */
    fun horizontalBarHeight(maxWidth: Int, maxHeight: Int): Int {
        require(maxWidth > 0 && maxHeight > 0) { "I massimi devono essere positivi" }
        return minOf(maxHeight, maxOf(1, maxWidth * 3 / 5))
    }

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

    /**
     * Dimensioni del lineare ruotato di 90°: la lunghezza di [moduleCount] moduli
     * occupa l'altezza, con il fattore intero più grande che entra in [maxHeight].
     * La larghezza è quella disponibile.
     *
     * @throws IllegalArgumentException se il codice non entra in altezza a un pixel per modulo.
     */
    fun rotatedOutputSize(moduleCount: Int, maxWidth: Int, maxHeight: Int): PixelSize {
        require(moduleCount > 0) { "La matrice deve avere dimensioni positive" }
        require(maxWidth > 0 && maxHeight > 0) { "I massimi devono essere positivi" }
        val scale = maxHeight / moduleCount
        require(scale >= 1) { "Il codice non entra in altezza ($maxHeight px)" }
        return PixelSize(maxWidth, moduleCount * scale)
    }

    /**
     * Disposizione e dimensioni della matrice entro i massimi, o `null` se non entra
     * in nessun modo. Un QR non viene mai ruotato.
     */
    fun fit(matrix: BitMatrix, maxWidth: Int, maxHeight: Int): Fit? {
        if (matrix.height != 1) {
            val size = try {
                outputSize(matrix.width, matrix.height, maxWidth, maxHeight)
            } catch (e: IllegalArgumentException) {
                return null
            }
            return Fit(Orientation.HORIZONTAL, size)
        }
        return when (chooseLinearOrientation(matrix.width, maxWidth, maxHeight) ?: return null) {
            Orientation.HORIZONTAL -> Fit(
                Orientation.HORIZONTAL,
                outputSize(matrix.width, 1, maxWidth, horizontalBarHeight(maxWidth, maxHeight)),
            )
            Orientation.ROTATED -> Fit(Orientation.ROTATED, rotatedOutputSize(matrix.width, maxWidth, maxHeight))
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

    /** Pixel ARGB del lineare ruotato di 90°: ogni riga segue un modulo della matrice lineare. */
    fun rotatedArgbPixels(matrix: BitMatrix, size: PixelSize): IntArray {
        require(matrix.height == 1) { "La rotazione vale solo per i lineari" }
        require(size.width > 0 && size.height > 0) { "Dimensioni non valide" }
        val pixels = IntArray(size.width * size.height)
        for (y in 0 until size.height) {
            val moduleX = y * matrix.width / size.height
            val color = if (matrix.get(moduleX, 0)) BLACK else WHITE
            pixels.fill(color, y * size.width, (y + 1) * size.width)
        }
        return pixels
    }

    /** Pixel ARGB della matrice secondo la disposizione scelta da [fit]. */
    fun argbPixels(matrix: BitMatrix, fit: Fit): IntArray = when (fit.orientation) {
        Orientation.HORIZONTAL -> argbPixels(matrix, fit.size)
        Orientation.ROTATED -> rotatedArgbPixels(matrix, fit.size)
    }

    /**
     * @throws IllegalArgumentException se la matrice non entra nei massimi a un pixel per modulo.
     */
    fun toBitmap(matrix: BitMatrix, maxWidth: Int, maxHeight: Int): Bitmap {
        val size = outputSize(matrix.width, matrix.height, maxWidth, maxHeight)
        return Bitmap.createBitmap(argbPixels(matrix, size), size.width, size.height, Bitmap.Config.ARGB_8888)
    }

    /**
     * Bitmap della matrice entro i massimi, anche ruotato, oppure `null` se il codice
     * non entra. Nessuna eccezione per il caso «non entra»: è un esito normale.
     */
    fun render(matrix: BitMatrix, maxWidth: Int, maxHeight: Int): Bitmap? {
        val fit = fit(matrix, maxWidth, maxHeight) ?: return null
        return Bitmap.createBitmap(argbPixels(matrix, fit), fit.size.width, fit.size.height, Bitmap.Config.ARGB_8888)
    }
}
