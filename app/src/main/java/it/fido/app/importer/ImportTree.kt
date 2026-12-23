package it.fido.app.importer

import it.fido.app.domain.CodeFormat

/** Profondità massima di annidamento letta. Oltre, il contenuto è trattato come rotto. */
internal const val MAX_DEPTH = 64

/**
 * Errore interno dei lettori. Non porta lo stack trace: viene lanciato spesso sui file rotti.
 */
internal class ImportSyntaxError : RuntimeException(null, null, false, false)

internal val SYNTAX_ERROR = ImportSyntaxError()

/**
 * Nodo dell'albero comune a JSON e XML. Una foglia ha [value]: per JSON è il valore scalare,
 * per XML è un attributo o un elemento senza figli né attributi. Un contenitore ha [children].
 */
internal class ImportNode(
    /** Chiave normalizzata (minuscole, senza `_` e `-`). Vuota per le voci di array e per la radice. */
    val key: String,
    /** Valore scalare. Per JSON `null` è la stringa vuota. */
    var value: String? = null,
) {
    val children = ArrayList<ImportNode>()

    /** Testo di un elemento XML che ha anche attributi. */
    var text: String? = null

    /** Elemento XML, per distinguerlo da un attributo. */
    var isElement = false

    /** Array JSON, per distinguere `[]` da un oggetto vuoto. */
    var isArray = false

    /** Elemento XML con testo non vuoto, anche se ha figli: il testo non si perde in silenzio. */
    var hasText = false

    /** Contenuto non chiuso o non letto fino in fondo. */
    var broken = false

    /** Voce di array (o radice) che il lettore non è riuscito a leggere: va sempre segnalata. */
    var slotError = false

    /** Cache di [CardExtractor]: 0 non calcolato, 1 contiene voci, 2 non ne contiene. */
    var entryCache = 0

    /** Valore scalare senza spazi di contorno, oppure `null` se vuoto o se non è una foglia. */
    fun scalar(): String? = (value ?: text)?.trim()?.takeIf { it.isNotEmpty() }

    fun isScalar(): Boolean = value != null || text != null
}

/** Chiavi riconosciute, in ordine di priorità. Confronto senza maiuscole, `_` e `-`. */
internal object ImportKeys {
    /** Nome: il primo presente e non vuoto vince. */
    val NAME = listOf(
        "name", "title", "label", "store", "storename", "merchant", "merchantname",
        "brand", "retailer", "cardname", "nome", "negozio",
    )

    /** Codice: prima i nomi specifici, poi quelli generici. */
    val CODE = listOf(
        "barcodevalue", "barcodenumber", "barcode", "cardnumber", "loyaltynumber",
        "membershipnumber", "code", "number", "value", "codice", "numero",
    )

    /** Formato: `type` può contenere valori che non sono formati, quindi si cercano tutti. */
    val FORMAT = listOf(
        "barcodeformat", "barcodetype", "codetype", "symbology", "format", "formato", "type", "tipo",
    )

    /** Chiavi di campo. Un oggetto con una di queste chiavi non è mai una carta a sé. */
    val FIELD: Set<String> = (NAME + CODE + FORMAT).toSet()

    /** Colore della tessera, `#AARRGGBB` o `#RRGGBB`. Non è un campo: non cambia il riconoscimento. */
    val COLOR = listOf("colore", "color")

    /** Logo scelto. Un oggetto con questa chiave non è mai una carta, né un contenitore. */
    val LOGO = listOf("logo")

    /** Chiavi di contenitori di carte: metadati di un nodo con queste chiavi non sono una carta. */
    val CONTAINER: Set<String> = setOf(
        "cards", "carte", "data", "items", "entries", "records", "rows", "list", "elements", "results", "export",
    )
}

/**
 * Chiave di contenitore di carte: quelle in [ImportKeys.CONTAINER] o che finiscono per
 * `cards` o `carte` (es. `loyaltycards`).
 */
internal fun isContainerKey(key: String): Boolean =
    key in ImportKeys.CONTAINER || key.endsWith("cards") || key.endsWith("carte")

/** Chiave normalizzata: minuscole, senza spazi, `_` e `-`. */
internal fun normalizeKey(raw: String): String =
    raw.trim().lowercase().filter { it != '_' && it != '-' && !it.isWhitespace() }

private val FORMAT_BY_KEY: Map<String, CodeFormat> = HashMap<String, CodeFormat>().apply {
    for (format in CodeFormat.values()) put(format.name.replace("_", "").lowercase(), format)
    put("qrcode", CodeFormat.QR)
    put("interleaved2of5", CodeFormat.ITF)
}

/**
 * Riconosce il formato da un testo come `ean13`, `EAN-13`, `code_128`, `qr`, `QR_CODE`.
 * Restituisce `null` per i valori sconosciuti (es. `loyalty`).
 */
internal fun parseFormat(raw: String): CodeFormat? {
    val key = raw.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }
    return FORMAT_BY_KEY[key]
}
