package it.fido.app.ui.code

import android.content.Context
import android.graphics.Bitmap
import android.content.Intent
import android.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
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
import it.fido.app.AnrDismissRule
import it.fido.app.FidoApplication
import it.fido.app.TEST_POLL_MS
import it.fido.app.TEST_TIMEOUT_MS
import it.fido.app.FocusDiagnosticRule
import it.fido.app.TestCards
import it.fido.app.appRepository
import it.fido.app.waitForNode
import it.fido.app.waitUntilClosed
import it.fido.app.data.AddResult
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.delete.DeleteCardActivity
import it.fido.app.ui.logoTag
import java.util.UUID
import kotlin.random.Random
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @get:Rule
    val focusDiagnostic = FocusDiagnosticRule()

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

        assertEquals(card.code, readCode(BarcodeFormat.EAN_13))
        assertNumberOnlyInCodeDescription(card)
        scenario.close()
    }

    @Test
    fun ean8IsShownAndReadsBackWithZxing() {
        val card = addCard(CodeFormat.EAN_8, gs1Code(8))
        val scenario = launchCode(card.id)

        waitForCode()

        assertEquals(card.code, readCode(BarcodeFormat.EAN_8))
        assertNumberShown(card)
        scenario.close()
    }

    @Test
    fun upcAIsShownAndReadsBackWithZxing() {
        val card = addCard(CodeFormat.UPC_A, gs1Code(12))
        val scenario = launchCode(card.id)

        waitForCode()

        assertEquals(card.code, readCode(BarcodeFormat.UPC_A))
        assertNumberShown(card)
        scenario.close()
    }

    @Test
    fun formatButtonChangesTheFormatAndTheCodeReadsBackInTheNewOne() {
        val card = addCard(CodeFormat.EAN_13, ean13())
        val scenario = launchCode(card.id)
        waitForCode()

        composeRule.onNodeWithTag(TAG_FORMAT).performClick()
        composeRule.waitForNode(hasTag(TAG_FORMAT_DIALOG))
        composeRule.onNodeWithTag(formatOptionTag(CodeFormat.CODE_128)).performClick()
        composeRule.waitUntil(TEST_TIMEOUT_MS) {
            runBlocking { repository.get(card.id)?.format } == CodeFormat.CODE_128
        }
        waitForCode()

        // Il numero non cambia e il codice si rilegge nel formato nuovo.
        assertEquals(card.code, readCode(BarcodeFormat.CODE_128))
        assertNumberShown(card)
        scenario.close()
    }

    @Test
    fun qrIsShownAndReadsBackWithZxing() {
        val card = addCard(CodeFormat.QR, "https://example.com/tessera?id=${UUID.randomUUID()}")
        launchCode(card.id)

        waitForCode()

        assertEquals(card.code, readCode(BarcodeFormat.QR_CODE))
        assertNumberShown(card)
    }

    @Test
    fun longCode128IsRotatedOrFitsAndReadsBackWithZxing() {
        // Quarantotto caratteri: sul display da 1080 px il codice non entra in larghezza con fattore 2.
        val code = "CODICE-LUNGO-" + UUID.randomUUID().toString().replace("-", "").uppercase().take(33)
        val card = addCard(CodeFormat.CODE_128, code)
        launchCode(card.id)

        waitForCode()

        // Se il codice è ruotato il bitmap è più alto che largo: si riporta in orizzontale prima di leggere.
        assertEquals(card.code, readCode(BarcodeFormat.CODE_128, rotatedIfTall = true))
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

    // --- tessera della carta ---

    @Test
    fun cardWithLogoShowsTheLogoTileAndTheCodeReadsBack() {
        // Il nome contiene una catena con logo: colore automatico, quindi tessera bianca con il logo.
        val card = cards.add("Esselunga ${UUID.randomUUID()}", ean13(), CodeFormat.EAN_13)
        val scenario = launchCode(card.id)

        waitForCode()

        composeRule.onNodeWithTag(TAG_CODE_TILE, useUnmergedTree = true).assertIsDisplayed()
        composeRule.onNodeWithTag(logoTag("esselunga"), useUnmergedTree = true).assertIsDisplayed()
        assertEquals(card.code, readCode(BarcodeFormat.EAN_13))
        assertNumberOnlyInCodeDescription(card)
        scenario.close()
    }

    @Test
    fun cardWithoutLogoShowsTheColouredTileAndTheCodeReadsBack() {
        val card = addCard(CodeFormat.EAN_13, ean13())
        val scenario = launchCode(card.id)

        waitForCode()

        composeRule.onNodeWithTag(TAG_CODE_TILE, useUnmergedTree = true).assertIsDisplayed()
        assertEquals(card.code, readCode(BarcodeFormat.EAN_13))
        assertNumberOnlyInCodeDescription(card)
        scenario.close()
    }

    @Test
    fun tileCodeNumberAndButtonsAreStackedWithoutOverlapAndVisible() {
        // Code 128, non EAN-13: il numero si scrive sotto il codice, come nel layout che si controlla qui.
        val card = cards.add("Esselunga ${UUID.randomUUID()}", ean13(), CodeFormat.CODE_128)
        val scenario = launchCode(card.id)
        waitForCode()

        val tile = composeRule.onNodeWithTag(TAG_CODE_TILE, useUnmergedTree = true)
        val code = composeRule.onNodeWithTag(TAG_CODE)
        val number = composeRule.onNodeWithText(card.code)
        val buttons = composeRule.onNodeWithTag(TAG_FORMAT)
        tile.assertIsDisplayed()
        code.assertIsDisplayed()
        number.assertIsDisplayed()
        buttons.assertIsDisplayed()

        val tileBox = tile.fetchSemanticsNode().boundsInRoot
        val codeBox = code.fetchSemanticsNode().boundsInRoot
        val numberBox = number.fetchSemanticsNode().boundsInRoot
        val buttonsBox = buttons.fetchSemanticsNode().boundsInRoot
        // In ordine dall'alto in basso, senza sovrapposizioni.
        assertTrue("tessera sopra il codice", tileBox.bottom <= codeBox.top)
        assertTrue("numero sotto il codice", codeBox.bottom <= numberBox.top)
        assertTrue("pulsanti sotto il numero", numberBox.bottom <= buttonsBox.top)
        // Il numero è subito sotto il codice: al più circa 32 dp di distanza.
        val density = context.resources.displayMetrics.density
        assertTrue("numero vicino al codice", numberBox.top - codeBox.bottom <= 32f * density)
        scenario.close()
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

    /**
     * EAN-13 con le cifre sotto le barre: il numero non è scritto in grande, ma la descrizione del codice lo
     * comprende, così chi usa un lettore dello schermo lo sente una volta sola.
     */
    private fun assertNumberOnlyInCodeDescription(card: Card) {
        composeRule.onAllNodesWithText(card.code).assertCountEquals(0)
        composeRule.onNodeWithTag(TAG_CODE).assert(hasContentDescription(card.code, substring = true))
    }

    private fun hasTag(tag: String) = androidx.compose.ui.test.hasTestTag(tag)
    private fun hasText(text: String) = androidx.compose.ui.test.hasText(text)
    private fun hasTitle() = androidx.compose.ui.test.hasText("Eliminare la carta?")

    /**
     * Cattura e rilegge il codice mostrato. La cattura può arrivare prima che il codice sia disegnato
     * (immagine tutta bianca): se ZXing non lo trova si cattura di nuovo, dopo una pausa, finché il
     * tempo non scade. Solo allo scadere il test fallisce, con la diagnostica dell'ultima cattura.
     * Il controllo non cambia: il testo letto deve essere quello della carta.
     */
    private fun readCode(format: BarcodeFormat, rotatedIfTall: Boolean = false): String {
        val deadline = System.currentTimeMillis() + TEST_TIMEOUT_MS
        var attempts = 0
        while (true) {
            attempts++
            composeRule.waitForIdle()
            val bitmap = composeRule.onNodeWithTag(TAG_CODE).captureToImage().asAndroidBitmap()
            decodeOnce(bitmap, format, rotatedIfTall)?.let { return it }
            if (System.currentTimeMillis() >= deadline) {
                throw AssertionError(
                    "Codice non leggibile da ZXing ($format) dopo $attempts catture in ${TEST_TIMEOUT_MS} ms: " +
                        diagnostic(bitmap),
                )
            }
            Thread.sleep(TEST_POLL_MS)
        }
    }

    /**
     * Rilegge una singola cattura. Restituisce null se ZXing non trova il codice. Se il bitmap è più
     * alto che largo il codice è ruotato: si trasporta la matrice in modo che le barre tornino orizzontali.
     */
    private fun decodeOnce(bitmap: Bitmap, format: BarcodeFormat, rotatedIfTall: Boolean): String? {
        val width = bitmap.width
        val height = bitmap.height
        val pixels = pixelsOf(bitmap)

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
        return try {
            MultiFormatReader().apply { setHints(hints) }
                .decode(BinaryBitmap(GlobalHistogramBinarizer(source)))
                .text
        } catch (e: NotFoundException) {
            null
        }
    }

    private fun pixelsOf(bitmap: Bitmap): IntArray {
        val pixels = IntArray(bitmap.width * bitmap.height)
        bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
        return pixels
    }

    /**
     * Diagnostica dell'ultima cattura: dimensioni, densità dello schermo e pixel neri, bianchi e
     * intermedi (né quasi bianchi né quasi neri), così si vede se la cattura era vuota.
     */
    private fun diagnostic(bitmap: Bitmap): String {
        val pixels = pixelsOf(bitmap)
        val density = context.resources.displayMetrics.density
        val black = pixels.count { isNearBlack(it) }
        val white = pixels.count { isNearWhite(it) }
        return "cattura ${bitmap.width}x${bitmap.height} px, densità schermo $density, " +
            "pixel neri $black, pixel bianchi $white, pixel né bianchi né neri ${pixels.size - black - white} " +
            "su ${pixels.size}"
    }

    /** Quasi bianco: tutti i canali sopra 230. */
    private fun isNearWhite(pixel: Int): Boolean =
        Color.red(pixel) >= 230 && Color.green(pixel) >= 230 && Color.blue(pixel) >= 230

    /** Quasi nero: tutti i canali sotto 25. */
    private fun isNearBlack(pixel: Int): Boolean =
        Color.red(pixel) <= 25 && Color.green(pixel) <= 25 && Color.blue(pixel) <= 25

    /** Codice GS1 di [length] cifre (8, 12 o 13) con cifra di controllo corretta, casuale. */
    private fun gs1Code(length: Int): String {
        val payload = List(length - 1) { Random.nextInt(10) }
        val sum = payload.reversed().mapIndexed { i, d -> d * if (i % 2 == 0) 3 else 1 }.sum()
        return payload.joinToString("") + ((10 - sum % 10) % 10)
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
