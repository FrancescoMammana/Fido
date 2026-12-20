package it.fido.app.scan

import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage

/**
 * Analizza i fotogrammi della fotocamera. Gira sull'esecutore di [ScanViewModel], un thread alla volta.
 *
 * Ogni [ImageProxy] viene chiusa una sola volta, nel `finally`, dopo che [MlKitFrameReader.read] ha
 * finito con entrambi i riconoscitori, anche se uno fallisce. Dopo la prima proposta i fotogrammi
 * vengono scartati senza essere letti. Nessun log con i codici letti.
 */
internal class ScanAnalyzer(
    private val reader: MlKitFrameReader,
    private val proposal: ScanProposal,
    private val onCandidate: (ScanCandidate) -> Unit,
) : ImageAnalysis.Analyzer {

    override fun analyze(image: ImageProxy) {
        try {
            if (proposal.isFinished) return
            val media = image.image ?: return
            val rotation = image.imageInfo.rotationDegrees
            val input = InputImage.fromMediaImage(media, rotation)
            // Ruotato di 90 o 270 gradi, larghezza e altezza si scambiano.
            val sideways = rotation % 180 != 0
            val uprightWidth = if (sideways) image.height else image.width
            val uprightHeight = if (sideways) image.width else image.height
            val frame = reader.read(input, uprightWidth, uprightHeight)
            proposal.offer(frame)?.let(onCandidate)
        } catch (e: Exception) {
            // Un fotogramma che non si legge si salta: la scansione continua con il successivo.
        } finally {
            image.close()
        }
    }
}
