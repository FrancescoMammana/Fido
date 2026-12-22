package it.fido.app.ui.add

import androidx.lifecycle.SavedStateHandle
import it.fido.app.data.CardRepository
import it.fido.app.data.FakeCardDao
import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import it.fido.app.ui.code.CodeRender
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AddCardViewModelTest {

    /** Il ViewModel usa `Dispatchers.Main`: lo si sostituisce con lo scheduler del test. */
    private fun vmTest(block: suspend TestScope.() -> Unit) {
        val dispatcher = StandardTestDispatcher()
        Dispatchers.setMain(dispatcher)
        try {
            runTest(dispatcher) { block() }
        } finally {
            Dispatchers.resetMain()
        }
    }

    private class Fixture(
        scope: TestScope,
        initial: AddCardInput = AddCardInput(),
        handle: SavedStateHandle = SavedStateHandle(),
    ) {
        val dao = FakeCardDao()
        val repository = CardRepository(dao)
        val rendered = mutableListOf<Card>()
        val viewModel = AddCardViewModel(
            repository = repository,
            saveScope = scope,
            initial = initial,
            previewDispatcher = StandardTestDispatcher(scope.testScheduler),
            renderPreview = { card, _ ->
                rendered += card
                CodeRender.Unavailable
            },
            handle = handle,
        )
    }

    private val validEan = AddCardInput(name = "Esselunga", code = "4006381333931", format = CodeFormat.EAN_13)

    @Test
    fun saveWithEmptyFormWritesNothingAndFocusesTheName() = vmTest {
        val fixture = Fixture(this)

        fixture.viewModel.save()
        advanceUntilIdle()

        assertTrue(fixture.dao.rows.isEmpty())
        assertEquals(AddCardField.NAME, fixture.viewModel.focusRequests.first())
        assertEquals("Inserisci il nome della carta", fixture.viewModel.state.value.presentation().nameError)
    }

    @Test
    fun wrongChecksumIsNotSavedAndFocusGoesToTheCode() = vmTest {
        val fixture = Fixture(this, AddCardInput(name = "Esselunga", code = "4006381333932", format = CodeFormat.EAN_13))

        fixture.viewModel.save()
        advanceUntilIdle()

        assertTrue(fixture.dao.rows.isEmpty())
        assertEquals(AddCardField.CODE, fixture.viewModel.focusRequests.first())
        assertEquals(
            "L'ultima cifra non torna: controlla il numero",
            fixture.viewModel.state.value.presentation().codeError,
        )
    }

    @Test
    fun doubleSaveWritesOnlyOnce() = vmTest {
        val fixture = Fixture(this, validEan)

        fixture.viewModel.save()
        fixture.viewModel.save()
        advanceUntilIdle()

        assertEquals(1, fixture.dao.insertCalls)
        assertEquals(1, fixture.dao.rows.size)
        assertTrue(fixture.viewModel.state.value.saved)
        assertFalse(fixture.viewModel.state.value.saving)
    }

    @Test
    fun duplicateNamesTheExistingCardAndTheErrorGoesAwayWhenTheCodeChanges() = vmTest {
        val fixture = Fixture(this, AddCardInput(name = "Altra", code = "AB-1", format = CodeFormat.CODE_128))
        fixture.repository.add("Coop", "AB-1", CodeFormat.CODE_128)

        fixture.viewModel.save()
        advanceUntilIdle()

        assertEquals("Coop", fixture.viewModel.state.value.duplicateName)
        assertEquals(
            "Questo codice è già salvato come «Coop»",
            fixture.viewModel.state.value.presentation().codeError,
        )
        assertEquals(AddCardField.CODE, fixture.viewModel.focusRequests.first())

        fixture.viewModel.onCodeChange("AB-2")
        advanceUntilIdle()

        assertNull(fixture.viewModel.state.value.duplicateName)
        assertNull(fixture.viewModel.state.value.presentation().codeError)
    }

    @Test
    fun errorsAppearOnlyAfterTheFieldIsLeft() = vmTest {
        val fixture = Fixture(this, AddCardInput(format = CodeFormat.EAN_13))

        fixture.viewModel.onCodeChange("123")
        advanceUntilIdle()
        assertNull(fixture.viewModel.state.value.presentation().codeError)

        fixture.viewModel.onCodeFocusLost()
        assertEquals(
            "Un codice EAN-13 ha 13 cifre, qui sono 3",
            fixture.viewModel.state.value.presentation().codeError,
        )
    }

    @Test
    fun automaticThirteenDigitsShowWarningAndAreSavedAsCode128() = vmTest {
        val fixture = Fixture(this, AddCardInput(name = "Esselunga"))

        fixture.viewModel.onCodeChange("4006381333932")
        advanceUntilIdle()
        assertEquals(
            "Sembra un EAN-13 con una cifra sbagliata: controlla il numero",
            fixture.viewModel.state.value.presentation().codeWarning,
        )

        fixture.viewModel.save()
        advanceUntilIdle()

        assertEquals("CODE_128", fixture.dao.rows.single().format)
    }

    @Test
    fun formatOutsideStandardChoicesIsOfferedAndKeptOnSave() = vmTest {
        val fixture = Fixture(this, AddCardInput(name = "Negozio", code = "ABC-1", format = CodeFormat.CODE_39))

        assertEquals(CodeFormat.CODE_39, fixture.viewModel.state.value.formatChoices.last())
        fixture.viewModel.save()
        advanceUntilIdle()

        assertEquals("CODE_39", fixture.dao.rows.single().format)
    }

    @Test
    fun pastedLineBreaksAreRemovedBeforeTheCodeIsStored() = vmTest {
        val fixture = Fixture(this, AddCardInput(name = "Esselunga", format = CodeFormat.EAN_13))

        fixture.viewModel.onCodeChange("4006\n381333931\r")
        advanceUntilIdle()

        assertEquals("4006381333931", fixture.viewModel.state.value.input.code)
    }

    @Test
    fun previewIsRenderedOnlyForTheFinalNormalizedCode() = vmTest {
        val fixture = Fixture(this, AddCardInput(name = "Esselunga", format = CodeFormat.EAN_13))

        fixture.viewModel.onCodeChange("4006")
        advanceTimeBy(10)
        fixture.viewModel.onCodeChange("4006 381 333931")
        advanceUntilIdle()

        assertEquals(listOf("4006381333931"), fixture.rendered.map { it.code })
        assertEquals(CodeFormat.EAN_13, fixture.rendered.single().format)
        assertEquals(PreviewKey("4006381333931", CodeFormat.EAN_13), fixture.viewModel.state.value.preview?.key)
    }

    @Test
    fun databaseErrorBecomesAMessageAndNothingIsSaved() = vmTest {
        val fixture = Fixture(this, validEan)
        fixture.dao.failOnInsertCall = 1

        fixture.viewModel.save()
        advanceUntilIdle()

        val state = fixture.viewModel.state.value
        assertTrue(state.saveFailed)
        assertFalse(state.saved)
        assertFalse(state.saving)
    }

    @Test
    fun savedValuesWinOverTheIntentAfterProcessDeath() = vmTest {
        val handle = SavedStateHandle(
            mapOf("name" to "Salvato", "code" to "ABC-1", "format" to "CODE_39"),
        )
        val fixture = Fixture(this, AddCardInput(name = "Intent", code = "4006381333931", format = CodeFormat.EAN_13), handle)

        val input = fixture.viewModel.state.value.input
        assertEquals(AddCardInput(name = "Salvato", code = "ABC-1", format = CodeFormat.CODE_39), input)
        assertEquals(CodeFormat.CODE_39, fixture.viewModel.state.value.formatChoices.last())
    }

    @Test
    fun savedAutomaticFormatWinsOverAnIntentFormat() = vmTest {
        val handle = SavedStateHandle(mapOf("name" to "Negozio", "code" to "4006381333931", "format" to null))
        val fixture = Fixture(this, AddCardInput(format = CodeFormat.QR), handle)

        assertNull(fixture.viewModel.state.value.input.format)
    }

    @Test
    fun scannedFormatStaysAvailableAfterRestoringAnotherChoice() {
        val handle = SavedStateHandle(mapOf("name" to "Negozio", "code" to "ABC", "format" to "QR"))

        val state = AddCardViewModel.initialState(AddCardInput(code = "ABC", format = CodeFormat.CODE_39), handle)

        assertEquals(CodeFormat.QR, state.input.format)
        assertEquals(listOf(null, CodeFormat.EAN_13, CodeFormat.CODE_128, CodeFormat.QR, CodeFormat.CODE_39), state.formatChoices)
    }

    @Test
    fun editsAreWrittenToTheHandle() = vmTest {
        val handle = SavedStateHandle()
        val fixture = Fixture(this, AddCardInput(), handle)

        fixture.viewModel.onNameChange("Coop")
        fixture.viewModel.onCodeChange("AB-7")
        fixture.viewModel.onFormatChange(CodeFormat.QR)
        advanceUntilIdle()

        assertEquals("Coop", handle.get<String>("name"))
        assertEquals("AB-7", handle.get<String>("code"))
        assertEquals("QR", handle.get<String>("format"))
    }

    @Test
    fun saveFinishesEvenWhenNobodyObservesAndALaterObserverSeesSaved() = vmTest {
        val fixture = Fixture(this, validEan)

        fixture.viewModel.save()
        advanceUntilIdle()

        // Nessun osservatore durante il salvataggio: il valore resta nello StateFlow.
        assertEquals(1, fixture.dao.rows.size)
        val seen = fixture.viewModel.state.first()
        assertTrue(seen.saved)
        assertFalse(seen.saving)
    }

    // --- colore della tessera ---

    @Test
    fun chosenColorIsSavedWithTheCard() = vmTest {
        val fixture = Fixture(this, validEan)
        val red = 0xFFD7322C.toInt()

        fixture.viewModel.onColorChange(red)
        fixture.viewModel.save()
        advanceUntilIdle()

        assertEquals(red, fixture.dao.rows.single().color)
    }

    @Test
    fun automaticColorIsSavedAsNull() = vmTest {
        val fixture = Fixture(this, validEan)

        fixture.viewModel.onColorChange(0xFF123456.toInt())
        fixture.viewModel.onColorChange(null)
        fixture.viewModel.save()
        advanceUntilIdle()

        assertNull(fixture.dao.rows.single().color)
    }

    @Test
    fun colorFromThePhotoIsOfferedAndChosen() = vmTest {
        val fixture = Fixture(this, validEan)
        val photo = 0xFF2E6A55.toInt()

        fixture.viewModel.onPhotoColor(photo)

        assertEquals(photo, fixture.viewModel.state.value.photoColor)
        assertEquals(photo, fixture.viewModel.state.value.input.color)
    }

    @Test
    fun colorFromTheIntentIsThePhotoColorAndIsChosen() {
        val photo = 0xFF2E6A55.toInt()
        val state = AddCardViewModel.initialState(validEan.copy(color = photo), SavedStateHandle())

        assertEquals(photo, state.input.color)
        assertEquals(photo, state.photoColor)
    }

    @Test
    fun savedColorChoiceWinsOverTheIntentAfterProcessDeath() = vmTest {
        val handle = SavedStateHandle()
        val first = Fixture(this, validEan.copy(color = 0xFF2E6A55.toInt()), handle)
        first.viewModel.onColorChange(null)

        val restored = AddCardViewModel.initialState(validEan.copy(color = 0xFF2E6A55.toInt()), handle)

        assertNull(restored.input.color)
        assertEquals(0xFF2E6A55.toInt(), restored.photoColor)
    }

    // --- colore dalla foto: solo una proposta ---

    @Test
    fun photoColorWithKnownChainIsSavedAsAutomaticSoTheLogoShows() = vmTest {
        val fixture = Fixture(this, validEan.copy(color = 0xFF2E6A55.toInt()))

        fixture.viewModel.save()
        advanceUntilIdle()

        assertNull(fixture.dao.rows.single().color)
    }

    @Test
    fun photoColorWithUnknownNameIsSaved() = vmTest {
        val photo = 0xFF2E6A55.toInt()
        val fixture = Fixture(this, validEan.copy(name = "Palestra Sole", color = photo))

        fixture.viewModel.save()
        advanceUntilIdle()

        assertEquals(photo, fixture.dao.rows.single().color)
    }

    @Test
    fun photoColorFollowsTheNameTypedAfterTheCapture() = vmTest {
        val photo = 0xFF2E6A55.toInt()
        val fixture = Fixture(this, validEan.copy(name = "", color = photo))

        fixture.viewModel.onNameChange("Esselunga")
        assertNull(AddCardForm.colorToSave(fixture.viewModel.state.value.input.name, photo, photo, false))
        fixture.viewModel.save()
        advanceUntilIdle()

        assertNull(fixture.dao.rows.single().color)
    }

    @Test
    fun colorTouchedByTheUserWinsOverTheLogo() = vmTest {
        val photo = 0xFF2E6A55.toInt()
        val fixture = Fixture(this, validEan.copy(color = photo))

        fixture.viewModel.onColorChange(photo)
        fixture.viewModel.save()
        advanceUntilIdle()

        assertEquals(photo, fixture.dao.rows.single().color)
    }

    @Test
    fun photoTakenInTheFormWinsOverTheLogo() = vmTest {
        val photo = 0xFF2E6A55.toInt()
        val fixture = Fixture(this, validEan)

        fixture.viewModel.onPhotoColor(photo)
        fixture.viewModel.save()
        advanceUntilIdle()

        assertEquals(photo, fixture.dao.rows.single().color)
    }

    @Test
    fun colorChoiceSurvivesProcessDeath() = vmTest {
        val photo = 0xFF2E6A55.toInt()
        val handle = SavedStateHandle()
        val first = Fixture(this, validEan.copy(color = photo), handle)
        first.viewModel.onColorChange(photo)

        val restored = AddCardViewModel.initialState(validEan.copy(color = photo), handle)

        assertTrue(restored.colorChosen)
    }
}
