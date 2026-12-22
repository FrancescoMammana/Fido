package it.fido.app.barcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.common.BitMatrix
import it.fido.app.barcode.CodeBitmap.Orientation
import it.fido.app.barcode.CodeBitmap.PixelSize
import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class CodeBitmapOrientationTest {

    // --- chooseLinearOrientation: funzione pura ---

    @Test
    fun choose_horizontalWhenWidthFactorIsAtLeastTwo() {
        // 117 moduli (EAN-13 con quiet zone) in 1080 px: fattore 9 in larghezza.
        assertEquals(Orientation.HORIZONTAL, CodeBitmap.chooseLinearOrientation(117, 1080, 2000))
    }

    @Test
    fun choose_horizontalAtExactlyThreeEvenIfRotatedIsLarger() {
        // 360 moduli in 1080 px: fattore 3, non si ruota anche se in altezza ci sta di più.
        assertEquals(Orientation.HORIZONTAL, CodeBitmap.chooseLinearOrientation(360, 1080, 3000))
    }

    @Test
    fun choose_rotatedWhenWidthFactorIsTwo() {
        // 540 moduli in 1080 px: fattore 2 è sotto la soglia di 3, in altezza il fattore è 5.
        assertEquals(Orientation.ROTATED, CodeBitmap.chooseLinearOrientation(540, 1080, 3000))
    }

    @Test
    fun choose_rotatedWhenWidthFactorIsBelowThreeAndHeightFactorIsLarger() {
        // 600 moduli: 1080 / 600 = 1 in larghezza, 2000 / 600 = 3 in altezza.
        assertEquals(Orientation.ROTATED, CodeBitmap.chooseLinearOrientation(600, 1080, 2000))
    }

    @Test
    fun choose_rotatedWhenWidthFactorIsZeroAndHeightFits() {
        // 1200 moduli: non entra in larghezza a 1080 px, in altezza sì con fattore 1.
        assertEquals(Orientation.ROTATED, CodeBitmap.chooseLinearOrientation(1200, 1080, 1500))
    }

    @Test
    fun choose_horizontalWhenRotatingDoesNotImproveTheFactor() {
        // 1000 moduli: fattore 1 in larghezza e fattore 1 in altezza, nessun vantaggio a ruotare.
        assertEquals(Orientation.HORIZONTAL, CodeBitmap.chooseLinearOrientation(1000, 1080, 1500))
    }

    @Test
    fun choose_nullWhenNeitherOrientationFits() {
        assertNull(CodeBitmap.chooseLinearOrientation(2000, 1080, 1500))
    }

    @Test
    fun choose_rejectsNonPositiveInput() {
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.chooseLinearOrientation(0, 10, 10) }
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.chooseLinearOrientation(10, 0, 10) }
    }

    // --- horizontalBarHeight ---

    @Test
    fun horizontalBarHeight_isFortyFivePercentOfWidth() {
        assertEquals(486, CodeBitmap.horizontalBarHeight(1080, 2400))
    }

    @Test
    fun horizontalBarHeight_isCappedByAvailableHeight() {
        assertEquals(300, CodeBitmap.horizontalBarHeight(1080, 300))
    }

    @Test
    fun horizontalBarHeight_isAtLeastOnePixel() {
        assertEquals(1, CodeBitmap.horizontalBarHeight(1, 1000))
    }

    // --- rotatedOutputSize ---

    @Test
    fun rotatedOutputSize_usesLargestIntegerFactorInHeight() {
        assertEquals(PixelSize(1080, 1800), CodeBitmap.rotatedOutputSize(600, 1080, 2000, maxModulePx = 100))
    }

    @Test
    fun rotatedOutputSize_isCappedByMaxModulePx() {
        // Lo spazio darebbe fattore 3, il massimo 2.
        assertEquals(PixelSize(1080, 1200), CodeBitmap.rotatedOutputSize(600, 1080, 2000, maxModulePx = 2))
    }

    @Test
    fun rotatedOutputSize_tooTallForOnePixelPerModuleThrows() {
        assertThrows(IllegalArgumentException::class.java) {
            CodeBitmap.rotatedOutputSize(600, 1080, 500, maxModulePx = 100)
        }
    }

    // --- rotatedArgbPixels ---

    @Test
    fun rotatedArgbPixels_eachModuleBecomesAFullWidthBand() {
        val matrix = BitMatrix(3, 1)
        matrix.set(1, 0)

        // Ogni modulo occupa 2 righe; ogni riga è uniforme su tutta la larghezza.
        val pixels = CodeBitmap.rotatedArgbPixels(matrix, PixelSize(4, 6))
        assertEquals(List(4) { W }, pixels.slice(0 until 4))
        assertEquals(List(4) { W }, pixels.slice(4 until 8))
        assertEquals(List(4) { B }, pixels.slice(8 until 12))
        assertEquals(List(4) { B }, pixels.slice(12 until 16))
        assertEquals(List(4) { W }, pixels.slice(16 until 20))
        assertEquals(List(4) { W }, pixels.slice(20 until 24))
    }

    // --- fit ---

    @Test
    fun fit_longCode128IsRotatedAndReadsBackWithZxing() {
        val code = "CODICE-LUNGO-0123456789-ABCDEFGHIJKLMNOPQRS"
        val matrix = CodeEncoder.encode(code, CodeFormat.CODE_128)
        val fit = CodeBitmap.fit(matrix, CodeFormat.CODE_128, 200, 2000, LARGE_LIMIT)!!

        assertEquals(Orientation.ROTATED, fit.orientation)
        assertEquals(PixelSize(200, matrix.width * (2000 / matrix.width)), fit.size)

        // La rilettura avviene dopo aver riportato le barre in orizzontale (trasposizione),
        // perché ZXing legge i lineari per righe.
        val pixels = CodeBitmap.argbPixels(matrix, fit)
        val transposed = transpose(pixels, fit.size)
        val result = ZxingTestReader.readPixels(transposed, fit.size.height, fit.size.width, BarcodeFormat.CODE_128)
        assertEquals(code, result.text)
    }

    @Test
    fun fit_ean13StaysHorizontalWithBarsAtFortyFivePercentOfCodeWidth() {
        val matrix = CodeEncoder.encode("4006381333931", CodeFormat.EAN_13)
        val fit = CodeBitmap.fit(matrix, CodeFormat.EAN_13, 1080, 1920, MM_420_LIMIT)!!
        assertEquals(Orientation.HORIZONTAL, fit.orientation)
        // Fattore 7 (massimo a 420 dpi, 0,43 mm): il codice è largo 117 * 7 = 819 px, le barre 45% di 819 = 368 px,
        // poi la fascia delle cifre di 9 moduli = 63 px. Le guardie scendono di 5 moduli = 35 px.
        assertEquals(7, fit.factor)
        assertEquals(368, fit.barHeight)
        assertEquals(35, fit.longExtension)
        assertEquals(63, fit.digitBand)
        assertEquals(PixelSize(819, 431), fit.size)
    }

    @Test
    fun fit_qrIsNeverRotatedAndNullWhenTooLarge() {
        val matrix = CodeEncoder.encode("https://example.com/card?id=42", CodeFormat.QR)
        assertEquals(Orientation.HORIZONTAL, CodeBitmap.fit(matrix, CodeFormat.QR, 400, 400, MM_420_LIMIT)!!.orientation)
        assertNull(CodeBitmap.fit(matrix, CodeFormat.QR, 10, 10, MM_420_LIMIT))
    }

    @Test
    fun fit_nullWhenLinearDoesNotFitEitherWay() {
        val matrix = CodeEncoder.encode("CODICE-LUNGO-0123456789-ABCDEFGHIJKLMNOPQRS", CodeFormat.CODE_128)
        assertNull(CodeBitmap.fit(matrix, CodeFormat.CODE_128, 10, 10, MM_420_LIMIT))
    }

    /** Trasposizione dei pixel ARGB: la riga j del risultato è la colonna j dell'originale. */
    private fun transpose(pixels: IntArray, size: PixelSize): IntArray {
        val out = IntArray(pixels.size)
        for (y in 0 until size.height) {
            for (x in 0 until size.width) {
                out[x * size.height + y] = pixels[y * size.width + x]
            }
        }
        return out
    }

    private companion object {
        const val B = CodeBitmap.BLACK
        const val W = CodeBitmap.WHITE
        val LARGE_LIMIT = CodeBitmap.ModuleLimit(horizontalPx = 1000, rotatedPx = 1000)
        val MM_420_LIMIT = CodeBitmap.moduleLimit(420f, 420f, 420)
    }
}
