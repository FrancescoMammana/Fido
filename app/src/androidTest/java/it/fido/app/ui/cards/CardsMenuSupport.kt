package it.fido.app.ui.cards

import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick

/** Apre il menu «Altre azioni» e tocca la voce con [itemTag]. */
internal fun ComposeTestRule.openCardsMenuItem(itemTag: String) {
    onNodeWithTag(TAG_CARDS_MENU).performClick()
    onNodeWithTag(itemTag).performClick()
}
