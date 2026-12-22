package it.fido.app.domain

/** Logo da salvare quando una carta cambia nome. Kotlin puro. */
object LogoRename {

    /**
     * Scelta del logo dopo aver rinominato la carta da [oldName] a [newName]. [savedColor] e [current]
     * sono quelli di prima della modifica.
     *
     * Con [LogoChoice.Automatic], se la carta mostrava un logo e il nome nuovo non corrisponde a una
     * catena con logo, il logo mostrato diventa una scelta esplicita: non si perde. Se il nome nuovo
     * corrisponde a una catena, resta automatico. [LogoChoice.None] e [LogoChoice.Chain] non cambiano.
     */
    fun choiceAfterRename(oldName: String, newName: String, savedColor: Int?, current: LogoChoice): LogoChoice {
        if (current != LogoChoice.Automatic) return current
        val shown = TileLogos.keyOf(oldName, savedColor, LogoChoice.Automatic) ?: return current
        return if (TileLogos.keyOf(newName, null, LogoChoice.Automatic) != null) {
            LogoChoice.Automatic
        } else {
            LogoChoice.Chain(shown)
        }
    }
}
