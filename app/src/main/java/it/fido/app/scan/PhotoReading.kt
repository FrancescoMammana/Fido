package it.fido.app.scan

import android.content.ContentResolver
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import it.fido.app.domain.DominantColor
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Lettura di una foto della carta, tutta in memoria: nessuna copia viene salvata.
 * Le funzioni sono bloccanti: vanno chiamate fuori dal main thread.
 */
object PhotoReading {

    /** Lato più lungo della foto letta: basta per il codice a barre e tiene bassa la memoria. */
    const val MAX_SIDE_PX = 1600

    /** Lato più lungo della copia usata per il colore. */
    private const val COLOR_SIDE_PX = 200

    /**
     * La foto di [uri], ridotta perché il lato più lungo non superi [MAX_SIDE_PX], già raddrizzata
     * secondo l'orientamento salvato (da Android 9). `null` se non si apre o non è un'immagine.
     */
    fun load(resolver: ContentResolver, uri: Uri): Bitmap? = try {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(resolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                val longest = max(info.size.width, info.size.height)
                if (longest > MAX_SIDE_PX) {
                    val scale = MAX_SIDE_PX.toDouble() / longest
                    decoder.setTargetSize(
                        (info.size.width * scale).roundToInt().coerceAtLeast(1),
                        (info.size.height * scale).roundToInt().coerceAtLeast(1),
                    )
                }
                // Pixel leggibili con getPixels: niente bitmap in memoria grafica.
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        } else {
            loadLegacy(resolver, uri)
        }
    } catch (e: Exception) {
        null
    } catch (e: OutOfMemoryError) {
        null
    }

    /** Android 8: riduzione a potenze di due con BitmapFactory, senza orientamento. */
    private fun loadLegacy(resolver: ContentResolver, uri: Uri): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE_PX) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
    }

    /** Colore principale della foto (vedi [DominantColor]), o `null` se la foto è vuota. */
    fun dominantColor(bitmap: Bitmap): Int? {
        val longest = max(bitmap.width, bitmap.height)
        if (longest == 0) return null
        val scale = minOf(1.0, COLOR_SIDE_PX.toDouble() / longest)
        val width = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val height = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        val small = if (width == bitmap.width && height == bitmap.height) {
            bitmap
        } else {
            Bitmap.createScaledBitmap(bitmap, width, height, true)
        }
        val software = if (small.config == Bitmap.Config.HARDWARE) small.copy(Bitmap.Config.ARGB_8888, false) else small
        val pixels = IntArray(width * height)
        software.getPixels(pixels, 0, width, 0, 0, width, height)
        return DominantColor.of(pixels, width, height)
    }
}
