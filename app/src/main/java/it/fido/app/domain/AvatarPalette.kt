package it.fido.app.domain

/**
 * Colore stabile del cerchio di una carta, ricavato dal nome, e iniziale mostrata sopra.
 * Kotlin puro: lo usano l'elenco e, più avanti, il widget (che vuole il valore ARGB).
 *
 * Tutti i colori reggono il testo bianco con contrasto di almeno 4,5:1, in chiaro e in scuro.
 */
object AvatarPalette {

    val COLORS_ARGB: List<Int> = listOf(
        0xFF1E5AA8.toInt(), // blu
        0xFF2E7D32.toInt(), // verde
        0xFF8E3B6E.toInt(), // magenta
        0xFFB65A00.toInt(), // arancio scuro
        0xFF5D4037.toInt(), // marrone
        0xFF00695C.toInt(), // verde acqua
        0xFF5B3DF5.toInt(), // viola
        0xFF37474F.toInt(), // grigio blu
        0xFFC62828.toInt(), // rosso
    )

    /** Stesso nome (senza maiuscole e spazi di contorno), stesso colore: sempre. */
    fun colorFor(name: String): Int {
        val key = name.trim().lowercase()
        return COLORS_ARGB[Math.floorMod(key.hashCode(), COLORS_ARGB.size)]
    }

    /** Prima lettera del nome in maiuscolo, o `?` se il nome è vuoto. */
    fun initialOf(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "?"
        val codePoint = trimmed.codePointAt(0)
        return String(Character.toChars(codePoint)).uppercase()
    }
}
