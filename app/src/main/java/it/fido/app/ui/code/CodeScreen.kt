package it.fido.app.ui.code

import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.fido.app.R
import it.fido.app.barcode.CodeBitmap
import it.fido.app.barcode.CodeEncoder
import it.fido.app.barcode.CodeLayout
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.domain.CodeRules
import it.fido.app.ui.add.AddCardMessages
import it.fido.app.ui.color.TileFace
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

/** Bitmap della disposizione già scelta dal piano (vedi [CodeLayout.plan]): stesse dimensioni del Fit. */
internal fun renderFit(card: Card, fit: CodeBitmap.Fit): CodeRender {
    val matrix = try {
        CodeEncoder.encode(card.code, card.format)
    } catch (e: IllegalArgumentException) {
        return CodeRender.Unavailable
    }
    return CodeRender.Ready(CodeBitmap.render(matrix, card.format, card.code, fit).asImageBitmap())
}

/** Tag di test: immagine del codice, pulsanti Formato, Modifica ed Elimina, finestra del formato. */
internal const val TAG_CODE = "codice"
internal const val TAG_DELETE = "elimina_carta"
internal const val TAG_EDIT = "modifica_carta"
internal const val TAG_FORMAT = "formato_carta"
internal const val TAG_FORMAT_DIALOG = "finestra_formato"

/** Tag della voce di formato nella finestra, uno per formato. */
internal fun formatOptionTag(format: CodeFormat): String = "formato_${format.name.lowercase()}"

/**
 * Chiave di una richiesta di rendering: cambiando carta, codice, formato o disposizione scelta dal piano,
 * il bitmap viene rigenerato. Il Fit è quello del piano: il bitmap non lo ricalcola.
 */
private data class RenderRequest(
    val cardId: Long,
    val code: String,
    val format: CodeFormat,
    val fit: CodeBitmap.Fit,
)

internal const val TAG_CODE_TILE = "tessera_codice"

/** Righe massime del numero: oltre, il testo si accorcia con i puntini. */
private const val NUMBER_MAX_LINES = 3

/** Margine sopra e sotto il numero, dentro il riquadro. */
private const val NUMBER_MARGIN_DP = 8

/** Margine bianco sopra il codice, dentro il riquadro: si riduce se lo spazio non basta. */
private const val TOP_GAP_DP = 16

/** Spazio intorno al messaggio «codice troppo grande». */
private const val MESSAGE_PADDING_DP = 16

/** Spazio tra tessera e riquadro del codice. */
private const val TILE_GAP_DP = 12

/** Angoli della tessera. */
private const val TILE_RADIUS_DP = 14

/** Angoli del riquadro bianco e spessore del suo bordo, che sta fuori dal riquadro. */
private const val FRAME_RADIUS_DP = 12
private const val FRAME_BORDER_DP = 1

/** Spazi tra il nome e l'area del codice, e tra l'area del codice e i pulsanti. */
private const val NAME_GAP_DP = 10
private const val BUTTONS_GAP_DP = 8

/** Bordo del riquadro e della tessera: grigio scuro, leggibile sul bianco in tema chiaro e scuro. */
private val FRAME_BORDER_COLOR = Color(0xFF767676)

/**
 * Schermata a schermo pieno: sfondo bianco, nome, tessera della carta (se c'è spazio), riquadro con
 * codice e numero, pulsanti Formato, Modifica ed Elimina. [onFormat] riceve il formato scelto nella
 * finestra del formato.
 */
@Composable
internal fun CodeScreen(
    card: Card,
    onClose: () -> Unit,
    onDelete: () -> Unit,
    onEdit: () -> Unit = {},
    onFormat: (CodeFormat) -> Unit = {},
) {
    val deleteDescription = stringResource(R.string.code_delete_description, card.name)
    val editDescription = stringResource(R.string.code_edit_description, card.name)
    val formatDescription = stringResource(R.string.code_format_description, card.name)
    var formatDialogOpen by rememberSaveable { mutableStateOf(false) }
    Column(
        modifier = Modifier
            .fillMaxSize()
            // Un tocco sullo sfondo chiude, e anche un tocco sulla tessera: il tocco non è consumato.
            // Codice e numero consumano i propri tocchi (vedi CodeFrame).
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
        Spacer(Modifier.height(NAME_GAP_DP.dp))
        CodeArea(card = card, modifier = Modifier.weight(1f).fillMaxWidth())
        Spacer(Modifier.height(BUTTONS_GAP_DP.dp))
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
                onClick = onEdit,
                modifier = Modifier
                    .weight(1f)
                    .testTag(TAG_EDIT)
                    .semantics { contentDescription = editDescription },
                colors = ButtonDefaults.textButtonColors(contentColor = Color.Black),
            ) {
                Text(stringResource(R.string.code_edit), textAlign = TextAlign.Center)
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
 * Area della tessera e del riquadro del codice. Lo spazio si misura una volta sola, qui: il piano
 * ([CodeLayout.plan]) decide tessera, disposizione del codice e altezza del riquadro nella stessa
 * composizione. Il bitmap si genera una volta per piano, con l'altezza del Fit scelto, così dimensioni
 * previste e reali coincidono. Il numero e il messaggio si misurano con il testo vero.
 */
@Composable
private fun CodeArea(card: Card, modifier: Modifier) {
    val density = LocalDensity.current
    val limit = rememberModuleLimit()
    val verticalDpi = rememberVerticalDpi()
    val textMeasurer = rememberTextMeasurer()
    val numberStyle = MaterialTheme.typography.titleLarge
    val messageStyle = MaterialTheme.typography.bodyLarge
    val messageText = stringResource(R.string.code_too_large)
    // La matrice serve alla decisione sulla tessera; il bitmap la ricodifica in background.
    val matrix = remember(card.code, card.format) {
        try {
            CodeEncoder.encode(card.code, card.format)
        } catch (e: IllegalArgumentException) {
            null
        }
    }
    BoxWithConstraints(modifier = modifier) {
        // Misure del riquadro copiate in valori: nelle colonne annidate il receiver non è più disponibile.
        val areaWidth = maxWidth
        val areaHeight = maxHeight
        val widthPx = with(density) { areaWidth.roundToPx() }
        val heightPx = with(density) { areaHeight.roundToPx() }
        val marginPx = with(density) { NUMBER_MARGIN_DP.dp.roundToPx() }
        val topGapPx = with(density) { TOP_GAP_DP.dp.roundToPx() }
        val tileGapPx = with(density) { TILE_GAP_DP.dp.roundToPx() }
        val messagePadPx = with(density) { MESSAGE_PADDING_DP.dp.roundToPx() }
        val numberPx = if (widthPx > 0) {
            textMeasurer.measure(
                text = card.code,
                style = numberStyle,
                overflow = TextOverflow.Ellipsis,
                maxLines = NUMBER_MAX_LINES,
                constraints = Constraints(maxWidth = widthPx),
            ).size.height
        } else {
            0
        }
        val messagePx = if (widthPx > 0) {
            textMeasurer.measure(
                text = messageText,
                style = messageStyle,
                constraints = Constraints(maxWidth = (widthPx - 2 * messagePadPx).coerceAtLeast(1)),
            ).size.height + 2 * messagePadPx
        } else {
            0
        }
        val plan = CodeLayout.plan(
            matrix = matrix,
            format = card.format,
            width = widthPx,
            height = heightPx,
            numberPx = numberPx,
            marginPx = marginPx,
            topGapPx = topGapPx,
            tileGapPx = tileGapPx,
            messagePx = messagePx,
            limit = limit,
            verticalDpi = verticalDpi,
        )
        val fit = plan.codeFit
        // Altezza dell'area del codice: quella del Fit, o quella del messaggio se il codice non entra.
        val codeHeightPx = fit?.size?.height ?: messagePx

        // Senza Fit il risultato è già noto: il messaggio compare subito, senza richiesta di rendering.
        val request = fit?.let { RenderRequest(card.id, card.code, card.format, it) }
        val rendered by produceState<Pair<RenderRequest, CodeRender>?>(null, request) {
            value = if (request != null) {
                request to withContext(Dispatchers.Default) { renderFit(card, request.fit) }
            } else {
                null
            }
        }
        // Il risultato vale solo per la richiesta corrente: niente immagine della carta precedente.
        val result = if (request == null) {
            CodeRender.Unavailable
        } else {
            rendered?.takeIf { it.first == request }?.second
        }

        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = if (plan.showTile) Arrangement.Top else Arrangement.Center,
        ) {
            if (plan.showTile) {
                CodeTile(
                    card = card,
                    width = areaWidth,
                    height = with(density) { plan.tileHeightPx.toDp() },
                )
                Spacer(Modifier.height(TILE_GAP_DP.dp))
            }
            CodeFrame(
                card = card,
                result = result,
                width = areaWidth,
                topGap = with(density) { plan.topGapPx.toDp() },
                codeHeight = with(density) { codeHeightPx.toDp() },
                frameHeight = with(density) { plan.frameHeightPx.toDp() },
                showNumber = plan.showNumber,
                numberStyle = numberStyle,
                messageStyle = messageStyle,
            )
        }
    }
}

/**
 * Riquadro bianco con il margine sopra il codice, il codice e, sotto, il numero (se si mostra). Il bordo e gli angoli
 * stanno fuori dal riquadro, nel margine dello schermo. Un tocco su codice e numero non chiude la
 * schermata: il tocco è consumato qui. Lo spazio sotto il riquadro non consuma i tocchi: chiude.
 */
@Composable
private fun CodeFrame(
    card: Card,
    result: CodeRender?,
    width: Dp,
    topGap: Dp,
    codeHeight: Dp,
    frameHeight: Dp,
    showNumber: Boolean,
    numberStyle: TextStyle,
    messageStyle: TextStyle,
) {
    val density = LocalDensity.current
    val numberDescription = stringResource(R.string.code_number_description, card.name, card.code)
    Column(
        modifier = Modifier
            .width(width)
            .height(frameHeight)
            .drawBehind {
                val radius = FRAME_RADIUS_DP.dp.toPx()
                val border = FRAME_BORDER_DP.dp.toPx()
                val half = border / 2f
                drawRoundRect(color = Color.White, cornerRadius = CornerRadius(radius))
                // Lo spessore sta tutto fuori dal riquadro: il centro della linea è a metà spessore fuori.
                drawRoundRect(
                    color = FRAME_BORDER_COLOR,
                    topLeft = Offset(-half, -half),
                    size = Size(size.width + border, size.height + border),
                    cornerRadius = CornerRadius(radius + half),
                    style = Stroke(width = border),
                )
            }
            .pointerInput(Unit) { detectTapGestures(onTap = {}) },
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.height(topGap))
        Box(
            modifier = Modifier.fillMaxWidth().height(codeHeight).clipToBounds(),
            contentAlignment = Alignment.Center,
        ) {
            when (result) {
                is CodeRender.Ready -> {
                    val image = result.image
                    // Senza il numero scritto (EAN-13 con le cifre sotto le barre) la descrizione lo comprende, una volta sola.
                    val description = if (showNumber) {
                        stringResource(
                            if (card.format.isQr) R.string.code_qr_description else R.string.code_barcode_description,
                            card.name,
                        )
                    } else {
                        stringResource(R.string.code_barcode_number_description, card.name, card.code)
                    }
                    // Dimensioni esatte del bitmap, 1:1: requiredSize non lo riduce mai.
                    Image(
                        bitmap = image,
                        contentDescription = description,
                        filterQuality = FilterQuality.None,
                        modifier = Modifier.testTag(TAG_CODE).requiredSize(
                            width = with(density) { image.width.toDp() },
                            height = with(density) { image.height.toDp() },
                        ),
                    )
                }
                CodeRender.Unavailable -> Text(
                    text = stringResource(R.string.code_too_large),
                    modifier = Modifier.padding(MESSAGE_PADDING_DP.dp),
                    color = Color.Black,
                    style = messageStyle,
                    textAlign = TextAlign.Center,
                )
                null -> Unit
            }
        }
        // Senza numero il riquadro finisce con il margine bianco sotto le cifre del codice.
        if (showNumber) {
            Text(
                text = card.code,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = NUMBER_MARGIN_DP.dp)
                    .semantics { contentDescription = numberDescription },
                color = Color.Black,
                style = numberStyle,
                textAlign = TextAlign.Center,
                maxLines = NUMBER_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

/**
 * Tessera della carta, sopra il riquadro: con il logo mostra solo il logo grande (il nome è nel titolo),
 * senza logo è del colore della carta con il nome. È decorativa e non consuma i tocchi: un tocco sulla
 * tessera chiude come lo sfondo.
 */
@Composable
private fun CodeTile(card: Card, width: Dp, height: Dp) {
    TileFace(
        name = card.name,
        selected = card.color,
        logo = card.logo,
        shape = RoundedCornerShape(TILE_RADIUS_DP.dp),
        borderColor = FRAME_BORDER_COLOR,
        nameStyle = MaterialTheme.typography.headlineSmall,
        logoNameStyle = MaterialTheme.typography.titleMedium,
        emptyLabel = stringResource(R.string.color_preview_placeholder),
        showNameWithLogo = false,
        modifier = Modifier.width(width).height(height).testTag(TAG_CODE_TILE),
    )
}

/** Risoluzione verticale del display, affidabile (vedi [CodeBitmap.reliableDpi]), per le barre minime. */
@Composable
private fun rememberVerticalDpi(): Float {
    val configuration = LocalConfiguration.current
    val context = LocalContext.current
    return remember(configuration) { displayVerticalDpi(context) }
}

/** Risoluzione verticale affidabile dei `DisplayMetrics` del contesto. */
private fun displayVerticalDpi(context: Context): Float {
    val metrics = context.resources.displayMetrics
    return CodeBitmap.reliableDpi(metrics.ydpi, metrics.densityDpi)
}
