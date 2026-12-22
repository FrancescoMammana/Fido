package it.fido.app.ui.code

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.fido.app.R
import it.fido.app.barcode.CodeBitmap
import it.fido.app.barcode.CodeEncoder
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import it.fido.app.ui.add.AddCardMessages
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Esito della preparazione del codice, calcolato fuori dal main thread. */
internal sealed interface CodeRender {
    data class Ready(val image: ImageBitmap) : CodeRender

    /** Il codice non entra nel riquadro neppure ruotato, oppure non è codificabile. */
    data object Unavailable : CodeRender
}

/**
 * Genera il bitmap del codice entro il riquadro in pixel, con i massimi per modulo di [limit],
 * così viene mostrato 1:1. Non lancia eccezioni per il caso «non entra»: restituisce
 * [CodeRender.Unavailable].
 */
internal fun renderCode(card: Card, maxWidthPx: Int, maxHeightPx: Int, limit: CodeBitmap.ModuleLimit): CodeRender {
    val matrix = try {
        CodeEncoder.encode(card.code, card.format)
    } catch (e: IllegalArgumentException) {
        return CodeRender.Unavailable
    }
    val bitmap = CodeBitmap.render(matrix, card.format, card.code, maxWidthPx, maxHeightPx, limit)
        ?: return CodeRender.Unavailable
    return CodeRender.Ready(bitmap.asImageBitmap())
}

/** Tag di test: immagine del codice, pulsanti Formato, Colore ed Elimina, finestra del formato. */
internal const val TAG_CODE = "codice"
internal const val TAG_DELETE = "elimina_carta"
internal const val TAG_COLOR = "colore_carta"
internal const val TAG_FORMAT = "formato_carta"
internal const val TAG_FORMAT_DIALOG = "finestra_formato"

/** Tag della voce di formato nella finestra, uno per formato. */
internal fun formatOptionTag(format: CodeFormat): String = "formato_${format.name.lowercase()}"

/**
 * Chiave di una richiesta di rendering: cambiando una delle sue parti il bitmap viene rigenerato.
 * Dipende da carta, codice, formato, dimensioni del riquadro e massimi per modulo.
 */
private data class RenderRequest(
    val cardId: Long,
    val code: String,
    val format: CodeFormat,
    val widthPx: Int,
    val heightPx: Int,
    val limit: CodeBitmap.ModuleLimit,
)

/**
 * Schermata a schermo pieno: sfondo bianco, nome, codice e numero leggibile, pulsanti Formato,
 * Colore ed Elimina. [onFormat] riceve il formato scelto nella finestra del formato.
 */
@Composable
internal fun CodeScreen(
    card: Card,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    onColor: () -> Unit = {},
    onFormat: (CodeFormat) -> Unit = {},
) {
    val numberDescription = stringResource(R.string.code_number_description, card.name, card.code)
    val deleteDescription = stringResource(R.string.code_delete_description, card.name)
    val colorDescription = stringResource(R.string.code_color_description, card.name)
    val formatDescription = stringResource(R.string.code_format_description, card.name)
    var formatDialogOpen by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Un tocco sullo sfondo chiude. Il pointerInput non aggiunge semantica di clic
            // e non unisce i nodi: codice e numero consumano i propri tocchi.
            .pointerInput(onClose) { detectTapGestures(onTap = { onClose() }) }
            .background(Color.White)
            .windowInsetsPadding(WindowInsets.systemBars)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = card.name,
            modifier = Modifier.fillMaxWidth(),
            color = Color.Black,
            style = MaterialTheme.typography.headlineSmall,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        CodeArea(card = card, modifier = Modifier.weight(1f).fillMaxWidth())
        Text(
            text = card.code,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .semantics { contentDescription = numberDescription }
                // Un tocco sul numero non chiude la schermata.
                .pointerInput(Unit) { detectTapGestures(onTap = {}) },
            color = Color.Black,
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
        )
        Spacer(Modifier.height(8.dp))
        // Tre pulsanti a pari larghezza: con il testo ingrandito vanno a capo invece di uscire.
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            TextButton(
                onClick = { formatDialogOpen = true },
                modifier = Modifier
                    .weight(1f)
                    .testTag(TAG_FORMAT)
                    .semantics { contentDescription = formatDescription },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.Black),
            ) {
                Text(stringResource(R.string.code_format), textAlign = TextAlign.Center)
            }
            TextButton(
                onClick = onColor,
                modifier = Modifier
                    .weight(1f)
                    .testTag(TAG_COLOR)
                    .semantics { contentDescription = colorDescription },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.Black),
            ) {
                Text(stringResource(R.string.code_color), textAlign = TextAlign.Center)
            }
            TextButton(
                onClick = onDelete,
                modifier = Modifier
                    .weight(1f)
                    .testTag(TAG_DELETE)
                    .semantics { contentDescription = deleteDescription },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.Black),
            ) {
                Text(stringResource(R.string.code_delete), textAlign = TextAlign.Center)
            }
        }
    }

    if (formatDialogOpen) {
        FormatDialog(
            card = card,
            onPick = { format ->
                formatDialogOpen = false
                if (format != card.format) onFormat(format)
            },
            onDismiss = { formatDialogOpen = false },
        )
    }
}

/**
 * Finestra del formato: solo i formati validi per il codice della carta, con quello attuale
 * selezionato. Scegliendone uno il codice viene ridisegnato dalla schermata.
 */
@Composable
private fun FormatDialog(card: Card, onPick: (CodeFormat) -> Unit, onDismiss: () -> Unit) {
    val validFormats = remember(card.code) {
        CodeFormat.entries.filter { CodeRules.validate(card.code, it) == null }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .testTag(TAG_FORMAT_DIALOG)
            // La finestra è un livello a parte, ma un tocco sul suo contenuto non deve arrivare
            // allo sfondo della schermata del codice, che chiude al tocco.
            .pointerInput(Unit) { detectTapGestures(onTap = {}) },
        title = { Text(stringResource(R.string.code_format_title)) },
        text = {
            // Scorrevole: con sei formati, testo ingrandito o schermo orizzontale le voci in fondo restano raggiungibili.
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text(stringResource(R.string.code_format_explanation))
                Spacer(Modifier.height(8.dp))
                validFormats.forEach { format ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = format == card.format,
                                role = Role.RadioButton,
                                onClick = { onPick(format) },
                            )
                            .testTag(formatOptionTag(format)),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = format == card.format, onClick = null)
                        Spacer(Modifier.size(12.dp))
                        Text(AddCardMessages.formatLabel(format))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.code_format_close)) }
        },
    )
}

/**
 * Massimi del modulo per il display corrente, da xdpi e ydpi (con densityDpi di riserva). Il valore
 * si ricalcola quando cambia la configurazione, letta da [LocalConfiguration].
 */
@Composable
internal fun rememberModuleLimit(): CodeBitmap.ModuleLimit {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    return remember(configuration) { displayModuleLimit(context) }
}

/** Massimi del modulo letti dai `DisplayMetrics` del contesto. */
private fun displayModuleLimit(context: Context): CodeBitmap.ModuleLimit {
    val metrics = context.resources.displayMetrics
    return CodeBitmap.moduleLimit(metrics.xdpi, metrics.ydpi, metrics.densityDpi)
}

/**
 * Riquadro del codice. Il bitmap è generato alla dimensione in pixel del riquadro, fuori dal
 * main thread, e rigenerato solo se cambiano carta, codice, formato, dimensioni o massimi per modulo.
 */
@Composable
private fun CodeArea(card: Card, modifier: Modifier) {
    val density = LocalDensity.current
    val limit = rememberModuleLimit()
    BoxWithConstraints(
        // Un tocco sul codice non chiude la schermata: il tocco è consumato qui.
        modifier = modifier.pointerInput(Unit) { detectTapGestures(onTap = {}) },
        contentAlignment = Alignment.Center,
    ) {
        val request = RenderRequest(
            cardId = card.id,
            code = card.code,
            format = card.format,
            widthPx = with(density) { maxWidth.roundToPx() },
            heightPx = with(density) { maxHeight.roundToPx() },
            limit = limit,
        )
        val rendered by produceState<Pair<RenderRequest, CodeRender>?>(null, request) {
            value = if (request.widthPx > 0 && request.heightPx > 0) {
                request to withContext(Dispatchers.Default) {
                    renderCode(card, request.widthPx, request.heightPx, request.limit)
                }
            } else {
                null
            }
        }
        // Il risultato vale solo per la richiesta corrente: niente immagine della carta precedente.
        val result = rendered?.takeIf { it.first == request }?.second

        when (result) {
            is CodeRender.Ready -> {
                val image = result.image
                val description = stringResource(
                    if (card.format.isQr) R.string.code_qr_description else R.string.code_barcode_description,
                    card.name,
                )
                Image(
                    bitmap = image,
                    contentDescription = description,
                    filterQuality = FilterQuality.None,
                    modifier = Modifier.testTag(TAG_CODE).size(
                        width = with(density) { image.width.toDp() },
                        height = with(density) { image.height.toDp() },
                    ),
                )
            }
            CodeRender.Unavailable -> Text(
                text = stringResource(R.string.code_too_large),
                modifier = Modifier.padding(16.dp),
                color = Color.Black,
                style = MaterialTheme.typography.bodyLarge,
                textAlign = TextAlign.Center,
            )
            null -> Unit
        }
    }
}
