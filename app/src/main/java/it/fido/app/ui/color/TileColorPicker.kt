package it.fido.app.ui.color

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import it.fido.app.R
import it.fido.app.domain.LogoChoice
import it.fido.app.domain.TileColors
import it.fido.app.domain.TileLogos
import it.fido.app.ui.LogoResources
import it.fido.app.scan.PhotoReading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal const val TAG_COLOR_PREVIEW = "colore_anteprima"
internal const val TAG_COLOR_AUTO = "colore_automatico"
internal const val TAG_COLOR_PHOTO = "colore_foto"
internal const val TAG_COLOR_TAKE_PHOTO = "colore_scatta_foto"
internal const val TAG_COLOR_PICK_PHOTO = "colore_scegli_foto"

/** Tag della voce della tavolozza con [color]. */
internal fun colorTag(color: Int): String = "colore_${Integer.toHexString(color)}"

/**
 * Scelta del colore della tessera: anteprima con il nome (se [showPreview]), «Automatico» (catalogo o
 * tavolozza), il colore preso da una foto se c'è, la tavolozza e i due modi di prendere il colore da una foto.
 *
 * @param selected colore scelto, `null` per l'automatico.
 * @param photoColor colore letto dall'ultima foto, mostrato come prima voce dopo «Automatico».
 * @param onPhotoColor riceve il colore letto da una foto; la voce va anche scelta.
 * @param logo logo scelto, per l'anteprima: come nel widget.
 * @param showPreview `false` se la schermata mostra già l'anteprima altrove (vedi [TilePreview]).
 */
@Composable
internal fun TileColorPicker(
    name: String,
    selected: Int?,
    photoColor: Int?,
    onSelect: (Int?) -> Unit,
    onPhotoColor: (Int) -> Unit,
    modifier: Modifier = Modifier,
    logo: LogoChoice = LogoChoice.Automatic,
    showPreview: Boolean = true,
) {
    val photo = rememberPhotoColorLaunchers(onColor = onPhotoColor)

    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (showPreview) {
            TilePreview(name = name, selected = selected, logo = logo)
        }
        Text(text = stringResource(R.string.color_label), style = MaterialTheme.typography.titleSmall)

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Swatch(
                color = TileColors.automaticFor(name),
                label = stringResource(R.string.color_automatic),
                selected = selected == null,
                onSelect = { onSelect(null) },
                modifier = Modifier.testTag(TAG_COLOR_AUTO),
                showLabel = true,
            )
            if (photoColor != null) {
                Swatch(
                    color = photoColor,
                    label = stringResource(R.string.color_from_photo),
                    selected = selected == photoColor,
                    onSelect = { onSelect(photoColor) },
                    modifier = Modifier.testTag(TAG_COLOR_PHOTO),
                    showLabel = true,
                )
            }
            TileColors.PALETTE.forEachIndexed { index, color ->
                Swatch(
                    color = color,
                    label = stringResource(R.string.color_palette_item, index + 1),
                    selected = selected == color && photoColor != color,
                    onSelect = { onSelect(color) },
                    modifier = Modifier.testTag(colorTag(color)),
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = photo.take,
                enabled = !photo.reading,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(TAG_COLOR_TAKE_PHOTO),
            ) {
                Text(stringResource(R.string.color_take_photo), textAlign = TextAlign.Center)
            }
            OutlinedButton(
                onClick = photo.pick,
                enabled = !photo.reading,
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag(TAG_COLOR_PICK_PHOTO),
            ) {
                Text(stringResource(R.string.color_pick_photo), textAlign = TextAlign.Center)
            }
        }
        if (photo.reading) LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(
            text = stringResource(R.string.color_photo_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Anteprima della tessera, come quella del widget: con il logo mostrato (sopra, con il nome sotto) oppure
 * con il colore e il nome. Le regole di logo e colore sono quelle di [TileLogos] e [TileColors].
 */
@Composable
internal fun TilePreview(
    name: String,
    selected: Int?,
    modifier: Modifier = Modifier,
    logo: LogoChoice = LogoChoice.Automatic,
) {
    val background = TileColors.backgroundOf(name, selected)
    val text = TileColors.textOf(name, selected)
    val previewDescription = stringResource(R.string.color_preview_description, name.ifBlank { "?" })
    val logoKey = TileLogos.keyOf(name, selected, logo)
    val logoRes = logoKey?.let(LogoResources::drawableOf)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(96.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(if (logoRes != null) Color.White else Color(background))
            .then(
                if (logoRes != null) {
                    Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(14.dp))
                } else {
                    Modifier
                },
            )
            .semantics { contentDescription = previewDescription }
            .testTag(TAG_COLOR_PREVIEW),
        contentAlignment = Alignment.Center,
    ) {
        if (logoRes != null) {
            // Con il logo: logo sopra e nome sotto, come il widget.
            Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Image(
                    painter = painterResource(logoRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().weight(1f).padding(horizontal = 24.dp),
                )
                Text(
                    text = name,
                    color = Color(TileColors.DARK_TEXT),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
        } else {
            Text(
                text = name.ifBlank { stringResource(R.string.color_preview_placeholder) },
                color = Color(text),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
    }
}

/** Una voce della tavolozza: quadrato colorato da 48 dp, bordo spesso se scelta. */
@Composable
private fun Swatch(
    color: Int,
    label: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    showLabel: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = modifier
                .size(48.dp)
                .clip(shape)
                .background(Color(color))
                .border(
                    width = if (selected) 3.dp else 1.dp,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    shape = shape,
                )
                .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
                .semantics { contentDescription = label },
        )
        if (showLabel) {
            Text(text = label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

/** Azioni per prendere il colore da una foto. [reading] è vero mentre la foto viene letta. */
internal class PhotoColorLaunchers(val take: () -> Unit, val pick: () -> Unit, val reading: Boolean)

/**
 * «Scatta una foto» usa l'app fotocamera e riceve solo un'anteprima in memoria; «Scegli una foto»
 * usa il selettore di foto di sistema, senza permessi. Nessuna foto viene salvata da Fido.
 *
 * Il manifest dichiara il permesso della fotocamera, quindi Android lo chiede anche per l'app
 * fotocamera: se manca si chiede prima di aprirla.
 */
@Composable
internal fun rememberPhotoColorLaunchers(onColor: (Int) -> Unit): PhotoColorLaunchers {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val latestOnColor by rememberUpdatedState(onColor)
    var reading by remember { mutableStateOf(false) }

    fun read(load: () -> Bitmap?) {
        reading = true
        scope.launch {
            val color = try {
                withContext(Dispatchers.Default) { load()?.let(PhotoReading::dominantColor) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            reading = false
            if (color != null) latestOnColor(color) else context.toast(R.string.color_photo_failed)
        }
    }

    val takeLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicturePreview()) { bitmap ->
        if (bitmap != null) read { bitmap }
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchCamera(context) { takeLauncher.launch(null) } else context.toast(R.string.color_camera_denied)
    }
    val pickLauncher = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) read { PhotoReading.load(context.contentResolver, uri) }
    }

    return PhotoColorLaunchers(
        take = {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
            if (granted) launchCamera(context) { takeLauncher.launch(null) } else permissionLauncher.launch(Manifest.permission.CAMERA)
        },
        pick = { pickLauncher.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        reading = reading,
    )
}

/** Apre l'app fotocamera; senza un'app che risponda, un messaggio invece di un errore. */
private fun launchCamera(context: Context, launch: () -> Unit) {
    try {
        launch()
    } catch (e: Exception) {
        context.toast(R.string.color_no_camera_app)
    }
}

private fun Context.toast(message: Int) {
    Toast.makeText(this, message, Toast.LENGTH_LONG).show()
}
