package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AvatarPaletteTest {

    @Test
    fun sameNameGivesSameColorIgnoringCaseAndSpaces() {
        assertEquals(AvatarPalette.colorFor("Esselunga"), AvatarPalette.colorFor("  esselunga "))
    }

    @Test
    fun everyColorHasEnoughContrastWithWhiteText() {
        for (color in AvatarPalette.COLORS_ARGB) {
            val ratio = contrastWithWhite(color)
            assertTrue("Contrasto insufficiente: $ratio per ${Integer.toHexString(color)}", ratio >= 4.5)
        }
    }

    @Test
    fun colorIsAlwaysOneOfThePalette() {
        for (name in listOf("", "A", "Decathlon", "Ünïcödé", "123")) {
            assertTrue(AvatarPalette.colorFor(name) in AvatarPalette.COLORS_ARGB)
        }
    }

    @Test
    fun initialIsTheUppercaseFirstLetter() {
        assertEquals("E", AvatarPalette.initialOf("esselunga"))
        assertEquals("D", AvatarPalette.initialOf("  Decathlon"))
        assertEquals("?", AvatarPalette.initialOf("   "))
    }

    /** Rapporto di contrasto WCAG tra il bianco e il colore di sfondo (alfa ignorato). */
    private fun contrastWithWhite(argb: Int): Double {
        val r = channel((argb shr 16) and 0xFF)
        val g = channel((argb shr 8) and 0xFF)
        val b = channel(argb and 0xFF)
        val luminance = 0.2126 * r + 0.7152 * g + 0.0722 * b
        return 1.05 / (luminance + 0.05)
    }

    private fun channel(value: Int): Double {
        val c = value / 255.0
        return if (c <= 0.03928) c / 12.92 else Math.pow((c + 0.055) / 1.055, 2.4)
    }
}
