package it.fido.app.importer

/**
 * Importazione di carte da un file JSON o XML. Riconosce il formato dal primo carattere
 * significativo (BOM e spazi ignorati). Le voci rotte vengono segnalate e il resto viene
 * importato. Non lancia mai eccezioni, qualunque sia il testo.
 */
object CardImportParser {

    fun parse(text: String): ParseResult = try {
        parseUnchecked(text)
    } catch (e: Throwable) {
        // Ultimo presidio: il parser non dovrebbe mai arrivarci.
        unrecognized()
    }

    private fun parseUnchecked(text: String): ParseResult {
        val start = firstSignificant(text)
        if (start < 0) return unrecognized()
        return when (text[start]) {
            '{', '[' -> {
                val root = ImportNode("")
                val reader = JsonImportReader(text, start)
                reader.readInto(root)
                val extractor = CardExtractor()
                extractor.extract(root)
                // Un array vuoto valido non è un file sbagliato.
                finish(extractor, cleanEmpty = !reader.failed && reader.sawArray)
            }
            '<' -> {
                val root = ImportNode("")
                val reader = XmlImportReader(text, start)
                reader.readInto(root)
                val extractor = CardExtractor()
                extractor.extract(root)
                finish(extractor, cleanEmpty = !reader.failed && hasContainerElement(root))
            }
            else -> unrecognized()
        }
    }

    private fun finish(extractor: CardExtractor, cleanEmpty: Boolean): ParseResult {
        if (extractor.entries.isEmpty() && extractor.problems.isEmpty() && !cleanEmpty) {
            return unrecognized()
        }
        return ParseResult(extractor.entries.toList(), extractor.problems.toList())
    }

    private fun unrecognized(): ParseResult =
        ParseResult(emptyList(), listOf(ImportProblem(0, ImportReason.UNRECOGNIZED_FILE, null)))

    private fun firstSignificant(text: String): Int {
        var i = 0
        while (i < text.length && (text[i].isWhitespace() || text[i] == '\uFEFF')) i++
        return if (i < text.length) i else -1
    }

    private fun hasContainerElement(node: ImportNode): Boolean =
        node.children.any { (it.isElement && it.key in ImportKeys.CONTAINER) || hasContainerElement(it) }
}
