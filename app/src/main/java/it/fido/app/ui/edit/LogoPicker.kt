package it.fido.app.ui.edit

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import it.fido.app.R
import it.fido.app.domain.BrandCatalog
import it.fido.app.domain.LogoChoice
import it.fido.app.ui.LogoResources

internal const val TAG_LOGO_DIALOG = "logo_finestra"
internal const val TAG_LOGO_SEARCH = "logo_cerca"

/** Tag di una voce dell'elenco dei loghi: automatico, nessun logo, o la catena con la sua chiave. */
internal fun logoOptionTag(choice: LogoChoice): String = when (choice) {
    LogoChoice.Automatic -> "logo_scelta_automatico"
    LogoChoice.None -> "logo_scelta_nessuno"
    is LogoChoice.Chain -> "logo_scelta_${choice.key}"
}

/**
 * Elenco per scegliere il logo: «Automatico», «Nessun logo» e tutte le catene con logo in ordine
 * alfabetico, ciascuna con il suo logo e il nome. Il campo in alto filtra le catene. L'elenco è pigro
 * e la scelta attuale è selezionata. Scegliendo una voce si chiama [onPick] con la nuova scelta.
 */
@Composable
internal fun LogoPickerDialog(
    current: LogoChoice,
    onPick: (LogoChoice) -> Unit,
    onDismiss: () -> Unit,
) {
    var query by rememberSaveable { mutableStateOf("") }
    val brands = remember(query) { BrandCatalog.search(query) }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag(TAG_LOGO_DIALOG),
        title = { Text(stringResource(R.string.logo_dialog_title)) },
        text = {
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().testTag(TAG_LOGO_SEARCH),
                    label = { Text(stringResource(R.string.logo_search_label)) },
                    singleLine = true,
                )
                LazyColumn(Modifier.fillMaxWidth().height(360.dp)) {
                    item(key = "automatico") {
                        LogoOption(
                            title = stringResource(R.string.edit_logo_automatic),
                            logoRes = null,
                            selected = current == LogoChoice.Automatic,
                            onSelect = { onPick(LogoChoice.Automatic) },
                            tag = logoOptionTag(LogoChoice.Automatic),
                        )
                    }
                    item(key = "nessuno") {
                        LogoOption(
                            title = stringResource(R.string.edit_logo_none),
                            logoRes = null,
                            selected = current == LogoChoice.None,
                            onSelect = { onPick(LogoChoice.None) },
                            tag = logoOptionTag(LogoChoice.None),
                        )
                    }
                    items(brands, key = { it.logo ?: it.name }) { brand ->
                        val key = checkNotNull(brand.logo)
                        val choice = LogoChoice.Chain(key)
                        LogoOption(
                            title = brand.name,
                            logoRes = LogoResources.drawableOf(key),
                            selected = current == choice,
                            onSelect = { onPick(choice) },
                            tag = logoOptionTag(choice),
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.logo_close)) }
        },
    )
}

/** Una voce dell'elenco: bersaglio di almeno 56 dp, con il logo a sinistra del nome quando c'è. */
@Composable
private fun LogoOption(
    title: String,
    logoRes: Int?,
    selected: Boolean,
    onSelect: () -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(8.dp))
        if (logoRes != null) {
            val shape = RoundedCornerShape(6.dp)
            Box(
                modifier = Modifier
                    .size(width = 52.dp, height = 34.dp)
                    .clip(shape)
                    .background(Color.White)
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, shape)
                    // Il nome accanto è già letto: il logo non va letto due volte.
                    .clearAndSetSemantics { },
                contentAlignment = Alignment.Center,
            ) {
                Image(
                    painter = painterResource(logoRes),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize().padding(4.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
        }
        Text(text = title, maxLines = 2)
    }
}
