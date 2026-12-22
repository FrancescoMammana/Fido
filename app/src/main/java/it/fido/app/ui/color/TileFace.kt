package it.fido.app.ui.color

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import it.fido.app.domain.LogoChoice
import it.fido.app.domain.TileColors
import it.fido.app.domain.TileLogos
import it.fido.app.ui.LogoResources
import it.fido.app.ui.logoTag

/**
 * Faccia della tessera, la stessa dell'anteprima e della schermata del codice. Con un logo (vedi
 * [TileLogos.keyOf]) è bianca con bordo, il logo al centro e il nome sotto; altrimenti del colore della
 * carta, con il nome al centro. Il nome è decorativo: lo legge già il titolo della schermata, quindi
 * non viene annunciato due volte. Il logo ha il tag [logoTag] per i test.
 *
 * @param selected colore scelto, `null` per l'automatico.
 * @param borderColor colore del bordo della tessera con logo: leggibile sul bianco in entrambi i temi.
 * @param emptyLabel testo mostrato se il nome è vuoto, senza logo.
 * @param showNameWithLogo con il logo, mostra anche il nome sotto; `false` quando il nome è già nel titolo
 *   della schermata, e il logo occupa tutta la tessera.
 */
@Composable
internal fun TileFace(
    name: String,
    selected: Int?,
    logo: LogoChoice,
    shape: Shape,
    borderColor: Color,
    nameStyle: TextStyle,
    logoNameStyle: TextStyle,
    emptyLabel: String,
    modifier: Modifier = Modifier,
    logoPadding: Dp = 24.dp,
    showNameWithLogo: Boolean = true,
) {
    val background = TileColors.backgroundOf(name, selected)
    val text = TileColors.textOf(name, selected)
    val logoKey = TileLogos.keyOf(name, selected, logo)
    val logoRes = logoKey?.let(LogoResources::drawableOf)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (logoRes != null) Color.White else Color(background))
            .then(if (logoRes != null) Modifier.border(1.dp, borderColor, shape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (logoKey != null && logoRes != null && !showNameWithLogo) {
            Image(
                painter = painterResource(logoRes),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = logoPadding, vertical = 16.dp)
                    .testTag(logoTag(logoKey)),
            )
        } else if (logoKey != null && logoRes != null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Image(
                    painter = painterResource(logoRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(horizontal = logoPadding)
                        .testTag(logoTag(logoKey)),
                )
                Text(
                    text = name,
                    color = Color(TileColors.DARK_TEXT),
                    style = logoNameStyle,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 16.dp).clearAndSetSemantics { },
                )
            }
        } else {
            Text(
                text = name.ifBlank { emptyLabel },
                color = Color(text),
                style = nameStyle,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 16.dp).clearAndSetSemantics { },
            )
        }
    }
}
