package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TileLogosTest {

    @Test
    fun knownChainWithAutomaticColorShowsItsLogo() {
        assertEquals("esselunga", TileLogos.keyOf("Esselunga", null))
        assertEquals("esselunga", TileLogos.keyOf("Carta Fidaty Esselunga", null))
    }

    @Test
    fun newChainsShowTheirLogoWithAutomaticColor() {
        assertEquals("mediaworld", TileLogos.keyOf("MediaWorld", null))
        assertEquals("ip", TileLogos.keyOf("IP Plus", null))
    }

    @Test
    fun iperLaGrandeIIsIperNotIp() {
        // «Iper La grande i» è Iper, non IP: il nome più lungo vince.
        assertEquals("iper", TileLogos.keyOf("Iper La grande i", null))
    }

    @Test
    fun savedColorHidesTheLogo() {
        assertNull(TileLogos.keyOf("Esselunga", 0xFF123456.toInt()))
    }

    @Test
    fun chainWithoutLogoShowsNoLogo() {
        assertNull(TileLogos.keyOf("Conad", null))
    }

    @Test
    fun unknownNameShowsNoLogo() {
        assertNull(TileLogos.keyOf("Palestra Sole", null))
    }

    @Test
    fun cardOverloadUsesNameAndColor() {
        val card = Card(id = 1, name = "Esselunga", code = "4006381333931", format = CodeFormat.EAN_13)
        assertEquals("esselunga", TileLogos.keyOf(card))
        assertNull(TileLogos.keyOf(card.copy(color = 0xFF123456.toInt())))
    }
}
