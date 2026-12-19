package it.fido.app.importer

/**
 * Tokenizzatore XML tollerante, scritto a mano. Non risolve entità esterne né DTD.
 *
 * Gestisce attributi, CDATA, entità standard e numeriche, commenti, processing instruction
 * e namespace (il prefisso viene ignorato). Un tag non chiuso rompe il suo elemento e
 * tutti gli elementi che contiene. Un `<` che non apre un tag è testo. Non lancia eccezioni.
 */
internal class XmlImportReader(private val s: String, start: Int) {

    private var pos = start
    private val n = s.length
    private val stack = ArrayList<Frame>()

    /** Elementi aperti oltre [MAX_DEPTH], la cui chiusura va ignorata. */
    private var skipped = 0

    /** Almeno un elemento è rotto o non chiuso. */
    var failed = false
        private set

    private class Frame(val node: ImportNode, val text: StringBuilder)

    /** Legge il documento e aggiunge i suoi elementi di primo livello a [root]. */
    fun readInto(root: ImportNode) {
        stack.add(Frame(root, StringBuilder()))
        while (pos < n) {
            when {
                s[pos] != '<' -> textRun()
                pos + 1 < n -> markup()
                else -> {
                    appendText("<")
                    pos++
                }
            }
        }
        while (stack.size > 1) closeTop(unclosed = true)
    }

    private fun textRun() {
        val end = s.indexOf('<', pos).let { if (it < 0) n else it }
        appendText(decodeEntities(s.substring(pos, end)))
        pos = end
    }

    private fun markup() {
        val d = s[pos + 1]
        when {
            s.startsWith("<!--", pos) -> pos = skipPast("-->", pos + 4)
            s.startsWith("<![CDATA[", pos) -> {
                val end = s.indexOf("]]>", pos + 9)
                appendText(s.substring(pos + 9, if (end < 0) n else end))
                pos = if (end < 0) n else end + 3
            }
            d == '?' -> pos = skipPast("?>", pos + 2)
            d == '!' -> pos = skipPast(">", pos + 2)
            d == '/' -> endTag()
            d.isLetter() || d == '_' || d == ':' -> startTag()
            else -> {
                appendText("<")
                pos++
            }
        }
    }

    private fun skipPast(token: String, from: Int): Int {
        val i = s.indexOf(token, from)
        return if (i < 0) n else i + token.length
    }

    private fun startTag() {
        var p = pos + 1
        val nameStart = p
        while (p < n && isNameChar(s[p])) p++
        val node = if (stack.size > MAX_DEPTH) {
            null
        } else {
            ImportNode(localKey(s.substring(nameStart, p))).apply { isElement = true }
        }
        var selfClosed = false
        var broken = false
        loop@ while (true) {
            while (p < n && s[p].isWhitespace()) p++
            if (p >= n) {
                broken = true
                break@loop
            }
            val c = s[p]
            when {
                c == '>' -> {
                    p++
                    break@loop
                }
                c == '/' && p + 1 < n && s[p + 1] == '>' -> {
                    p += 2
                    selfClosed = true
                    break@loop
                }
                c == '<' -> {
                    broken = true
                    break@loop
                }
                c == '/' || c == '=' -> p++
                else -> {
                    val attrStart = p
                    while (p < n && !isAttrEnd(p)) p++
                    val attrName = s.substring(attrStart, p)
                    while (p < n && s[p].isWhitespace()) p++
                    var value = ""
                    if (p < n && s[p] == '=') {
                        p++
                        while (p < n && s[p].isWhitespace()) p++
                        val read = readAttrValue(p)
                        value = read.first
                        p = read.second
                        if (read.third) broken = true
                    }
                    if (node != null && !attrName.startsWith("xmlns")) {
                        node.children.add(ImportNode(localKey(attrName), decodeEntities(value)))
                    }
                }
            }
        }
        pos = p

        if (node == null) {
            if (!selfClosed) skipped++
            return
        }
        val parent = stack[stack.size - 1].node
        parent.children.add(node)
        if (broken) {
            node.broken = true
            failed = true
        }
        if (selfClosed) {
            finish(node, StringBuilder())
            if (node.broken) parent.broken = true
        } else {
            stack.add(Frame(node, StringBuilder()))
        }
    }

    /**
     * Legge un valore di attributo che inizia a [start]. Restituisce valore, posizione
     * successiva e un flag di rottura. Con virgolette non chiuse il valore arriva al
     * primo `>` o `<`, senza superarli.
     */
    private fun readAttrValue(start: Int): Triple<String, Int, Boolean> {
        if (start >= n) return Triple("", n, true)
        val quote = s[start]
        if (quote != '"' && quote != '\'') {
            var e = start
            while (e < n && !s[e].isWhitespace() && s[e] != '>' && s[e] != '<' && !(s[e] == '/' && e + 1 < n && s[e + 1] == '>')) e++
            return Triple(s.substring(start, e), e, false)
        }
        val close = s.indexOf(quote, start + 1)
        val lt = s.indexOf('<', start + 1).let { if (it < 0) n else it }
        if (close in 0 until lt) return Triple(s.substring(start + 1, close), close + 1, false)
        var e = start + 1
        while (e < lt && s[e] != '>') e++
        return Triple(s.substring(start + 1, e), e, true)
    }

    private fun endTag() {
        var p = pos + 2
        while (p < n && s[p] != '>' && s[p] != '<') p++
        val key = localKey(s.substring(pos + 2, p).trim())
        pos = if (p < n && s[p] == '>') p + 1 else p
        if (skipped > 0) {
            skipped--
            return
        }
        val index = findOpen(key)
        if (index < 0) return // chiusura senza apertura: si ignora
        // Gli elementi aperti dopo quello chiuso restano non chiusi: si rompono.
        while (stack.size - 1 > index) closeTop(unclosed = true)
        closeTop(unclosed = false)
    }

    private fun findOpen(key: String): Int {
        for (i in stack.size - 1 downTo 1) if (stack[i].node.key == key) return i
        return -1
    }

    private fun closeTop(unclosed: Boolean) {
        val frame = stack.removeAt(stack.size - 1)
        val node = frame.node
        if (unclosed) node.broken = true
        if (node.broken) failed = true
        finish(node, frame.text)
        if (node.broken) stack[stack.size - 1].node.broken = true
    }

    /**
     * Imposta il valore di un elemento chiuso. Senza figli è una foglia con il suo testo.
     * Con attributi o figli, il testo resta solo se non ci sono elementi figli.
     */
    private fun finish(node: ImportNode, text: StringBuilder) {
        val content = text.toString().trim()
        node.hasText = content.isNotEmpty()
        if (node.children.isEmpty()) {
            node.value = content
        } else if (node.children.none { it.isElement } && content.isNotEmpty()) {
            node.text = content
        }
    }

    private fun appendText(text: String) {
        stack[stack.size - 1].text.append(text)
    }

    private fun isNameChar(c: Char): Boolean =
        c.isLetterOrDigit() || c == '_' || c == '-' || c == '.' || c == ':'

    private fun isAttrEnd(p: Int): Boolean {
        val c = s[p]
        return c.isWhitespace() || c == '=' || c == '>' || c == '<' ||
            (c == '/' && p + 1 < n && s[p + 1] == '>')
    }

    private fun localKey(raw: String): String = normalizeKey(raw.substringAfterLast(':'))
}

/** Decodifica le entità standard e numeriche. Le entità sconosciute restano come testo. */
internal fun decodeEntities(raw: String): String {
    if (raw.indexOf('&') < 0) return raw
    val sb = StringBuilder(raw.length)
    var i = 0
    while (i < raw.length) {
        if (raw[i] == '&') {
            val semi = findSemicolon(raw, i)
            if (semi > 0) {
                val decoded = decodeEntity(raw.substring(i + 1, semi))
                if (decoded != null) {
                    sb.append(decoded)
                    i = semi + 1
                    continue
                }
            }
        }
        sb.append(raw[i])
        i++
    }
    return sb.toString()
}

private fun findSemicolon(raw: String, amp: Int): Int {
    val limit = minOf(raw.length, amp + 12)
    for (j in amp + 1 until limit) if (raw[j] == ';') return j
    return -1
}

private fun decodeEntity(name: String): String? = when (name) {
    "lt" -> "<"
    "gt" -> ">"
    "amp" -> "&"
    "quot" -> "\""
    "apos" -> "'"
    else -> when {
        name.length > 2 && name[0] == '#' && (name[1] == 'x' || name[1] == 'X') ->
            name.substring(2).toIntOrNull(16)?.let(::codePointString)
        name.length > 1 && name[0] == '#' -> name.substring(1).toIntOrNull(10)?.let(::codePointString)
        else -> null
    }
}

private fun codePointString(codePoint: Int): String? =
    if (codePoint in 1..0x10FFFF) String(Character.toChars(codePoint)) else null
