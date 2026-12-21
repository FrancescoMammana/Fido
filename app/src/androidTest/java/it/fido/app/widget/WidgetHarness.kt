package it.fido.app.widget

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.os.Build
import android.view.Gravity
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import it.fido.app.TEST_POLL_MS
import it.fido.app.TEST_TIMEOUT_MS
import it.fido.app.TEST_WIDGET_HOST_ID

/**
 * Colloca il widget delle carte in un host vero: un [AppWidgetHost] con una [android.appwidget.AppWidgetHostView]
 * dentro un'Activity, come farebbe la home.
 *
 * L'Activity è [ComponentActivity] (già nel manifest di debug per i test Compose), così non serve dichiarare
 * componenti nuovi. Il collegamento richiede `BIND_APPWIDGET`:
 * - da API 29 la shell lo ottiene con `UiAutomation.adoptShellPermissionIdentity`, solo per il tempo del collegamento;
 * - sotto API 29 la shell non serve: si apre la finestra di sistema `ACTION_APPWIDGET_BIND`, come farebbe un utente,
 *   si spunta "Consenti sempre" e si conferma (issue 16).
 *
 * [hide] chiude l'host ma tiene il widget collegato (come la home quando l'utente se ne va);
 * [show] lo riapre; [release] libera anche l'id. Va chiamato in `@After`.
 */
class WidgetHarness {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val appWidgetManager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, TEST_WIDGET_HOST_ID)
    private val device = UiDevice.getInstance(instrumentation)

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var scenario: ActivityScenario<ComponentActivity>? = null

    /** Collega il widget e lo mostra nell'host. */
    fun place(): ActivityScenario<ComponentActivity> {
        val id = host.allocateAppWidgetId()
        val started = ActivityScenario.launch(ComponentActivity::class.java)
        scenario = started
        try {
            bindWidget(id, started)
        } catch (e: Throwable) {
            host.deleteAppWidgetId(id)
            throw e
        }
        appWidgetId = id
        started.onActivity { activity -> attachWidget(activity, id) }
        return started
    }

    /** Riapre l'host con il widget già collegato. */
    fun show(): ActivityScenario<ComponentActivity> {
        check(appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) { "Widget non collegato" }
        val started = ActivityScenario.launch(ComponentActivity::class.java)
        scenario = started
        started.onActivity { activity -> attachWidget(activity, appWidgetId) }
        return started
    }

    /** Chiude l'host e lascia il widget collegato. */
    fun hide() {
        scenario?.let { started ->
            started.onActivity { host.stopListening() }
            started.close()
        }
        scenario = null
    }

    /** Eseguito sul thread principale: crea la vista del widget e la mostra, con dimensioni vicine a 4x3 celle. */
    private fun attachWidget(activity: Activity, widgetId: Int) {
        val density = activity.resources.displayMetrics.density
        val info = appWidgetManager.getAppWidgetInfo(widgetId)
        val view = host.createView(activity, widgetId, info)
        host.startListening()
        val frame = FrameLayout(activity)
        frame.addView(
            view,
            FrameLayout.LayoutParams(
                (WIDGET_WIDTH_DP * density).toInt(),
                (WIDGET_HEIGHT_DP * density).toInt(),
                Gravity.TOP or Gravity.CENTER_HORIZONTAL,
            ).apply { topMargin = (TOP_MARGIN_DP * density).toInt() },
        )
        activity.setContentView(frame)
    }

    /** Collega il widget: con la shell da API 29, con la finestra di sistema prima. */
    private fun bindWidget(widgetId: Int, started: ActivityScenario<ComponentActivity>) {
        val provider = ComponentName(context, CardsWidgetReceiver::class.java)
        if (bindAllowed(widgetId, provider)) return
        check(Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            "Collegamento del widget non consentito con la shell. Pacchetto: ${context.packageName}, provider: $provider"
        }
        // Se la prima finestra chiude senza permesso, si ripete il giro una volta (issue 16, secondo giro).
        val attempts = mutableListOf<String>()
        repeat(WINDOW_ATTEMPTS) { attempt ->
            val wasChecked = bindThroughSystemWindow(started, widgetId, provider)
            if (bindAllowedWhenReady(widgetId, provider)) return
            attempts += "tentativo ${attempt + 1}: casella già spuntata=$wasChecked"
        }
        throw AssertionError(
            "Collegamento del widget ancora non consentito dopo la finestra di sistema " +
                "(${attempts.joinToString("; ")}). Pacchetto: ${context.packageName}, provider: $provider. " +
                foregroundDiagnostic(),
        )
    }

    /** Prova il collegamento con il permesso della shell (da API 29) o senza (prima). */
    private fun bindAllowed(widgetId: Int, provider: ComponentName): Boolean {
        val adopted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        val automation = instrumentation.uiAutomation
        if (adopted) automation.adoptShellPermissionIdentity(BIND_APPWIDGET)
        try {
            return appWidgetManager.bindAppWidgetIdIfAllowed(widgetId, provider)
        } finally {
            if (adopted) automation.dropShellPermissionIdentity()
        }
    }

    /** Dopo la finestra di sistema il permesso arriva con un attimo di ritardo: si ritenta fino al timeout. */
    private fun bindAllowedWhenReady(widgetId: Int, provider: ComponentName): Boolean {
        val deadline = System.currentTimeMillis() + TEST_TIMEOUT_MS
        while (true) {
            if (bindAllowed(widgetId, provider)) return true
            if (System.currentTimeMillis() >= deadline) return false
            Thread.sleep(TEST_POLL_MS)
        }
    }

    /**
     * Apre la finestra di sistema per il collegamento dall'Activity di prova (con `startActivityForResult`,
     * perché la finestra controlla il pacchetto chiamante), spunta "Consenti sempre" e conferma.
     * Gli elementi si cercano per id di risorsa, con attesa esplicita.
     */
    @Suppress("DEPRECATION")
    private fun bindThroughSystemWindow(
        started: ActivityScenario<ComponentActivity>,
        widgetId: Int,
        provider: ComponentName,
    ): Boolean {
        val intent = Intent(AppWidgetManager.ACTION_APPWIDGET_BIND)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            .putExtra(AppWidgetManager.EXTRA_APPWIDGET_PROVIDER, provider)
        started.onActivity { activity -> activity.startActivityForResult(intent, BIND_REQUEST_CODE) }

        // La finestra è in primo piano da com.android.settings, ma gli id della casella e del pulsante
        // appartengono al pacchetto 'android' (provato nella issue 16, API 26).
        val alwaysUse = device.wait(Until.findObject(By.res(ANDROID_PACKAGE, ID_ALWAYS_USE)), TEST_TIMEOUT_MS)
            ?: throw AssertionError(
                "La finestra di sistema per il collegamento del widget non è comparsa " +
                    "(manca la casella '$ID_ALWAYS_USE' in $ANDROID_PACKAGE). ${foregroundDiagnostic()}",
            )
        val wasChecked = alwaysUse.isChecked
        if (!wasChecked) alwaysUse.click()

        val confirm = device.wait(Until.findObject(By.res(ANDROID_PACKAGE, ID_BUTTON1)), TEST_TIMEOUT_MS)
            ?: throw AssertionError(
                "Pulsante di conferma '$ID_BUTTON1' non trovato nella finestra di collegamento del widget. " +
                    foregroundDiagnostic(),
            )
        confirm.click()
        check(device.wait(Until.gone(By.res(ANDROID_PACKAGE, ID_ALWAYS_USE)), TEST_TIMEOUT_MS)) {
            "La finestra di collegamento del widget non si è chiusa dopo la conferma. ${foregroundDiagnostic()}"
        }
        return wasChecked
    }

    /** Solo al fallimento: pacchetto in primo piano e id degli elementi visibili, accorciati. */
    private fun foregroundDiagnostic(): String {
        val pkg = device.currentPackageName ?: return "Pacchetto in primo piano: sconosciuto."
        val ids = device.findObjects(By.pkg(pkg))
            .mapNotNull { it.resourceName }
            .distinct()
            .take(DIAGNOSTIC_ITEMS)
            .joinToString()
            .take(DIAGNOSTIC_CHARS)
        return "Pacchetto in primo piano: $pkg; id visibili: [$ids]."
    }

    /** Chiude l'host e libera l'id del widget. Sicuro da chiamare più volte. */
    fun release() {
        hide()
        if (appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID) {
            host.deleteAppWidgetId(appWidgetId)
            appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
        }
    }

    private companion object {
        const val BIND_APPWIDGET = "android.permission.BIND_APPWIDGET"
        const val BIND_REQUEST_CODE = 0x1601
        const val ANDROID_PACKAGE = "android"
        const val ID_ALWAYS_USE = "alwaysUse"
        const val ID_BUTTON1 = "button1"
        const val WIDGET_WIDTH_DP = 300
        const val WIDGET_HEIGHT_DP = 260
        const val TOP_MARGIN_DP = 32
        const val WINDOW_ATTEMPTS = 2
        const val DIAGNOSTIC_ITEMS = 20
        const val DIAGNOSTIC_CHARS = 400
    }
}
