package it.fido.app.ui.add

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fido.app.R
import it.fido.app.ui.color.TileColorPicker
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.code.CodeRender
import it.fido.app.ui.code.rememberModuleLimit
import it.fido.app.ui.theme.FidoTheme

internal const val TAG_ADD_NAME = "add_nome"
internal const val TAG_ADD_CODE = "add_codice"
internal const val TAG_ADD_SAVE = "add_salva"
internal const val TAG_ADD_SAVE_ERROR = "add_errore_salvataggio"
internal const val TAG_ADD_PREVIEW = "add_anteprima"

/** Tag della voce del selettore per [format]; `null` è il codice a barre automatico. */
internal fun formatTag(format: CodeFormat?): String = "add_formato_${format?.name ?: "AUTO"}"

/**
 * Modulo di aggiunta manuale: nome, codice, formato, anteprima. Lo stato sta in [viewModel], quindi
 * sopravvive alla rotazione. Chiama [onSaved] quando la carta è salvata, anche se lo schermo è stato
 * ruotato nel frattempo: lo stato dice che il salvataggio è avvenuto.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddCardScreen(
    viewModel: AddCardViewModel,
    onClose: () -> Unit,
    onSaved: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val presentation = state.presentation()
    val nameFocus = remember { FocusRequester() }
    val codeFocus = remember { FocusRequester() }

    LaunchedEffect(state.saved) {
        if (state.saved) onSaved()
    }
    LaunchedEffect(viewModel) {
        viewModel.focusRequests.collect { field ->
            when (field) {
                AddCardField.NAME -> nameFocus.requestFocus()
                AddCardField.CODE -> codeFocus.requestFocus()
            }
        }
    }

    // L'anteprima vale solo se è stata calcolata per il codice attuale.
    val previewKey = AddCardViewModel.previewKeyOf(state)
    val previewRender = state.preview?.takeIf { it.key == previewKey }?.render
    val previewDescription = stringResource(R.string.add_preview_description)

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.add_title)) },
                navigationIcon = {
                    TextButton(onClick = onClose) { Text(stringResource(R.string.add_cancel)) }
                },
                // In alto, sempre visibile: la tastiera non lo copre.
                actions = {
                    TextButton(
                        onClick = viewModel::save,
                        enabled = !state.saving && !state.saved,
                        modifier = Modifier.testTag(TAG_ADD_SAVE),
                    ) {
                        Text(stringResource(R.string.add_save))
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            var nameHadFocus by rememberSaveable { mutableStateOf(false) }
            OutlinedTextField(
                value = state.input.name,
                onValueChange = viewModel::onNameChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(nameFocus)
                    .testTag(TAG_ADD_NAME)
                    .onFocusChanged { focus ->
                        if (focus.isFocused) {
                            nameHadFocus = true
                        } else if (nameHadFocus) {
                            nameHadFocus = false
                            viewModel.onNameFocusLost()
                        }
                    },
                label = { Text(stringResource(R.string.add_name_label)) },
                singleLine = true,
                isError = presentation.nameError != null,
                supportingText = presentation.nameError?.let { messageSupport(it, isError = true) },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(onNext = { codeFocus.requestFocus() }),
            )

            var codeHadFocus by rememberSaveable { mutableStateOf(false) }
            val codeMessage = presentation.codeError ?: presentation.codeWarning
            OutlinedTextField(
                value = state.input.code,
                onValueChange = viewModel::onCodeChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(codeFocus)
                    .testTag(TAG_ADD_CODE)
                    .onFocusChanged { focus ->
                        if (focus.isFocused) {
                            codeHadFocus = true
                        } else if (codeHadFocus) {
                            codeHadFocus = false
                            viewModel.onCodeFocusLost()
                        }
                    },
                label = { Text(stringResource(R.string.add_code_label)) },
                singleLine = true,
                isError = presentation.codeError != null,
                supportingText = codeMessage?.let { messageSupport(it, isError = presentation.codeError != null) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Ascii,
                    capitalization = KeyboardCapitalization.None,
                    autoCorrectEnabled = false,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { viewModel.save() }),
            )

            Text(
                text = stringResource(R.string.add_format_label),
                style = MaterialTheme.typography.titleSmall,
            )
            Column(Modifier.selectableGroup()) {
                state.formatChoices.forEach { format ->
                    FormatRow(
                        format = format,
                        selected = format == state.input.format,
                        onSelect = { viewModel.onFormatChange(format) },
                    )
                }
            }

            TileColorPicker(
                name = state.input.name,
                // Il colore che si salverà: la proposta dalla foto cede al logo di una catena riconosciuta.
                selected = AddCardForm.colorToSave(
                    state.input.name,
                    state.input.color,
                    state.photoColor,
                    state.colorChosen,
                ),
                photoColor = state.photoColor,
                onSelect = viewModel::onColorChange,
                onPhotoColor = viewModel::onPhotoColor,
                modifier = Modifier.padding(top = 4.dp),
            )

            if (previewKey != null) {
                // Il riquadro misura sé stesso: il codice si disegna con le sue dimensioni reali, 1:1.
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(if (previewKey.format.isQr) 220.dp else 130.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(Color.White)
                        .testTag(TAG_ADD_PREVIEW)
                        .semantics { contentDescription = previewDescription },
                    contentAlignment = Alignment.Center,
                ) {
                    val density = LocalDensity.current
                    val area = PreviewArea(
                        widthPx = with(density) { maxWidth.roundToPx() },
                        heightPx = with(density) { maxHeight.roundToPx() },
                        limit = rememberModuleLimit(),
                    )
                    LaunchedEffect(area) { viewModel.onPreviewArea(area) }
                    val image = (previewRender as? CodeRender.Ready)?.image
                    if (image != null) {
                        Image(
                            bitmap = image,
                            contentDescription = null,
                            filterQuality = FilterQuality.None,
                            modifier = Modifier.size(
                                width = with(density) { image.width.toDp() },
                                height = with(density) { image.height.toDp() },
                            ),
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.add_preview_number, previewKey.code),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }

            if (state.saveFailed) {
                Text(
                    text = AddCardMessages.SAVE_FAILED,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.testTag(TAG_ADD_SAVE_ERROR),
                )
            }
        }
    }
}

/** Una voce del selettore di formato: l'intera riga è il bersaglio del tocco. */
@Composable
private fun FormatRow(format: CodeFormat?, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .testTag(formatTag(format)),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null)
        Spacer(Modifier.width(14.dp))
        Text(text = AddCardMessages.formatLabel(format), style = MaterialTheme.typography.bodyLarge)
    }
}

/** Messaggio sotto un campo: errore in rosso, avviso in tono neutro. */
private fun messageSupport(text: String, isError: Boolean): @Composable () -> Unit = {
    Text(
        text = text,
        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
