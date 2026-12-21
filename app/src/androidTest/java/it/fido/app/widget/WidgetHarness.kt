package it.fido.app.widget

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.os.Build
import android.view.Gravity
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import it.fido.app.TEST_WIDGET_HOST_ID
import it.fido.app.shellCommand
import it.fido.app.shellOutput

/**
 * Colloca il widget delle carte in un host vero: un [AppWidgetHost] con una [android.appwidget.AppWidgetHostView]
 * dentro un'Activity, come farebbe la home.
 *
 * L'Activity è [ComponentActivity] (già nel manifest di debug per i test Compose), così non serve dichiarare
 * componenti nuovi. Il collegamento richiede `BIND_APPWIDGET`, che la shell ottiene con
 * `UiAutomation.adoptShellPermissionIdentity`: lo si tiene solo per il tempo del collegamento.
 *
 * [hide] chiude l'host ma tiene il widget collegato (come la home quando l'utente se ne va);
 * [show] lo riapre; [release] libera anche l'id. Va chiamato in `@After`.
 */
class WidgetHarness {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val context = instrumentation.targetContext
    private val appWidgetManager = AppWidgetManager.getInstance(context)
    private val host = AppWidgetHost(context, TEST_WIDGET_HOST_ID)

    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var scenario: ActivityScenario<ComponentActivity>? = null

    /** Collega il widget e lo mostra nell'host. */
    fun place(): ActivityScenario<ComponentActivity> {
        appWidgetId = allocateAndBind()
        return show()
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

    private fun allocateAndBind(): Int {
        // Da API 29 la shell si adotta per il collegamento; prima il permesso si concede con `appwidget grantbind`.
        val automation = instrumentation.uiAutomation
        val adopted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q
        if (adopted) automation.adoptShellPermissionIdentity(BIND_APPWIDGET)
        try {
            val id = host.allocateAppWidgetId()
            // Il permesso va al pacchetto che ospita il widget (l'app), come da issue 16.
            // Con 2>&1 anche l'errore di stderr torna nell'uscita, che altrimenti UiAutomation scarta.
            val grant = if (adopted) "" else shellCommand("cmd appwidget grantbind --package ${context.packageName} --user current 2>&1")
            val provider = ComponentName(context, CardsWidgetReceiver::class.java)
            if (!appWidgetManager.bindAppWidgetIdIfAllowed(id, provider)) {
                // Diagnostica (issue 16): uscita del comando di concessione e i comandi appwidget disponibili.
                val service = shellOutput("service check appwidget 2>&1").trim()
                val help = shellOutput("cmd appwidget help 2>&1").take(DIAGNOSTIC_CHARS)
                host.deleteAppWidgetId(id)
                throw AssertionError(
                    "Collegamento del widget non consentito. grantbind: '${grant.trim()}'. " +
                        "Servizio: '${service}'. Comandi appwidget: '$help'. Pacchetto: ${context.packageName}, provider: $provider",
                )
            }
            return id
        } finally {
            if (adopted) automation.dropShellPermissionIdentity()
        }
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
        const val WIDGET_WIDTH_DP = 300
        const val WIDGET_HEIGHT_DP = 260
        const val TOP_MARGIN_DP = 32
        const val DIAGNOSTIC_CHARS = 400
    }
}
