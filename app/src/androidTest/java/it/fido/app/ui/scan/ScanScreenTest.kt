package it.fido.app.ui.scan

import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.AnrDismissRule
import it.fido.app.R
import it.fido.app.ui.theme.FidoTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Stati della schermata di scansione, senza fotocamera. Il permesso negato si prova così: con la
 * schermata in stato «negato», senza revocare il permesso (che ucciderebbe il processo di test).
 */
@RunWith(AndroidJUnit4::class)
class ScanScreenTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createComposeRule()

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun assertAbsent(tag: String) = composeRule.onAllNodesWithTag(tag).assertCountEquals(0)

    private fun show(
        status: ScanStatus,
        torchAvailable: Boolean = false,
        torchOn: Boolean = false,
        onRetryPermission: () -> Unit = {},
        onOpenSettings: () -> Unit = {},
        onRetryCamera: () -> Unit = {},
        onToggleTorch: () -> Unit = {},
        onManual: () -> Unit = {},
    ) {
        composeRule.setContent {
            FidoTheme {
                ScanScreen(
                    status = status,
                    torchAvailable = torchAvailable,
                    torchOn = torchOn,
                    preview = {},
                    onRetryPermission = onRetryPermission,
                    onOpenSettings = onOpenSettings,
                    onRetryCamera = onRetryCamera,
                    onToggleTorch = onToggleTorch,
                    onManual = onManual,
                    onClose = {},
                )
            }
        }
    }

    @Test
    fun deniedShowsTheExplanationWithRetryAndManualButtons() {
        var retried = false
        var manual = false
        show(ScanStatus.DENIED, onRetryPermission = { retried = true }, onManual = { manual = true })

        composeRule.onNodeWithText(context.getString(R.string.scan_permission_title)).assertIsDisplayed()
        composeRule.onNodeWithText(context.getString(R.string.scan_permission_message)).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_SCAN_RETRY).performClick()
        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).performClick()
        assertAbsent(TAG_SCAN_SETTINGS)
        check(retried) { "«Riprova» non ha chiesto il permesso" }
        check(manual) { "«Inserisci a mano» non ha aperto il modulo" }
    }

    @Test
    fun permanentlyDeniedShowsOpenSettingsInsteadOfRetry() {
        var settings = false
        show(ScanStatus.DENIED_PERMANENTLY, onOpenSettings = { settings = true })

        composeRule.onNodeWithText(context.getString(R.string.scan_permission_denied_forever)).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_SCAN_SETTINGS).performClick()
        assertAbsent(TAG_SCAN_RETRY)
        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).assertIsDisplayed()
        check(settings) { "«Apri impostazioni» non è stato chiamato" }
    }

    @Test
    fun missingCameraShowsTheMessageAndManualButtonOnly() {
        show(ScanStatus.NO_CAMERA)

        composeRule.onNodeWithText(context.getString(R.string.scan_no_camera_title)).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).assertIsDisplayed()
        assertAbsent(TAG_SCAN_RETRY)
        assertAbsent(TAG_SCAN_SETTINGS)
        assertAbsent(TAG_SCAN_GUIDE)
    }

    @Test
    fun cameraErrorOffersRetryAndManualInput() {
        var retried = false
        show(ScanStatus.CAMERA_ERROR, onRetryCamera = { retried = true })

        composeRule.onNodeWithText(context.getString(R.string.scan_camera_error_title)).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_SCAN_RETRY).performClick()
        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).assertIsDisplayed()
        check(retried) { "«Riprova» non ha riavviato la fotocamera" }
    }

    @Test
    fun grantedShowsTheGuideAndInstructionsWithoutAPanel() {
        show(ScanStatus.GRANTED)

        composeRule.onNodeWithTag(TAG_SCAN_GUIDE).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_SCAN_INSTRUCTIONS).assertIsDisplayed()
        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).assertIsDisplayed()
        assertAbsent(TAG_SCAN_PANEL)
    }

    @Test
    fun torchButtonAppearsOnlyWhenTheDeviceHasATorch() {
        show(ScanStatus.GRANTED, torchAvailable = false)
        assertAbsent(TAG_SCAN_TORCH)
    }

    @Test
    fun torchButtonTogglesAndExposesItsStateToAccessibility() {
        var toggled = false
        show(ScanStatus.GRANTED, torchAvailable = true, torchOn = true, onToggleTorch = { toggled = true })

        composeRule.onNodeWithTag(TAG_SCAN_TORCH)
            .assertIsDisplayed()
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, context.getString(R.string.scan_torch_state_on)))
            .performClick()
        check(toggled) { "La torcia non è stata accesa o spenta" }
    }

    @Test
    fun torchStateIsSpentWhenOff() {
        show(ScanStatus.GRANTED, torchAvailable = true, torchOn = false)

        composeRule.onNodeWithTag(TAG_SCAN_TORCH)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, context.getString(R.string.scan_torch_state_off)))
    }

    @Test
    fun manualButtonIsAlwaysAvailable() {
        var manual = false
        show(ScanStatus.ASK, onManual = { manual = true })

        composeRule.onNodeWithTag(TAG_SCAN_MANUAL).performClick()
        check(manual) { "«Inserisci a mano» non risponde mentre si attende il permesso" }
    }
}
