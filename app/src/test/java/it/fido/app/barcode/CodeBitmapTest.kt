package it.fido.app.barcode

import com.google.zxing.BarcodeFormat
import com.google.zxing.common.BitMatrix
import it.fido.app.barcode.CodeBitmap.PixelSize
import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CodeBitmapTest {

    // --- outputSize: QR (matrice quadrata) ---

    @Test
    fun outputSize_qrScalesBothDimensionsByLargestIntegerFactor() {
        assertEquals(PixelSize(100, 100), CodeBitmap.outputSize(25, 25, 100, 100))
        assertEquals(PixelSize(75, 75), CodeBitmap.outputSize(25, 25, 100, 80))
    }

    @Test
    fun outputSize_qrTooLargeForOnePixelPerModuleThrows() {
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.outputSize(200, 200, 100, 100) }
    }

    // --- outputSize: lineari (matrice alta un modulo) ---

    @Test
    fun outputSize_linearScalesWidthByIntegerAndFillsMaxHeight() {
        assertEquals(PixelSize(760, 120), CodeBitmap.outputSize(95, 1, 800, 120))
    }

    @Test
    fun outputSize_linearTooWideThrows() {
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.outputSize(200, 1, 100, 50) }
    }

    @Test
    fun outputSize_rejectsNonPositiveSizes() {
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.outputSize(0, 1, 10, 10) }
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.outputSize(1, 1, 0, 10) }
    }

    // --- argbPixels ---

    @Test
    fun argbPixels_qrBlocksAreScaledSquares() {
        val matrix = BitMatrix(2, 2)
        matrix.set(0, 0)
        matrix.set(1, 1)

        val pixels = CodeBitmap.argbPixels(matrix, PixelSize(4, 4))
        assertEquals(listOf(B, B, W, W), pixels.slice(0 until 4))
        assertEquals(listOf(B, B, W, W), pixels.slice(4 until 8))
        assertEquals(listOf(W, W, B, B), pixels.slice(8 until 12))
        assertEquals(listOf(W, W, B, B), pixels.slice(12 until 16))
    }

    @Test
    fun argbPixels_linearStretchesVerticallyWithoutChangingColumns() {
        val matrix = BitMatrix(3, 1)
        matrix.set(1, 0)

        // 9 colonne: ogni modulo occupa 3 colonne; 5 righe: tutte uguali.
        val pixels = CodeBitmap.argbPixels(matrix, PixelSize(9, 5))
        val expectedRow = listOf(W, W, W, B, B, B, W, W, W)
        for (y in 0 until 5) {
            assertEquals("riga $y", expectedRow, pixels.slice(y * 9 until (y + 1) * 9))
        }
    }

    // --- rilettura con ZXing dei pixel prodotti ---

    @Test
    fun linearPixelsReadBackWithZxing() {
        val code = "5901234123457"
        val matrix = CodeEncoder.encode(code, CodeFormat.EAN_13)
        val size = CodeBitmap.outputSize(matrix.width, matrix.height, 800, 160)
        val pixels = CodeBitmap.argbPixels(matrix, size)

        val result = ZxingTestReader.readPixels(pixels, size.width, size.height, BarcodeFormat.EAN_13)
        assertEquals(code, result.text)
        assertEquals(BarcodeFormat.EAN_13, result.barcodeFormat)
    }

    @Test
    fun qrPixelsReadBackWithZxing() {
        val code = "https://example.com/card?id=42"
        val matrix = CodeEncoder.encode(code, CodeFormat.QR)
        val size = CodeBitmap.outputSize(matrix.width, matrix.height, 400, 400)
        val pixels = CodeBitmap.argbPixels(matrix, size)

        val result = ZxingTestReader.readPixels(pixels, size.width, size.height, BarcodeFormat.QR_CODE)
        assertEquals(code, result.text)
        assertEquals(BarcodeFormat.QR_CODE, result.barcodeFormat)
    }

    private companion object {
        const val B = CodeBitmap.BLACK
        const val W = CodeBitmap.WHITE
    }
}
