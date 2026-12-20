package it.fido.app.ui.cards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.fido.app.R
import it.fido.app.importer.ImportFailure
import it.fido.app.importer.ImportOutcome
import it.fido.app.importer.ImportProblem
import it.fido.app.importer.ImportReason
import it.fido.app.importer.ImportSummary

internal const val TAG_IMPORT_RESULT = "import_result"
internal const val TAG_IMPORT_RESULT_CLOSE = "import_result_close"
internal const val TAG_IMPORT_PROBLEMS = "import_problems"

/**
 * Esito dell'importazione in una finestra. Prima le carte importate, poi quelle già presenti,
 * poi l'elenco scorrevole dei problemi. La finestra si adatta al contenuto e occupa al massimo
 * l'85% dell'altezza; «Chiudi» resta sempre visibile, anche con centinaia di problemi.
 */
@Composable
internal fun ImportResultDialog(outcome: ImportOutcome, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = maxHeight * 0.85f)
                    .testTag(TAG_IMPORT_RESULT),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        text = stringResource(R.string.import_result_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(16.dp))
                    when (outcome) {
                        is ImportOutcome.Failed -> Text(
                            text = stringResource(failureMessage(outcome.failure)),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        is ImportOutcome.Finished -> ImportSummaryContent(
                            summary = outcome.summary,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss, modifier = Modifier.testTag(TAG_IMPORT_RESULT_CLOSE)) {
                            Text(stringResource(R.string.import_close))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ImportSummaryContent(summary: ImportSummary, modifier: Modifier) {
    if (summary.problems.any { it.reason == ImportReason.UNRECOGNIZED_FILE }) {
        Text(
            text = stringResource(R.string.import_unrecognized),
            style = MaterialTheme.typography.bodyLarge,
            modifier = modifier,
        )
        return
    }

    Column(modifier) {
        // Il numero delle carte importate è la prima cosa che si legge.
        if (summary.added > 0) {
            Text(
                text = pluralStringResource(R.plurals.import_added, summary.added, summary.added),
                style = MaterialTheme.typography.headlineSmall,
            )
        } else {
            Text(
                text = stringResource(R.string.import_none_added),
                style = MaterialTheme.typography.titleMedium,
            )
        }
        if (summary.duplicates > 0) {
            Text(
                text = pluralStringResource(R.plurals.import_duplicates, summary.duplicates, summary.duplicates),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 4.dp),
            )
        }

        if (summary.problems.isNotEmpty()) {
            Spacer(Modifier.height(16.dp))
            Text(
                text = pluralStringResource(R.plurals.import_problems, summary.problems.size, summary.problems.size),
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(Modifier.height(8.dp))
            // L'elenco è statico: nessuna chiave, si usa la posizione. Non occupa più spazio del necessario.
            LazyColumn(
                modifier = Modifier.weight(1f, fill = false).fillMaxWidth().testTag(TAG_IMPORT_PROBLEMS),
            ) {
                items(summary.problems) { problem ->
                    Text(
                        text = problemText(problem),
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/** «Voce 3 (Esselunga): manca il codice», oppure «Voce 3: manca il nome» se il nome non c'è. */
@Composable
private fun problemText(problem: ImportProblem): String {
    val reason = stringResource(
        when (problem.reason) {
            ImportReason.MISSING_NAME -> R.string.import_reason_missing_name
            ImportReason.MISSING_CODE -> R.string.import_reason_missing_code
            ImportReason.INVALID_CODE -> R.string.import_reason_invalid_code
            ImportReason.MALFORMED, ImportReason.UNRECOGNIZED_FILE -> R.string.import_reason_malformed
        },
    )
    val name = problem.name
    return if (name == null) {
        stringResource(R.string.import_problem_unnamed, problem.position, reason)
    } else {
        stringResource(R.string.import_problem_named, problem.position, name, reason)
    }
}

private fun failureMessage(failure: ImportFailure): Int = when (failure) {
    ImportFailure.TOO_LARGE -> R.string.import_failed_too_large
    ImportFailure.DENIED -> R.string.import_failed_denied
    ImportFailure.READ_ERROR -> R.string.import_failed_read
    ImportFailure.NO_STREAM -> R.string.import_failed_no_stream
    ImportFailure.SAVE_ERROR -> R.string.import_failed_save
    ImportFailure.UNEXPECTED -> R.string.import_failed_unexpected
}
