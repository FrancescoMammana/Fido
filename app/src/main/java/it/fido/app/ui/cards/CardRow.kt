package it.fido.app.ui.cards

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import it.fido.app.R
import it.fido.app.domain.Card
import it.fido.app.domain.TileColors
import it.fido.app.domain.TileLogos
import it.fido.app.ui.LogoResources
import it.fido.app.ui.logoTag

/**
 * Riga dell'elenco. Il tocco sulla riga apre il codice; il cestino chiede la cancellazione; la
 * maniglia a destra, trascinata, sposta la carta ([dragHandle] la rende trascinabile).
 * Tutte le aree sono di almeno 48 dp e hanno una descrizione diversa per ogni carta.
 */
@Composable
internal fun CardRow(
    card: Card,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    dragHandle: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.cards_open_description, card.name),
                onClick = onOpen,
            )
            .padding(start = 16.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
            .testTag(TAG_CARD_ROW),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CardTileThumbnail(card = card)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = card.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = card.code,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        IconButton(onClick = onDelete) {
            Icon(
                painter = painterResource(R.drawable.ic_delete),
                contentDescription = stringResource(R.string.cards_delete_description, card.name),
            )
        }
        Box(
            modifier = dragHandle
                .size(48.dp)
                .testTag(TAG_CARD_DRAG),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_drag),
                // Per chi usa un lettore dello schermo lo spostamento è nelle azioni della riga.
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * Piccola tessera nel colore della carta, come il widget: con un logo, bianca con il logo al posto
 * dell'iniziale (bordo sottile per staccarla dallo sfondo).
 */
@Composable
internal fun CardTileThumbnail(card: Card) {
    val shape = RoundedCornerShape(6.dp)
    val logoKey = TileLogos.keyOf(card)
    val logo = logoKey?.let(LogoResources::drawableOf)
    if (logo != null) {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 34.dp)
                .clip(shape)
                .background(Color.White)
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                // Il nome è già letto dalla riga: il logo non va letto due volte.
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Image(
                painter = painterResource(logo),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .testTag(logoTag(logoKey)),
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(width = 52.dp, height = 34.dp)
                .clip(shape)
                .background(Color(TileColors.backgroundOf(card)))
                // Il nome è già letto dalla riga: l'iniziale non va letta due volte.
                .clearAndSetSemantics { },
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = TileColors.initialOf(card.name),
                color = Color(TileColors.textOf(card)),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

internal const val TAG_CARD_ROW = "card_row"
internal const val TAG_CARD_DRAG = "card_drag"
