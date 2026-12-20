package it.fido.app.importer

import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/**
 * Converte i byte di un file di importazione in testo. Kotlin puro, senza Android.
 *
 * - BOM UTF-8, UTF-16 LE o UTF-16 BE: il BOM viene tolto e si usa la codifica indicata.
 * - Senza BOM: UTF-8 se i byte sono UTF-8 validi, altrimenti Windows-1252.
 */
fun decodeImportText(bytes: ByteArray): String = when {
    bytes.startsWith(0xEF, 0xBB, 0xBF) -> String(bytes, 3, bytes.size - 3, StandardCharsets.UTF_8)
    bytes.startsWith(0xFF, 0xFE) -> String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16LE)
    bytes.startsWith(0xFE, 0xFF) -> String(bytes, 2, bytes.size - 2, StandardCharsets.UTF_16BE)
    else -> decodeUtf8OrWindows1252(bytes)
}

/**
 * Legge al massimo [maxBytes] byte contando quelli letti davvero, non la dimensione dichiarata
 * dal provider. Restituisce `null` se il flusso contiene più di [maxBytes] byte.
 */
fun readAtMost(input: InputStream, maxBytes: Int): ByteArray? {
    val out = java.io.ByteArrayOutputStream()
    val buffer = ByteArray(DEFAULT_BUFFER)
    var total = 0L
    while (true) {
        val read = input.read(buffer)
        if (read < 0) break
        total += read
        if (total > maxBytes) return null
        out.write(buffer, 0, read)
    }
    return out.toByteArray()
}

private const val DEFAULT_BUFFER = 8 * 1024

private fun decodeUtf8OrWindows1252(bytes: ByteArray): String {
    val decoder = StandardCharsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return try {
        decoder.decode(ByteBuffer.wrap(bytes)).toString()
    } catch (e: CharacterCodingException) {
        String(bytes, WINDOWS_1252)
    }
}

private val WINDOWS_1252: Charset = Charset.forName("windows-1252")

private fun ByteArray.startsWith(vararg prefix: Int): Boolean {
    if (size < prefix.size) return false
    return prefix.indices.all { this[it] == prefix[it].toByte() }
}
