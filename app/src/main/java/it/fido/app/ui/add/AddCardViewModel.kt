package it.fido.app.ui.add

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import it.fido.app.data.AddResult
import it.fido.app.barcode.CodeBitmap
import it.fido.app.data.CardRepository
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.code.CodeRender
import it.fido.app.ui.code.renderCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Area in cui disegnare l'anteprima: dimensioni in pixel del riquadro e massimi per modulo
 * ricavati dal dispositivo. Il bitmap dipende da tutti e tre.
 */
internal data class PreviewArea(val widthPx: Int, val heightPx: Int, val limit: CodeBitmap.ModuleLimit) {
    companion object {
        const val MAX_WIDTH_PX = 1000
        const val MAX_HEIGHT_PX = 400

        /** Area iniziale, prima che il modulo misuri il riquadro vero. */
        val DEFAULT = PreviewArea(MAX_WIDTH_PX, MAX_HEIGHT_PX, CodeBitmap.moduleLimit(420f, 420f, 420))
    }
}

/**
 * Chiave di un'anteprima: il codice normalizzato, il formato reale con cui viene disegnato e
 * l'area disponibile.
 */
internal data class PreviewKey(val code: String, val format: CodeFormat, val area: PreviewArea = PreviewArea.DEFAULT)

/** Anteprima calcolata per [key]. Vale solo se la chiave coincide ancora con quella attuale. */
internal data class PreviewResult(val key: PreviewKey, val render: CodeRender)

/**
 * Stato del modulo. [saving] e [saved] regolano il salvataggio; [submitAttempted] e i
 * «blurred» decidono quali errori mostrare (mai su campi non ancora toccati).
 */
internal data class AddCardUiState(
    val input: AddCardInput,
    val formatChoices: List<CodeFormat?>,
    val nameBlurred: Boolean = false,
    val codeBlurred: Boolean = false,
    val submitAttempted: Boolean = false,
    val duplicateName: String? = null,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val saveFailed: Boolean = false,
    val preview: PreviewResult? = null,
    /** Colore letto da una foto della carta, proposto tra le scelte. */
    val photoColor: Int? = null,
    /** Vero se l'utente ha scelto un colore; il colore della foto all'inizio è solo una proposta. */
    val colorChosen: Boolean = false,
    /** Area disponibile per l'anteprima, misurata dalla schermata. */
    val previewArea: PreviewArea = PreviewArea.DEFAULT,
)

/** Testi degli errori da mostrare accanto ai campi, `null` se non vanno mostrati. */
internal data class AddCardPresentation(
    val nameError: String?,
    val codeError: String?,
    val codeWarning: String?,
)

/** Decide cosa mostrare: errori solo dopo un tentativo di salvataggio o dopo aver lasciato il campo. */
internal fun AddCardUiState.presentation(): AddCardPresentation {
    val check = AddCardForm.check(input)
    val nameShown = submitAttempted || nameBlurred
    val codeShown = submitAttempted || codeBlurred
    val codeError = when {
        duplicateName != null -> AddCardMessages.duplicate(duplicateName)
        codeShown && check.codeError != null -> AddCardMessages.codeError(check.codeError, check.resolvedFormat, check.normalizedCode)
        else -> null
    }
    return AddCardPresentation(
        nameError = if (check.nameError && nameShown) AddCardMessages.NAME_EMPTY else null,
        codeError = codeError,
        // L'avviso non blocca il salvataggio: compare subito, perché segue la digitazione.
        codeWarning = if (check.checksumWarning && codeError == null) AddCardMessages.CHECKSUM_WARNING else null,
    )
}

/**
 * Stato e salvataggio del modulo di aggiunta. Vive nel ViewModel: sopravvive alla rotazione.
 *
 * Il salvataggio gira in [saveScope] (in produzione l'ambito dell'applicazione): una rotazione o
 * la chiusura dell'Activity non lo interrompono. L'anteprima si calcola fuori dal main thread,
 * con debounce; una richiesta vecchia viene annullata da `mapLatest` quando ne arriva una nuova.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
internal class AddCardViewModel(
    private val repository: CardRepository,
    private val saveScope: CoroutineScope,
    initial: AddCardInput = AddCardInput(),
    private val previewDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val renderPreview: suspend (Card, PreviewArea) -> CodeRender = { card, area ->
        renderCode(card, area.widthPx, area.heightPx, area.limit)
    },
    /**
     * Valori di nome, codice e formato. Il sistema li conserva se chiude il processo mentre
     * l'utente è in un'altra app: quando sono presenti hanno la precedenza sull'intent.
     */
    private val handle: SavedStateHandle = SavedStateHandle(),
) : ViewModel() {

    private val _state = MutableStateFlow(initialState(initial, handle))
    val state: StateFlow<AddCardUiState> = _state.asStateFlow()

    private val focusChannel = Channel<AddCardField>(Channel.CONFLATED)

    /** Campo da portare in primo piano dopo un salvataggio rifiutato. */
    val focusRequests: Flow<AddCardField> = focusChannel.receiveAsFlow()

    init {
        viewModelScope.launch {
            _state
                .map { previewKeyOf(it) }
                .distinctUntilChanged()
                .debounce(PREVIEW_DEBOUNCE_MS)
                .mapLatest { key ->
                    key?.let { PreviewResult(it, renderFor(it)) }
                }
                .collect { result -> _state.update { it.copy(preview = result) } }
        }
    }

    fun onNameChange(value: String) {
        edit { it.copy(input = it.input.copy(name = value), saveFailed = false) }
    }

    fun onCodeChange(raw: String) {
        edit {
            it.copy(
                input = it.input.copy(code = AddCardForm.cleanCodeInput(raw)),
                duplicateName = null,
                saveFailed = false,
            )
        }
    }

    fun onFormatChange(format: CodeFormat?) {
        edit { it.copy(input = it.input.copy(format = format), duplicateName = null, saveFailed = false) }
    }

    /** Area disponibile per l'anteprima, misurata dalla schermata. Cambia solo se cambia il riquadro. */
    fun onPreviewArea(area: PreviewArea) {
        _state.update { if (it.previewArea == area) it else it.copy(previewArea = area) }
    }

    /** Colore della tessera scelto dall'utente; `null` torna all'automatico. */
    fun onColorChange(color: Int?) {
        edit { it.copy(input = it.input.copy(color = color), colorChosen = true) }
    }

    /** Colore letto da una foto nel modulo: diventa una scelta dell'utente. */
    fun onPhotoColor(color: Int) {
        edit { it.copy(input = it.input.copy(color = color), photoColor = color, colorChosen = true) }
    }

    /** Aggiorna lo stato e copia nel [handle] nome, codice, formato e colori. */
    private fun edit(transform: (AddCardUiState) -> AddCardUiState) {
        _state.update(transform)
        val state = _state.value
        val input = state.input
        handle[KEY_NAME] = input.name
        handle[KEY_CODE] = input.code
        handle[KEY_FORMAT] = input.format?.name
        handle[KEY_COLOR] = input.color
        handle[KEY_PHOTO_COLOR] = state.photoColor
        handle[KEY_COLOR_CHOSEN] = state.colorChosen
    }

    fun onNameFocusLost() {
        _state.update { it.copy(nameBlurred = true) }
    }

    fun onCodeFocusLost() {
        _state.update { it.copy(codeBlurred = true) }
    }

    /**
     * Salva la carta. Con un errore non scrive nulla, mostra gli errori e porta il focus sul primo
     * campo sbagliato. Un secondo tocco mentre si salva (o dopo il salvataggio) viene ignorato.
     */
    fun save() {
        val current = _state.value
        if (current.saving || current.saved) return
        val check = AddCardForm.check(current.input)
        if (!check.isValid) {
            _state.update { it.copy(submitAttempted = true) }
            check.firstInvalid?.let { focusChannel.trySend(it) }
            return
        }
        // Stato «in salvataggio» impostato subito, sul main thread: il secondo tocco lo trova già.
        _state.update { it.copy(submitAttempted = true, saving = true, saveFailed = false, duplicateName = null) }
        val input = current.input
        val color = AddCardForm.colorToSave(input.name, input.color, current.photoColor, current.colorChosen)
        saveScope.launch {
            val outcome: AddResult? = try {
                repository.add(input.name, input.code, input.format, color)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            when (outcome) {
                is AddResult.Added -> _state.update { it.copy(saving = false, saved = true) }
                is AddResult.Duplicate -> {
                    _state.update { it.copy(saving = false, duplicateName = outcome.existing.name) }
                    focusChannel.trySend(AddCardField.CODE)
                }
                null, is AddResult.InvalidName, is AddResult.InvalidCode ->
                    _state.update { it.copy(saving = false, saveFailed = true) }
            }
        }
    }

    private suspend fun renderFor(key: PreviewKey): CodeRender = withContext(previewDispatcher) {
        renderPreview(Card(id = 0, name = "", code = key.code, format = key.format), key.area)
    }

    companion object {
        const val PREVIEW_DEBOUNCE_MS = 150L

        private const val KEY_NAME = "name"
        private const val KEY_CODE = "code"
        private const val KEY_FORMAT = "format"
        private const val KEY_COLOR = "color"
        private const val KEY_PHOTO_COLOR = "photo_color"
        private const val KEY_COLOR_CHOSEN = "color_chosen"

        /** Stato iniziale: i valori salvati prevalgono su quelli dell'intent. */
        internal fun initialState(initial: AddCardInput, handle: SavedStateHandle): AddCardUiState {
            val name = handle.get<String>(KEY_NAME) ?: initial.name
            val code = AddCardForm.cleanCodeInput(handle.get<String>(KEY_CODE) ?: initial.code)
            val format = if (handle.contains(KEY_FORMAT)) {
                handle.get<String>(KEY_FORMAT)?.let { CodeFormat.valueOf(it) }
            } else {
                initial.format
            }
            // Il colore arrivato con l'intent viene da una foto: è anche la scelta «Dalla foto».
            val color = if (handle.contains(KEY_COLOR)) handle.get<Int>(KEY_COLOR) else initial.color
            val photoColor = if (handle.contains(KEY_PHOTO_COLOR)) handle.get<Int>(KEY_PHOTO_COLOR) else initial.color
            val colorChosen = handle.get<Boolean>(KEY_COLOR_CHOSEN) == true
            val input = AddCardInput(name = name, code = code, format = format, color = color)
            // Il formato letto dalla fotocamera resta tra le scelte anche se l'utente ne aveva scelto un altro.
            val choices = (AddCardForm.formatChoices(initial.format) + AddCardForm.formatChoices(format)).distinct()
            return AddCardUiState(
                input = input,
                formatChoices = choices,
                photoColor = photoColor,
                colorChosen = colorChosen,
            )
        }

        /** Anteprima solo per un codice valido: niente da disegnare altrimenti. */
        internal fun previewKeyOf(state: AddCardUiState): PreviewKey? {
            val check = AddCardForm.check(state.input)
            return if (check.codeError == null) {
                PreviewKey(check.normalizedCode, check.resolvedFormat, state.previewArea)
            } else {
                null
            }
        }
    }
}
