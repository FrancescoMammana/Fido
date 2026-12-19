package it.fido.app.importer

import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardImportParserXmlTest {

    private fun parse(text: String) = CardImportParser.parse(text)

    @Test
    fun elementiFiglioConNomeECodice() {
        val result = parse(
            """<?xml version="1.0"?>
            <cards>
              <card><name>Esselunga</name><code>4006381333931</code></card>
              <card><name>Decathlon</name><code>ABC123</code></card>
            </cards>""",
        )

        assertEquals(listOf("Esselunga", "Decathlon"), result.entries.map { it.name })
        assertEquals(listOf("4006381333931", "ABC123"), result.entries.map { it.code })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun datiNegliAttributi() {
        val result = parse("""<cards name="export"><card name="Decathlon" code="ABC123" type="code128"/></cards>""")

        val card = result.entries.single()
        assertEquals("Decathlon", card.name)
        assertEquals("ABC123", card.code)
        assertEquals(CodeFormat.CODE_128, card.format)
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun containerConAttributoNonEUnaCarta() {
        val result = parse("""<cards name="export"></cards>""")

        assertTrue(result.entries.isEmpty())
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun containerConCarteNonDiventaUnProblema() {
        val result = parse("""<cards name="export"><card><name>A</name><code>1</code></card></cards>""")

        assertEquals(listOf("A"), result.entries.map { it.name })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun sezioneCDATA() {
        val result = parse("""<cards><card><name><![CDATA[Bar & Co <centro>]]></name><code>123</code></card></cards>""")

        assertEquals("Bar & Co <centro>", result.entries.single().name)
    }

    @Test
    fun entitaStandardENumeriche() {
        val result = parse("""<cards><card><name>A &amp; B &#65;&#x42;</name><code>&lt;1&gt;</code></card></cards>""")

        assertEquals("A & B AB", result.entries.single().name)
        assertEquals("<1>", result.entries.single().code)
    }

    @Test
    fun entitaSconosciutaRestaTesto() {
        val result = parse("""<cards><card><name>A &nbsp; B</name><code>1</code></card></cards>""")

        assertEquals("A &nbsp; B", result.entries.single().name)
    }

    @Test
    fun commentiENamespace() {
        val result = parse(
            """<!-- esportazione -->
            <ns:cards xmlns:ns="urn:x">
              <!-- una carta -->
              <ns:card><ns:name>A</ns:name><ns:code>1</ns:code></ns:card>
            </ns:cards>""",
        )

        assertEquals("A", result.entries.single().name)
        assertEquals("1", result.entries.single().code)
    }

    @Test
    fun codiceZeriIniziali() {
        val result = parse("""<cards><card><name>A</name><code>0012345678905</code></card></cards>""")

        assertEquals("0012345678905", result.entries.single().code)
    }

    @Test
    fun codiceNelTestoDiElementoConAttributo() {
        val result = parse("""<cards><card><name>A</name><barcode format="QR">123456</barcode></card></cards>""")

        val card = result.entries.single()
        assertEquals("123456", card.code)
        assertEquals(CodeFormat.QR, card.format)
    }

    @Test
    fun merchantEBarcodeAnnidatiNonSonoCarteASe() {
        val result = parse(
            """<cards><card>
              <merchant><name>Esselunga</name></merchant>
              <barcode><value>4006381333931</value><format>EAN13</format></barcode>
            </card></cards>""",
        )

        assertEquals(1, result.entries.size)
        assertEquals("Esselunga", result.entries.single().name)
        assertEquals(CodeFormat.EAN_13, result.entries.single().format)
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun typeLoyaltyEFormatoNullo() {
        val result = parse("""<cards><card><name>A</name><code>1</code><type>loyalty</type></card></cards>""")

        assertNull(result.entries.single().format)
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun senzaCodiceSegnalaMissingCode() {
        val result = parse("""<cards><card><name>Solo nome</name></card></cards>""")

        assertEquals(listOf(ImportProblem(1, ImportReason.MISSING_CODE, "Solo nome")), result.problems)
    }

    @Test
    fun senzaNomeSegnalaMissingName() {
        val result = parse("""<cards><card><code>123</code></card></cards>""")

        assertEquals(listOf(ImportProblem(1, ImportReason.MISSING_NAME, null)), result.problems)
    }

    @Test
    fun codiceNonValidoSegnalatoENonSalvato() {
        val result = parse("""<cards><card><name>A</name><code>€€</code><format>EAN13</format></card></cards>""")

        assertTrue(result.entries.isEmpty())
        assertEquals(ImportReason.INVALID_CODE, result.problems.single().reason)
    }

    @Test
    fun voceMalformataInMezzoLeDueValideVengonoImportate() {
        val result = parse(
            """<cards>
              <card><name>A</name><code>1</code></card>
              <card><name>B</name><code>2</card>
              <card><name>C</name><code>3</code></card>
            </cards>""",
        )

        assertEquals(listOf("A", "C"), result.entries.map { it.name })
        assertEquals(listOf(ImportProblem(2, ImportReason.MALFORMED, "B")), result.problems)
    }

    @Test
    fun tagNonChiusoRecuperaLeVociSuccessive() {
        // Il primo <card> non viene chiuso: il successivo è un fratello nel file.
        val result = parse(
            """<cards><card><name>A</name><code>1</code>
              <card><name>B</name><code>2</code></card>
              <card><name>C</name><code>3</code></card>
            </cards>""",
        )

        assertEquals(listOf("B", "C"), result.entries.map { it.name })
        assertEquals(1, result.problems.size)
        assertEquals(ImportReason.MALFORMED, result.problems.single().reason)
    }

    @Test
    fun tagNonChiusoAlFinaleSegnalaLaVoceRotta() {
        val result = parse("""<cards><card><name>A</name><code>1</code></card><card><name>B</name><code>23""")

        assertEquals(listOf("A"), result.entries.map { it.name })
        assertEquals(listOf(ImportProblem(2, ImportReason.MALFORMED, "B")), result.problems)
    }

    @Test
    fun attributoConVirgolettaNonChiusaRompeLaVoce() {
        val result = parse("""<cards><card name="A" code="1"/><card name="B" code="2><card name="C" code="3"/></cards>""")

        assertEquals(listOf("A", "C"), result.entries.map { it.name })
        assertEquals(ImportReason.MALFORMED, result.problems.single().reason)
    }

    @Test
    fun elementoSenzaCarteOContenitoreVuoto() {
        assertTrue(parse("<cards/>").entries.isEmpty())
        assertTrue(parse("<cards/>").problems.isEmpty())
    }

    @Test
    fun xmlSenzaCarteSegnalaUnicoUnrecognizedFile() {
        val result = parse("<html><body>ciao</body></html>")

        assertEquals(listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)), result.problems)
        assertTrue(result.entries.isEmpty())
    }

    @Test
    fun exportConNomeECodiceEContenitoreCarteNonEUnaCartaFinta() {
        val result = parse(
            """<export name="E" code="IT"><cards><card><name>X</name><code>12</code></card></cards></export>""",
        )

        assertEquals(listOf("X"), result.entries.map { it.name })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun loyaltyCardsConNomeECodiceNonEUnaCartaFinta() {
        val result = parse(
            """<export name="E" code="IT"><loyaltyCards><card><name>X</name><code>12</code></card></loyaltyCards></export>""",
        )

        assertEquals(listOf("X"), result.entries.map { it.name })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun elementoSenzaCarteSoloContenitoriVuotiEUnrecognizedFile() {
        val result = parse("<root><altro/></root>")

        assertEquals(listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)), result.problems)
    }

    @Test
    fun duplicatiNelFileSonoTuttiRestituiti() {
        val result = parse("""<cards><card><name>A</name><code>1</code></card><card><name>A</name><code>1</code></card></cards>""")

        assertEquals(2, result.entries.size)
    }
}
