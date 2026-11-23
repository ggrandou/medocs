package net.grandou.rappels.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class BoxTextTest {
    private fun word(text: String, confidence: Float = 90f) = OcrWord(text, 0, 0, 100, 40, confidence)

    @Test fun punctuationAroundAWordIsDropped() {
        val words = BoxText.usableWords(listOf(word("Santé,"), word("|Voie"), word("gastro-résistants"), word("(40)")))
        assertEquals(listOf("Santé", "Voie", "gastro-résistants", "40"), words.map { it.text })
    }

    @Test fun lowConfidenceAndEmptyWordsAreDropped() {
        val words = BoxText.usableWords(listOf(word("Pantoprazole", 92f), word("VIATRIS", 20f), word("| _ |", 80f), word("", 95f)))
        assertEquals(listOf("Pantoprazole"), words.map { it.text })
    }

    @Test fun aSingleCharacterNeedsHighConfidence() {
        val words = BoxText.usableWords(listOf(word("A", 50f), word("B", 85f), word("mg", 50f)))
        assertEquals(listOf("B", "mg"), words.map { it.text })
    }

    @Test fun emptyBoxesAreDropped() {
        assertEquals(emptyList<OcrWord>(), BoxText.usableWords(listOf(OcrWord("Mot", 10, 10, 10, 30, 90f))))
    }
}
