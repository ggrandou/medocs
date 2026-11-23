package net.grandou.rappels.ocr

import org.junit.Assert.assertEquals
import org.junit.Test

class BoxTextTest {
    @Test fun tallestLettersComeFirst() {
        val lines = listOf(
            OcrLine("Laboratoire Exemple", 20, 90f),
            OcrLine("DOLIPRANE 500 mg", 80, 85f),
            OcrLine("Boîte de 16 comprimés", 35, 88f),
        )
        assertEquals(listOf("DOLIPRANE 500 mg", "Boîte de 16 comprimés", "Laboratoire Exemple"), BoxText.candidates(lines))
    }

    @Test fun noiseIsDropped() {
        val lines = listOf(
            OcrLine("|| ~ 1 2", 90, 80f),       // too few letters
            OcrLine("Vitamine D", 70, 20f),    // low confidence
            OcrLine("  - Spray nasal. ", 60, 75f),
        )
        assertEquals(listOf("Spray nasal"), BoxText.candidates(lines))
    }

    @Test fun duplicatesAndLimit() {
        val lines = (1..8).map { OcrLine("Produit $it", 100 - it, 90f, top = it * 1000) } + OcrLine("PRODUIT 1", 10, 90f, top = 20000)
        val result = BoxText.candidates(lines, max = 3)
        assertEquals(listOf("Produit 1", "Produit 2", "Produit 3"), result)
    }

    @Test fun stackedLinesOfSameSizeAreOneName() {
        val lines = listOf(
            OcrLine("MINI", 90, 90f, top = 100),
            OcrLine("FILETS", 95, 90f, top = 210),
            OcrLine("EN SAUCE - IN SAUS", 40, 90f, top = 330),
            OcrLine("Sélection aux Poissons", 45, 90f, top = 900),
        )
        assertEquals(listOf("MINI FILETS", "Sélection aux Poissons", "EN SAUCE - IN SAUS"), BoxText.candidates(lines))
    }
}
