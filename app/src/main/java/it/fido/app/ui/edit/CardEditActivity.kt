package it.fido.app.ui.edit

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fido.app.FidoApplication
import it.fido.app.R
import it.fido.app.domain.BrandCatalog
import it.fido.app.domain.Card
import it.fido.app.domain.LogoChoice
import it.fido.app.domain.LogoRename
import it.fido.app.domain.TileLogos
import it.fido.app.ui.LogoResources
import it.fido.app.ui.color.TileColorPicker
import it.fido.app.ui.color.TilePreview
import it.fido.app.ui.theme.FidoTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

/**
 * Modifica di una carta già salvata: nome, logo e colore, dalla schermata del codice. «Salva» scrive
 * tutto in una volta e chiude; il widget si aggiorna. Annullando non cambia nulla. Se la carta non
 * esiste più la schermata si chiude.
 */
class CardEditActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as FidoApplication
        val cardId = intent.getLongExtra(EXTRA_CARD_ID, NO_CARD_ID)

        setContent {
            FidoTheme {
                val cards by app.repository.cards.collectAsStateWithLifecycle<List<Card>?>(initialValue = null)
                val card = cards?.firstOrNull { it.id == cardId }
                LaunchedEffect(cards, card) {
                    if (cards != null && card == null) finish()
                }
                if (card != null) EditScreen(app, card)
            }
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun EditScreen(app: FidoApplication, card: Card) {
        // Modifiche in corso: partono dalla carta salvata e sopravvivono alla rotazione.
        var name by rememberSaveable(card.id) { mutableStateOf(card.name) }
        var chosen by rememberSaveable(card.id) { mutableStateOf(card.color) }
        var photoColor by rememberSaveable(card.id) { mutableStateOf<Int?>(null) }
        // Finché l'utente non tocca il logo vale la regola della rinomina (vedi LogoRename), che si ricalcola
        // a ogni modifica del nome: anteprima e salvataggio dicono sempre la stessa cosa.
        var logoTouched by rememberSaveable(card.id) { mutableStateOf(false) }
        var logoStored by rememberSaveable(card.id) { mutableStateOf(card.logo.toStored()) }
        var logoOpen by rememberSaveable { mutableStateOf(false) }

        val logo = if (logoTouched) {
            LogoChoice.fromStored(logoStored)
        } else {
            LogoRename.choiceAfterRename(card.name, name, card.color, card.logo, chosen)
        }
        val canSave = name.isNotBlank()

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.edit_title)) },
                    navigationIcon = {
                        TextButton(onClick = ::finish) { Text(stringResource(R.string.edit_cancel)) }
                    },
                    actions = {
                        TextButton(
                            onClick = {
                                save(app, card.id, name, chosen, logo)
                                finish()
                            },
                            enabled = canSave,
                            modifier = Modifier.testTag(TAG_SAVE),
                        ) {
                            Text(stringResource(R.string.edit_save))
                        }
                    },
                )
            },
        ) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                TilePreview(name = name, selected = chosen, logo = logo)

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    modifier = Modifier.fillMaxWidth().testTag(TAG_NAME),
                    label = { Text(stringResource(R.string.edit_name_label)) },
                    singleLine = true,
                    isError = !canSave,
                    supportingText = { if (!canSave) Text(stringResource(R.string.edit_name_empty)) },
                )

                LogoRow(
                    name = name,
                    chosen = chosen,
                    logo = logo,
                    onOpen = { logoOpen = true },
                )
                if (TileLogos.hiddenByColor(name, chosen, logo)) {
                    Text(
                        text = stringResource(R.string.edit_logo_hidden_by_color),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(TAG_LOGO_HIDDEN),
                    )
                }

                TileColorPicker(
                    name = name,
                    selected = chosen,
                    photoColor = photoColor,
                    logo = logo,
                    onSelect = { chosen = it },
                    onPhotoColor = {
                        photoColor = it
                        chosen = it
                    },
                    showPreview = false,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (logo is LogoChoice.Chain) {
                    Text(
                        text = stringResource(R.string.edit_color_hidden_by_logo),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(TAG_COLOR_NOTE),
                    )
                }
            }
        }

        if (logoOpen) {
            LogoPickerDialog(
                current = logo,
                onPick = { picked ->
                    logoStored = picked.toStored()
                    logoTouched = true
                    logoOpen = false
                },
                onDismiss = { logoOpen = false },
            )
        }
    }

    /** Riga del logo: mostra la scelta attuale e apre l'elenco. */
    @Composable
    private fun LogoRow(name: String, chosen: Int?, logo: LogoChoice, onOpen: () -> Unit) {
        val logoRes = TileLogos.keyOf(name, chosen, logo)?.let(LogoResources::drawableOf)
        val brandName = when (logo) {
            is LogoChoice.Chain -> BrandCatalog.brandForLogo(logo.key)?.name
            else -> null
        }
        val label = when (logo) {
            LogoChoice.Automatic -> {
                val automatic = TileLogos.automaticBrandName(name)
                if (automatic != null) stringResource(R.string.edit_logo_automatic_brand, automatic) else stringResource(R.string.edit_logo_automatic)
            }
            LogoChoice.None -> stringResource(R.string.edit_logo_none)
            is LogoChoice.Chain -> brandName ?: stringResource(R.string.edit_logo_none)
        }
        val description = stringResource(R.string.edit_logo_description, label)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(text = stringResource(R.string.edit_logo_label), style = MaterialTheme.typography.titleSmall)
            OutlinedButton(
                onClick = onOpen,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(TAG_LOGO)
                    .semantics { contentDescription = description },
            ) {
                if (logoRes != null) {
                    Box(
                        modifier = Modifier
                            .size(width = 52.dp, height = 34.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color.White)
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(6.dp))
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
                Text(
                    text = label,
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Start,
                )
            }
        }
    }

    /** Nell'ambito dell'applicazione: il salvataggio finisce anche se la schermata si chiude. */
    private fun save(app: FidoApplication, cardId: Long, name: String, color: Int?, logo: LogoChoice) {
        app.applicationScope.launch {
            try {
                app.repository.updateAppearance(cardId, name, color, logo)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // La carta resta com'era: nessun dato perso.
            }
        }
    }

    companion object {
        const val TAG_SAVE = "modifica_salva"
        const val TAG_NAME = "modifica_nome"
        const val TAG_LOGO = "modifica_logo"
        const val TAG_COLOR_NOTE = "modifica_nota_colore"
        const val TAG_LOGO_HIDDEN = "modifica_logo_nascosto"
        private const val EXTRA_CARD_ID = "card_id"
        private const val NO_CARD_ID = -1L

        /** Intent per la carta [cardId], con un indirizzo proprio per carta. */
        fun intent(context: Context, cardId: Long): Intent =
            Intent(context, CardEditActivity::class.java)
                .setData("fido://edit/$cardId".toUri())
                .putExtra(EXTRA_CARD_ID, cardId)
    }
}
