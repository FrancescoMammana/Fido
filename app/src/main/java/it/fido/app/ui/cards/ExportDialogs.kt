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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import it.fido.app.R
import it.fido.app.importer.ExportFailure

internal const val TAG_EXPORT_WARNING = "export_warning"
internal const val TAG_EXPORT_WARNING_CANCEL = "export_warning_cancel"
internal const val TAG_EXPORT_WARNING_CONTINUE = "export_warning_continue"
internal const val TAG_EXPORT_RESULT = "export_result"
internal const val TAG_EXPORT_RESULT_CLOSE = "export_result_close"

/**
 * Avviso prima di scegliere il file: il file non è protetto da password e contiene i numeri delle
 * carte. Come la finestra dell'esito, scorre quando il testo è lungo e lascia i pulsanti in fondo.
 */
@Composable
internal fun ExportWarningDialog(onCancel: () -> Unit, onContinue: () -> Unit) {
    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = maxHeight * 0.85f)
                    .testTag(TAG_EXPORT_WARNING),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        text = stringResource(R.string.export_warning_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    ) {
                        Text(
                            text = stringResource(R.string.export_warning_message),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onCancel, modifier = Modifier.testTag(TAG_EXPORT_WARNING_CANCEL)) {
                            Text(stringResource(R.string.export_warning_cancel))
                        }
                        TextButton(onClick = onContinue, modifier = Modifier.testTag(TAG_EXPORT_WARNING_CONTINUE)) {
                            Text(stringResource(R.string.export_warning_continue))
                        }
                    }
                }
            }
        }
    }
}

/** Esito dell'esportazione: quante carte sono nel file, oppure che il file non è completo. */
@Composable
internal fun ExportResultDialog(outcome: ExportOutcome, onDismiss: () -> Unit) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth(0.92f)
                    .heightIn(max = maxHeight * 0.85f)
                    .testTag(TAG_EXPORT_RESULT),
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
            ) {
                Column(Modifier.padding(24.dp)) {
                    Text(
                        text = stringResource(R.string.export_result_title),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Spacer(Modifier.height(16.dp))
                    Column(
                        modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    ) {
                        when (outcome) {
                            is ExportOutcome.Finished -> {
                                Text(
                                    text = pluralStringResource(R.plurals.export_done, outcome.count, outcome.count),
                                    style = MaterialTheme.typography.headlineSmall,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.export_done_hint),
                                    style = MaterialTheme.typography.bodyLarge,
                                )
                            }
                            is ExportOutcome.Failed -> Text(
                                text = stringResource(exportFailureMessage(outcome.failure)),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(onClick = onDismiss, modifier = Modifier.testTag(TAG_EXPORT_RESULT_CLOSE)) {
                            Text(stringResource(R.string.import_close))
                        }
                    }
                }
            }
        }
    }
}

private fun exportFailureMessage(failure: ExportFailure): Int = when (failure) {
    ExportFailure.NO_STREAM -> R.string.export_failed_no_stream
    ExportFailure.WRITE_ERROR -> R.string.export_failed_write
    ExportFailure.UNEXPECTED -> R.string.export_failed_unexpected
    ExportFailure.NO_PICKER -> R.string.export_failed_no_picker
}
