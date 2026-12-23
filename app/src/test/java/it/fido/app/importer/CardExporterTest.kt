package it.fido.app.importer

import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.LogoChoice
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CardExporterTest {

    private fun card(
        name: String,
        code: String,
        format: CodeFormat,
        color: Int? = null,
        logo: LogoChoice = LogoChoice.Automatic,
    ) = Card(id = 0, name = name, code = code, format = format, color = color, logo = logo)

    private fun roundTrip(cards: List<Card>) = CardImportParser.parse(CardExporter.toJson(cards))

    // --- forma del file ---

    @Test
    fun fileHasAppVersionAndCardsWithReadableFields() {
        val json = CardExporter.toJson(
            listOf(card("Supermercato", "4006381333931", CodeFormat.EAN_13, 0xFF0A7D3B.toInt(), LogoChoice.Chain("conad"))),
        )

        assertTrue(json.contains("\"app\": \"Fido\""))
        assertTrue(json.contains("\"versione\": 1"))
        assertTrue(json.contains("\"nome\": \"Supermercato\""))
        assertTrue(json.contains("\"codice\": \"4006381333931\""))
        assertTrue(json.contains("\"formato\": \"EAN_13\""))
        assertTrue(json.contains("\"colore\": \"#FF0A7D3B\""))
        assertTrue(json.contains("\"logo\": \"conad\""))
    }

    @Test
    fun automaticColorAndLogoAreOmitted() {
        val json = CardExporter.toJson(listOf(card("Bennet", "AB-12", CodeFormat.CODE_128)))

        assertFalse(json.contains("colore"))
        assertFalse(json.contains("logo"))
    }

    @Test
    fun noLogoIsWrittenAsDash() {
        val json = CardExporter.toJson(listOf(card("Bennet", "AB-12", CodeFormat.CODE_128, logo = LogoChoice.None)))

        assertTrue(json.contains("\"logo\": \"-\""))
    }

    @Test
    fun emptyListIsAValidEmptyFile() {
        val json = CardExporter.toJson(emptyList())

        assertTrue(json.contains("\"carte\": []"))
        val result = CardImportParser.parse(json)
        assertTrue(result.entries.isEmpty())
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun colorIsAlwaysEightHexDigits() {
        assertEquals("#00102030", CardExporter.colorText(0x00102030))
        assertEquals("#FFFFFFFF", CardExporter.colorText(-1))
    }

    @Test
    fun fileNameUsesIsoDate() {
        assertEquals("Fido-carte-2026-12-22.json", CardExporter.fileName(LocalDate.of(2026, 12, 22)))
    }

    // --- escape ---

    @Test
    fun jsonEscapesQuotesBackslashesAndControlCharacters() {
        assertEquals("\"a\\\"b\\\\c\\n\\r\\t\\b\\f\\u0001\"", jsonString("a\"b\\c\n\r\t\b\u000C\u0001"))
    }

    @Test
    fun jsonKeepsValidSurrogatePairsAndEscapesLoneOnes() {
        assertEquals("\"\uD83D\uDE00\"", jsonString("\uD83D\uDE00"))
        assertEquals("\"\\ud83d\"", jsonString("\uD83D"))
        assertEquals("\"\\ude00\"", jsonString("\uDE00"))
    }

    // --- andata e ritorno ---

    @Test
    fun roundTripKeepsEveryFormat() {
        val cards = listOf(
            card("Esselunga", "4006381333931", CodeFormat.EAN_13),
            card("Ottica", "96385074", CodeFormat.EAN_8),
            card("Bricoman", "036000291452", CodeFormat.UPC_A),
            card("Decathlon", "AB-123 x", CodeFormat.CODE_128),
            card("Tessera", "ABC-123", CodeFormat.CODE_39),
            card("Deposito", "1234", CodeFormat.ITF),
            card("Biblioteca", "A123456B", CodeFormat.CODABAR),
            card("Sito", "https://example.org/a?b=1\nc", CodeFormat.QR),
        )

        val result = roundTrip(cards)

        assertTrue(result.problems.isEmpty())
        assertEquals(cards.map { it.name }, result.entries.map { it.name })
        assertEquals(cards.map { it.code }, result.entries.map { it.code })
        assertEquals(cards.map { it.format }, result.entries.map { it.format })
    }

    @Test
    fun leadingZerosSurviveTheRoundTrip() {
        val result = roundTrip(listOf(card("Zeri", "0012345678905", CodeFormat.EAN_13)))

        assertEquals("0012345678905", result.entries.single().code)
    }

    @Test
    fun code128WithThirteenDigitsAndValidCheckDigitStaysCode128() {
        val result = roundTrip(listOf(card("Lungo", "4006381333931", CodeFormat.CODE_128)))

        assertEquals(CodeFormat.CODE_128, result.entries.single().format)
    }

    @Test
    fun specialCharactersInNamesSurviveTheRoundTrip() {
        val name = "Caffè \"Bio\" \\ tab\tnota\nriga 😀 Ünïcode"
        val result = roundTrip(listOf(card(name, "AB-1", CodeFormat.CODE_128)))

        assertEquals(name, result.entries.single().name)
    }

    @Test
    fun loneSurrogateSurvivesTheFileRoundTrip() {
        val name = "rotta\uD800fine"
        val out = ByteArrayOutputStream()
        val json = CardExporter.toJson(listOf(card(name, "AB-1", CodeFormat.CODE_128)))

        val written = writeExportFile({ out }, json)
        val parsed = CardImportParser.parse(decodeImportText(out.toByteArray()))

        assertEquals(ExportWriteResult.Written, written)
        assertEquals(name, parsed.entries.single().name)
    }

    @Test
    fun colorAndLogoSurviveTheRoundTrip() {
        val cards = listOf(
            card("Colorata", "AB-1", CodeFormat.CODE_128, color = 0xFF0A7D3B.toInt(), logo = LogoChoice.Chain("conad")),
            card("Nessun logo", "AB-2", CodeFormat.CODE_128, color = 0xFF112233.toInt(), logo = LogoChoice.None),
            card("Automatica", "AB-3", CodeFormat.CODE_128),
        )

        val entries = roundTrip(cards).entries

        assertEquals(cards.map { it.color }, entries.map { it.color })
        assertEquals(cards.map { it.logo }, entries.map { it.logo })
    }

    @Test
    fun orderIsKeptInTheFile() {
        val cards = (1..5).map { card("Carta $it", "AB-$it", CodeFormat.CODE_128) }

        val entries = roundTrip(cards).entries

        assertEquals(cards.map { it.name }, entries.map { it.name })
        assertEquals((1..5).toList(), entries.map { it.position })
    }
}
