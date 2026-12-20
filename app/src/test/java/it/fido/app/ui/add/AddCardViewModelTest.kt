package it.fido.app.ui.add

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

    private class Fixture(scope: TestScope, initial: AddCardInput = AddCardInput()) {
        val dao = FakeCardDao()
        val repository = CardRepository(dao)
        val rendered = mutableListOf<Card>()
        val viewModel = AddCardViewModel(
            repository = repository,
            saveScope = scope,
            initial = initial,
            previewDispatcher = StandardTestDispatcher(scope.testScheduler),
            renderPreview = { card ->
                rendered += card
                CodeRender.Unavailable
            },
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
}
