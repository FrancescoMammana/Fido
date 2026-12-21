package it.fido.app.ui.code

import android.content.Context
import android.content.Intent
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.UiDevice
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.NotFoundException
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import it.fido.app.FidoApplication
import it.fido.app.TestCards
import it.fido.app.appRepository
import it.fido.app.waitForNode
import it.fido.app.waitUntilClosed
import it.fido.app.data.AddResult
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.delete.DeleteCardActivity
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Schermata del codice, cancellazione con conferma e apertura di due carte di seguito.
 *
 * Usano il repository vero dell'app: ogni carta viene creata con un nome univoco e
 * cancellata in [cleanUp], così non toccano le carte dell'utente.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(AndroidJUnit4::class)
class CodeActivityTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val repository = appRepository()
    private val cards = TestCards(repository)
    private val scenarios = mutableListOf<ActivityScenario<*>>()

    @After
    fun cleanUp() {
        scenarios.forEach { it.close() }
        scenarios.clear()
        cards.cleanUp()
    }

    // --- codice mostrato e leggibile ---

    @Test
    fun ean13IsShownAndReadsBackWithZxing() {
        val card = addCard(CodeFormat.EAN_13, ean13())
        val scenario = launchCode(card.id)

        waitForCode()
        val image = composeRule.onNodeWithTag(TAG_CODE).captureToImage()

        assertEquals(card.code, decode(image, BarcodeFormat.EAN_13))
        assertNumberShown(card)
        scenario.close()
    }

    @Test
    fun qrIsShownAndReadsBackWithZxing() {
        val card = addCard(CodeFormat.QR, "https://example.com/tessera?id=${UUID.randomUUID()}")
        launchCode(card.id)

        waitForCode()
        val image = composeRule.onNodeWithTag(TAG_CODE).captureToImage()

        assertEquals(card.code, decode(image, BarcodeFormat.QR_CODE))
        assertNumberShown(card)
    }

    @Test
    fun longCode128IsRotatedOrFitsAndReadsBackWithZxing() {
        // Quarantotto caratteri: sul display da 1080 px il codice non entra in larghezza con fattore 2.
        val code = "CODICE-LUNGO-" + UUID.randomUUID().toString().replace("-", "").uppercase().take(33)
        val card = addCard(CodeFormat.CODE_128, code)
        launchCode(card.id)

        waitForCode()
        val image = composeRule.onNodeWithTag(TAG_CODE).captureToImage()

        // Se il codice è ruotato il bitmap è più alto che largo: si riporta in orizzontale prima di leggere.
        assertEquals(card.code, decode(image, BarcodeFormat.CODE_128, rotatedIfTall = true))
        assertNumberShown(card)
    }

    // --- annullamento e conferma ---

    @Test
    fun cancelKeepsTheCard() {
        val card = addCard(CodeFormat.CODE_128, "ANNULLA-${UUID.randomUUID()}")
        val scenario = launchDelete(card.id)

        composeRule.waitForNode(hasTitle())
        composeRule.onNodeWithTag(DeleteCardActivity.TAG_CANCEL).performClick()

        composeRule.waitUntilClosed(scenario)
        assertNotNull(runBlocking { repository.get(card.id) })
    }

    @Test
    fun confirmDeletesTheCard() {
        val card = addCard(CodeFormat.CODE_128, "ELIMINA-${UUID.randomUUID()}")
        val scenario = launchDelete(card.id)

        composeRule.waitForNode(hasTitle())
        composeRule.onNodeWithTag(DeleteCardActivity.TAG_CONFIRM).performClick()

        composeRule.waitUntilClosed(scenario)
        assertNull(runBlocking { repository.get(card.id) })
    }

    @Test
    fun deletingFromCodeScreenClosesIt() {
        val card = addCard(CodeFormat.CODE_128, "DAL-CODICE-${UUID.randomUUID()}")
        val scenario = launchCode(card.id)

        waitForCode()
        composeRule.onNodeWithTag(TAG_DELETE).performClick()
        composeRule.waitForNode(hasTitle())
        composeRule.onNodeWithTag(DeleteCardActivity.TAG_CONFIRM).performClick()

        composeRule.waitUntilClosed(scenario)
        assertNull(runBlocking { repository.get(card.id) })
    }

    // --- carta inesistente ---

    @Test
    fun missingCardClosesWithoutError() {
        val scenario = ActivityScenario.launch<CodeActivity>(CodeActivity.intent(context, MISSING_ID).newTask())
        scenarios += scenario

        composeRule.waitUntilClosed(scenario)
    }

    // --- tocchi ---

    @Test
    fun tapOnCodeDoesNotCloseButTapOnBackgroundDoes() {
        val card = addCard(CodeFormat.CODE_128, "TOCCHI-${UUID.randomUUID()}")
        val scenario = launchCode(card.id)
        waitForCode()

        composeRule.onNodeWithTag(TAG_CODE).performClick()
        composeRule.waitForIdle()
        assertEquals(Lifecycle.State.RESUMED, scenario.state)

        // Angolo in alto a sinistra: fuori dal codice, dal numero e dal pulsante.
        composeRule.onRoot().performTouchInput { click(Offset(5f, 5f)) }
        composeRule.waitUntilClosed(scenario)
    }

    // --- due carte di seguito ---

    @Test
    fun secondCardOpenedAfterHomeShowsTheSecondCard() {
        val first = addCard(CodeFormat.CODE_128, "PRIMA-${UUID.randomUUID()}")
        val second = addCard(CodeFormat.CODE_128, "SECONDA-${UUID.randomUUID()}")

        context.startActivity(CodeActivity.intent(context, first.id).newTask())
        composeRule.waitForNode(hasText(first.name))

        UiDevice.getInstance(InstrumentationRegistry.getInstrumentation()).pressHome()

        context.startActivity(CodeActivity.intent(context, second.id).newTask())
        composeRule.waitForNode(hasText(second.name))
        composeRule.onNodeWithText(second.name).assertIsDisplayed()
        assertNumberShown(second)
    }

    // --- helper ---

    private fun addCard(format: CodeFormat, code: String): Card =
        cards.add("Test ${format.name} ${UUID.randomUUID()}", code, format)

    private fun launchCode(cardId: Long): ActivityScenario<CodeActivity> =
        ActivityScenario.launch<CodeActivity>(CodeActivity.intent(context, cardId).newTask()).also { scenarios += it }

    private fun launchDelete(cardId: Long): ActivityScenario<DeleteCardActivity> =
        ActivityScenario.launch<DeleteCardActivity>(DeleteCardActivity.intent(context, cardId).newTask()).also { scenarios += it }

    private fun Intent.newTask(): Intent = addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    private fun waitForCode() {
        composeRule.waitForNode(hasTag(TAG_CODE))
        composeRule.waitForIdle()
    }

    private fun assertNumberShown(card: Card) {
        composeRule.onNodeWithText(card.code).assertIsDisplayed()
    }

    private fun hasTag(tag: String) = androidx.compose.ui.test.hasTestTag(tag)
    private fun hasText(text: String) = androidx.compose.ui.test.hasText(text)
    private fun hasTitle() = androidx.compose.ui.test.hasText("Eliminare la carta?")

    /**
     * Rilegge l'immagine catturata dallo schermo. Se il bitmap è più alto che largo il codice è
     * ruotato: si trasporta la matrice in modo che le barre tornino orizzontali.
     */
    private fun decode(image: ImageBitmap, format: BarcodeFormat, rotatedIfTall: Boolean = false): String {
        val bitmap = image.asAndroidBitmap()
        val width = bitmap.width
        val height = bitmap.height
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val (readWidth, readHeight, readPixels) = if (rotatedIfTall && height > width) {
            val transposed = IntArray(pixels.size)
            for (y in 0 until height) for (x in 0 until width) {
                transposed[x * height + y] = pixels[y * width + x]
            }
            Triple(height, width, transposed)
        } else {
            Triple(width, height, pixels)
        }

        val hints = mapOf(
            DecodeHintType.POSSIBLE_FORMATS to listOf(format),
            DecodeHintType.CHARACTER_SET to "UTF-8",
            DecodeHintType.TRY_HARDER to true,
        )
        val source = RGBLuminanceSource(readWidth, readHeight, readPixels)
        try {
            return MultiFormatReader().apply { setHints(hints) }
                .decode(BinaryBitmap(GlobalHistogramBinarizer(source)))
                .text
        } catch (e: NotFoundException) {
            // Diagnostica per la issue 16: dimensioni della cattura, densità dello schermo e pixel né bianchi né neri.
            val density = context.resources.displayMetrics.density
            throw AssertionError(
                "Codice non leggibile da ZXing ($format): cattura ${width}x$height px, " +
                    "densità schermo $density, pixel né bianchi né neri ${intermediatePixels(pixels)} su ${pixels.size}",
                e,
            )
        }
    }

    /** Conta i pixel che non sono né quasi bianchi né quasi neri (tutti i canali sopra 230, o tutti sotto 25). */
    private fun intermediatePixels(pixels: IntArray): Int = pixels.count { pixel ->
        val r = Color.red(pixel)
        val g = Color.green(pixel)
        val b = Color.blue(pixel)
        val nearWhite = r >= 230 && g >= 230 && b >= 230
        val nearBlack = r <= 25 && g <= 25 && b <= 25
        !nearWhite && !nearBlack
    }

    /** EAN-13 valido con prefisso casuale; la cifra di controllo GS1 è calcolata qui. */
    private fun ean13(): String {
        // Mai uno zero iniziale: avrebbe le stesse barre di un UPC-A e ZXing lo leggerebbe senza lo zero.
        val prefix = listOf(Random.nextInt(1, 10)) + List(11) { Random.nextInt(10) }
        val sum = prefix.mapIndexed { i, d -> d * if (i % 2 == 0) 1 else 3 }.sum()
        return prefix.joinToString("") + ((10 - sum % 10) % 10)
    }

    private companion object {
        const val MISSING_ID = 987_654_321L
    }
}
