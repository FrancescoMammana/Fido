package it.fido.app.importer

import it.fido.app.domain.Card
import java.time.LocalDate

/**
 * Esportazione delle carte in un file JSON leggibile (issue 52). Kotlin puro: il file ha la forma
 * `{"app":"Fido","versione":1,"carte":[…]}` e si ripristina con l'importazione normale.
 *
 * Ogni carta ha `nome`, `codice` (sempre testo, così gli zeri iniziali restano), `formato`
 * (il nome di [it.fido.app.domain.CodeFormat]), e `colore` e `logo` solo se non sono automatici.
 */
object CardExporter {

    const val APP_NAME = "Fido"
    const val FORMAT_VERSION = 1

    /** Nome suggerito al selettore di sistema, per esempio `Fido-carte-2026-12-22.json`. */
    fun fileName(date: LocalDate): String = "Fido-carte-$date.json"

    /** Testo JSON di [cards], nell'ordine ricevuto. Senza carte il file ha `"carte": []`. */
    fun toJson(cards: List<Card>): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"app\": ").append(jsonString(APP_NAME)).append(",\n")
        sb.append("  \"versione\": ").append(FORMAT_VERSION).append(",\n")
        if (cards.isEmpty()) {
            sb.append("  \"carte\": []\n")
        } else {
            sb.append("  \"carte\": [\n")
            cards.forEachIndexed { index, card ->
                sb.append("    {").append(cardFields(card).joinToString(", ")).append('}')
                if (index < cards.lastIndex) sb.append(',')
                sb.append('\n')
            }
            sb.append("  ]\n")
        }
        sb.append("}\n")
        return sb.toString()
    }

    private fun cardFields(card: Card): List<String> = buildList {
        add("\"nome\": ${jsonString(card.name)}")
        add("\"codice\": ${jsonString(card.code)}")
        add("\"formato\": ${jsonString(card.format.name)}")
        card.color?.let { add("\"colore\": ${jsonString(colorText(it))}") }
        card.logo.toStored()?.let { add("\"logo\": ${jsonString(it)}") }
    }

    /** `#AARRGGBB`, sempre con otto cifre esadecimali. */
    internal fun colorText(argb: Int): String = "#" + Integer.toHexString(argb).uppercase().padStart(8, '0')
}

/**
 * Testo JSON tra virgolette. Escape di virgolette, barre inverse e caratteri di controllo.
 * I surrogati Unicode spaiati diventano `\uXXXX`: in UTF-8 non avrebbero una forma valida e si
 * perderebbero. Le coppie valide restano come testo.
 */
internal fun jsonString(text: String): String {
    val sb = StringBuilder(text.length + 2).append('"')
    var i = 0
    while (i < text.length) {
        val c = text[i]
        when {
            c == '"' -> sb.append("\\\"")
            c == '\\' -> sb.append("\\\\")
            c == '\n' -> sb.append("\\n")
            c == '\r' -> sb.append("\\r")
            c == '\t' -> sb.append("\\t")
            c == '\b' -> sb.append("\\b")
            c == '\u000C' -> sb.append("\\f")
            c < ' ' -> appendUnicodeEscape(sb, c)
            c.isHighSurrogate() && i + 1 < text.length && text[i + 1].isLowSurrogate() -> {
                sb.append(c).append(text[i + 1])
                i++
            }
            c.isSurrogate() -> appendUnicodeEscape(sb, c)
            else -> sb.append(c)
        }
        i++
    }
    return sb.append('"').toString()
}

private fun appendUnicodeEscape(sb: StringBuilder, c: Char) {
    sb.append("\\u").append(Integer.toHexString(c.code).padStart(4, '0'))
}
