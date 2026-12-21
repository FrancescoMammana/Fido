package it.fido.app.ui.add

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import com.google.mlkit.vision.common.InputImage
import it.fido.app.R
import it.fido.app.scan.MlKitFrameReader
import it.fido.app.scan.PhotoReading
import it.fido.app.scan.ScanCandidate
import it.fido.app.scan.photoCandidate
import it.fido.app.ui.theme.FidoTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** A che punto è la lettura della foto. */
internal sealed interface PhotoAddState {
    /** Il selettore di foto è aperto (o sta per aprirsi). */
    data object Picking : PhotoAddState

    data object Reading : PhotoAddState

    /** Foto letta. [candidate] `null`: nessun codice trovato; [color] `null`: colore non leggibile. */
    data class Read(val candidate: ScanCandidate?, val color: Int?) : PhotoAddState

    /** La foto non si apre. */
    data object Failed : PhotoAddState
}

/**
 * Lettura della foto fuori dal main thread; sopravvive alla rotazione. La foto resta in memoria e
 * non viene salvata. Il riconoscitore ML Kit si crea per la foto e si chiude subito dopo.
 */
internal class PhotoAddViewModel : ViewModel() {

    private val _state = MutableStateFlow<PhotoAddState>(PhotoAddState.Picking)
    val state: StateFlow<PhotoAddState> = _state.asStateFlow()

    /** `true` dopo l'apertura del selettore: la rotazione non lo riapre. */
    var pickerLaunched = false

    fun read(context: Context, uri: Uri) {
        if (_state.value != PhotoAddState.Picking) return
        _state.value = PhotoAddState.Reading
        val resolver = context.applicationContext.contentResolver
        viewModelScope.launch {
            _state.value = try {
                withContext(Dispatchers.Default) {
                    val bitmap = PhotoReading.load(resolver, uri) ?: return@withContext PhotoAddState.Failed
                    val color = PhotoReading.dominantColor(bitmap)
                    val frame = MlKitFrameReader().use { reader ->
                        reader.read(InputImage.fromBitmap(bitmap, 0), bitmap.width, bitmap.height)
                    }
                    PhotoAddState.Read(photoCandidate(frame), color)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                PhotoAddState.Failed
            }
        }
    }
}

/**
 * Aggiunta da una foto della carta: apre il selettore di foto di sistema (nessun permesso), legge il
 * codice a barre o il numero stampato e il colore della carta, poi apre il modulo già compilato.
 * Se il codice non c'è, il modulo si apre con il solo colore e un messaggio lo spiega.
 *
 * Finestra trasparente come la scelta di aggiunta; mentre legge mostra un indicatore.
 */
class PhotoAddActivity : ComponentActivity() {

    private val viewModel: PhotoAddViewModel by viewModels()

    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri == null) finish() else viewModel.read(this, uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!viewModel.pickerLaunched) {
            viewModel.pickerLaunched = true
            picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        setContent {
            FidoTheme {
                val state by viewModel.state.collectAsStateWithLifecycle()
                if (state == PhotoAddState.Reading) ReadingDialog()
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    when (state) {
                        is PhotoAddState.Read -> {
                            val candidate = state.candidate
                            if (candidate == null) toast(R.string.photo_no_code)
                            startActivity(AddCardActivity.intent(this@PhotoAddActivity, candidate?.code, candidate?.format, state.color))
                            finish()
                        }
                        PhotoAddState.Failed -> {
                            toast(R.string.photo_failed)
                            finish()
                        }
                        PhotoAddState.Picking, PhotoAddState.Reading -> Unit
                    }
                }
            }
        }
    }

    private fun toast(message: Int) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        const val TAG_READING = "foto_lettura"

        /** Intent dell'aggiunta da foto. Dal widget va aggiunto `FLAG_ACTIVITY_NEW_TASK`. */
        fun intent(context: Context): Intent = Intent(context, PhotoAddActivity::class.java)
    }
}

@Composable
private fun ReadingDialog() {
    Dialog(
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
    ) {
        Surface(shape = MaterialTheme.shapes.large, modifier = Modifier.testTag(PhotoAddActivity.TAG_READING)) {
            Row(
                modifier = Modifier.padding(24.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                CircularProgressIndicator(Modifier.size(32.dp))
                Text(stringResource(R.string.photo_reading), style = MaterialTheme.typography.bodyLarge)
            }
        }
    }
}
