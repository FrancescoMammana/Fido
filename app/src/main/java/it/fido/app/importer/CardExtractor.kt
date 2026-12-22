package it.fido.app.importer

import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import it.fido.app.domain.LogoChoice

/**
 * Ricava carte e problemi dall'albero comune, in ordine di documento. Un nodo è una carta
 * se ha un codice (diretto o in un campo annidato di un livello). Se ha solo un nome, è una
 * carta senza codice, a meno che sia un contenitore di altre voci o di una chiave contenitore.
 */
internal class CardExtractor {

    val entries = ArrayList<ParsedCard>()
    val problems = ArrayList<ImportProblem>()
    private var lastPosition = 0

    private class Resolved(val code: String, val format: CodeFormat?)

    /** [root] ha come figli i valori di primo livello: un valore scalare è contenuto estraneo. */
    fun extract(root: ImportNode) {
        for (child in root.children) {
            if (child.isScalar()) {
                if (child.slotError) addProblem(ImportReason.MALFORMED, null)
            } else {
                visit(child)
            }
        }
    }

    private fun visit(node: ImportNode) {
        val fields = fieldsOf(node)
        val name = pick(fields, ImportKeys.NAME)
        val code = pick(fields, ImportKeys.CODE)
        when {
            // Un contenitore con elenchi di carte non è una carta, anche se ha nome e codice.
            hasContainerChild(node) -> {
                if (node.broken && node.slotError) addProblem(ImportReason.MALFORMED, name)
                visitChildren(node)
            }
            node.broken -> {
                if (node.slotError || code != null || (name != null && !isContainer(node))) {
                    addProblem(ImportReason.MALFORMED, name)
                }
                visitChildren(node)
            }
            code != null -> addCard(name, code, pickFormat(fields), pickColor(directFields(node)), pickLogo(directFields(node)))
            name != null && !isContainer(node) -> addProblem(ImportReason.MISSING_CODE, name)
            else -> visitChildren(node)
        }
    }

    /** Dentro una carta valida non si cercano altre carte: i suoi figli sono campi (merchant, barcode...). */
    private fun visitChildren(node: ImportNode) {
        for (child in node.children) if (isStructural(child)) visit(child)
    }

    private fun addCard(name: String?, rawCode: String, declared: CodeFormat?, color: Int?, logo: LogoChoice) {
        val position = nextPosition()
        if (name == null) {
            problems.add(ImportProblem(position, ImportReason.MISSING_NAME, null))
            return
        }
        val resolved = resolveCode(rawCode, declared)
        if (resolved == null) {
            problems.add(ImportProblem(position, ImportReason.INVALID_CODE, name))
        } else {
            entries.add(ParsedCard(position, name, resolved.code, resolved.format, color, logo))
        }
    }

    private fun addProblem(reason: ImportReason, name: String?) {
        problems.add(ImportProblem(nextPosition(), reason, name))
    }

    private fun nextPosition(): Int = ++lastPosition

    /**
     * Con un formato dichiarato valido, usa quello. Altrimenti prova il formato automatico.
     * Se nessuno dei due è valido, restituisce `null`. Il formato automatico è `null`.
     */
    private fun resolveCode(raw: String, declared: CodeFormat?): Resolved? {
        if (declared != null) {
            val code = CodeRules.normalize(raw, declared)
            if (CodeRules.validate(code, declared) == null) return Resolved(code, declared)
        }
        val code = CodeRules.normalize(raw, null)
        val auto = CodeRules.detectLinear(code)
        return if (CodeRules.validate(code, auto) == null) Resolved(code, null) else null
    }

    /**
     * Un nodo con nome e senza codice è un contenitore se ha figli strutturali con voci
     * (o con una chiave contenitore). Altrimenti è una carta senza codice.
     */
    private fun isContainer(node: ImportNode): Boolean =
        isContainerKey(node.key) ||
            node.children.any { isStructural(it) && (isContainerKey(it.key) || hasEntry(it)) }

    /** Ha un figlio contenitore di carte che contiene voci (es. `cards`, `loyaltyCards`). */
    private fun hasContainerChild(node: ImportNode): Boolean =
        node.children.any { isStructural(it) && isContainerKey(it.key) && hasEntry(it) }

    /** Il nodo è una voce o contiene voci. Calcolato una volta per nodo: il tempo resta lineare. */
    private fun hasEntry(node: ImportNode): Boolean {
        if (node.entryCache != 0) return node.entryCache == 1
        val fields = fieldsOf(node)
        val found = pick(fields, ImportKeys.NAME) != null ||
            pick(fields, ImportKeys.CODE) != null ||
            node.children.any { isStructural(it) && hasEntry(it) }
        node.entryCache = if (found) 1 else 2
        return found
    }

    /** Un nodo strutturale è un contenitore non scalare che non è un campo (merchant, barcode...). */
    private fun isStructural(node: ImportNode): Boolean =
        !node.isScalar() && node.key !in ImportKeys.FIELD && node.key !in ImportKeys.LOGO
}

/**
 * Coppie (chiave, valore) visibili da un nodo: i figli scalari, e i figli scalari di
 * un figlio che è esso stesso un campo (es. `"barcode":{"value":"1","format":"QR"}`).
 * I figli diretti vengono prima, così la priorità per chiave resta quella dichiarata.
 */
private fun fieldsOf(node: ImportNode): List<Pair<String, String>> {
    val out = ArrayList<Pair<String, String>>()
    for (child in node.children) child.scalar()?.let { out.add(child.key to it) }
    for (child in node.children) {
        if (child.key in ImportKeys.FIELD) {
            for (grand in child.children) grand.scalar()?.let { out.add(grand.key to it) }
        }
    }
    return out
}

/**
 * Colore della tessera. Solo `#AARRGGBB` o `#RRGGBB` (opaco); altro testo vale `null`, cioè automatico.
 */
internal fun parseTileColor(raw: String): Int? {
    val hex = when {
        raw.length == 7 && raw[0] == '#' -> "FF" + raw.substring(1)
        raw.length == 9 && raw[0] == '#' -> raw.substring(1)
        else -> return null
    }
    if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
    return hex.toLong(16).toInt()
}

/**
 * Solo i figli scalari diretti della carta (attributi ed elementi XML compresi). Colore o logo di un
 * campo annidato, come `barcode` o `merchant`, appartengono a quel campo e non alla carta.
 */
private fun directFields(node: ImportNode): List<Pair<String, String>> =
    node.children.mapNotNull { child -> child.scalar()?.let { child.key to it } }

private fun pickColor(fields: List<Pair<String, String>>): Int? =
    pick(fields, ImportKeys.COLOR)?.let(::parseTileColor)

/** Logo scelto: solo `-` o una chiave del catalogo; altro valore vale automatico. */
private fun pickLogo(fields: List<Pair<String, String>>): LogoChoice =
    pick(fields, ImportKeys.LOGO)?.let { LogoChoice.fromStored(it) } ?: LogoChoice.Automatic

/** Primo valore nell'ordine delle chiavi. Per una stessa chiave vince il primo della lista. */
private fun pick(fields: List<Pair<String, String>>, keys: List<String>): String? {
    for (key in keys) {
        for (field in fields) if (field.first == key) return field.second
    }
    return null
}

private fun pickFormat(fields: List<Pair<String, String>>): CodeFormat? {
    for (key in ImportKeys.FORMAT) {
        for (field in fields) {
            if (field.first == key) parseFormat(field.second)?.let { return it }
        }
    }
    return null
}
