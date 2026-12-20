package it.fido.app.widget

import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetStateTest {

    private val card = Card(id = 1, name = "Esselunga", code = "1234567890", format = CodeFormat.CODE_128)

    @Test
    fun noCardsMeansEmptyAndCardsMeanReady() {
        assertEquals(WidgetState.Empty, widgetStateOf(emptyList()))
        assertEquals(WidgetState.Ready(listOf(card)), widgetStateOf(listOf(card)))
    }

    @Test
    fun firstStateIsLoadingBeforeAnyCardIsRead() = runBlocking {
        val states = widgetStates(flow { emit(listOf(card)) }).toList()
        assertEquals(WidgetState.Loading, states.first())
    }

    @Test
    fun readingCardsEndsInReady() = runBlocking {
        val states = widgetStates(flow { emit(listOf(card)) }).toList()
        assertEquals(listOf(WidgetState.Loading, WidgetState.Ready(listOf(card))), states)
    }

    @Test
    fun emptyDatabaseEndsInEmptyNotInLoading() = runBlocking {
        val states = widgetStates(flow { emit(emptyList()) }).toList()
        assertEquals(listOf(WidgetState.Loading, WidgetState.Empty), states)
    }

    @Test
    fun readErrorShowsFailedInsteadOfStayingLoading() = runBlocking {
        val states = widgetStates(failing()).toList()
        assertEquals(listOf(WidgetState.Loading, WidgetState.Failed), states)
    }

    @Test
    fun cancellationIsNotSwallowedAsFailure() = runBlocking {
        val flow = widgetStates(flow<List<Card>> { throw CancellationException("annullato") })
        var cancelled = false
        try {
            flow.first { it is WidgetState.Failed }
        } catch (e: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }

    private fun failing(): Flow<List<Card>> = flow { throw IllegalStateException("database non leggibile") }
}
