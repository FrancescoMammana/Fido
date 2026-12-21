package it.fido.app.ui.add

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import it.fido.app.R
import it.fido.app.ui.scan.ScanActivity
import it.fido.app.ui.theme.FidoTheme

/**
 * Scelta del modo di aggiunta: con la fotocamera, da una foto della carta oppure a mano. Ha l'aspetto di una finestra di
 * dialogo sopra la schermata da cui è stata aperta, come la conferma di cancellazione.
 *
 * «Con la fotocamera» apre [ScanActivity]; «Da una foto della carta» apre [PhotoAddActivity];
 * «Inserisci a mano» apre [AddCardActivity]. In tutti i casi
 * questa finestra si chiude subito dopo l'avvio della schermata scelta.
 */
class AddChooserActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FidoTheme {
                AlertDialog(
                    onDismissRequest = { finish() },
                    title = { Text(stringResource(R.string.chooser_title)) },
                    text = {
                        Column {
                            OutlinedButton(
                                onClick = {
                                    startActivity(ScanActivity.intent(this@AddChooserActivity))
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag(TAG_CAMERA),
                            ) {
                                Text(stringResource(R.string.chooser_camera))
                            }
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    startActivity(PhotoAddActivity.intent(this@AddChooserActivity))
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag(TAG_PHOTO),
                            ) {
                                Text(stringResource(R.string.chooser_photo))
                            }
                            Spacer(Modifier.height(12.dp))
                            Button(
                                onClick = {
                                    startActivity(AddCardActivity.intent(this@AddChooserActivity))
                                    finish()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 56.dp)
                                    .testTag(TAG_MANUAL),
                            ) {
                                Text(stringResource(R.string.chooser_manual))
                            }
                        }
                    },
                    confirmButton = {},
                    dismissButton = {
                        TextButton(onClick = { finish() }) {
                            Text(stringResource(R.string.add_cancel))
                        }
                    },
                )
            }
        }
    }

    companion object {
        const val TAG_CAMERA = "scelta_fotocamera"
        const val TAG_PHOTO = "scelta_foto"
        const val TAG_MANUAL = "scelta_a_mano"

        /** Intent della scelta. Dal widget va aggiunto `FLAG_ACTIVITY_NEW_TASK`. */
        fun intent(context: Context): Intent = Intent(context, AddChooserActivity::class.java)
    }
}
