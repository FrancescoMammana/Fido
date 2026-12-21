package it.fido.app

import android.os.ParcelFileDescriptor
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import it.fido.app.data.AddResult
import it.fido.app.data.NewCard
import it.fido.app.data.CardRepository
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.rules.TestRule
import org.junit.runner.Description
import org.junit.runners.model.Statement

/** Supporto condiviso dei test strumentali: attese e carte di prova. */

const val TEST_TIMEOUT_MS = 15_000L
const val TEST_POLL_MS = 100L

/** Parole che nell'uscita di un comando di shell indicano un errore (comando assente, uso sbagliato, rifiuto). */
private val SHELL_ERROR = Regex("Exception|Error|Failure|Unknown|Denied|not found|Usage", RegexOption.IGNORE_CASE)

/**
 * Esegue un comando di shell con i permessi della shell e ne restituisce tutta l'uscita.
 * La lettura va fino in fondo e il [ParcelFileDescriptor] viene chiuso: senza, il comando può
 * non essere terminato quando il test prosegue. Se l'uscita contiene un errore, il test fallisce con quel messaggio.
 */
fun shellCommand(command: String): String {
    val output = shellOutput(command)
    check(!SHELL_ERROR.containsMatchIn(output)) { "Comando '$command' fallito: ${output.trim()}" }
    return output
}

/** Come [shellCommand], ma senza controllare l'uscita: serve per la diagnostica dei test. */
fun shellOutput(command: String): String {
    val descriptor = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { it.bufferedReader().readText() }
}

/**
 * Diagnostica dei test: se il test fallisce, aggiunge al messaggio le righe di `dumpsys window`
 * su finestra con il focus (`mCurrentFocus`) e app in primo piano (`mFocusedApp`). Così il rapporto
 * del job dice quale finestra aveva il focus al momento del fallimento.
 */
class FocusDiagnosticRule : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            try {
                base.evaluate()
            } catch (errore: Throwable) {
                val messaggio = errore.message ?: errore.javaClass.simpleName
                throw AssertionError("$messaggio\n${focusDiagnosis()}", errore)
            }
        }
    }
}

/**
 * Chiude le finestre "Application Not Responding" prima di ogni test (issue 23): su emulatore lento
 * una finestra di errore di sistema prende il focus e il tasto Indietro non arriva all'app.
 * Non fa mai fallire un test: ogni errore della regola viene ignorato.
 */
class AnrDismissRule : TestRule {
    override fun apply(base: Statement, description: Description): Statement = object : Statement() {
        override fun evaluate() {
            runCatching { chiudiFinestreAnr() }
            base.evaluate()
        }
    }
}

private const val ANR_TITOLO = "Application Not Responding"
private const val ANR_TENTATIVI = 3
private const val ANR_ATTESA_MS = 3_000L

/**
 * Se `mCurrentFocus` è una finestra ANR, preme "Attendi" (`android:id/aerr_wait`) o, se il pulsante
 * non c'è, Indietro. Ripete fino a [ANR_TENTATIVI] volte e attende che il focus torni a una finestra normale.
 */
fun chiudiFinestreAnr() {
    val device = UiDevice.getInstance(InstrumentationRegistry.getInstrumentation())
    repeat(ANR_TENTATIVI) {
        if (!focoSuAnr()) return
        val attendi = device.findObject(By.res("android", "aerr_wait"))
        if (attendi != null) attendi.click() else device.pressBack()
        val fine = System.currentTimeMillis() + ANR_ATTESA_MS
        while (focoSuAnr() && System.currentTimeMillis() < fine) Thread.sleep(TEST_POLL_MS)
    }
}

/** Vero se la finestra con il focus è una finestra "Application Not Responding". */
private fun focoSuAnr(): Boolean = shellOutput("dumpsys window")
    .lineSequence()
    .any { "mCurrentFocus" in it && ANR_TITOLO in it }

/** Righe di `dumpsys window` che dicono chi ha il focus. Non lancia mai: in caso di errore lo scrive. */
fun focusDiagnosis(): String = runCatching {
    val righe = shellOutput("dumpsys window")
        .lineSequence()
        .filter { "mCurrentFocus" in it || "mFocusedApp" in it }
        .map { it.trim() }
        .toList()
    if (righe.isEmpty()) "Diagnostica del focus: nessuna riga mCurrentFocus o mFocusedApp"
    else "Diagnostica del focus:\n" + righe.joinToString("\n")
}.getOrElse { "Diagnostica del focus non disponibile: ${it.message}" }

/** Id dell'host di prova del widget: diverso da quello dell'app, che non ne usa. */
const val TEST_WIDGET_HOST_ID = 7103

/** Repository vero dell'app, lo stesso usato dalle schermate. */
fun appRepository(): CardRepository =
    (InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as FidoApplication).repository

/**
 * Attende che [matcher] trovi almeno un nodo. Se non c'è nessuna gerarchia Compose (per esempio
 * tra la chiusura di un'Activity e la ripresa dell'altra) è come non trovarlo: il ciclo continua
 * fino al timeout, poi fallisce.
 */
fun ComposeTestRule.waitForNode(matcher: SemanticsMatcher, timeoutMs: Long = TEST_TIMEOUT_MS) {
    waitUntilOrFail(timeoutMs, "Nodo non comparso in tempo: $matcher") {
        onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false).isNotEmpty()
    }
}

/** Attende che nessun nodo risponda a [matcher]. Senza gerarchie Compose il nodo non c'è. */
fun ComposeTestRule.waitUntilGone(matcher: SemanticsMatcher, timeoutMs: Long = TEST_TIMEOUT_MS) {
    waitUntilOrFail(timeoutMs, "Nodo ancora presente: $matcher") {
        onAllNodes(matcher).fetchSemanticsNodes(atLeastOneRootRequired = false).isEmpty()
    }
}

/** Attende che l'Activity [scenario] sia distrutta. */
fun ComposeTestRule.waitUntilClosed(scenario: ActivityScenario<*>, timeoutMs: Long = TEST_TIMEOUT_MS) {
    waitUntilOrFail(timeoutMs, "L'Activity non si è chiusa in tempo") {
        scenario.state == Lifecycle.State.DESTROYED
    }
}

/**
 * Fa avanzare il dispatcher di Compose del test finché [condition] è vera. Con un semplice
 * `waitUntil` lo stato delle coroutine (per esempio `produceState`) non viene consumato.
 */
private fun ComposeTestRule.waitUntilOrFail(timeoutMs: Long, message: String, condition: () -> Boolean) {
    val deadline = System.currentTimeMillis() + timeoutMs
    while (!condition()) {
        check(System.currentTimeMillis() < deadline) { message }
        waitForIdle()
        Thread.sleep(TEST_POLL_MS)
    }
}

/**
 * Carte di prova create dal test. Ogni carta viene ricordata per id e per prefisso di codice,
 * così [cleanUp] elimina solo quelle create dal test, mai quelle dell'utente.
 */
class TestCards(private val repository: CardRepository = appRepository()) {

    private val ids = mutableListOf<Long>()
    private val prefixes = mutableListOf<String>()

    /** Prefisso univoco per i codici di questo test. */
    fun newPrefix(label: String = "TST"): String =
        "$label-${UUID.randomUUID().toString().take(8)}-".also { prefixes += it }

    /** Crea una carta e la ricorda. Fallisce se il repository la rifiuta. */
    fun add(name: String, code: String, format: CodeFormat = CodeFormat.CODE_128): Card {
        val result = runBlocking { repository.add(name, code, format) }
        val card = (result as? AddResult.Added)?.card
            ?: throw AssertionError("Carta di test non creata: $result")
        ids += card.id
        return card
    }

    /**
     * Crea più carte (nome, codice) in un'unica transazione: una sola notifica al widget.
     * Le carte vengono ricordate come [add]. Fallisce se una voce viene rifiutata.
     */
    fun addMany(entries: List<Pair<String, String>>): List<Card> {
        val results = runBlocking {
            repository.addAll(entries.map { (name, code) -> NewCard(name, code, CodeFormat.CODE_128) })
        }
        val created = results.map { result ->
            (result as? AddResult.Added)?.card ?: throw AssertionError("Carta di test non creata: $result")
        }
        ids += created.map { it.id }
        return created
    }

    /** Elimina le carte ricordate e quelle con un prefisso registrato. */
    fun cleanUp() {
        runBlocking {
            repository.cards.first()
                .filter { it.id in ids || prefixes.any { prefix -> it.code.startsWith(prefix) } }
                .forEach { repository.delete(it.id) }
        }
        ids.clear()
        prefixes.clear()
    }
}
