package it.fido.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class CardLinksTest {

    @Test
    fun codeAndDeleteLinksHaveTheFixedShape() {
        assertEquals("fido://card/7/code", CardLinks.codeLink(7))
        assertEquals("fido://card/7/delete", CardLinks.deleteLink(7))
    }

    @Test
    fun everyCardGetsItsOwnLink() {
        val links = (1L..100L).flatMap { listOf(CardLinks.codeLink(it), CardLinks.deleteLink(it)) }
        assertEquals(links.size, links.toSet().size)
    }

    @Test
    fun codeAndDeleteOfTheSameCardDiffer() {
        assertNotEquals(CardLinks.codeLink(3), CardLinks.deleteLink(3))
    }
}
