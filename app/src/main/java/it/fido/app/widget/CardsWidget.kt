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
import androidx.glance.appwidget.lazy.GridCells
import androidx.glance.appwidget.lazy.LazyVerticalGrid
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
import androidx.glance.layout.ContentScale
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.semantics.contentDescription
import androidx.glance.semantics.semantics
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as FixedColorProvider
import it.fido.app.FidoApplication
import it.fido.app.MainActivity
import it.fido.app.R
import it.fido.app.domain.BrandCatalog
import it.fido.app.domain.Card
import it.fido.app.domain.TileColors
import it.fido.app.domain.TileLogos
import it.fido.app.ui.LogoResources
import it.fido.app.ui.add.AddChooserActivity
import it.fido.app.ui.code.CodeActivity

/**
 * Widget delle carte sulla schermata home. Griglia scorrevole di tessere colorate, due per riga,
 * nell'ordine scelto dall'utente: un tocco su una tessera mostra il codice subito, «+» apre la scelta
 * di aggiunta. La cancellazione si fa dalla schermata del codice.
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

/** Altezza di una tessera: proporzione simile a una carta, con due tessere per riga. */
private val TileHeight = 84.dp

@Composable
private fun WidgetBody(state: WidgetState) {
    val context = LocalContext.current
    Column(
        modifier = GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_panel_bg))
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(modifier = GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = context.getString(R.string.widget_title),
                modifier = GlanceModifier.defaultWeight().padding(start = 6.dp),
                style = TextStyle(color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                maxLines = 1,
            )
            AddButton(action = launch(AddChooserActivity.intent(context)))
        }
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
            is WidgetState.Ready -> CardGrid(state.cards)
        }
    }
}

/** Pulsante «+» da 48 dp, con la descrizione per chi usa un lettore dello schermo. */
@Composable
private fun AddButton(action: Action) {
    val context = LocalContext.current
    Box(
        modifier = GlanceModifier
            .size(48.dp)
            .clickable(action)
            .semantics { contentDescription = context.getString(R.string.widget_add_description) },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            provider = ImageProvider(R.drawable.ic_add),
            contentDescription = null,
            modifier = GlanceModifier.size(24.dp),
            colorFilter = ColorFilter.tint(TextPrimary),
        )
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
private fun ColumnScope.CardGrid(cards: List<Card>) {
    LazyVerticalGrid(
        gridCells = GridCells.Fixed(2),
        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
    ) {
        items(cards, { it.id }) { card ->
            CardTile(card)
        }
    }
}

/**
 * Tessera di una carta: colore della carta (salvato, dal catalogo o automatico) e nome al centro.
 * Con un logo (colore automatico, catena con logo) la tessera è bianca, con il logo sopra e il nome sotto.
 * Il tocco apre il codice. Il margine sta nel contenitore esterno, così la tessera colorata non
 * si allarga nello spazio tra una tessera e l'altra.
 */
@Composable
private fun CardTile(card: Card) {
    val context = LocalContext.current
    val logoKey = TileLogos.keyOf(card)
    val logo = logoKey?.let(LogoResources::drawableOf)
    val text = if (logo != null) Color(TileColors.DARK_TEXT) else Color(TileColors.textOf(card))
    // Il logo è della catena che si vede: la descrizione usa il nome di quella, non quello della carta.
    val brandName = logoKey?.let { BrandCatalog.brandForLogo(it)?.name } ?: card.name
    Box(modifier = GlanceModifier.fillMaxWidth().padding(4.dp)) {
        Box(
            modifier = GlanceModifier
                .fillMaxWidth()
                .height(TileHeight)
                .clickable(launch(CodeActivity.intent(context, card.id)))
                .semantics {
                    contentDescription = context.getString(R.string.cards_open_description, card.name)
                },
            contentAlignment = Alignment.Center,
        ) {
            if (logo != null) {
                // Bianca con bordo, senza tinta: il bordo la distingue dallo sfondo bianco del widget.
                Image(
                    provider = ImageProvider(R.drawable.widget_tile_logo),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxWidth().height(TileHeight),
                )
            } else {
                Image(
                    provider = ImageProvider(R.drawable.widget_tile),
                    contentDescription = null,
                    modifier = GlanceModifier.fillMaxWidth().height(TileHeight),
                    colorFilter = ColorFilter.tint(FixedColorProvider(Color(TileColors.backgroundOf(card)))),
                )
            }
            if (logo != null) {
                Column(
                    modifier = GlanceModifier.fillMaxSize().padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(
                        provider = ImageProvider(logo),
                        contentDescription = context.getString(R.string.widget_logo_description, brandName),
                        contentScale = ContentScale.Fit,
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight().padding(horizontal = 12.dp),
                    )
                    Text(
                        text = card.name,
                        modifier = GlanceModifier.padding(horizontal = 10.dp),
                        style = TextStyle(
                            color = FixedColorProvider(text),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center,
                        ),
                        maxLines = 1,
                    )
                }
            } else {
                Text(
                    text = card.name,
                    modifier = GlanceModifier.padding(horizontal = 10.dp),
                    style = TextStyle(
                        color = FixedColorProvider(text),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    ),
                    maxLines = 2,
                )
            }
        }
    }
}

/**
 * Azione che apre un'Activity dal widget. Il widget non è un'Activity: serve `FLAG_ACTIVITY_NEW_TASK`.
 */
private fun launch(intent: Intent): Action {
    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return actionStartActivity(intent)
}
