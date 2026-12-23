package it.fido.app.importer

import it.fido.app.data.AddResult
import it.fido.app.data.CardRepository
import it.fido.app.data.NewCard

/**
 * Importa le carte di un testo JSON o XML. Le voci malformate diventano problemi e il resto
 * viene salvato. Le carte già presenti, nel file o nell'app, sono contate come duplicati.
 * Un solo salvataggio in blocco, quindi una sola notifica di modifica.
 */
class CardImporter(private val repository: CardRepository) {

    suspend fun importText(text: String): ImportSummary {
        val parsed = CardImportParser.parse(text)
        val results = repository.addAll(
            parsed.entries.map { NewCard(name = it.name, code = it.code, format = it.format, color = it.color, logo = it.logo) },
        )

        var added = 0
        var duplicates = 0
        val problems = ArrayList(parsed.problems)
        results.forEachIndexed { index, result ->
            val entry = parsed.entries[index]
            when (result) {
                is AddResult.Added -> added++
                is AddResult.Duplicate -> duplicates++
                AddResult.InvalidName ->
                    problems += ImportProblem(entry.position, ImportReason.MISSING_NAME, null)
                is AddResult.InvalidCode ->
                    problems += ImportProblem(entry.position, ImportReason.INVALID_CODE, entry.name)
            }
        }
        return ImportSummary(added, duplicates, problems.sortedBy { it.position })
    }
}
