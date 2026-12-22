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
    fun chainsAddedWithTheLastLogosAreRecognised() {
        assertEquals("CHE 48", brandOf("CHE 48"))
        assertEquals("CHE 48", brandOf("Che48 Shoes"))
        assertEquals("Casa dell'acqua", brandOf("Casa dell'acqua"))
        assertEquals("Casa dell'acqua", brandOf("Casa dell\u2019Acqua"))
        assertEquals("DeN", brandOf("DeN"))
        assertEquals("Quartieri", brandOf("Quartieri"))
        assertEquals("Pollo & Friends", brandOf("Pollo & Friends"))
        assertNull(brandOf("Denim"))
    }

    @Test
    fun emptyOrBlankNameMatchesNothing() {
        assertNull(brandOf(""))
        assertNull(brandOf("   "))
        assertNull(brandOf("--"))
    }

    @Test
    fun catalogHasSeventyBrandsWithUniqueNames() {
        assertEquals(70, BrandCatalog.BRANDS.size)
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
    fun everyChainHasAUniqueLogo() {
        val keys = BrandCatalog.BRANDS.mapNotNull { it.logo }
        assertEquals(70, keys.size)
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

    @Test
    fun denStoreNamesAreDeN() {
        assertEquals("DeN", brandOf("DeN Store"))
        assertEquals("DeN", brandOf("DenStore"))
        assertEquals("DeN", brandOf("den store Milano"))
        assertNull(brandOf("Denim"))
    }

    @Test
    fun lotteryNameIsTheLotteryOfReceipts() {
        assertEquals("Lotteria degli Scontrini", brandOf("Lotteria"))
    }

    @Test
    fun brandIsFoundFromItsLogoKey() {
        assertEquals("Esselunga", BrandCatalog.brandForLogo("esselunga")?.name)
        assertEquals("DeN", BrandCatalog.brandForLogo("den")?.name)
        assertNull(BrandCatalog.brandForLogo("chiave_inventata"))
    }

    @Test
    fun searchWithoutTextListsEveryChainWithALogoInAlphabeticalOrder() {
        val names = BrandCatalog.search("").map { it.name }

        assertEquals(BrandCatalog.BRANDS.size, names.size)
        assertEquals(names.sortedBy { BrandCatalog.normalize(it) }, names)
        assertTrue(BrandCatalog.search("   ").size == names.size)
    }

    @Test
    fun searchFindsPartialNamesAndAliases() {
        assertEquals(listOf("Esselunga"), BrandCatalog.search("esse").map { it.name })
        assertEquals(listOf("Esselunga"), BrandCatalog.search("fidaty").map { it.name })
        assertEquals(listOf("Acqua & Sapone"), BrandCatalog.search("acqua e sapone").map { it.name })
        assertTrue(BrandCatalog.search("Tigot").any { it.name == "Tigotà" })
        assertTrue(BrandCatalog.search("ikea").any { it.name == "IKEA" })
        assertTrue(BrandCatalog.search("zzzz-nessuna").isEmpty())
    }

    @Test
    fun everyChainInTheSearchHasALogo() {
        assertTrue(BrandCatalog.search("").all { it.logo != null })
    }
}
