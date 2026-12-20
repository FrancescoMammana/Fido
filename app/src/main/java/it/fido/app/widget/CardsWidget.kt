package it.fido.app.widget

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.provideContent
import kotlinx.coroutines.flow.first
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ColumnScope
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import it.fido.app.FidoApplication
import it.fido.app.MainActivity
import it.fido.app.R
import it.fido.app.domain.AvatarPalette
import it.fido.app.domain.Card
import it.fido.app.ui.add.AddChooserActivity
import it.fido.app.ui.code.CodeActivity
import it.fido.app.ui.delete.DeleteCardActivity

/**
 * Widget delle carte sulla schermata home. Elenco scorrevole: un tocco su una riga mostra il codice
 * subito, il cestino chiede la cancellazione, «Aggiungi» apre la scelta di aggiunta.
 *
 * Legge `repository.cards` in composizione, quindi si aggiorna anche senza la notifica di
 * `FidoApplication`. Ogni azione ha un intent con indirizzo distinto per carta.
 */
class CardsWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val repository = (context.applicationContext as FidoApplication).repository
        val states = widgetStates(repository.cards)
        // Il primo stato si legge prima della composizione: una sessione nuova non parte mai dal vuoto,
        // quindi il widget non lampeggia né perde la posizione di scorrimento.
        val initial = states.first()
        provideContent {
            val state by states.collectAsState(initial = initial)
            WidgetBody(state)
        }
    }
}

// Colori del widget, chiaro e scuro. Gli sfondi arrotondati sono drawable con la variante notturna.
private val TextPrimary = ColorProvider(day = Color(0xFF1C1B1F), night = Color(0xFFE6E1E5))
private val TextSecondary = ColorProvider(day = Color(0xFF49454F), night = Color(0xFFCAC4D0))
private val PillText = ColorProvider(day = Color.White, night = Color(0xFF1D1B20))
private val TrashTint = ColorProvider(day = Color(0xFF49454F), night = Color(0xFFCAC4D0))

@Composable
private fun WidgetBody(state: WidgetState) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_panel_bg))
            .padding(12.dp),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = context.getString(R.string.widget_title),
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            ActionPill(
                label = context.getString(R.string.widget_add),
                description = context.getString(R.string.widget_add_description),
                action = launch(AddChooserActivity.intent(context)),
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        when (state) {
            WidgetState.Empty -> Message(
                title = context.getString(R.string.widget_empty_title),
                message = context.getString(R.string.widget_empty_message),
            )
            WidgetState.Failed -> Column(
                modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = context.getString(R.string.widget_failed_message),
                    style = TextStyle(color = TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
                )
                Spacer(GlanceModifier.height(8.dp))
                ActionPill(
                    label = context.getString(R.string.widget_open_app),
                    description = context.getString(R.string.widget_open_app),
                    action = launch(Intent(context, MainActivity::class.java)),
                )
            }
            is WidgetState.Ready -> CardList(state.cards)
        }
    }
}

@Composable
private fun ActionPill(label: String, description: String, action: Action) {
    Box(
        modifier = GlanceModifier
            .height(48.dp)
            .padding(horizontal = 16.dp)
            .background(ImageProvider(R.drawable.widget_pill_bg))
            .clickable(action)
            .semantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = TextStyle(color = PillText, fontSize = 14.sp, fontWeight = FontWeight.Bold),
            maxLines = 1,
        )
    }
}

@Composable
private fun ColumnScope.Message(title: String, message: String) {
    Column(
        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = TextStyle(color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center),
        )
        Spacer(GlanceModifier.height(4.dp))
        Text(
            text = message,
            style = TextStyle(color = TextSecondary, fontSize = 13.sp, textAlign = TextAlign.Center),
        )
    }
}

@Composable
private fun ColumnScope.CardList(cards: List<Card>) {
    LazyColumn(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
        items(cards, { it.id }) { card ->
            CardRow(card)
        }
    }
}

/**
 * Riga di una carta: iniziale colorata, nome su una sola linea e cestino. Il tocco sulla riga
 * apre il codice; il cestino apre la conferma. Il padding sta nel contenitore esterno, così lo
 * sfondo arrotondato della riga non si allarga nello spazio tra una riga e l'altra.
 */
@Composable
private fun CardRow(card: Card) {
    val context = LocalContext.current
    Column(modifier = GlanceModifier.fillMaxWidth().padding(bottom = 8.dp)) {
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(56.dp)
                .background(ImageProvider(R.drawable.widget_row_bg))
                .clickable(launch(CodeActivity.intent(context, card.id)))
                .semantics {
                    contentDescription = context.getString(R.string.cards_open_description, card.name)
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(GlanceModifier.width(12.dp))
            CardAvatar(card.name)
            Spacer(GlanceModifier.width(12.dp))
            Text(
                text = card.name,
                modifier = GlanceModifier.defaultWeight(),
                style = TextStyle(color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                maxLines = 1,
            )
            Box(
                modifier = GlanceModifier
                    .size(48.dp)
                    .clickable(launch(DeleteCardActivity.intent(context, card.id)))
                    .semantics {
                        contentDescription = context.getString(R.string.cards_delete_description, card.name)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    provider = ImageProvider(R.drawable.ic_delete),
                    contentDescription = null,
                    modifier = GlanceModifier.size(24.dp),
                    colorFilter = ColorFilter.tint(TrashTint),
                )
            }
            Spacer(GlanceModifier.width(4.dp))
        }
    }
}

/** Cerchio con l'iniziale. Colore e iniziale vengono da [AvatarPalette], come nell'elenco. */
@Composable
private fun CardAvatar(name: String) {
    Box(
        modifier = GlanceModifier.size(40.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.widget_circle),
            contentDescription = null,
            modifier = GlanceModifier.size(40.dp),
            colorFilter = ColorFilter.tint(androidx.glance.unit.ColorProvider(Color(AvatarPalette.colorFor(name)))),
        )
        Text(
            text = AvatarPalette.initialOf(name),
            style = TextStyle(color = ColorProvider(day = Color.White, night = Color.White), fontSize = 16.sp, fontWeight = FontWeight.Bold),
        )
    }
}

/**
 * Azione che apre un'Activity dal widget. Il widget non è un'Activity: serve `FLAG_ACTIVITY_NEW_TASK`.
 */
private fun launch(intent: Intent): Action {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return actionStartActivity(intent)
}
