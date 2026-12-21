package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TileColorsTest {

    @Test
    fun sameNameGivesSameFallbackIgnoringCaseAndSpaces() {
        assertEquals(TileColors.fallbackFor("Palestra"), TileColors.fallbackFor("  palestra "))
    }

    @Test
    fun fallbackIsAlwaysOneOfThePalette() {
        for (name in listOf("", "A", "Palestra", "Ünïcödé", "123")) {
            assertTrue(TileColors.fallbackFor(name) in TileColors.PALETTE)
        }
    }

    @Test
    fun savedColorWinsOverCatalogAndPalette() {
        val saved = 0xFF123456.toInt()
        assertEquals(saved, TileColors.backgroundOf("Esselunga", saved))
    }

    @Test
    fun savedColorIsMadeOpaque() {
        assertEquals(0xFF123456.toInt(), TileColors.backgroundOf("Palestra", 0x00123456))
    }

    @Test
    fun catalogColorIsUsedWhenNothingIsSaved() {
        val brand = BrandCatalog.match("Esselunga")!!
        assertEquals(brand.color, TileColors.backgroundOf("Carta Esselunga", null))
    }

    @Test
    fun unknownNameUsesThePalette() {
        assertEquals(TileColors.fallbackFor("Palestra Sole"), TileColors.backgroundOf("Palestra Sole", null))
    }

    @Test
    fun textIsDarkOnLightAndWhiteOnDark() {
        assertEquals(TileColors.DARK_TEXT, TileColors.textOn(0xFFF4EC8C.toInt()))
        assertEquals(TileColors.LIGHT_TEXT, TileColors.textOn(0xFF1F3B2A.toInt()))
        assertEquals(TileColors.DARK_TEXT, TileColors.textOn(0xFFFFFFFF.toInt()))
        assertEquals(TileColors.LIGHT_TEXT, TileColors.textOn(0xFF000000.toInt()))
    }

    @Test
    fun everyPaletteColorReadsWellWithItsText() {
        for (color in TileColors.PALETTE) {
            val ratio = TileColors.contrast(color, TileColors.textOn(color))
            assertTrue("Contrasto insufficiente: $ratio per ${Integer.toHexString(color)}", ratio >= 4.5)
        }
    }

    @Test
    fun brandTextColorIsUsedOnlyWithTheCatalogColor() {
        val lidl = BrandCatalog.match("Lidl Plus")!!
        assertEquals(lidl.text, TileColors.textOf("Lidl Plus", null))
        // Colore scelto dall'utente: il testo segue il contrasto, non il marchio.
        assertEquals(TileColors.DARK_TEXT, TileColors.textOf("Lidl Plus", 0xFFFFFFFF.toInt()))
    }

    @Test
    fun contrastOfBlackAndWhiteIs21() {
        assertEquals(21.0, TileColors.contrast(0xFF000000.toInt(), 0xFFFFFFFF.toInt()), 0.01)
    }

    @Test
    fun initialIsTheUppercaseFirstLetter() {
        assertEquals("E", TileColors.initialOf("esselunga"))
        assertEquals("D", TileColors.initialOf("  Decathlon"))
        assertEquals("?", TileColors.initialOf("   "))
    }
}
