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
    fun chainsWithFreeLicenseLogosShowTheirLogoWithAutomaticColor() {
        assertEquals("conad", TileLogos.keyOf("Conad Carta Insieme", null))
        assertEquals("pam", TileLogos.keyOf("Pam Panorama", null))
        assertNull(TileLogos.keyOf("Conad Carta Insieme", 0xFF123456.toInt()))
        assertNull(TileLogos.keyOf("Pam Panorama", 0xFF123456.toInt()))
    }

    @Test
    fun chainsWithTheirLogoShowIt() {
        assertEquals("tigros", TileLogos.keyOf("Tigros", null))
        assertEquals("trony", TileLogos.keyOf("Trony", null))
        assertNull(TileLogos.keyOf("Tigros", 0xFF123456.toInt()))
        assertNull(TileLogos.keyOf("Trony", 0xFF123456.toInt()))
    }

    @Test
    fun chainWithoutLogoShowsNoLogo() {
        assertNull(TileLogos.keyOf("Palestra Sole", null))
    }

    @Test
    fun logosOfTheLatestChainsShowWithAutomaticColor() {
        assertEquals("trenitalia", TileLogos.keyOf("Trenitalia", null))
        assertEquals("tigota", TileLogos.keyOf("Tigotà", null))
        assertNull(TileLogos.keyOf("Trenitalia", 0xFF123456.toInt()))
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
