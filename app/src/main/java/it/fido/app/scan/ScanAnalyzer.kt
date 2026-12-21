package it.fido.app.scan

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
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
    private val session: ScanSession,
    private val onOffer: (ScanOffer) -> Unit,
) : ImageAnalysis.Analyzer {

    // image.image è marcata sperimentale in CameraX, ma è il modo indicato da ML Kit per passare i fotogrammi.
    @OptIn(ExperimentalGetImage::class)
    override fun analyze(image: ImageProxy) {
        try {
            // Il token si legge prima del riconoscimento: una proposta in ritardo non passerà dopo un reset.
            val token = session.token()
            if (!session.canScan()) return
            val media = image.image ?: return
            val rotation = image.imageInfo.rotationDegrees
            val input = InputImage.fromMediaImage(media, rotation)
            // Ruotato di 90 o 270 gradi, larghezza e altezza si scambiano.
            val sideways = rotation % 180 != 0
            val uprightWidth = if (sideways) image.height else image.width
            val uprightHeight = if (sideways) image.width else image.height
            val frame = reader.read(input, uprightWidth, uprightHeight)
            session.offer(token, frame)?.let(onOffer)
        } catch (e: Exception) {
            // Un fotogramma che non si legge si salta: la scansione continua con il successivo.
        } finally {
            image.close()
        }
    }
}
