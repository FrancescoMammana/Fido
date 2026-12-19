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
                finish(extractor, cleanEmpty = !reader.failed && isEmptyJsonDocument(root))
            }
            '<' -> {
                val root = ImportNode("")
                val reader = XmlImportReader(text, start)
                reader.readInto(root)
                val extractor = CardExtractor()
                extractor.extract(root)
                finish(extractor, cleanEmpty = !reader.failed && isEmptyXmlDocument(root))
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

    /**
     * Il documento è un contenitore davvero vuoto: solo array e oggetti che sono contenitori di
     * carte, senza valori. Almeno uno è vuoto, come `[]`, `{"cards":[]}`. `[1,2,"x"]` no.
     */
    private fun isEmptyJsonDocument(root: ImportNode): Boolean {
        var foundEmpty = false
        fun walk(node: ImportNode, top: Boolean): Boolean {
            val isContainer = (top && node.isArray) || isContainerKey(node.key)
            if (isContainer && node.children.none { !it.isScalar() }) foundEmpty = true
            for (child in node.children) {
                if (child.isScalar()) {
                    if (child.key.isEmpty()) return false // valore dentro un array
                } else if (!isContainerKey(child.key) || !walk(child, false)) {
                    return false
                }
            }
            return true
        }
        if (root.children.isEmpty()) return false
        val contentOnlyContainers = root.children.all { !it.isScalar() && walk(it, true) }
        return contentOnlyContainers && foundEmpty
    }

    /** Come [isEmptyJsonDocument], per XML: elementi contenitore di carte, senza altro. */
    private fun isEmptyXmlDocument(root: ImportNode): Boolean {
        fun empty(element: ImportNode): Boolean =
            isContainerKey(element.key) && !element.hasText &&
                element.children.all { if (it.isElement) empty(it) else it.isScalar() }
        return root.children.isNotEmpty() && root.children.all { it.isElement && empty(it) }
    }
}
