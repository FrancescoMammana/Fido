package it.fido.app.barcode

import android.graphics.Bitmap
import androidx.core.graphics.createBitmap
import com.google.zxing.common.BitMatrix
import it.fido.app.domain.CodeFormat
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * Converte la matrice in bitmap bianco e nero.
 *
 * - QR (matrice quadrata): ingrandimento di un fattore intero in entrambe le direzioni.
 * - Lineari orizzontali (matrice alta un modulo): ingrandimento intero in larghezza, con un massimo
 *   per modulo (vedi [maxModulePx]). Le barre sono alte il 45% della larghezza del codice, al più
 *   l'altezza disponibile. EAN-13, EAN-8 e UPC-A hanno la forma standard: barre di guardia più
 *   lunghe e cifre sotto le barre (vedi [LinearStandard]).
 * - Lineari ruotati di 90°: le barre sono orizzontali, la lunghezza del codice segue l'altezza
 *   disponibile con il fattore intero più grande, al più il massimo per il lato ruotato.
 *
 * Solo il disegno delle cifre usa Canvas (vedi [CodeDigits]); le barre sono pixel esatti.
 */
object CodeBitmap {

    const val BLACK = 0xFF000000.toInt()
    const val WHITE = 0xFFFFFFFF.toInt()

    /** Sotto questo fattore intero in larghezza un lineare orizzontale è troppo stretto per essere letto. */
    private const val MIN_HORIZONTAL_FACTOR = 3

    /** Modulo al più di questa misura, in millimetri: la misura nominale EAN è 0,33 mm, lo standard arriva a 0,66 mm. */
    const val MAX_MODULE_MM = 0.43

    /** Il massimo non scende mai sotto questo numero di pixel per modulo, se lo spazio lo consente. */
    const val MIN_MODULE_PX = 2

    /** Oltre questo scarto relativo da densityDpi, xdpi e ydpi non sono affidabili. */
    private const val DPI_TOLERANCE = 0.25

    data class PixelSize(val width: Int, val height: Int)

    /** Disposizione di un codice lineare nel riquadro. */
    enum class Orientation { HORIZONTAL, ROTATED }

    /**
     * Massimo del modulo in pixel per le due direzioni: [horizontalPx] per i lineari orizzontali
     * (si misura con xdpi), [rotatedPx] per quelli ruotati (ydpi).
     */
    data class ModuleLimit(val horizontalPx: Int, val rotatedPx: Int)

    /**
     * Disposizione scelta e dimensioni del bitmap risultante.
     *
     * Per i lineari orizzontali: il modulo misura [factor] pixel; le barre normali sono alte
     * [barHeight] pixel; le barre di guardia ([longModules], coordinate della matrice con la quiet
     * zone) scendono di altri [longExtension] pixel; sotto le barre c'è la fascia delle cifre, alta
     * [digitBand] pixel (0 se il formato non ha cifre). `size.height` è `barHeight + digitBand`.
     */
    data class Fit(
        val orientation: Orientation,
        val size: PixelSize,
        val factor: Int,
        val barHeight: Int = size.height,
        val longModules: List<IntRange> = emptyList(),
        val longExtension: Int = 0,
        val digitBand: Int = 0,
    )

    /** Pixel per millimetro di un dpi affidabile; densityDpi se il valore riportato non lo è. */
    fun reliableDpi(reported: Float, densityDpi: Int): Float {
        val density = densityDpi.toFloat()
        val reliable = reported > 0f && abs(reported - density) <= DPI_TOLERANCE * density
        return if (reliable) reported else density
    }

    /** Massimi del modulo in pixel per i due assi, da `DisplayMetrics` (xdpi, ydpi, densityDpi). */
    fun moduleLimit(xdpi: Float, ydpi: Float, densityDpi: Int): ModuleLimit = ModuleLimit(
        horizontalPx = maxModulePx(reliableDpi(xdpi, densityDpi)),
        rotatedPx = maxModulePx(reliableDpi(ydpi, densityDpi)),
    )

    /**
     * Pixel massimi per modulo a [dpi]: il più grande intero per cui un modulo misura al più
     * [MAX_MODULE_MM], mai meno di [MIN_MODULE_PX].
     */
    fun maxModulePx(dpi: Float): Int {
        val pixelsPerMm = dpi.toDouble() / 25.4
        return max(MIN_MODULE_PX, floor(MAX_MODULE_MM * pixelsPerMm).toInt())
    }

    /** Fattore intero: il più grande che entra nello spazio, al più il massimo, e mai sotto 1 se lo spazio c'è. */
    private fun cappedFactor(spaceFactor: Int, maxModulePx: Int): Int =
        min(spaceFactor, max(MIN_MODULE_PX, maxModulePx))

    /**
     * Sceglie la disposizione di un lineare di [moduleCount] moduli in un riquadro
     * [maxWidth] x [maxHeight], confrontando i fattori interi che ciascuna consente.
     * Lo spazio decide prima del massimo per modulo.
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
     * Altezza in pixel delle barre orizzontali: il 45% della larghezza del codice ([codeWidth]),
     * al più [maxHeight], e almeno 1 pixel.
     */
    fun horizontalBarHeight(codeWidth: Int, maxHeight: Int): Int {
        require(codeWidth > 0 && maxHeight > 0) { "I massimi devono essere positivi" }
        return minOf(maxHeight, maxOf(1, codeWidth * 45 / 100))
    }

    /**
     * Dimensioni in pixel di una matrice senza forma standard (QR), entro [maxWidth] x [maxHeight].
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
     * Dimensioni del lineare ruotato di 90°: la lunghezza di [moduleCount] moduli occupa l'altezza,
     * con il fattore intero più grande che entra in [maxHeight] e non supera [maxModulePx].
     * La larghezza è quella disponibile.
     *
     * @throws IllegalArgumentException se il codice non entra in altezza a un pixel per modulo.
     */
    fun rotatedOutputSize(moduleCount: Int, maxWidth: Int, maxHeight: Int, maxModulePx: Int): PixelSize {
        require(moduleCount > 0) { "La matrice deve avere dimensioni positive" }
        require(maxWidth > 0 && maxHeight > 0) { "I massimi devono essere positivi" }
        val scale = cappedFactor(maxHeight / moduleCount, maxModulePx)
        require(scale >= 1) { "Il codice non entra in altezza ($maxHeight px)" }
        return PixelSize(maxWidth, moduleCount * scale)
    }

    /**
     * Disposizione e dimensioni della matrice entro i massimi, o `null` se non entra in nessun modo.
     * Un QR non viene mai ruotato. [format] dice se il lineare ha la forma standard (EAN, UPC).
     */
    fun fit(matrix: BitMatrix, format: CodeFormat, maxWidth: Int, maxHeight: Int, limit: ModuleLimit): Fit? {
        if (matrix.height != 1) {
            val size = try {
                outputSize(matrix.width, matrix.height, maxWidth, maxHeight)
            } catch (e: IllegalArgumentException) {
                return null
            }
            return Fit(Orientation.HORIZONTAL, size, factor = size.width / matrix.width)
        }
        return when (chooseLinearOrientation(matrix.width, maxWidth, maxHeight) ?: return null) {
            Orientation.HORIZONTAL -> horizontalFit(matrix.width, format, maxWidth, maxHeight, limit.horizontalPx)
            Orientation.ROTATED -> {
                val size = rotatedOutputSize(matrix.width, maxWidth, maxHeight, limit.rotatedPx)
                Fit(Orientation.ROTATED, size, factor = size.height / matrix.width)
            }
        }
    }

    private fun horizontalFit(moduleCount: Int, format: CodeFormat, maxWidth: Int, maxHeight: Int, maxModulePx: Int): Fit? {
        val factor = cappedFactor(maxWidth / moduleCount, maxModulePx)
        val longs = LinearStandard.longModules(format)
        val hasStandardForm = longs.isNotEmpty()
        val guardExtension = if (hasStandardForm) LinearStandard.GUARD_EXTENSION_MODULES * factor else 0
        val digitBand = if (hasStandardForm) LinearStandard.DIGITS_BAND_MODULES * factor else 0
        // Le barre normali devono restare sopra la fascia delle cifre: se non c'è spazio, non entra.
        val availableBars = maxHeight - digitBand
        if (availableBars < 1) return null
        val codeWidth = moduleCount * factor
        val barHeight = horizontalBarHeight(codeWidth, availableBars)
        val quiet = LinearStandard.quietModules(format, moduleCount)
        val shifted = longs.map { (it.first + quiet)..(it.last + quiet) }
        return Fit(
            orientation = Orientation.HORIZONTAL,
            size = PixelSize(codeWidth, barHeight + digitBand),
            factor = factor,
            barHeight = barHeight,
            longModules = shifted,
            longExtension = guardExtension,
            digitBand = digitBand,
        )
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

    /**
     * Pixel ARGB di un lineare orizzontale con barre normali e lunghe: le barre lunghe scendono
     * oltre [Fit.barHeight]. Le barre restano a pixel esatti, senza interpolazione.
     */
    private fun standardArgbPixels(matrix: BitMatrix, fit: Fit): IntArray {
        val size = fit.size
        val longAt = BooleanArray(matrix.width)
        for (range in fit.longModules) {
            for (module in range) if (module in longAt.indices) longAt[module] = true
        }
        val pixels = IntArray(size.width * size.height)
        for (y in 0 until size.height) {
            val inNormalBars = y < fit.barHeight
            for (x in 0 until size.width) {
                val module = x * matrix.width / size.width
                val black = matrix.get(module, 0) &&
                    (inNormalBars || (longAt[module] && y < fit.barHeight + fit.longExtension))
                pixels[y * size.width + x] = if (black) BLACK else WHITE
            }
        }
        return pixels
    }

    /** Pixel ARGB della matrice secondo la disposizione scelta da [fit]. */
    fun argbPixels(matrix: BitMatrix, fit: Fit): IntArray = when (fit.orientation) {
        Orientation.HORIZONTAL ->
            if (matrix.height == 1) standardArgbPixels(matrix, fit) else argbPixels(matrix, fit.size)
        Orientation.ROTATED -> rotatedArgbPixels(matrix, fit.size)
    }

    /**
     * Bitmap della matrice entro i massimi, anche ruotato, oppure `null` se il codice non entra.
     * Nessuna eccezione per il caso «non entra»: è un esito normale. Per EAN-13, EAN-8 e UPC-A
     * disegna anche le cifre sotto le barre, tra le guardie.
     */
    fun render(
        matrix: BitMatrix,
        format: CodeFormat,
        code: String,
        maxWidth: Int,
        maxHeight: Int,
        limit: ModuleLimit,
    ): Bitmap? {
        val fit = fit(matrix, format, maxWidth, maxHeight, limit) ?: return null
        return render(matrix, format, code, fit)
    }

    /**
     * Bitmap della disposizione [fit] già scelta, senza ricalcolarla: il piano della schermata decide una
     * volta sola (orientamento e fattore), e il bitmap ha esattamente le dimensioni di [fit].
     */
    fun render(matrix: BitMatrix, format: CodeFormat, code: String, fit: Fit): Bitmap {
        // Bitmap mutabile per tutti i formati: Canvas lo richiede per disegnare le cifre. createBitmap(int[])
        // darebbe un bitmap immutabile su API 26. I pixel sono scritti 1:1, senza scalatura.
        val bitmap = createBitmap(fit.size.width, fit.size.height, Bitmap.Config.ARGB_8888)
        bitmap.setPixels(argbPixels(matrix, fit), 0, fit.size.width, 0, 0, fit.size.width, fit.size.height)
        if (fit.orientation == Orientation.HORIZONTAL && fit.digitBand > 0) {
            val boxes = LinearStandard.digitBoxes(
                format = format,
                code = code,
                factor = fit.factor,
                quietModules = LinearStandard.quietModules(format, matrix.width),
                barHeight = fit.barHeight,
                bandPx = fit.digitBand,
            )
            CodeDigits.draw(bitmap, boxes)
        }
        return bitmap
    }
}
