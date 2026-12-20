package it.fido.app.scan

import it.fido.app.domain.CodeFormat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val EAN_13 = "4006381333931"
private const val UPC_A = "036000291452"

class ScanSessionTest {

    private val eanFrame = ScanFrame(barcodes = listOf(ScanBarcode(EAN_13, CodeFormat.EAN_13, 0.1)))
    private val upcFrame = ScanFrame(barcodes = listOf(ScanBarcode(UPC_A, CodeFormat.UPC_A, 0.1)))

    @Test
    fun aFreshSessionCanScan() {
        assertTrue(ScanSession().canScan())
    }

    @Test
    fun aCurrentTokenProducesAnOffer() {
        val session = ScanSession()
        val token = session.token()

        val offer = session.offer(token, eanFrame)

        assertEquals(ScanOffer(token, ScanCandidate(EAN_13, CodeFormat.EAN_13)), offer)
    }

    // --- sospensione prima del modulo a mano ---

    @Test
    fun openingTheManualModuleSuspendsTheScan() {
        val session = ScanSession()

        assertTrue(session.openModule())

        assertFalse(session.canScan())
        assertTrue(session.isModuleOpen())
    }

    @Test
    fun aFrameReadBeforeTheManualModuleCannotBecomeAProposal() {
        val session = ScanSession()
        val inFlight = session.token()

        session.openModule()
        // Il fotogramma era in lettura quando l'utente ha toccato «Inserisci a mano».
        assertNull(session.offer(inFlight, eanFrame))
    }

    // --- un solo modulo aperto, anche con doppio tocco ---

    @Test
    fun aSecondManualOpenIsRefusedWhileTheModuleIsOpen() {
        val session = ScanSession()

        assertTrue(session.openModule())
        assertFalse(session.openModule())
    }

    @Test
    fun aProposalCannotOpenASecondModule() {
        val session = ScanSession()
        val offer = session.offer(session.token(), eanFrame)
        assertNotNull(offer)
        assertTrue(session.openFor(offer!!))

        assertFalse(session.openFor(offer))
        assertFalse(session.openModule())
    }

    @Test
    fun aProposalCannotOpenWhileTheManualModuleIsOpen() {
        val session = ScanSession()
        val offer = session.offer(session.token(), eanFrame)!!
        assertTrue(session.openModule())

        assertFalse(session.openFor(offer))
    }

    // --- proposta in ritardo e reset ---

    @Test
    fun aProposalFromBeforeAResetIsRejected() {
        val session = ScanSession()
        val stale = session.token()

        session.resetScan()

        assertNull(session.offer(stale, eanFrame))
    }

    @Test
    fun aStaleOfferCannotOpenTheModule() {
        val session = ScanSession()
        val offer = session.offer(session.token(), eanFrame)!!

        session.resetScan()

        assertFalse(session.openFor(offer))
        assertFalse(session.isModuleOpen())
    }

    @Test
    fun resetRestartsTheScanWithANewToken() {
        val session = ScanSession()
        val before = session.token()

        session.resetScan()

        assertTrue(session.token() != before)
        assertTrue(session.canScan())
        assertEquals(ScanCandidate(UPC_A, CodeFormat.UPC_A), session.offer(session.token(), upcFrame)?.candidate)
    }

    @Test
    fun aModuleClosedWithoutSavingRestartsTheScan() {
        val session = ScanSession()
        val offer = session.offer(session.token(), eanFrame)!!
        session.openFor(offer)

        session.moduleClosed(saved = false)

        assertFalse(session.isModuleOpen())
        assertTrue(session.canScan())
        assertEquals(ScanCandidate(UPC_A, CodeFormat.UPC_A), session.offer(session.token(), upcFrame)?.candidate)
    }

    @Test
    fun aManualModuleClosedWithoutSavingCanBeOpenedAgain() {
        val session = ScanSession()
        assertTrue(session.openModule())

        session.moduleClosed(saved = false)

        assertTrue(session.openModule())
    }

    @Test
    fun aModuleClosedWithSavingKeepsTheScanSuspended() {
        val session = ScanSession()
        assertTrue(session.openModule())

        session.moduleClosed(saved = true)

        assertFalse(session.isModuleOpen())
        assertFalse(session.canScan())
    }

    @Test
    fun aSessionWithAFinishedProposalStopsScanning() {
        val session = ScanSession()
        session.offer(session.token(), eanFrame)

        assertFalse(session.canScan())
    }

    @Test
    fun aRejectedOfferIsNotRepeatedAfterReopening() {
        val session = ScanSession()
        val offer = session.offer(session.token(), eanFrame)!!
        session.openFor(offer)
        session.moduleClosed(saved = false)

        // La proposta di prima è vecchia: un nuovo fotogramma parte da zero.
        assertNull(session.offer(offer.token, eanFrame))
    }
}
