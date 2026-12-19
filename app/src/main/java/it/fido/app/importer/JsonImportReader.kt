package it.fido.app.importer

/**
 * Lettore JSON tollerante, scritto a mano (org.json non è disponibile nei test JVM).
 *
 * Accetta virgole finali e mancanti, chiavi senza virgolette e numeri copiati come testo.
 * Un errore rompe la voce in cui avviene. Se la voce è un elemento di array, il lettore
 * riprende dal `{` successivo che segue una virgola, una `}` o una `]`. Non lancia eccezioni.
 */
internal class JsonImportReader(private val s: String, start: Int) {

    private var pos = start
    private val n = s.length

    /** Almeno un errore o una struttura non chiusa. */
    var failed = false
        private set

    /** Il documento contiene almeno un array. */
    var sawArray = false
        private set

    /** Legge il valore alla posizione iniziale e lo aggiunge come figlio di [root]. */
    fun readInto(root: ImportNode) {
        try {
            parseValue(root, "", 0)
        } catch (e: ImportSyntaxError) {
            failed = true
        }
    }

    private fun parseValue(parent: ImportNode, key: String, depth: Int) {
        skipSpace()
        if (pos >= n || depth > MAX_DEPTH) throw SYNTAX_ERROR
        val c = s[pos]
        when {
            c == '{' -> {
                val node = ImportNode(key)
                parent.children.add(node)
                parseObject(node, depth)
            }
            c == '[' -> {
                val node = ImportNode(key)
                parent.children.add(node)
                parseArray(node, depth)
            }
            c == '"' -> parent.children.add(ImportNode(key, readString()))
            c == 't' || c == 'f' || c == 'n' -> parent.children.add(ImportNode(key, readLiteral()))
            c == '-' || c in '0'..'9' -> parent.children.add(ImportNode(key, readNumber()))
            else -> throw SYNTAX_ERROR
        }
    }

    private fun parseObject(node: ImportNode, depth: Int) {
        pos++ // '{'
        try {
            while (true) {
                skipSpace()
                if (pos >= n) throw SYNTAX_ERROR
                val c = s[pos]
                if (c == '}') {
                    pos++
                    return
                }
                if (c == ',') {
                    pos++
                    continue
                }
                val key = readKey()
                skipSpace()
                if (pos >= n || s[pos] != ':') throw SYNTAX_ERROR
                pos++
                parseValue(node, normalizeKey(key), depth + 1)
            }
        } catch (e: ImportSyntaxError) {
            node.broken = true
            failed = true
            throw e
        }
    }

    private fun parseArray(node: ImportNode, depth: Int) {
        sawArray = true
        pos++ // '['
        while (true) {
            skipSpace()
            if (pos >= n) {
                node.broken = true
                failed = true
                return
            }
            val c = s[pos]
            if (c == ']') {
                pos++
                return
            }
            if (c == ',') {
                pos++
                continue
            }
            val start = pos
            val before = node.children.size
            try {
                parseValue(node, "", depth + 1)
            } catch (e: ImportSyntaxError) {
                failed = true
                // La voce parziale resta, ma senza figli strutturali: così il ripristino
                // non può riportare in superficie la stessa voce due volte.
                val slot = if (node.children.size > before) {
                    node.children[before]
                } else {
                    ImportNode("").also { node.children.add(it) }
                }
                slot.children.removeAll { !it.isScalar() && it.key !in ImportKeys.FIELD }
                slot.broken = true
                slot.slotError = true
                pos = resyncAfter(start)
            }
        }
    }

    /** Prossima posizione di una nuova voce di array a partire da [start], o la fine del testo. */
    private fun resyncAfter(start: Int): Int {
        var i = start + 1
        while (i < n) {
            if (s[i] == '{') {
                var k = i - 1
                while (k >= start && s[k].isWhitespace()) k--
                if (k >= start && (s[k] == ',' || s[k] == '}' || s[k] == ']')) return i
            }
            i++
        }
        return n
    }

    private fun readKey(): String {
        if (s[pos] == '"') return readString()
        val start = pos
        while (pos < n && (s[pos].isLetterOrDigit() || s[pos] == '_' || s[pos] == '-' || s[pos] == '$')) pos++
        if (pos == start) throw SYNTAX_ERROR
        return s.substring(start, pos)
    }

    private fun readString(): String {
        pos++ // '"'
        val sb = StringBuilder()
        while (true) {
            if (pos >= n) throw SYNTAX_ERROR
            val c = s[pos]
            when {
                c == '"' -> {
                    pos++
                    return sb.toString()
                }
                // In JSON una stringa non può andare a capo: la virgoletta non chiusa si ferma qui.
                c == '\n' || c == '\r' -> throw SYNTAX_ERROR
                c == '\\' -> readEscape(sb)
                else -> {
                    sb.append(c)
                    pos++
                }
            }
        }
    }

    private fun readEscape(sb: StringBuilder) {
        if (pos + 1 >= n) throw SYNTAX_ERROR
        val e = s[pos + 1]
        pos += 2
        when (e) {
            'n' -> sb.append('\n')
            't' -> sb.append('\t')
            'r' -> sb.append('\r')
            'b' -> sb.append('\b')
            'f' -> sb.append('\u000C')
            'u' -> {
                if (pos + 4 > n) throw SYNTAX_ERROR
                val code = s.substring(pos, pos + 4).toIntOrNull(16) ?: throw SYNTAX_ERROR
                sb.append(code.toChar())
                pos += 4
            }
            else -> sb.append(e) // \" \\ \/ e sequenze sconosciute: il carattere resta
        }
    }

    private fun readLiteral(): String {
        val start = pos
        while (pos < n && s[pos] in 'a'..'z') pos++
        val word = s.substring(start, pos)
        return when (word) {
            "true", "false" -> word
            "null" -> ""
            else -> throw SYNTAX_ERROR
        }
    }

    private fun readNumber(): String {
        val start = pos
        var digits = false
        while (pos < n) {
            val c = s[pos]
            if (c in '0'..'9') {
                digits = true
            } else if (c != '-' && c != '+' && c != '.' && c != 'e' && c != 'E') {
                break
            }
            pos++
        }
        if (!digits) throw SYNTAX_ERROR
        // Il testo resta come scritto: zeri iniziali e cifre senza notazione scientifica.
        return s.substring(start, pos)
    }

    private fun skipSpace() {
        while (pos < n && (s[pos].isWhitespace() || s[pos] == '\uFEFF')) pos++
    }
}
