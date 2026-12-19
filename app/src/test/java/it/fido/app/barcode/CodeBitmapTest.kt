package it.fido.app.barcode

import com.google.zxing.common.BitMatrix
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class CodeBitmapTest {

    @Test
    fun integerScale_takesLargestFactorThatFits() {
        assertEquals(8, CodeBitmap.integerScale(95, 1, 800, 300))
        assertEquals(4, CodeBitmap.integerScale(25, 25, 100, 100))
        assertEquals(3, CodeBitmap.integerScale(25, 25, 100, 80))
    }

    @Test
    fun integerScale_isZeroWhenNothingFitsAtOnePixelPerModule() {
        assertEquals(0, CodeBitmap.integerScale(200, 10, 100, 100))
        assertEquals(0, CodeBitmap.integerScale(10, 200, 100, 100))
    }

    @Test
    fun integerScale_rejectsNonPositiveSizes() {
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.integerScale(0, 1, 10, 10) }
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.integerScale(1, 1, 0, 10) }
    }

    @Test
    fun argbPixels_scalesEachModuleToAScaleBySquareBlock() {
        val matrix = BitMatrix(2, 2)
        matrix.set(0, 0) // nero in alto a sinistra
        matrix.set(1, 1) // nero in basso a destra

        val pixels = CodeBitmap.argbPixels(matrix, 2)
        val width = 4
        // Riga 0 e 1: a sinistra nero, a destra bianco.
        assertEquals(listOf(B, B, W, W), pixels.slice(0 until 4))
        assertEquals(listOf(B, B, W, W), pixels.slice(4 until 8))
        // Riga 2 e 3: a sinistra bianco, a destra nero.
        assertEquals(listOf(W, W, B, B), pixels.slice(8 until 12))
        assertEquals(listOf(W, W, B, B), pixels.slice(12 until 16))
        assertEquals(width * 4, pixels.size)
    }

    @Test
    fun argbPixels_scaleOneKeepsModules() {
        val matrix = BitMatrix(3, 1)
        matrix.set(1, 0)
        assertEquals(listOf(W, B, W), CodeBitmap.argbPixels(matrix, 1).toList())
    }

    @Test
    fun argbPixels_rejectsScaleBelowOne() {
        assertThrows(IllegalArgumentException::class.java) { CodeBitmap.argbPixels(BitMatrix(1, 1), 0) }
    }

    private companion object {
        const val B = CodeBitmap.BLACK
        const val W = CodeBitmap.WHITE
    }
}
