package it.fido.app.data

import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import it.fido.app.domain.LogoChoice
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Unico punto di scrittura delle carte. Le funzioni `suspend` si possono
 * chiamare dal main thread: Room le esegue sul proprio executor.
 *
 * @param onChanged chiamata dopo ogni modifica riuscita, mai se non è cambiato nulla.
 * @param inTransaction esegue un blocco in un'unica transazione. Il default esegue il blocco
 *   così com'è: serve ai test con il DAO finto. L'app passa `RoomDatabase.withTransaction`.
 */
class CardRepository(
    private val dao: CardDao,
    private val onChanged: suspend () -> Unit = {},
    private val inTransaction: suspend (block: suspend () -> Unit) -> Unit = { block -> block() },
) {

    /** Tutte le carte, nell'ordine scelto dall'utente. Le carte nuove vanno in fondo. */
    val cards: Flow<List<Card>> = dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun get(id: Long): Card? = dao.getById(id)?.toDomain()

    /**
     * Aggiunge una carta. Con [format] nullo il formato è rilevato con
     * [CodeRules.detectLinear]. La deduplicazione è sul codice normalizzato,
     * indipendentemente dal formato; l'indice univoco è la garanzia finale.
     * [color] è il colore della tessera in ARGB, `null` per quello automatico.
     */
    suspend fun add(name: String, code: String, format: CodeFormat?, color: Int? = null): AddResult {
        var result: AddResult = AddResult.InvalidName
        // Nella stessa transazione la posizione letta non può essere presa da un'altra carta.
        inTransaction { result = addOne(name, code, format, color) }
        if (result is AddResult.Added) notifyChanged()
        return result
    }

    /**
     * Aggiunge più carte e restituisce un esito per ogni voce, nello stesso ordine.
     * Le voci vanno a blocchi di [BATCH_SIZE] in una transazione ciascuno: con migliaia di voci
     * non si paga un commit per carta. Un blocco che fallisce viene annullato, quelli già
     * confermati restano.
     *
     * [onChanged] viene chiamata una sola volta alla fine, se almeno una carta è stata aggiunta,
     * anche quando un blocco successivo lancia un'eccezione (che poi viene rilanciata).
     */
    suspend fun addAll(entries: List<NewCard>): List<AddResult> {
        val results = ArrayList<AddResult>(entries.size)
        var anyAdded = false
        try {
            for (batch in entries.chunked(BATCH_SIZE)) {
                var batchResults: List<AddResult> = emptyList()
                inTransaction {
                    batchResults = batch.map { addOne(it.name, it.code, it.format) }
                }
                // Raggiunto solo se il blocco è stato confermato.
                results += batchResults
                if (batchResults.any { it is AddResult.Added }) anyAdded = true
            }
        } finally {
            if (anyAdded) notifyChanged()
        }
        return results
    }

    /**
     * Mette le carte nell'ordine di [orderedIds]. Gli id che non esistono più vengono ignorati; le carte
     * che mancano dall'elenco (per esempio aggiunte nel frattempo) restano dopo, nel loro ordine.
     * Restituisce `true` se l'ordine è cambiato.
     */
    suspend fun reorder(orderedIds: List<Long>): Boolean {
        var changed = false
        inTransaction {
            val current = dao.orderedIds()
            val existing = current.toSet()
            val requested = orderedIds.distinct().filter { it in existing }
            val wanted = requested + current.filterNot { it in requested.toSet() }
            if (wanted != current) {
                wanted.forEachIndexed { index, id -> dao.updatePosition(id, index) }
                changed = true
            }
        }
        if (changed) notifyChanged()
        return changed
    }

    /**
     * Sposta la carta [id] alla posizione [toIndex] (contata da 0, limitata all'elenco).
     * Restituisce `true` se l'ordine è cambiato.
     */
    suspend fun move(id: Long, toIndex: Int): Boolean {
        val current = dao.orderedIds()
        if (id !in current) return false
        val wanted = current.toMutableList().apply {
            remove(id)
            add(toIndex.coerceIn(0, size), id)
        }
        return reorder(wanted)
    }

    /**
     * Cambia il colore della tessera; `null` torna al colore automatico.
     * Restituisce `true` se la carta esiste.
     */
    suspend fun setColor(id: Long, color: Int?): Boolean {
        val updated = dao.updateColor(id, color) > 0
        if (updated) notifyChanged()
        return updated
    }

    /**
     * Cambia nome, colore e logo di una carta in un'unica transazione. Il nome è ripulito dagli spazi di
     * contorno e rifiutato se vuoto. Codice, formato e posizione non cambiano. Restituisce `true` se la
     * carta esiste e la modifica è stata scritta.
     */
    suspend fun updateAppearance(id: Long, name: String, color: Int?, logo: LogoChoice): Boolean {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return false
        var updated = false
        inTransaction { updated = dao.updateAppearance(id, cleanName, color, logo.toStored()) > 0 }
        if (updated) notifyChanged()
        return updated
    }

    /**
     * Cambia il formato di una carta salvata; il codice non cambia. Accetta solo un formato per cui
     * [CodeRules.validate] sul codice salvato dà `null`. Restituisce `true` se la carta esiste e il
     * formato è stato scritto.
     */
    suspend fun setFormat(id: Long, format: CodeFormat): Boolean {
        var updated = false
        inTransaction {
            val current = dao.getById(id) ?: return@inTransaction
            if (CodeRules.validate(current.code, format) != null) return@inTransaction
            updated = dao.updateFormat(id, format.name) > 0
        }
        if (updated) notifyChanged()
        return updated
    }

    /** Restituisce `true` se la carta è stata cancellata, `false` se non esisteva. */
    suspend fun delete(id: Long): Boolean {
        val deleted = dao.deleteById(id) > 0
        if (deleted) notifyChanged()
        return deleted
    }

    /**
     * Logica di inserimento di una singola carta, senza notifiche. La usano [add] e [addAll].
     */
    private suspend fun addOne(name: String, code: String, format: CodeFormat?, color: Int? = null): AddResult {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return AddResult.InvalidName

        val normalized = CodeRules.normalize(code, format)
        val resolved = format ?: CodeRules.detectLinear(normalized)
        CodeRules.validate(normalized, resolved)?.let { return AddResult.InvalidCode(it) }

        repeat(MAX_ADD_ATTEMPTS) {
            val entity = CardEntity(
                name = cleanName,
                code = normalized,
                format = resolved.name,
                position = dao.nextPosition(),
                color = color,
            )
            val id = dao.insert(entity)
            if (id != IGNORED_INSERT) {
                return AddResult.Added(Card(id = id, name = cleanName, code = normalized, format = resolved, color = color))
            }
            // Codice già presente: si rilegge la carta esistente. Se nel frattempo è stata
            // cancellata, si ritenta l'inserimento.
            val existing = dao.findByCode(normalized)
            if (existing != null) return AddResult.Duplicate(existing.toDomain())
        }
        error("Inserimento della carta non riuscito dopo $MAX_ADD_ATTEMPTS tentativi")
    }

    /**
     * Un errore in [onChanged] non annulla un salvataggio già riuscito.
     * La cancellazione della coroutine viene invece rilanciata.
     */
    private suspend fun notifyChanged() {
        try {
            onChanged()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Il dato è già stato scritto: l'eccezione del listener non è un fallimento del salvataggio.
        }
    }

    private companion object {
        /** Valore restituito da Room quando `OnConflictStrategy.IGNORE` scarta la riga. */
        const val IGNORED_INSERT = -1L
        const val MAX_ADD_ATTEMPTS = 3
        /** Voci per transazione. */
        const val BATCH_SIZE = 200
    }
}
