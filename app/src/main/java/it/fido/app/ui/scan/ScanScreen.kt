package it.fido.app.ui.scan

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import it.fido.app.R

/** Tag di prova della schermata di scansione. */
const val TAG_SCAN_GUIDE = "scan_riquadro"
const val TAG_SCAN_INSTRUCTIONS = "scan_istruzioni"
const val TAG_SCAN_MANUAL = "scan_a_mano"
const val TAG_SCAN_CLOSE = "scan_chiudi"
const val TAG_SCAN_TORCH = "scan_torcia"
const val TAG_SCAN_RETRY = "scan_riprova"
const val TAG_SCAN_SETTINGS = "scan_impostazioni"
const val TAG_SCAN_PANEL = "scan_pannello"

/** Proporzione del riquadro guida: un codice a barre lineare è più largo che alto. */
private const val GUIDE_ASPECT = 1.6f

private val ButtonMinHeight = 56.dp
private val ScrimColor = Color(0xB3000000)

/**
 * Schermata di scansione. [preview] è l'anteprima della fotocamera, a schermo intero sotto i
 * controlli; con uno stato diverso da [ScanStatus.GRANTED] non è visibile. I testi stanno sopra
 * l'anteprima, su un velo scuro o su un pannello chiaro, e rispettano le barre di sistema.
 */
@Composable
fun ScanScreen(
    status: ScanStatus,
    torchAvailable: Boolean,
    torchOn: Boolean,
    preview: @Composable () -> Unit,
    onRetryPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryCamera: () -> Unit,
    onToggleTorch: () -> Unit,
    onManual: () -> Unit,
    onClose: () -> Unit,
) {
    Box(Modifier.fillMaxSize().background(Color.Black)) {
        preview()
        Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = onClose,
                    modifier = Modifier
                        .padding(end = 8.dp)
                        .heightIn(min = 48.dp)
                        .background(ScrimColor, RoundedCornerShape(12.dp))
                        .testTag(TAG_SCAN_CLOSE),
                ) {
                    Text(stringResource(R.string.scan_close), color = Color.White)
                }
            }

            Box(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (status == ScanStatus.GRANTED) {
                    GuideFrame()
                } else {
                    StatusPanel(
                        status = status,
                        onRetryPermission = onRetryPermission,
                        onOpenSettings = onOpenSettings,
                        onRetryCamera = onRetryCamera,
                    )
                }
            }

            if (status == ScanStatus.GRANTED) {
                Text(
                    text = stringResource(R.string.scan_instructions),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .background(ScrimColor, RoundedCornerShape(12.dp))
                        .padding(12.dp)
                        .testTag(TAG_SCAN_INSTRUCTIONS),
                )
            }

            Row(
                Modifier.fillMaxWidth().padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
            ) {
                if (status == ScanStatus.GRANTED && torchAvailable) {
                    val torchState = stringResource(if (torchOn) R.string.scan_torch_state_on else R.string.scan_torch_state_off)
                    OutlinedButton(
                        onClick = onToggleTorch,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        modifier = Modifier
                            .heightIn(min = ButtonMinHeight)
                            .semantics { stateDescription = torchState }
                            .testTag(TAG_SCAN_TORCH),
                    ) {
                        Text(stringResource(if (torchOn) R.string.scan_torch_on else R.string.scan_torch_off))
                    }
                }
                Button(
                    onClick = onManual,
                    modifier = Modifier.heightIn(min = ButtonMinHeight).testTag(TAG_SCAN_MANUAL),
                ) {
                    Text(stringResource(R.string.chooser_manual))
                }
            }
        }
    }
}

/** Riquadro in cui inquadrare il codice. Occupa la parte centrale, senza uscire dallo spazio disponibile. */
@Composable
private fun GuideFrame() {
    val guideDescription = stringResource(R.string.scan_guide_description)
    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        val width = minOf(maxWidth * 0.85f, maxHeight * 0.8f * GUIDE_ASPECT)
        Box(
            Modifier
                .width(width)
                .height(width / GUIDE_ASPECT)
                .border(2.dp, Color.White, RoundedCornerShape(12.dp))
                .semantics { contentDescription = guideDescription }
                .testTag(TAG_SCAN_GUIDE),
        )
    }
}

/**
 * Pannello per gli stati in cui la fotocamera non c'è o non si può usare: spiegazione chiara e
 * il pulsante che serve. «Inserisci a mano» è sempre in basso.
 */
@Composable
private fun StatusPanel(
    status: ScanStatus,
    onRetryPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onRetryCamera: () -> Unit,
) {
    if (status == ScanStatus.ASK) return
    val (title, message) = when (status) {
        ScanStatus.DENIED -> stringResource(R.string.scan_permission_title) to
            stringResource(R.string.scan_permission_message)
        ScanStatus.DENIED_PERMANENTLY -> stringResource(R.string.scan_permission_title) to
            stringResource(R.string.scan_permission_denied_forever)
        ScanStatus.NO_CAMERA -> stringResource(R.string.scan_no_camera_title) to
            stringResource(R.string.scan_no_camera_message)
        ScanStatus.CAMERA_ERROR -> stringResource(R.string.scan_camera_error_title) to
            stringResource(R.string.scan_camera_error_message)
        else -> return
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().testTag(TAG_SCAN_PANEL),
    ) {
        Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(message, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Spacer(Modifier.height(16.dp))
            when (status) {
                ScanStatus.DENIED -> Button(
                    onClick = onRetryPermission,
                    modifier = Modifier.heightIn(min = ButtonMinHeight).testTag(TAG_SCAN_RETRY),
                ) { Text(stringResource(R.string.scan_retry)) }
                ScanStatus.DENIED_PERMANENTLY -> Button(
                    onClick = onOpenSettings,
                    modifier = Modifier.heightIn(min = ButtonMinHeight).testTag(TAG_SCAN_SETTINGS),
                ) { Text(stringResource(R.string.scan_open_settings)) }
                ScanStatus.CAMERA_ERROR -> Button(
                    onClick = onRetryCamera,
                    modifier = Modifier.heightIn(min = ButtonMinHeight).testTag(TAG_SCAN_RETRY),
                ) { Text(stringResource(R.string.scan_retry)) }
                else -> Unit
            }
        }
    }
}
