package it.fido.app.scan

import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Codici con cifra di controllo corretta, per EAN-13 e UPC-A. */
private const val EAN_13 = "4006381333931"
private const val EAN_13_WRONG_CHECK = "4006381333932"
private const val UPC_A = "036000291452"
private const val EAN_13_LEADING_ZERO = "0036000291452"

class ScanProposalTest {

    private fun barcode(value: String, format: CodeFormat? = CodeFormat.EAN_13, distance: Double = 0.5) =
        ScanBarcode(value, format, distance)

    private fun text(vararg lines: String) = ScanFrame(textLines = lines.toList())

    private fun frame(vararg barcodes: ScanBarcode, lines: List<String> = emptyList()) =
        ScanFrame(barcodes = barcodes.toList(), textLines = lines)

    /** Dà al modulo lo stesso numero stampato per [count] fotogrammi e restituisce l'ultimo esito. */
    private fun ScanProposal.offerNumber(number: String, count: Int): ScanCandidate? {
        var last: ScanCandidate? = null
        repeat(count) { last = offer(text(number)) }
        return last
    }

    // --- precedenza del barcode ---

    @Test
    fun barcodeWinsOverPrintedNumberInTheSameFrame() {
        val proposal = ScanProposal()
        val result = proposal.offer(frame(barcode(EAN_13), lines = listOf("12345678")))

        assertEquals(ScanCandidate(EAN_13, CodeFormat.EAN_13), result)
    }

    @Test
    fun barcodeIsProposedAtTheFirstFrameWithoutWaiting() {
        val proposal = ScanProposal()

        assertEquals(ScanCandidate(EAN_13, CodeFormat.EAN_13), proposal.offer(frame(barcode(EAN_13))))
        assertTrue(proposal.isFinished)
    }

    @Test
    fun barcodeSeenAfterSomeTextFramesStillWins() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(text("12345678")))
        assertNull(proposal.offer(text("12345678")))

        assertEquals(ScanCandidate(EAN_13, CodeFormat.EAN_13), proposal.offer(frame(barcode(EAN_13))))
    }

    @Test
    fun qrCodeIsProposedWithItsFormat() {
        val result = ScanProposal().offer(frame(barcode("FIDO-QR-1", CodeFormat.QR)))

        assertEquals(ScanCandidate("FIDO-QR-1", CodeFormat.QR), result)
    }

    // --- numero stampato: conferma su più fotogrammi ---

    @Test
    fun printedNumberIsProposedOnlyAfterThreeConsecutiveFrames() {
        val proposal = ScanProposal()

        assertNull(proposal.offer(text("1234 5678 9")))
        assertNull(proposal.offer(text("1234 5678 9")))
        assertEquals(ScanCandidate("123456789", null), proposal.offer(text("1234 5678 9")))
    }

    @Test
    fun printedNumberHasAutomaticFormat() {
        val result = ScanProposal().offerNumber("12345678", 3)

        assertEquals(null, result?.format)
    }

    @Test
    fun aDifferentNumberRestartsTheCount() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(text("11111111")))
        assertNull(proposal.offer(text("11111111")))
        assertNull(proposal.offer(text("22222222")))
        assertNull(proposal.offer(text("22222222")))

        assertEquals(ScanCandidate("22222222", null), proposal.offer(text("22222222")))
    }

    @Test
    fun anEmptyFrameResetsTheCount() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(text("11111111")))
        assertNull(proposal.offer(text("11111111")))
        assertNull(proposal.offer(ScanFrame()))
        assertNull(proposal.offer(text("11111111")))
        assertNull(proposal.offer(text("11111111")))

        assertEquals(ScanCandidate("11111111", null), proposal.offer(text("11111111")))
    }

    @Test
    fun aFrameWithoutAnyNumberResetsTheCount() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(text("11111111")))
        assertNull(proposal.offer(text("11111111")))
        assertNull(proposal.offer(text("NEGOZIO")))
        assertNull(proposal.offer(text("11111111")))
        assertNull(proposal.offer(text("11111111")))

        assertFalse(proposal.isFinished)
    }

    // --- testo non numerico e numeri da scartare ---

    @Test
    fun textWithoutDigitsIsNeverProposed() {
        val proposal = ScanProposal()
        repeat(10) { assertNull(proposal.offer(text("CARTA FEDELTÀ ESSELUNGA"))) }
        assertFalse(proposal.isFinished)
    }

    @Test
    fun aNumberWithLettersInTheSameLineIsIgnored() {
        val proposal = ScanProposal()
        repeat(5) { assertNull(proposal.offer(text("Tessera n. 12345678"))) }
    }

    @Test
    fun fewerThanEightDigitsAreIgnored() {
        val proposal = ScanProposal()
        repeat(5) { assertNull(proposal.offer(text("1234567"))) }
    }

    @Test
    fun exactlyEightDigitsAreEnough() {
        assertEquals(ScanCandidate("12345678", null), ScanProposal().offerNumber("12345678", 3))
    }

    @Test
    fun pricesAndDecimalNumbersAreIgnored() {
        val proposal = ScanProposal()
        repeat(5) { assertNull(proposal.offer(text("12.50"))) }
        repeat(5) { assertNull(proposal.offer(text("1234,5678"))) }
    }

    @Test
    fun datesAreIgnored() {
        val proposal = ScanProposal()
        repeat(5) { assertNull(proposal.offer(text("20122026"))) }
        repeat(5) { assertNull(proposal.offer(text("20261220"))) }
        repeat(5) { assertNull(proposal.offer(text("31-12-2026"))) }
        assertFalse(proposal.isFinished)
    }

    @Test
    fun aNumberThatIsNotADateIsStillProposed() {
        // 8 cifre che non formano una data valida: 45 come giorno non esiste.
        assertEquals(ScanCandidate("45122026", null), ScanProposal().offerNumber("45122026", 3))
    }

    @Test
    fun longestNumberWinsWhenTheFrameHasSeveral() {
        val proposal = ScanProposal()
        repeat(2) { proposal.offer(text("1234567", "98765432")) }

        assertEquals(ScanCandidate("98765432", null), proposal.offer(text("1234567", "98765432")))
    }

    @Test
    fun tiedNumbersTakeTheFirstInReadingOrder() {
        val proposal = ScanProposal()
        repeat(2) { proposal.offer(text("11111111", "22222222")) }

        assertEquals(ScanCandidate("11111111", null), proposal.offer(text("11111111", "22222222")))
    }

    @Test
    fun numberLongerThanTheCodeLimitIsDiscarded() {
        val tooLong = "1".repeat(60)
        repeat(5) { assertNull(ScanProposal().offer(text(tooLong))) }
    }

    // --- UPC-A, EAN-13 e altri formati ---

    @Test
    fun upcAWithTwelveDigitsIsKeptAsUpcA() {
        val result = ScanProposal().offer(frame(barcode(UPC_A, CodeFormat.UPC_A)))

        assertEquals(ScanCandidate(UPC_A, CodeFormat.UPC_A), result)
    }

    @Test
    fun ean13WithLeadingZeroIsKeptWithItsZero() {
        val result = ScanProposal().offer(frame(barcode(EAN_13_LEADING_ZERO, CodeFormat.EAN_13)))

        assertEquals(ScanCandidate(EAN_13_LEADING_ZERO, CodeFormat.EAN_13), result)
    }

    @Test
    fun upcAReportedAsEan13IsKeptAsUpcA() {
        val result = ScanProposal().offer(frame(barcode(UPC_A, CodeFormat.EAN_13)))

        assertEquals(ScanCandidate(UPC_A, CodeFormat.UPC_A), result)
    }

    @Test
    fun ean13WithLeadingZeroReportedAsUpcAIsKeptAsEan13() {
        val result = ScanProposal().offer(frame(barcode(EAN_13_LEADING_ZERO, CodeFormat.UPC_A)))

        assertEquals(ScanCandidate(EAN_13_LEADING_ZERO, CodeFormat.EAN_13), result)
    }

    @Test
    fun codeWithLeadingZerosAndSpacesIsNotAltered() {
        val result = ScanProposal().offer(frame(barcode(" 0012 3", CodeFormat.CODE_128)))

        assertEquals(ScanCandidate(" 0012 3", CodeFormat.CODE_128), result)
    }

    @Test
    fun codabarWithStartAndStopIsKept() {
        val result = ScanProposal().offer(frame(barcode("A1234567B", CodeFormat.CODABAR)))

        assertEquals(ScanCandidate("A1234567B", CodeFormat.CODABAR), result)
    }

    @Test
    fun barcodeWithoutSupportedFormatIsIgnored() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(frame(barcode("1234567890", format = null))))
        assertFalse(proposal.isFinished)
    }

    // --- scarti senza bloccare la scansione ---

    @Test
    fun invalidBarcodeIsDiscardedAndTheNumberStillCounts() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(frame(barcode(EAN_13_WRONG_CHECK), lines = listOf("12345678"))))
        assertNull(proposal.offer(frame(barcode(EAN_13_WRONG_CHECK), lines = listOf("12345678"))))

        assertEquals(ScanCandidate("12345678", null), proposal.offer(frame(barcode(EAN_13_WRONG_CHECK), lines = listOf("12345678"))))
    }

    @Test
    fun invalidCloserBarcodeDoesNotHideAValidOne() {
        val result = ScanProposal().offer(
            frame(
                barcode(EAN_13_WRONG_CHECK, distance = 0.1),
                barcode(EAN_13, distance = 0.9),
            ),
        )

        assertEquals(ScanCandidate(EAN_13, CodeFormat.EAN_13), result)
    }

    // --- più barcode nello stesso fotogramma ---

    @Test
    fun theBarcodeNearestToTheCenterWins() {
        val result = ScanProposal().offer(
            frame(
                barcode(UPC_A, CodeFormat.UPC_A, distance = 0.8),
                barcode(EAN_13, CodeFormat.EAN_13, distance = 0.2),
            ),
        )

        assertEquals(ScanCandidate(EAN_13, CodeFormat.EAN_13), result)
    }

    @Test
    fun theChoiceDoesNotDependOnTheOrderOfTheList() {
        val first = barcode(UPC_A, CodeFormat.UPC_A, distance = 0.8)
        val second = barcode(EAN_13, CodeFormat.EAN_13, distance = 0.2)

        assertEquals(
            ScanProposal().offer(frame(first, second)),
            ScanProposal().offer(frame(second, first)),
        )
    }

    @Test
    fun equalDistanceIsBrokenByTheCodeAlphabetically() {
        val result = ScanProposal().offer(
            frame(
                barcode(EAN_13, distance = 0.5),
                barcode(EAN_13_LEADING_ZERO, distance = 0.5),
            ),
        )

        assertEquals(ScanCandidate(EAN_13_LEADING_ZERO, CodeFormat.EAN_13), result)
    }

    // --- una sola proposta, poi reset ---

    @Test
    fun afterAProposalNothingElseIsProposedUntilReset() {
        val proposal = ScanProposal()
        assertEquals(ScanCandidate(EAN_13, CodeFormat.EAN_13), proposal.offer(frame(barcode(EAN_13))))

        assertNull(proposal.offer(frame(barcode(UPC_A, CodeFormat.UPC_A))))
        assertNull(proposal.offer(text("12345678")))
        assertTrue(proposal.isFinished)
    }

    @Test
    fun resetAfterCancelRestartsTheCountFromZero() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(text("12345678")))
        assertNull(proposal.offer(text("12345678")))

        proposal.reset()

        assertNull(proposal.offer(text("12345678")))
        assertNull(proposal.offer(text("12345678")))
        assertEquals(ScanCandidate("12345678", null), proposal.offer(text("12345678")))
    }

    @Test
    fun resetAfterAProposalReopensTheScan() {
        val proposal = ScanProposal()
        proposal.offer(frame(barcode(EAN_13)))

        proposal.reset()

        assertFalse(proposal.isFinished)
        assertEquals(ScanCandidate(UPC_A, CodeFormat.UPC_A), proposal.offer(frame(barcode(UPC_A, CodeFormat.UPC_A))))
    }

    @Test
    fun requiredFramesCanBeChanged() {
        val proposal = ScanProposal(requiredFrames = 1)

        assertEquals(ScanCandidate("12345678", null), proposal.offer(text("12345678")))
    }
}
