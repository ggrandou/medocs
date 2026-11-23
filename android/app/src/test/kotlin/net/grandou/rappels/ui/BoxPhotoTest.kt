package net.grandou.rappels.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class BoxPhotoTest {
    @Test fun wordsAreAppended() {
        assertEquals("Pantoprazole", toggleWord("", "Pantoprazole"))
        assertEquals("Pantoprazole Viatris Santé", toggleWord("Pantoprazole", "Viatris Santé"))
    }

    @Test fun tappingAgainRemovesTheWord() {
        assertEquals("Viatris Santé", toggleWord("Pantoprazole Viatris Santé", "Pantoprazole"))
        assertEquals("Pantoprazole", toggleWord("Pantoprazole Viatris Santé", "Viatris Santé"))
        assertEquals("", toggleWord("Pantoprazole", "pantoprazole"))
    }
}
