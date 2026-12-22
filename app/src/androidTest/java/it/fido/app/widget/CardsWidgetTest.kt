package it.fido.app.widget

import android.content.Context
import android.graphics.Rect
import android.os.Build
import android.os.SystemClock
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import it.fido.app.AnrDismissRule
import it.fido.app.R
import it.fido.app.TEST_TIMEOUT_MS
import it.fido.app.TestCards
import it.fido.app.appRepository
import it.fido.app.domain.Card
import it.fido.app.domain.LogoChoice
import it.fido.app.domain.TileColors
import java.util.UUID
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

// Il collegamento del widget di prova non è affidabile sotto Android 10: il servizio dei widget dell'emulatore
// a volte non trova il provider. Da API 29 in poi, vedi issue 16.
/**
 * Widget delle carte dentro un host vero (un AppWidgetHost di prova sulla home), pilotato con UiAutomator.
 *
 * Ogni test crea le sue carte con un suffisso univoco e le elimina in [after]: le carte dell'utente
 * non vengono toccate. Le attese sono su condizioni, mai su tempi fissi.
 */
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.Q)
@RunWith(AndroidJUnit4::class)
class CardsWidgetTest {

    @get:Rule(order = 0)
    val anrRule = AnrDismissRule()

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context: Context = instrumentation.targetContext
    private val device = UiDevice.getInstance(instrumentation)
    private val cards = TestCards()
    private val widget = WidgetHarness()

    /** Suffisso per i nomi di questa esecuzione: serve solo a non collidere con altre carte. */
    private val tag = UUID.randomUUID().toString().take(4)

    @Before
    fun placeWidget() {
        device.wakeUp()
        widget.place()
        waitForText(string(R.string.widget_title))
    }

    @After
    fun tearDown() {
        widget.release()
        cards.cleanUp()
        device.pressHome()
    }

    // --- aggiornamento: carte aggiunte e cancellate compaiono e spariscono ---

    @Test
    fun addedCardAppearsInTheWidgetWithoutRestart() {
        val card = addCard("Aggiunta")

        waitForText(card.name)
    }

    @Test
    fun deletedCardDisappearsFromTheWidget() {
        val card = addCard("Cancellata")
        waitForText(card.name)

        // La cancellazione si fa dalla schermata del codice (vedi CodeActivityTest): qui conta l'aggiornamento.
        runBlocking { appRepository().delete(card.id) }

        waitForGone(card.name)
    }

    // --- ordine: il widget segue l'ordine scelto dall'utente ---

    @Test
    fun widgetFollowsTheOrderChosenByTheUser() {
        val first = addCard("Prima")
        val second = addCard("Seconda")
        waitForText(second.name)
        check(readingOrder(first.name, second.name) <= 0) { "Le carte nuove vanno in fondo" }

        runBlocking { appRepository().move(second.id, 0) }

        waitUntil("Il widget non segue il nuovo ordine") { readingOrder(second.name, first.name) < 0 }
    }

    // --- tocco: apre subito la carta giusta ---

    @Test
    fun tapOnSecondCardOpensTheSecondCard() {
        val first = addCard("Alfa")
        val second = addCard("Bravo")
        waitForText(second.name)

        clickText(second.name)

        waitForText(second.code)
        assertNull(device.findObject(By.text(first.code)))
    }

    // --- aggiunta: la scelta con i modi di aggiungere ---

    @Test
    fun addButtonShowsAllWaysToAddCard() {
        clickAdd()

        waitForText(string(R.string.chooser_manual))
        waitForText(string(R.string.chooser_photo))
        waitForText(string(R.string.chooser_camera))
        val camera = checkNotNull(device.findObject(By.clickable(true).hasDescendant(By.text(string(R.string.chooser_camera))))) {
            "Voce della fotocamera non trovata"
        }
        assertTrue(camera.isEnabled)
    }

    @Test
    fun manualChoiceOpensTheAddForm() {
        clickAdd()
        clickText(string(R.string.chooser_manual))

        waitForText(string(R.string.add_title))
        waitForGone(string(R.string.chooser_title))
    }

    // --- molte carte: si scorre fino all'ultima e il tocco apre la sua ---

    @Test
    fun hundredCardsCanBeScrolledToTheLastOne() {
        val prefix = cards.newPrefix("LST")
        val entries = (1..HUNDRED).map { n ->
            "Lista %03d $tag".format(n) to "$prefix%03d".format(n)
        }
        val created = cards.addMany(entries)
        val last = created.last()

        scrollUntilVisible(last.name)

        clickText(last.name)

        waitForText(last.code)
    }

    // --- ritorno alla home: la seconda carta non fa riapparire la prima ---

    @Test
    fun afterHomeSecondTapShowsSecondCodeAndBackDoesNotBringBackFirst() {
        val first = addCard("Prima")
        val second = addCard("Seconda")
        waitForText(first.name)
        clickText(first.name)
        waitForText(first.code)

        device.pressHome()
        widget.hide()
        widget.show()
        waitForText(second.name)
        clickText(second.name)

        waitForText(second.code)
        assertNull(device.findObject(By.text(first.code)))
        device.pressBack()
        device.waitForIdle()
        assertNull(device.findObject(By.text(first.code)))
    }

    // --- nome lungo: la tessera resta toccabile e apre la sua carta ---

    @Test
    fun longNameTileOpensItsCard() {
        val longName = "Supermercati del Centro Commerciale Lombardia Nord $tag"
        val card = cards.add(name = longName, code = cards.newPrefix("WID") + "01")

        clickTile(card.name)

        waitForText(card.code)
    }

    // --- logo: con colore automatico la catena con logo lo mostra; con un colore scelto no ---

    @Test
    fun chainWithLogoShowsItsLogoUntilAColorIsChosen() {
        val card = addCard("Esselunga")
        // La descrizione del logo è quella della catena ("Esselunga"), non del nome della carta.
        val logo = context.getString(R.string.widget_logo_description, "Esselunga")
        waitForDescription(logo)

        runBlocking { appRepository().updateAppearance(card.id, card.name, TileColors.PALETTE[0], LogoChoice.Automatic) }

        waitForGoneDescription(logo)
    }

    // --- logo scelto: si vede con qualunque nome, e il widget dice il nome della catena del logo ---

    @Test
    fun chosenLogoShowsItsChainWhateverTheNameOfTheCard() {
        val card = addCard("Carta mia")
        runBlocking { appRepository().updateAppearance(card.id, card.name, TileColors.PALETTE[0], LogoChoice.Chain("esselunga")) }

        // Il nome della carta non è di una catena, ma il logo scelto vince; la descrizione è quella della catena.
        waitForDescription(context.getString(R.string.widget_logo_description, "Esselunga"))
    }

    // --- helper ---

    private fun addCard(label: String): Card =
        cards.add(name = "$label $tag", code = cards.newPrefix("WID") + "01")

    private fun string(id: Int): String = context.getString(id)

    /** Scorre l'elenco del widget con fling finché [text] è visibile. Il limite evita attese infinite. */
    private fun scrollUntilVisible(text: String) {
        val list = checkNotNull(device.wait(Until.findObject(By.scrollable(true)), TEST_TIMEOUT_MS)) { "Elenco del widget non trovato" }
        repeat(MAX_FLINGS) {
            if (device.hasObject(By.text(text))) return
            list.fling(Direction.DOWN)
            device.waitForIdle()
        }
        check(device.hasObject(By.text(text))) { "Carta non visibile scorrendo: $text" }
    }

    private fun waitForText(text: String) {
        check(device.wait(Until.hasObject(By.text(text)), TEST_TIMEOUT_MS) == true) { "Testo non comparso: $text" }
    }

    private fun waitForDescription(description: String) {
        check(device.wait(Until.hasObject(By.desc(description)), TEST_TIMEOUT_MS) == true) { "Descrizione non comparsa: $description" }
    }

    private fun waitForGoneDescription(description: String) {
        check(device.wait(Until.gone(By.desc(description)), TEST_TIMEOUT_MS) == true) { "Descrizione ancora presente: $description" }
    }

    private fun waitForGone(text: String) {
        check(device.wait(Until.gone(By.text(text)), TEST_TIMEOUT_MS) == true) { "Testo ancora presente: $text" }
    }

    private fun clickText(text: String) {
        waitForText(text)
        device.findObject(By.text(text)).click()
    }

    /** Tocca la tessera della carta [cardName], riconosciuta dalla sua descrizione. */
    private fun clickTile(cardName: String) {
        val description = context.getString(R.string.cards_open_description, cardName)
        check(device.wait(Until.hasObject(By.desc(description)), TEST_TIMEOUT_MS) == true) { "Tessera non trovata: $cardName" }
        device.findObject(By.desc(description)).click()
    }

    /** Tocca «+», riconosciuto dalla sua descrizione. */
    private fun clickAdd() {
        val description = string(R.string.widget_add_description)
        check(device.wait(Until.hasObject(By.desc(description)), TEST_TIMEOUT_MS) == true) { "Pulsante + non trovato" }
        device.findObject(By.desc(description)).click()
    }

    /** Attende che [condition] sia vera, controllandola di continuo fino al limite di tempo. */
    private fun waitUntil(message: String, condition: () -> Boolean) {
        val deadline = SystemClock.uptimeMillis() + TEST_TIMEOUT_MS
        while (!condition()) {
            check(SystemClock.uptimeMillis() < deadline) { message }
            device.waitForIdle()
            SystemClock.sleep(POLL_MS)
        }
    }

    /** Posizione della tessera di [cardName] sullo schermo: bordo superiore e sinistro. */
    private fun bounds(cardName: String): Rect {
        waitForText(cardName)
        return device.findObject(By.text(cardName)).visibleBounds
    }

    /**
     * Confronta due tessere in ordine di lettura: prima per riga (top), a parità di riga per colonna (left).
     * Negativo se [a] viene prima di [b], zero se sono nella stessa posizione, positivo altrimenti.
     * Il solo top non basta: due carte sulla stessa riga della griglia hanno lo stesso top.
     */
    private fun readingOrder(a: String, b: String): Int {
        val first = bounds(a)
        val second = bounds(b)
        return if (first.top != second.top) first.top.compareTo(second.top) else first.left.compareTo(second.left)
    }

    private companion object {
        const val HUNDRED = 100
        const val MAX_FLINGS = 60
        const val POLL_MS = 100L
    }
}
