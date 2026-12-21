package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DominantColorTest {

    private val white = 0xFFFFFFFF.toInt()
    private val black = 0xFF000000.toInt()
    private val red = 0xFFD7322C.toInt()
    private val green = 0xFF2E6A55.toInt()

    /** Immagine [width]×[height] dove [paint] dà il colore di ogni pixel. */
    private fun image(width: Int = 100, height: Int = 60, paint: (x: Int, y: Int) -> Int): IntArray =
        IntArray(width * height) { index -> paint(index % width, index / width) }

    private fun assertClose(expected: Int, actual: Int?) {
        requireNotNull(actual)
        for (shift in listOf(16, 8, 0)) {
            val difference = (expected shr shift and 0xFF) - (actual shr shift and 0xFF)
            assertTrue("Atteso ${Integer.toHexString(expected)}, ottenuto ${Integer.toHexString(actual)}", difference in -8..8)
        }
        assertEquals(0xFF, actual ushr 24)
    }

    @Test
    fun singleColorImageGivesThatColor() {
        assertClose(red, DominantColor.of(image { _, _ -> red }, 100, 60))
    }

    @Test
    fun vividColorWinsOverMoreWhiteAndBlack() {
        // Carta rossa con molte scritte bianche e nere: il rosso è il 30%.
        val pixels = image { x, _ ->
            when {
                x < 30 -> white
                x < 50 -> black
                x < 80 -> red
                else -> white
            }
        }
        assertClose(red, DominantColor.of(pixels, 100, 60))
    }

    @Test
    fun almostWhiteCardStaysWhite() {
        // Solo un piccolo logo colorato: la carta è bianca.
        val pixels = image { x, y -> if (x in 45..50 && y in 25..30) red else white }
        assertClose(white, DominantColor.of(pixels, 100, 60))
    }

    @Test
    fun theBiggestVividColorWins() {
        val pixels = image { x, _ -> if (x < 60) green else red }
        assertClose(green, DominantColor.of(pixels, 100, 60))
    }

    @Test
    fun bordersAreIgnored() {
        // Tavolo verde tutto intorno, carta rossa al centro.
        val pixels = image { x, y -> if (x in 10 until 90 && y in 6 until 54) red else green }
        assertClose(red, DominantColor.of(pixels, 100, 60))
    }

    @Test
    fun transparentPixelsAreIgnored() {
        val pixels = image { x, _ -> if (x < 70) 0x00FFFFFF else red }
        assertClose(red, DominantColor.of(pixels, 100, 60))
    }

    @Test
    fun emptyOrFullyTransparentImageGivesNull() {
        assertNull(DominantColor.of(IntArray(0), 0, 0))
        assertNull(DominantColor.of(IntArray(100) { 0 }, 10, 10))
    }

    @Test
    fun largeImageIsSampledAndStillCorrect() {
        val width = 4000
        val height = 3000
        val pixels = IntArray(width * height) { red }
        assertClose(red, DominantColor.of(pixels, width, height))
    }

    @Test
    fun tinyImageStillWorks() {
        assertClose(green, DominantColor.of(intArrayOf(green), 1, 1))
    }
}
