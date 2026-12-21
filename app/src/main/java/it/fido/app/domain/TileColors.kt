package it.fido.app.domain

import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Colori delle tessere. Kotlin puro: i colori sono valori ARGB, li usano l'elenco, il widget e il modulo.
 *
 * Il colore di una tessera viene, nell'ordine, da:
 * 1. il colore salvato con la carta (scelto dall'utente o preso da una foto);
 * 2. il [BrandCatalog], se il nome corrisponde a un negozio conosciuto;
 * 3. [PALETTE], scelto in modo stabile dal nome.
 *
 * Il testo sopra la tessera è scuro o bianco, quello con più contrasto ([textOn]).
 */
object TileColors {

    const val DARK_TEXT: Int = 0xFF1C1B1F.toInt()
    const val LIGHT_TEXT: Int = 0xFFFFFFFF.toInt()

    /** Colori proposti nel modulo e usati per le carte che il catalogo non conosce. */
    val PALETTE: List<Int> = listOf(
        0xFFF4EC8C.toInt(), // giallo
        0xFFE7E3D6.toInt(), // sabbia
        0xFFB7CBA6.toInt(), // salvia
        0xFFD7322C.toInt(), // rosso
        0xFF57504D.toInt(), // talpa
        0xFF2E6A55.toInt(), // verde
        0xFF1F3B2A.toInt(), // bosco
        0xFF1E5AA8.toInt(), // blu
        0xFFA9C8E8.toInt(), // azzurro
        0xFF8E3B6E.toInt(), // prugna
        0xFFF2B5A0.toInt(), // pesca
        0xFF5B3DF5.toInt(), // viola Fido
    )

    /** Colore della tessera di una carta: salvato, dal catalogo o dalla tavolozza. */
    fun backgroundOf(card: Card): Int = backgroundOf(card.name, card.color)

    fun backgroundOf(name: String, savedColor: Int?): Int =
        savedColor?.let(::opaque) ?: automaticFor(name)

    /** Colore senza scelta dell'utente: catalogo, altrimenti tavolozza. */
    fun automaticFor(name: String): Int = BrandCatalog.match(name)?.color ?: fallbackFor(name)

    /** Stesso nome (senza maiuscole e spazi di contorno), stesso colore: sempre. */
    fun fallbackFor(name: String): Int {
        val key = name.trim().lowercase()
        return PALETTE[Math.floorMod(key.hashCode(), PALETTE.size)]
    }

    /** Colore del testo sulla tessera di una carta: quello del marchio, se il colore è del catalogo. */
    fun textOf(card: Card): Int = textOf(card.name, card.color)

    fun textOf(name: String, savedColor: Int?): Int {
        if (savedColor == null) BrandCatalog.match(name)?.text?.let { return it }
        return textOn(backgroundOf(name, savedColor))
    }

    /** Testo scuro o bianco, quello con più contrasto sul [background]. */
    fun textOn(background: Int): Int {
        val color = opaque(background)
        return if (contrast(color, DARK_TEXT) >= contrast(color, LIGHT_TEXT)) DARK_TEXT else LIGHT_TEXT
    }

    /** Rapporto di contrasto WCAG tra due colori opachi, da 1 a 21. */
    fun contrast(first: Int, second: Int): Double {
        val a = luminance(first)
        val b = luminance(second)
        return (max(a, b) + 0.05) / (min(a, b) + 0.05)
    }

    /** Luminanza relativa WCAG. */
    fun luminance(color: Int): Double {
        fun channel(value: Int): Double {
            val c = value / 255.0
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color shr 16 and 0xFF) +
            0.7152 * channel(color shr 8 and 0xFF) +
            0.0722 * channel(color and 0xFF)
    }

    /** Lo stesso colore con l'alfa al massimo: una tessera non è mai trasparente. */
    fun opaque(color: Int): Int = color or (0xFF shl 24)

    /** Prima lettera del nome in maiuscolo, o `?` se il nome è vuoto. */
    fun initialOf(name: String): String {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return "?"
        val codePoint = trimmed.codePointAt(0)
        return String(Character.toChars(codePoint)).uppercase()
    }
}
