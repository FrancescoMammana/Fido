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

/** Numero di fotogrammi per confermare il numero stampato. */
private val N = ScanProposal.REQUIRED_FRAMES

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
        val result = ScanProposal().offer(frame(barcode(EAN_13), lines = listOf("12345678")))

        assertEquals(ScanCandidate(EAN_13, CodeFormat.EAN_13), result)
    }

    @Test
    fun eanIsProposedAtTheFirstFrameWithoutWaiting() {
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
    fun qrCodeIsProposedAtTheFirstFrame() {
        val result = ScanProposal().offer(frame(barcode("FIDO-QR-1", CodeFormat.QR)))

        assertEquals(ScanCandidate("FIDO-QR-1", CodeFormat.QR), result)
    }

    @Test
    fun code128IsProposedAtTheFirstFrame() {
        val result = ScanProposal().offer(frame(barcode("FIDO-128-7741", CodeFormat.CODE_128)))

        assertEquals(ScanCandidate("FIDO-128-7741", CodeFormat.CODE_128), result)
    }

    @Test
    fun upcAIsProposedAtTheFirstFrame() {
        assertEquals(
            ScanCandidate(UPC_A, CodeFormat.UPC_A),
            ScanProposal().offer(frame(barcode(UPC_A, CodeFormat.UPC_A))),
        )
    }

    // --- ITF, Code 39, Codabar: stesso valore in due fotogrammi consecutivi ---

    @Test
    fun itfNeedsTheSameValueInTwoConsecutiveFrames() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(frame(barcode("1234567890", CodeFormat.ITF))))

        assertEquals(ScanCandidate("1234567890", CodeFormat.ITF), proposal.offer(frame(barcode("1234567890", CodeFormat.ITF))))
    }

    @Test
    fun code39NeedsTwoFramesToo() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(frame(barcode("FIDO-39", CodeFormat.CODE_39))))

        assertEquals(ScanCandidate("FIDO-39", CodeFormat.CODE_39), proposal.offer(frame(barcode("FIDO-39", CodeFormat.CODE_39))))
    }

    @Test
    fun codabarWithStartAndStopNeedsTwoFramesAndIsKept() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(frame(barcode("A1234567B", CodeFormat.CODABAR))))

        assertEquals(
            ScanCandidate("A1234567B", CodeFormat.CODABAR),
            proposal.offer(frame(barcode("A1234567B", CodeFormat.CODABAR))),
        )
    }

    @Test
    fun twoFrameCodeChangingBetweenFramesDoesNotConfirm() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(frame(barcode("1234567890", CodeFormat.ITF))))
        assertNull(proposal.offer(frame(barcode("1234567899", CodeFormat.ITF))))

        assertFalse(proposal.isFinished)
    }

    @Test
    fun twoFrameCodeInterruptedByAnEmptyFrameStartsAgain() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(frame(barcode("1234567890", CodeFormat.ITF))))
        assertNull(proposal.offer(ScanFrame()))

        assertNull(proposal.offer(frame(barcode("1234567890", CodeFormat.ITF))))
        assertFalse(proposal.isFinished)
    }

    @Test
    fun twoFrameCodeSeenAgainAfterAProposalIsNotReturnedTwice() {
        val proposal = ScanProposal()
        proposal.offer(frame(barcode("FIDO-39", CodeFormat.CODE_39)))
        proposal.offer(frame(barcode("FIDO-39", CodeFormat.CODE_39)))

        assertNull(proposal.offer(frame(barcode("FIDO-39", CodeFormat.CODE_39))))
    }

    // --- numero stampato: conferma su più fotogrammi ---

    @Test
    fun printedNumberIsProposedOnlyAfterTheRequiredFrames() {
        val proposal = ScanProposal()
        repeat(N - 1) { assertNull(proposal.offer(text("1234 5678 9"))) }

        assertEquals(ScanCandidate("123456789", null), proposal.offer(text("1234 5678 9")))
    }

    @Test
    fun tenFramesAreTheDefaultRequirement() {
        assertEquals(10, N)
        assertNull(ScanProposal().offerNumber("12345678", 9))
        assertEquals(ScanCandidate("12345678", null), ScanProposal().offerNumber("12345678", 10))
    }

    @Test
    fun printedNumberHasAutomaticFormat() {
        assertEquals(null, ScanProposal().offerNumber("12345678", N)?.format)
    }

    @Test
    fun aDifferentNumberRestartsTheCount() {
        val proposal = ScanProposal()
        repeat(N - 1) { proposal.offer(text("11111111")) }
        assertNull(proposal.offer(text("22222222")))

        // Il primo fotogramma con 2222 conta 1: ne servono N in totale.
        repeat(N - 2) { assertNull(proposal.offer(text("22222222"))) }
        assertEquals(ScanCandidate("22222222", null), proposal.offer(text("22222222")))
    }

    @Test
    fun anEmptyFrameResetsTheCount() {
        val proposal = ScanProposal()
        repeat(N - 1) { proposal.offer(text("11111111")) }
        assertNull(proposal.offer(ScanFrame()))

        repeat(N - 1) { assertNull(proposal.offer(text("11111111"))) }
        assertEquals(ScanCandidate("11111111", null), proposal.offer(text("11111111")))
    }

    @Test
    fun aFrameWithoutAnyNumberResetsTheCount() {
        val proposal = ScanProposal()
        repeat(N - 1) { proposal.offer(text("11111111")) }
        assertNull(proposal.offer(text("NEGOZIO")))

        repeat(N - 1) { assertNull(proposal.offer(text("11111111"))) }
        assertFalse(proposal.isFinished)
    }

    // --- barcode letto ma scartato: il testo non avanza ---

    @Test
    fun aRejectedBarcodeFrameDoesNotAdvanceTheTextCount() {
        val proposal = ScanProposal()
        repeat(N - 1) { proposal.offer(text("12345678")) }

        // Fotogramma con un barcode che CodeRules scarta (cifra di controllo errata) e lo stesso numero.
        assertNull(proposal.offer(frame(barcode(EAN_13_WRONG_CHECK), lines = listOf("12345678"))))

        assertFalse(proposal.isFinished)
        assertNull(proposal.offer(text("12345678")))
        assertFalse(proposal.isFinished)
    }

    @Test
    fun anUnsupportedBarcodeFrameDoesNotAdvanceTheTextCount() {
        val proposal = ScanProposal()
        repeat(N - 1) { proposal.offer(text("12345678")) }

        assertNull(proposal.offer(frame(barcode("1234567890", format = null), lines = listOf("12345678"))))
        assertNull(proposal.offer(text("12345678")))
        assertFalse(proposal.isFinished)
    }

    // --- testo non numerico e numeri da scartare ---

    @Test
    fun textWithoutDigitsIsNeverProposed() {
        val proposal = ScanProposal()
        repeat(N * 2) { assertNull(proposal.offer(text("CARTA FEDELTÀ ESSELUNGA"))) }
        assertFalse(proposal.isFinished)
    }

    @Test
    fun aNumberWithLettersInTheSameLineIsIgnored() {
        repeat(N * 2) { assertNull(ScanProposal().offer(text("Tessera n. 12345678"))) }
    }

    @Test
    fun fewerThanEightDigitsAreIgnored() {
        repeat(N * 2) { assertNull(ScanProposal().offer(text("1234567"))) }
    }

    @Test
    fun exactlyEightDigitsAreEnough() {
        assertEquals(ScanCandidate("12345678", null), ScanProposal().offerNumber("12345678", N))
    }

    @Test
    fun pricesAndDecimalNumbersAreIgnored() {
        repeat(N) { assertNull(ScanProposal().offer(text("12.50"))) }
        repeat(N) { assertNull(ScanProposal().offer(text("1234,5678"))) }
    }

    @Test
    fun datesAreIgnored() {
        repeat(N) { assertNull(ScanProposal().offer(text("20122026"))) }
        repeat(N) { assertNull(ScanProposal().offer(text("20261220"))) }
        repeat(N) { assertNull(ScanProposal().offer(text("31-12-2026"))) }
    }

    @Test
    fun aNumberThatIsNotADateIsStillProposed() {
        // 45 come giorno non esiste: non è una data.
        assertEquals(ScanCandidate("45122026", null), ScanProposal().offerNumber("45122026", N))
    }

    @Test
    fun longestNumberWinsWhenTheFrameHasSeveral() {
        val proposal = ScanProposal()
        repeat(N - 1) { proposal.offer(text("1234567", "98765432")) }

        assertEquals(ScanCandidate("98765432", null), proposal.offer(text("1234567", "98765432")))
    }

    @Test
    fun tiedNumbersTakeTheFirstInReadingOrder() {
        val proposal = ScanProposal()
        repeat(N - 1) { proposal.offer(text("11111111", "22222222")) }

        assertEquals(ScanCandidate("11111111", null), proposal.offer(text("11111111", "22222222")))
    }

    @Test
    fun numberLongerThanTheCodeLimitIsDiscarded() {
        repeat(N) { assertNull(ScanProposal().offer(text("1".repeat(60)))) }
    }

    // --- UPC-A, EAN-13 e altri formati ---

    @Test
    fun upcAReportedAsEan13IsKeptAsUpcA() {
        val result = ScanProposal().offer(frame(barcode(UPC_A, CodeFormat.EAN_13)))

        assertEquals(ScanCandidate(UPC_A, CodeFormat.UPC_A), result)
    }

    @Test
    fun ean13WithLeadingZeroIsKeptWithItsZero() {
        assertEquals(
            ScanCandidate(EAN_13_LEADING_ZERO, CodeFormat.EAN_13),
            ScanProposal().offer(frame(barcode(EAN_13_LEADING_ZERO, CodeFormat.EAN_13))),
        )
    }

    @Test
    fun ean13WithLeadingZeroReportedAsUpcAIsKeptAsEan13() {
        assertEquals(
            ScanCandidate(EAN_13_LEADING_ZERO, CodeFormat.EAN_13),
            ScanProposal().offer(frame(barcode(EAN_13_LEADING_ZERO, CodeFormat.UPC_A))),
        )
    }

    @Test
    fun codeWithLeadingZerosAndSpacesIsNotAltered() {
        assertEquals(
            ScanCandidate(" 0012 3", CodeFormat.CODE_128),
            ScanProposal().offer(frame(barcode(" 0012 3", CodeFormat.CODE_128))),
        )
    }

    @Test
    fun barcodeWithoutSupportedFormatIsIgnored() {
        val proposal = ScanProposal()
        assertNull(proposal.offer(frame(barcode("1234567890", format = null))))
        assertFalse(proposal.isFinished)
    }

    @Test
    fun invalidBarcodeAloneDoesNotBlockTheScan() {
        val proposal = ScanProposal()
        repeat(N * 2) { assertNull(proposal.offer(frame(barcode(EAN_13_WRONG_CHECK)))) }
        assertFalse(proposal.isFinished)

        assertEquals(ScanCandidate(EAN_13, CodeFormat.EAN_13), proposal.offer(frame(barcode(EAN_13))))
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
        repeat(N - 1) { proposal.offer(text("12345678")) }

        proposal.reset()

        repeat(N - 1) { assertNull(proposal.offer(text("12345678"))) }
        assertEquals(ScanCandidate("12345678", null), proposal.offer(text("12345678")))
    }

    @Test
    fun resetClearsAPendingTwoFrameBarcode() {
        val proposal = ScanProposal()
        proposal.offer(frame(barcode("FIDO-39", CodeFormat.CODE_39)))

        proposal.reset()

        // Il primo fotogramma prima del reset non conta più: serve di nuovo la coppia.
        assertNull(proposal.offer(frame(barcode("FIDO-39", CodeFormat.CODE_39))))
        assertEquals(
            ScanCandidate("FIDO-39", CodeFormat.CODE_39),
            proposal.offer(frame(barcode("FIDO-39", CodeFormat.CODE_39))),
        )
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
