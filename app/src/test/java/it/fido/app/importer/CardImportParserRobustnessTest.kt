package it.fido.app.importer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CardImportParserRobustnessTest {

    private fun parse(text: String) = CardImportParser.parse(text)

    private fun unrecognized(text: String) {
        val result = parse(text)
        assertTrue(result.entries.isEmpty())
        assertEquals(listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)), result.problems)
    }

    @Test
    fun fileVuotoOSoloSpazi() {
        unrecognized("")
        unrecognized("   \n\t ")
    }

    @Test
    fun testoACaso() {
        unrecognized("questo non è un file di carte")
        unrecognized("123 456 789")
    }

    @Test
    fun oggettoRottoDiPrimoLivelloEsSegnalatoComeMalformato() {
        // Un valore di primo livello rotto è una voce rotta: non è silenzio.
        val result = parse("{ questo non è json")

        assertTrue(result.entries.isEmpty())
        assertEquals(listOf(ImportProblem(1, ImportReason.MALFORMED, null)), result.problems)
    }

    @Test
    fun bomESpaziPrimaDelContenuto() {
        val result = parse("\uFEFF  \n [{\"name\":\"A\",\"code\":\"1\"}]")

        assertEquals(listOf("A"), result.entries.map { it.name })
    }

    @Test
    fun bomPrimaDiXml() {
        val result = parse("\uFEFF<cards><card><name>A</name><code>1</code></card></cards>")

        assertEquals(listOf("A"), result.entries.map { it.name })
    }

    @Test
    fun jsonTroncatoAOgniPosizioneNonLanciaEccezioni() {
        val doc = """[{"name":"Esselunga","code":"4006381333931"},{"name":"Decathlon","code":"ABC123","format":"code128"}]"""
        val firstEnd = doc.indexOf('}') + 1

        for (end in 0..doc.length) {
            val result = parse(doc.substring(0, end))
            assertTrue("troncato a $end", result.entries.all { it.name == "Esselunga" || it.name == "Decathlon" })
            if (end >= firstEnd) {
                assertTrue("la prima carta completa va importata a $end", result.entries.any { it.name == "Esselunga" })
            }
        }
    }

    @Test
    fun xmlTroncatoAOgniPosizioneNonLanciaEccezioni() {
        val doc = """<?xml version="1.0"?><cards><card><name>Esselunga</name><code>4006381333931</code></card><card name="Decathlon" code="ABC123"/></cards>"""
        val firstEnd = doc.indexOf("</card>") + "</card>".length

        for (end in 0..doc.length) {
            val result = parse(doc.substring(0, end))
            assertTrue("troncato a $end", result.entries.all { it.name == "Esselunga" || it.name == "Decathlon" })
            if (end >= firstEnd) {
                assertTrue("la prima carta completa va importata a $end", result.entries.any { it.name == "Esselunga" })
            }
        }
    }

    @Test
    fun vociMalformateInJsonETroncamentoNonBloccanoIlResto() {
        val text = """[{"name":"A","code":"1"},{"name":"B","code":},{"name":"C","code":"3"},{"name":"D","code":"4"""

        val result = parse(text)

        assertEquals(listOf("A", "C"), result.entries.map { it.name })
        assertEquals(listOf("B", "D"), result.problems.map { it.name })
    }

    /**
     * Per ogni taglio: ogni carta completa prima del taglio è importata una sola volta, con il
     * suo codice, nell'ordine del file. Nessuna carta compare due volte.
     */
    private fun assertTruncationKeepsCompleteCards(doc: String, cards: List<Triple<String, String, String>>) {
        val names = cards.map { it.first }
        val codes = cards.associate { it.first to it.second }
        val ends = cards.map { (_, _, text) -> doc.indexOf(text) + text.length }
        for (cut in 0..doc.length) {
            val result = parse(doc.substring(0, cut))
            val got = result.entries.map { it.name }
            assertEquals("cut=$cut: duplicati", got.size, got.distinct().size)
            assertEquals("cut=$cut: ordine", got.sortedBy { names.indexOf(it) }, got)
            for (entry in result.entries) assertEquals("cut=$cut: codice", codes[entry.name], entry.code)
            for (i in cards.indices) {
                if (ends[i] <= cut) assertEquals("cut=$cut: carta ${names[i]}", 1, got.count { it == names[i] })
            }
        }
    }

    private val jsonCards = listOf(
        Triple("A", "1", """{"name":"A","code":"1"}"""),
        Triple("B", "2", """{"name":"B","code":"2"}"""),
        Triple("C", "3", """{"name":"C","code":"3"}"""),
    )
    private val jsonZ = Triple("Z", "9", """{"name":"Z","code":"9"}""")

    @Test(timeout = 20_000)
    fun troncamentoJsonConservaOgniCartaCompletaUnaVolta() {
        val items = jsonCards.joinToString(",") { it.third }
        assertTruncationKeepsCompleteCards("[$items]", jsonCards)
        assertTruncationKeepsCompleteCards("""{"cards":[$items]}""", jsonCards)
        assertTruncationKeepsCompleteCards("""{"data":{"cards":[$items]}}""", jsonCards)
        assertTruncationKeepsCompleteCards("""{"cards":[$items],"x":}""", jsonCards)
        assertTruncationKeepsCompleteCards("""[{"cards":[$items],"x":}, ${jsonZ.third}]""", jsonCards + jsonZ)
    }

    private val xmlCards = listOf(
        Triple("A", "1", "<card><name>A</name><code>1</code></card>"),
        Triple("B", "2", "<card><name>B</name><code>2</code></card>"),
        Triple("C", "3", "<card><name>C</name><code>3</code></card>"),
    )

    @Test(timeout = 20_000)
    fun troncamentoXmlConservaOgniCartaCompletaUnaVolta() {
        val items = xmlCards.joinToString("") { it.third }
        assertTruncationKeepsCompleteCards("<cards>$items</cards>", xmlCards)
        assertTruncationKeepsCompleteCards("<data><cards>$items</cards></data>", xmlCards)
        assertTruncationKeepsCompleteCards("""<export name="E"><cards>$items</cards></export>""", xmlCards)
    }

    @Test
    fun jsonTroncatoDentroContenitoreRecuperaLeCarteComplete() {
        val result = parse("""{"cards":[{"name":"A","code":"1"},{"name":"B","code":"2"}""")

        assertEquals(listOf("A", "B"), result.entries.map { it.name })
        assertEquals(1, result.problems.size)
        assertEquals(ImportReason.MALFORMED, result.problems.single().reason)
    }

    @Test
    fun xmlTestoEstraneoDentroContenitoreNonEVuoto() {
        val result = parse("""<export name="E"><cards>mcard name="X" code="12"/></cards></export>""")

        assertTrue(result.entries.isEmpty())
        assertEquals(listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)), result.problems)
    }

    @Test(timeout = 20_000)
    fun fileJsonDiCircaCinqueMegabyte() {
        val sb = StringBuilder("[")
        var count = 0
        while (sb.length < 5 * 1024 * 1024) {
            if (count > 0) sb.append(',')
            sb.append("{\"name\":\"Carta ").append(count).append("\",\"code\":\"CODE").append(count).append("\"}")
            count++
        }
        sb.append(']')

        val result = parse(sb.toString())

        assertEquals(count, result.entries.size)
        assertTrue(result.problems.isEmpty())
    }

    @Test(timeout = 20_000)
    fun fileJsonLinesDiCircaCinqueMegabyteConRigheRotte() {
        val sb = StringBuilder()
        var count = 0
        var broken = 0
        while (sb.length < 5 * 1024 * 1024) {
            if (count % 1000 == 999) {
                sb.append("{\"name\":\"Rotta ").append(count).append("\",\"code\":}\n")
                broken++
            } else {
                sb.append("{\"name\":\"Carta ").append(count).append("\",\"code\":\"CODE").append(count).append("\"}\n")
            }
            count++
        }

        val result = parse(sb.toString())

        assertEquals(count - broken, result.entries.size)
        assertEquals(broken, result.problems.size)
        assertTrue(result.problems.all { it.reason == ImportReason.MALFORMED })
    }

    @Test(timeout = 20_000)
    fun fileXmlDiCircaCinqueMegabyte() {
        val sb = StringBuilder("<cards>")
        var count = 0
        while (sb.length < 5 * 1024 * 1024) {
            sb.append("<card><name>Carta ").append(count).append("</name><code>CODE").append(count).append("</code></card>")
            count++
        }
        sb.append("</cards>")

        val result = parse(sb.toString())

        assertEquals(count, result.entries.size)
        assertTrue(result.problems.isEmpty())
    }

    @Test(timeout = 20_000)
    fun annidamentoMoltoProfondoJsonNonLanciaEccezioni() {
        val levels = 100_000
        val text = "[".repeat(levels) + "]".repeat(levels)

        val result = parse(text)

        assertTrue(result.entries.isEmpty())
    }

    @Test(timeout = 20_000)
    fun annidamentoMoltoProfondoDiOggettiJsonNonLanciaEccezioni() {
        val text = "{\"a\":".repeat(100_000) + "1" + "}".repeat(100_000)

        val result = parse(text)

        assertTrue(result.entries.isEmpty())
    }

    @Test(timeout = 20_000)
    fun annidamentoMoltoProfondoXmlNonLanciaEccezioni() {
        val text = "<a>".repeat(100_000) + "</a>".repeat(100_000)

        val result = parse(text)

        assertTrue(result.entries.isEmpty())
    }

    @Test(timeout = 20_000)
    fun graffeNonChiusENonSonoQuadratiche() {
        parse("{".repeat(200_000))
        parse("[" + "{".repeat(200_000))
        parse("[{\"a\":{".repeat(50_000))
        parse("[{,".repeat(100_000))
    }

    @Test(timeout = 20_000)
    fun minoriNonChiusiNonSonoQuadratici() {
        assertEquals(0, parse("<".repeat(200_000)).entries.size)
        parse("<a".repeat(100_000))
        parse("<a x=\"".repeat(100_000))
        parse("<a><b".repeat(100_000))
        parse("<!--".repeat(50_000))
        parse("<![CDATA[".repeat(50_000))
    }

    @Test(timeout = 20_000)
    fun virgolettePendentiSuUnaRigaSoloNonSonoQuadratiche() {
        parse("[{\"name\":\"" + "\"x".repeat(100_000))
        parse("[" + "{\"name\":\"A\",\"code\":\"1},".repeat(50_000) + "]")
    }
}
