package it.fido.app.domain

import it.fido.app.ui.LogoResources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BrandCatalogTest {

    private fun brandOf(name: String): String? = BrandCatalog.match(name)?.name

    @Test
    fun matchesIgnoringCaseAccentsAndPunctuation() {
        assertEquals("Esselunga", brandOf("ESSELUNGA"))
        assertEquals("Esselunga", brandOf("Carta Fidaty - Esselunga"))
        assertEquals("Tigotà", brandOf("tigotà"))
        assertEquals("Tigotà", brandOf("TIGOTA"))
        assertEquals("Acqua & Sapone", brandOf("Acqua e Sapone"))
        assertEquals("H&M", brandOf("H&M Member"))
        assertEquals("IKEA", brandOf("Ikea Family"))
    }

    @Test
    fun matchesOnlyWholeWords() {
        // «pam» dentro un'altra parola non è Pam; «coop» dentro «cooperativa» non è Coop.
        assertNull(brandOf("Spam"))
        assertNull(brandOf("Cooperativa agricola"))
        assertNull(brandOf("Palestra"))
    }

    @Test
    fun longestNameWins() {
        assertEquals("Brico io", brandOf("Brico io Milano"))
        assertEquals("Pam", brandOf("Pam Panorama"))
    }

    @Test
    fun newChainsAreRecognised() {
        assertEquals("Cisalfa Sport", brandOf("Cisalfa Sport"))
        assertEquals("IKEA", brandOf("IKEA Family"))
        assertEquals("Brico io", brandOf("Bricoio"))
        assertEquals("MilleMiglia", brandOf("MilleMiglia"))
        assertEquals("Lotteria degli Scontrini", brandOf("Lotteria degli Scontrini"))
        assertEquals("La Piadineria", brandOf("La Piadineria"))
    }

    @Test
    fun emptyOrBlankNameMatchesNothing() {
        assertNull(brandOf(""))
        assertNull(brandOf("   "))
        assertNull(brandOf("--"))
    }

    @Test
    fun catalogHasSixtyFiveBrandsWithUniqueNames() {
        assertEquals(65, BrandCatalog.BRANDS.size)
        assertEquals(BrandCatalog.BRANDS.size, BrandCatalog.BRANDS.map { it.name }.toSet().size)
    }

    @Test
    fun everyAliasPointsToOneBrandOnly() {
        val owners = BrandCatalog.BRANDS
            .flatMap { brand -> brand.aliases.map { BrandCatalog.normalize(it) to brand.name } }
            .groupBy({ it.first }, { it.second })
        val shared = owners.filterValues { it.toSet().size > 1 }
        assertTrue("Nomi usati da più negozi: $shared", shared.isEmpty())
    }

    @Test
    fun everyBrandReadsWellWithItsText() {
        for (brand in BrandCatalog.BRANDS) {
            val text = brand.text ?: TileColors.textOn(brand.color)
            val ratio = TileColors.contrast(brand.color, text)
            assertTrue("Contrasto insufficiente per ${brand.name}: $ratio", ratio >= 4.5)
        }
    }

    @Test
    fun everyBrandMatchesItsOwnName() {
        for (brand in BrandCatalog.BRANDS) {
            assertEquals(brand.name, brandOf(brand.name))
        }
    }

    @Test
    fun logosAreUniqueAndCoverFiftyNineBrands() {
        val keys = BrandCatalog.BRANDS.mapNotNull { it.logo }
        assertEquals(59, keys.size)
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test
    fun everyLogoKeyHasAResource() {
        for (brand in BrandCatalog.BRANDS) {
            brand.logo?.let { key ->
                assertTrue("Nessuna risorsa per il logo $key (${brand.name})", LogoResources.drawableOf(key) != null)
            }
        }
    }

    @Test
    fun unknownLogoKeyHasNoResource() {
        assertNull(LogoResources.drawableOf("nessuno"))
    }
}
