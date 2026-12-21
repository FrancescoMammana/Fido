package it.fido.app.scan

import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PhotoCandidateTest {

    private val ean13 = "4006381333931"

    @Test
    fun barcodeInThePhotoIsProposed() {
        val frame = ScanFrame(barcodes = listOf(ScanBarcode(ean13, CodeFormat.EAN_13, 0.1)))
        assertEquals(ScanCandidate(ean13, CodeFormat.EAN_13), photoCandidate(frame))
    }

    @Test
    fun formatThatNeedsTwoReadingsIsAcceptedFromOnePhoto() {
        val frame = ScanFrame(barcodes = listOf(ScanBarcode("12345678", CodeFormat.ITF, 0.1)))
        assertEquals(ScanCandidate("12345678", CodeFormat.ITF), photoCandidate(frame))
    }

    @Test
    fun printedNumberIsProposedFromOnePhoto() {
        val frame = ScanFrame(textLines = listOf("Carta fedeltà", "4006 381 333931"))
        assertEquals(ScanCandidate(ean13, null), photoCandidate(frame))
    }

    @Test
    fun photoWithoutCodeGivesNothing() {
        assertNull(photoCandidate(ScanFrame(textLines = listOf("Buongiorno"))))
        assertNull(photoCandidate(ScanFrame()))
    }
}
