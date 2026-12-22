package it.fido.app.importer

import it.fido.app.domain.LogoChoice
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Colore e logo letti dal file: solo i valori validi cambiano qualcosa, il resto è automatico. */
class CardImportAppearanceTest {

    private fun parse(text: String) = CardImportParser.parse(text)

    @Test
    fun colorWithAlphaAndWithoutAreRead() {
        val result = parse(
            """[{"nome":"A","codice":"AB-1","colore":"#FF0A7D3B"},{"nome":"B","codice":"AB-2","colore":"#0A7D3B"}]""",
        )

        assertEquals(listOf(0xFF0A7D3B.toInt(), 0xFF0A7D3B.toInt()), result.entries.map { it.color })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun colorKeyInEnglishIsRead() {
        val result = parse("""[{"name":"A","code":"AB-1","color":"#80112233"}]""")

        assertEquals(0x80112233.toInt(), result.entries.single().color)
    }

    @Test
    fun invalidColorIsAutomaticAndTheCardIsStillImported() {
        val values = listOf("\"rosso\"", "\"#12345\"", "\"#GGGGGG\"", "\"0A7D3B\"", "\"\"", "123", "true", "null")
        for (value in values) {
            val result = parse("""[{"nome":"A","codice":"AB-1","colore":$value}]""")

            assertNull("colore $value", result.entries.single().color)
            assertTrue("colore $value", result.problems.isEmpty())
        }
    }

    @Test
    fun knownLogoIsReadAndDashMeansNoLogo() {
        val result = parse(
            """[{"nome":"A","codice":"AB-1","logo":"conad"},{"nome":"B","codice":"AB-2","logo":"-"}]""",
        )

        assertEquals(listOf(LogoChoice.Chain("conad"), LogoChoice.None), result.entries.map { it.logo })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun unknownLogoIsAutomaticWithoutProblems() {
        val result = parse("""[{"nome":"A","codice":"AB-1","logo":"Conad"},{"nome":"B","codice":"AB-2","logo":"xyz"}]""")

        assertEquals(listOf(LogoChoice.Automatic, LogoChoice.Automatic), result.entries.map { it.logo })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun appearanceDefaultsWhenAbsent() {
        val card = parse("""[{"nome":"A","codice":"AB-1"}]""").entries.single()

        assertNull(card.color)
        assertEquals(LogoChoice.Automatic, card.logo)
    }

    @Test
    fun xmlAttributesAndElementsCarryColorAndLogo() {
        val attributes = parse("""<carte><carta nome="A" codice="AB-1" colore="#FF112233" logo="conad"/></carte>""")
        val elements = parse("<carte><carta><nome>B</nome><codice>AB-2</codice><colore>#FF445566</colore><logo>-</logo></carta></carte>")

        assertEquals(0xFF112233.toInt(), attributes.entries.single().color)
        assertEquals(LogoChoice.Chain("conad"), attributes.entries.single().logo)
        assertEquals(0xFF445566.toInt(), elements.entries.single().color)
        assertEquals(LogoChoice.None, elements.entries.single().logo)
    }

    @Test
    fun nestedLogoObjectIsNotACard() {
        val result = parse(
            """{"cards":[{"name":"Esselunga","code":"4006381333931","logo":{"name":"Conad","code":"AB-9"}}]}""",
        )

        assertEquals(listOf("Esselunga"), result.entries.map { it.name })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun cardWithOnlyANestedLogoCardIsMissingItsCode() {
        val result = parse("""[{"nome":"Esselunga","logo":{"nome":"Conad","codice":"AB-9"}}]""")

        assertTrue(result.entries.isEmpty())
        assertEquals(listOf("Esselunga"), result.problems.map { it.name })
    }

    @Test
    fun colorInsideBarcodeBelongsToTheCodeNotTheCard() {
        val result = parse("""[{"name":"X","barcode":{"value":"AB-123","color":"#000000"}}]""")

        assertEquals(listOf("X"), result.entries.map { it.name })
        assertEquals(listOf("AB-123"), result.entries.map { it.code })
        assertNull(result.entries.single().color)
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun colorAndLogoInsideMerchantAreIgnoredForTheCard() {
        val result = parse("""[{"merchant":{"name":"Coop","color":"#000000","logo":"conad"},"code":"AB-1"}]""")

        val card = result.entries.single()
        assertEquals("Coop", card.name)
        assertNull(card.color)
        assertEquals(LogoChoice.Automatic, card.logo)
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun otherAppsFilesStillWork() {
        val result = parse(
            """{"loyaltyCards":[{"merchant":{"name":"Coop"},"barcode":{"value":"AB-5","format":"CODE128"}}]}""",
        )

        assertEquals(listOf("Coop"), result.entries.map { it.name })
        assertEquals(listOf("AB-5"), result.entries.map { it.code })
        assertTrue(result.problems.isEmpty())
    }
}
