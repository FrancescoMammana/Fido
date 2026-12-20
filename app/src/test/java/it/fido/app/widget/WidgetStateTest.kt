package it.fido.app.widget

import it.fido.app.domain.Card
import it.fido.app.domain.CodeFormat
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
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
    fun readingCardsEmitsReadyWithoutAnyLoadingState() = runTest {
        val states = widgetStates(flow { emit(listOf(card)) }).toList()
        assertEquals(listOf(WidgetState.Ready(listOf(card))), states)
    }

    @Test
    fun emptyDatabaseEmitsEmpty() = runTest {
        val states = widgetStates(flow { emit(emptyList()) }).toList()
        assertEquals(listOf(WidgetState.Empty), states)
    }

    @Test
    fun errorThenSuccessGoesFailedThenReady() = runTest {
        var reads = 0
        val source = flow {
            reads++
            if (reads == 1) throw IllegalStateException("database non leggibile")
            emit(listOf(card))
        }
        val states = widgetStates(source, retryDelayMs = 1_000).toList()
        assertEquals(listOf(WidgetState.Failed, WidgetState.Ready(listOf(card))), states)
        assertEquals(2, reads)
    }

    @Test
    fun persistentErrorStopsAfterTheLimitWithoutLoopingForever() = runTest {
        var reads = 0
        val source = flow<List<Card>> {
            reads++
            throw IllegalStateException("database non leggibile")
        }
        val states = widgetStates(source, retries = 3, retryDelayMs = 1_000).toList()
        // Una lettura iniziale più tre tentativi: quattro volte Failed, poi il flusso si chiude.
        assertEquals(List(4) { WidgetState.Failed }, states)
        assertEquals(4, reads)
    }

    @Test
    fun retryWaitsBetweenAttempts() = runTest {
        val source = flow<List<Card>> { throw IllegalStateException("x") }
        val before = testScheduler.currentTime
        widgetStates(source, retries = 2, retryDelayMs = 2_000).toList()
        // Due attese tra tre letture.
        assertEquals(4_000L, testScheduler.currentTime - before)
    }

    @Test
    fun cancellationIsNotSwallowedAsFailure() = runTest {
        val source: Flow<List<Card>> = flow { throw CancellationException("annullato") }
        var cancelled = false
        try {
            widgetStates(source).toList()
        } catch (e: CancellationException) {
            cancelled = true
        }
        assertTrue(cancelled)
    }
}
