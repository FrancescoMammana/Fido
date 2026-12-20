package it.fido.app.ui.scan

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.util.Size
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat

import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import it.fido.app.ui.add.AddCardActivity
import it.fido.app.ui.theme.FidoTheme
import kotlinx.coroutines.launch

/**
 * Aggiunta con la fotocamera: legge il codice a barre sul retro della carta e, se c'è, il numero stampato.
 * Quando riconosce un codice apre una sola volta il modulo di aggiunta precompilato.
 *
 * - Il permesso `CAMERA` si chiede all'apertura, una sola volta (la rotazione non lo richiede di nuovo).
 * - Con il permesso concesso dalle impostazioni, la fotocamera parte da sola al ritorno.
 * - Salvataggio nel modulo: si chiude anche questa schermata. Annullamento: la scansione riparte da zero.
 * - Nessuna immagine viene salvata: l'analisi lavora sui fotogrammi in memoria.
 *
 * Aperta dalla scelta di aggiunta, nello stesso task (taskAffinity vuoto nel manifest).
 */
class ScanActivity : ComponentActivity() {

    private val viewModel: ScanViewModel by viewModels()
    private lateinit var previewView: PreviewView
    private var camera: Camera? = null
    private var cameraBindRequested = false

    private val permissionLauncher = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        viewModel.setStatus(if (granted) ScanStatus.GRANTED else deniedStatus())
    }

    private val addCardLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val saved = result.resultCode == RESULT_OK
        // Annullato: la scansione riparte, con il conteggio da zero.
        viewModel.moduleClosed(saved)
        if (saved) {
            setResult(RESULT_OK)
            finish()
        }
    }

    /** Il binding è stato chiesto e la fotocamera è agganciata: usato dai test. */
    internal val cameraBound: Boolean get() = camera != null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Barre di sistema con icone chiare: lo sfondo è scuro.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        // Schermo acceso per tutta la scansione, solo mentre questa finestra è aperta.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        previewView = PreviewView(this).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }

        if (!hasCameraHardware()) viewModel.setStatus(ScanStatus.NO_CAMERA)
        // Chiesto all'apertura, una sola volta: la rotazione non richiede il permesso di nuovo.
        if (viewModel.status.value == ScanStatus.ASK && hasCameraHardware() && !cameraGranted() && !viewModel.permissionAsked) {
            viewModel.permissionAsked = true
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }

        setContent {
            FidoTheme {
                val status by viewModel.status.collectAsState()
                val torchAvailable by viewModel.torchAvailable.collectAsState()
                val torchOn by viewModel.torchOn.collectAsState()
                ScanScreen(
                    status = status,
                    torchAvailable = torchAvailable,
                    torchOn = torchOn,
                    preview = { AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize()) },
                    onRetryPermission = { permissionLauncher.launch(Manifest.permission.CAMERA) },
                    onOpenSettings = ::openAppSettings,
                    onRetryCamera = ::retryCamera,
                    onToggleTorch = {
                        viewModel.toggleTorch()
                        applyTorch()
                    },
                    onManual = {
                        if (viewModel.openManual()) addCardLauncher.launch(AddCardActivity.intent(this))
                    },
                    onClose = ::finish,
                )
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.offers.collect { offer ->
                    // Una sola apertura: la proposta vecchia o un secondo modulo vengono scartati.
                    if (viewModel.openFor(offer)) {
                        addCardLauncher.launch(
                            AddCardActivity.intent(this@ScanActivity, offer.candidate.code, offer.candidate.format),
                        )
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (viewModel.status.value == ScanStatus.NO_CAMERA) return
        // Dalle impostazioni, o dopo una revoca: lo stato segue il permesso reale.
        if (cameraGranted()) {
            if (viewModel.status.value != ScanStatus.GRANTED) viewModel.setStatus(ScanStatus.GRANTED)
            bindCamera()
            applyTorch()
        } else if (viewModel.status.value == ScanStatus.GRANTED) {
            viewModel.setStatus(deniedStatus())
        }
    }

    private fun bindCamera() {
        if (cameraBindRequested || viewModel.status.value != ScanStatus.GRANTED) return
        cameraBindRequested = true
        val providerFuture = ProcessCameraProvider.getInstance(this)
        providerFuture.addListener({
            // Rotazione veloce: questo listener può arrivare dopo la distruzione di questa Activity. In quel
            // caso non tocca il provider (condiviso con la nuova Activity) né lo stato del ViewModel.
            if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) {
                cameraBindRequested = false
                return@addListener
            }
            try {
                val provider = providerFuture.get()
                val selector = when {
                    provider.hasCamera(CameraSelector.DEFAULT_BACK_CAMERA) -> CameraSelector.DEFAULT_BACK_CAMERA
                    provider.hasCamera(CameraSelector.DEFAULT_FRONT_CAMERA) -> CameraSelector.DEFAULT_FRONT_CAMERA
                    else -> null
                }
                if (selector == null) {
                    // Nessuna fotocamera né posteriore né frontale: come se il dispositivo non ne avesse.
                    cameraBindRequested = false
                    viewModel.setStatus(ScanStatus.NO_CAMERA)
                    return@addListener
                }
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setResolutionSelector(
                        ResolutionSelector.Builder()
                            .setResolutionStrategy(
                                ResolutionStrategy(Size(1280, 720), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER),
                            )
                            .build(),
                    )
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(viewModel.analysisExecutor, viewModel.analyzer) }
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return@addListener
                provider.unbindAll()
                val bound = provider.bindToLifecycle(this, selector, preview, analysis)
                camera = bound
                viewModel.setTorchAvailable(bound.cameraInfo.hasFlashUnit())
                applyTorch()
            } catch (e: Exception) {
                cameraBindRequested = false
                camera = null
                // Activity già distrutta: l'errore non riguarda più la schermata in corso.
                if (!lifecycle.currentState.isAtLeast(Lifecycle.State.CREATED)) return@addListener
                // Nessun messaggio con dettagli: la schermata mostra la spiegazione e «Inserisci a mano».
                viewModel.setStatus(ScanStatus.CAMERA_ERROR)
            }
        }, ContextCompat.getMainExecutor(this))
    }

    private fun retryCamera() {
        viewModel.setStatus(ScanStatus.GRANTED)
        bindCamera()
    }

    /** Applica la torcia scelta alla fotocamera attuale. Va chiamata anche al ritorno, quando CameraX la riapre. */
    private fun applyTorch() {
        camera?.cameraControl?.enableTorch(viewModel.torchOn.value && viewModel.torchAvailable.value)
    }

    private fun cameraGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun hasCameraHardware(): Boolean =
        packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    /** Negato: si può chiedere di nuovo, oppure è negato per sempre (il sistema non mostra più la richiesta). */
    private fun deniedStatus(): ScanStatus =
        if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)) {
            ScanStatus.DENIED
        } else {
            ScanStatus.DENIED_PERMANENTLY
        }

    private fun openAppSettings() {
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    companion object {
        /** Intent della scansione. Dal widget va aggiunto `FLAG_ACTIVITY_NEW_TASK`. */
        fun intent(context: Context): Intent = Intent(context, ScanActivity::class.java)
    }
}
