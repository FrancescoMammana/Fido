package it.fido.app.data

import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * Unico punto di scrittura delle carte. Le funzioni `suspend` si possono
 * chiamare dal main thread: Room le esegue sul proprio executor.
 *
 * @param onChanged chiamata dopo ogni modifica riuscita, mai se non è cambiato nulla.
 */
class CardRepository(
    private val dao: CardDao,
    private val onChanged: suspend () -> Unit = {},
) {

    /** Tutte le carte, ordinate per nome senza distinguere maiuscole, poi per id. */
    val cards: Flow<List<Card>> = dao.observeAll().map { rows -> rows.map { it.toDomain() } }

    suspend fun get(id: Long): Card? = dao.getById(id)?.toDomain()

    /**
     * Aggiunge una carta. Con [format] nullo il formato è rilevato con
     * [CodeRules.detectLinear]. La deduplicazione è sul codice normalizzato,
     * indipendentemente dal formato; l'indice univoco è la garanzia finale.
     */
    suspend fun add(name: String, code: String, format: CodeFormat?): AddResult {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) return AddResult.InvalidName

        val normalized = CodeRules.normalize(code, format)
        val resolved = format ?: CodeRules.detectLinear(normalized)
        CodeRules.validate(normalized, resolved)?.let { return AddResult.InvalidCode(it) }

        val entity = CardEntity(name = cleanName, code = normalized, format = resolved.name)
        repeat(MAX_ADD_ATTEMPTS) {
            val id = dao.insert(entity)
            if (id != IGNORED_INSERT) {
                notifyChanged()
                return AddResult.Added(Card(id = id, name = cleanName, code = normalized, format = resolved))
            }
            // Codice già presente: si rilegge la carta esistente. Se nel frattempo è stata
            // cancellata, si ritenta l'inserimento.
            val existing = dao.findByCode(normalized)
            if (existing != null) return AddResult.Duplicate(existing.toDomain())
        }
        error("Inserimento della carta non riuscito dopo $MAX_ADD_ATTEMPTS tentativi")
    }

    /** Restituisce `true` se la carta è stata cancellata, `false` se non esisteva. */
    suspend fun delete(id: Long): Boolean {
        val deleted = dao.deleteById(id) > 0
        if (deleted) notifyChanged()
        return deleted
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
    }
}
