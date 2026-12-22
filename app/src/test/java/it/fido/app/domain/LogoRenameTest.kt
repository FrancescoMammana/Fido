package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class LogoRenameTest {

    private val red = 0xFFD7322C.toInt()

    @Test
    fun renamingAnAutomaticLogoToAGenericNameKeepsTheLogo() {
        val choice = LogoRename.choiceAfterRename("Esselunga", "Spesa mamma", null, LogoChoice.Automatic, null)

        assertEquals(LogoChoice.Chain("esselunga"), choice)
    }

    @Test
    fun renamingToAnotherChainFollowsTheNewChain() {
        val choice = LogoRename.choiceAfterRename("Esselunga", "Coop", null, LogoChoice.Automatic, null)

        assertEquals(LogoChoice.Automatic, choice)
        assertEquals("coop", TileLogos.keyOf("Coop", null, choice))
    }

    @Test
    fun explicitChoicesDoNotChange() {
        assertEquals(LogoChoice.None, LogoRename.choiceAfterRename("Esselunga", "Spesa", null, LogoChoice.None, null))
        assertEquals(
            LogoChoice.Chain("coop"),
            LogoRename.choiceAfterRename("Esselunga", "Spesa", null, LogoChoice.Chain("coop"), null),
        )
    }

    @Test
    fun cardWithoutLogoStaysAutomatic() {
        // Colore salvato: il logo automatico non si vedeva, quindi non c'è nulla da conservare.
        assertEquals(LogoChoice.Automatic, LogoRename.choiceAfterRename("Esselunga", "Spesa", red, LogoChoice.Automatic, null))
        // Nome senza catena: nessun logo prima, nessun logo dopo.
        assertEquals(LogoChoice.Automatic, LogoRename.choiceAfterRename("Palestra Sole", "Spesa", null, LogoChoice.Automatic, null))
    }

    @Test
    fun explicitColorChosenInTheSameEditWinsOverTheRename() {
        // Esselunga → Spesa con un colore scelto nella stessa modifica: il colore si vede, quindi il logo non resta.
        val red = 0xFFD7322C.toInt()

        assertEquals(LogoChoice.Automatic, LogoRename.choiceAfterRename("Esselunga", "Spesa", null, LogoChoice.Automatic, red))
    }

    @Test
    fun renameKeepsTheLogoWhenNoColorIsChosenInTheEdit() {
        assertEquals(
            LogoChoice.Chain("esselunga"),
            LogoRename.choiceAfterRename("Esselunga", "Spesa", null, LogoChoice.Automatic, null),
        )
    }
}
