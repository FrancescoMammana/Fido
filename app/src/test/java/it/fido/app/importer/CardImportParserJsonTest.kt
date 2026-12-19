package it.fido.app.importer

import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardImportParserJsonTest {

    private fun parse(text: String) = CardImportParser.parse(text)

    @Test
    fun arrayAlaRadiceImportaTutteLeCarte() {
        val result = parse("""[{"name":"Esselunga","code":"4006381333931"},{"name":"Decathlon","code":"ABC123"}]""")

        assertEquals(listOf("Esselunga", "Decathlon"), result.entries.map { it.name })
        assertEquals(listOf(1, 2), result.entries.map { it.position })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun cartePannidateInUnContenitore() {
        val result = parse("""{"data":{"cards":[{"name":"A","code":"1"}]}}""")

        assertEquals(listOf("A"), result.entries.map { it.name })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun metadatiDelContenitoreNonDiventanoUnaCartaNeUnProblema() {
        val result = parse("""{"name":"Export Klarna","version":1,"cards":[{"name":"A","code":"1"}]}""")

        assertEquals(listOf("A"), result.entries.map { it.name })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun containerVuotoNonDaProblemi() {
        val result = parse("""{"name":"Export Klarna","version":1,"cards":[]}""")

        assertTrue(result.entries.isEmpty())
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun codiceNumericoConservaLeCifreComeScritte() {
        val result = parse("""[{"name":"A","code":0012345678905}]""")

        assertEquals("0012345678905", result.entries.single().code)
        assertNull(result.entries.single().format)
    }

    @Test
    fun codiceNumericoSenzaNotazioneScientifica() {
        val result = parse("""[{"name":"A","code":4006381333931}]""")

        assertEquals("4006381333931", result.entries.single().code)
    }

    @Test
    fun nomeDaCampiAnnidati() {
        val result = parse("""[{"merchant":{"name":"Esselunga"},"code":"1"}]""")

        assertEquals("Esselunga", result.entries.single().name)
    }

    @Test
    fun codiceDaBarcodeAnnidatoConFormato() {
        val result = parse("""[{"name":"A","barcode":{"value":"4006381333931","format":"EAN13"}}]""")

        val card = result.entries.single()
        assertEquals("4006381333931", card.code)
        assertEquals(CodeFormat.EAN_13, card.format)
    }

    @Test
    fun campiAnnidatiDiUnaCartaNonSonoCarteASe() {
        val result = parse("""[{"name":"A","code":"1","merchant":{"name":"X","code":"2"},"barcode":{"value":"3"}}]""")

        assertEquals(1, result.entries.size)
        assertEquals("A", result.entries.single().name)
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun ordinePrioritaNomi() {
        val result = parse("""[{"merchant":"Merchant","name":"Nome","code":"1"}]""")

        assertEquals("Nome", result.entries.single().name)
    }

    @Test
    fun ordinePrioritaCodiciSpecificiPrimaDeiGenerici() {
        val result = parse("""[{"name":"A","code":"111","barcodevalue":"4006381333931"}]""")

        assertEquals("4006381333931", result.entries.single().code)
    }

    @Test
    fun valoriVuotiONullSonoSaltati() {
        val result = parse("""[{"name":"","title":"Esselunga","code":null,"number":"123"}]""")

        val card = result.entries.single()
        assertEquals("Esselunga", card.name)
        assertEquals("123", card.code)
    }

    @Test
    fun formatiRiconosciuti() {
        val cases = listOf(
            Triple("ean13", "4006381333931", CodeFormat.EAN_13),
            Triple("EAN-13", "4006381333931", CodeFormat.EAN_13),
            Triple("EAN_13", "4006381333931", CodeFormat.EAN_13),
            Triple("QR_CODE", "https-link-123", CodeFormat.QR),
            Triple("qrcode", "123456", CodeFormat.QR),
            Triple("qr", "123456", CodeFormat.QR),
            Triple("code_128", "ABC123", CodeFormat.CODE_128),
            Triple("CODE128", "ABC123", CodeFormat.CODE_128),
        )
        for ((format, code, expected) in cases) {
            val card = parse("""[{"name":"A","code":"$code","format":"$format"}]""").entries.single()
            assertEquals("formato $format", expected, card.format)
            assertEquals(code, card.code)
        }
    }

    @Test
    fun formatoSconosciutoOTipoLoyaltyEAutomatico() {
        val result = parse("""[{"name":"A","code":"4006381333931","type":"loyalty","format":"aztec"}]""")

        val card = result.entries.single()
        assertNull(card.format)
        assertEquals("4006381333931", card.code)
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun formatoPrioritaDiBarcodeTypeSuTypeGenerico() {
        val result = parse("""[{"name":"A","code":"123456","type":"loyalty","barcodetype":"QR"}]""")

        assertEquals(CodeFormat.QR, result.entries.single().format)
    }

    @Test
    fun formatoDichiaratoNonValidoUsaLAutomatico() {
        // Checksum EAN-13 sbagliato: non è EAN-13, ma è un Code 128 valido.
        val result = parse("""[{"name":"A","code":"4006381333932","format":"EAN13"}]""")

        val card = result.entries.single()
        assertNull(card.format)
        assertEquals("4006381333932", card.code)
    }

    @Test
    fun codiceNonValidoSegnalatoENonSalvato() {
        val result = parse("""[{"name":"A","code":"€€€","format":"EAN13"}]""")

        assertTrue(result.entries.isEmpty())
        assertEquals(1, result.problems.size)
        assertEquals(ImportReason.INVALID_CODE, result.problems.single().reason)
        assertEquals("A", result.problems.single().name)
    }

    @Test
    fun codiceSeparatoriDaEanNormalizzati() {
        val result = parse("""[{"name":"A","code":"4006-381 333931","format":"EAN13"}]""")

        assertEquals("4006381333931", result.entries.single().code)
    }

    @Test
    fun senzaNomeSegnalaMissingName() {
        val result = parse("""[{"code":"123"}]""")

        assertTrue(result.entries.isEmpty())
        assertEquals(listOf(ImportProblem(1, ImportReason.MISSING_NAME, null)), result.problems)
    }

    @Test
    fun senzaCodiceSegnalaMissingCode() {
        val result = parse("""[{"name":"Solo nome"}]""")

        assertTrue(result.entries.isEmpty())
        assertEquals(listOf(ImportProblem(1, ImportReason.MISSING_CODE, "Solo nome")), result.problems)
    }

    @Test
    fun nomiDeiCampiIgnoranoMaiuscoleTrattinoETrattiniBassi() {
        val ok = parse("""[{"STORE_NAME":"Esselunga","Barcode-Value":"123"}]""")
        assertEquals("Esselunga", ok.entries.single().name)
        assertEquals("123", ok.entries.single().code)

        // Shop-Name normalizzato diventa shopname, che non è un nome riconosciuto.
        val unknown = parse("""[{"Shop-Name":"A","Barcode-Value":"123"}]""")
        assertTrue(unknown.entries.isEmpty())
        assertEquals(ImportReason.MISSING_NAME, unknown.problems.single().reason)
    }

    @Test
    fun voceMalformataInMezzoLeDueValideVengonoImportate() {
        val result = parse("""[{"name":"A","code":"1"},{"name":"B","code":},{"name":"C","code":"3"}]""")

        assertEquals(listOf("A", "C"), result.entries.map { it.name })
        assertEquals(listOf(1, 3), result.entries.map { it.position })
        assertEquals(listOf(ImportProblem(2, ImportReason.MALFORMED, "B")), result.problems)
    }

    @Test
    fun virgolettaNonChiusaRecuperaLaVoceSuccessiva() {
        val result = parse("""[{"name":"A","code":"1},{"name":"C","code":"3"}]""")

        assertEquals(listOf("C"), result.entries.map { it.name })
        assertEquals(1, result.problems.size)
        assertEquals(ImportReason.MALFORMED, result.problems.single().reason)
    }

    @Test
    fun virgolettaNonChiusaSuPiuRigheRecuperaLaVoceSuccessiva() {
        val text = "[\n {\"name\":\"A\",\"code\":\"1},\n {\"name\":\"C\",\"code\":\"3\"}\n]"

        val result = parse(text)

        assertEquals(listOf("C"), result.entries.map { it.name })
        assertEquals(ImportReason.MALFORMED, result.problems.single().reason)
    }

    @Test
    fun duplicatiNelFileSonoTuttiRestituiti() {
        val result = parse("""[{"name":"A","code":"1"},{"name":"A","code":"1"}]""")

        assertEquals(2, result.entries.size)
        assertEquals(listOf(1, 2), result.entries.map { it.position })
    }

    @Test
    fun posizioneContaAncheLeVociConProblemi() {
        val result = parse("""[{"name":"A","code":"1"},{"code":"2"},{"name":"C","code":"3"}]""")

        assertEquals(listOf(1, 3), result.entries.map { it.position })
        assertEquals(listOf(2), result.problems.map { it.position })
        assertEquals(ImportReason.MISSING_NAME, result.problems.single().reason)
    }

    @Test
    fun virgolePendentiEMancantiSonoTollerate() {
        val result = parse("""[{"name":"A","code":"1",},{"name":"B" "code":"2"},]""")

        assertEquals(listOf("A", "B"), result.entries.map { it.name })
    }

    @Test
    fun arrayVuotoValidoNonDaNessunProblema() {
        val result = parse("[]")

        assertTrue(result.entries.isEmpty())
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun jsonSenzaCarteSegnalaUnicoUnrecognizedFile() {
        val result = parse("""{"foo":1,"bar":"x"}""")

        assertEquals(listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)), result.problems)
        assertTrue(result.entries.isEmpty())
    }

    // --- contenitore con un campo che sembra un codice ---

    @Test
    fun contenitoreConCodiceNonEUnaCartaFintaELeCarteFigliSiImportano() {
        val result = parse("""{"name":"Export","code":"IT","cards":[{"name":"X","code":"12"}]}""")

        assertEquals(listOf("X"), result.entries.map { it.name })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun contenitoreConLoyaltyCardsNonEUnaCartaFinta() {
        val result = parse("""{"name":"Export","code":"IT","loyaltyCards":[{"name":"X","code":"12"}]}""")

        assertEquals(listOf("X"), result.entries.map { it.name })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun cartaConElencoSecondarioNonEUnContenitore() {
        val result = parse("""[{"id":1,"name":"X","stores":[{"name":"Milano","number":"5"}],"cardNumber":"77"}]""")

        val card = result.entries.single()
        assertEquals("X", card.name)
        assertEquals("77", card.code)
        assertEquals(1, result.entries.size)
    }

    // --- JSON Lines: più valori di primo livello ---

    @Test
    fun jsonLinesImportaTuttiIValori() {
        val result = parse("{\"name\":\"A\",\"code\":\"1\"}\n{\"name\":\"B\",\"code\":\"2\"}\n")

        assertEquals(listOf("A", "B"), result.entries.map { it.name })
        assertEquals(listOf(1, 2), result.entries.map { it.position })
        assertTrue(result.problems.isEmpty())
    }

    @Test
    fun jsonLinesRigaRottaInMezzoSegnalataELeSuccessiveImportate() {
        val text = "{\"name\":\"A\",\"code\":\"1\"}\n{\"name\":\"B\",\"code\":}\n{\"name\":\"C\",\"code\":\"3\"}\n"

        val result = parse(text)

        assertEquals(listOf("A", "C"), result.entries.map { it.name })
        assertEquals(listOf(ImportProblem(2, ImportReason.MALFORMED, "B")), result.problems)
    }

    @Test
    fun jsonLinesRigaConStringaNonChiusaRecuperaLaSuccessiva() {
        val text = "{\"name\":\"A\",\"code\":\"1\"}\n{\"name\":\"B\",\"code\":\"2\n{\"name\":\"C\",\"code\":\"3\"}\n"

        val result = parse(text)

        assertEquals(listOf("A", "C"), result.entries.map { it.name })
        assertEquals(listOf(ImportProblem(2, ImportReason.MALFORMED, "B")), result.problems)
    }

    @Test
    fun jsonLinesContenutoEstraneoInCodaSegnalatoComeMalformato() {
        val result = parse("{\"name\":\"A\",\"code\":\"1\"}\nxyz\n")

        assertEquals(listOf("A"), result.entries.map { it.name })
        assertEquals(listOf(ImportProblem(2, ImportReason.MALFORMED, null)), result.problems)
    }

    @Test
    fun valoreScalarePrimoLivelloSegnalatoComeMalformato() {
        val result = parse("{\"name\":\"A\",\"code\":\"1\"}\n42\n")

        assertEquals(listOf("A"), result.entries.map { it.name })
        assertEquals(listOf(ImportProblem(2, ImportReason.MALFORMED, null)), result.problems)
    }

    // --- contenuto senza carte: mai "nessun problema" ---

    @Test
    fun arrayDiScalariSenzaCarteEUnrecognizedFile() {
        val result = parse("[1,2,\"x\"]")

        assertEquals(listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)), result.problems)
        assertTrue(result.entries.isEmpty())
    }

    @Test
    fun containerConContenutoNonVuotoSenzaCarteEUnrecognizedFile() {
        val result = parse("""{"cards":[1,2]}""")

        assertEquals(listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)), result.problems)
    }

    @Test
    fun containerVuotoConAltroContenutoEUnrecognizedFile() {
        val result = parse("""{"cards":[],"altro":[1,2]}""")

        assertEquals(listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)), result.problems)
    }
}
