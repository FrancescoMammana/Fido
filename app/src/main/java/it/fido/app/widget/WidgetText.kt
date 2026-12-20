package it.fido.app.widget

/** Lunghezza massima del nome in una riga del widget, in caratteri. */
const val WIDGET_NAME_MAX_CHARS = 22

/**
 * Nome accorciato per una sola riga. Glance 1.2 non mette i puntini di sospensione:
 * il nome lungo viene tagliato qui, con «…» alla fine. Non supera mai [maxChars] caratteri
 * (un punto di codice conta come un carattere).
 */
fun shortenForWidget(name: String, maxChars: Int = WIDGET_NAME_MAX_CHARS): String {
    require(maxChars >= 2) { "Il limite deve essere almeno 2" }
    val trimmed = name.trim()
    if (trimmed.codePointCount(0, trimmed.length) <= maxChars) return trimmed
    val end = trimmed.offsetByCodePoints(0, maxChars - 1)
    return trimmed.substring(0, end).trimEnd() + "…"
}
