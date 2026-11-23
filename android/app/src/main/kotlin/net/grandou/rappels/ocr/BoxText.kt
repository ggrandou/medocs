package net.grandou.rappels.ocr

/** A line of text read on a photo, with the height of its box in pixels and the OCR confidence (0–100). */
data class OcrLine(val text: String, val height: Int, val confidence: Float, val top: Int = 0)

/**
 * Picks the lines of a photographed box that are most likely to be the product name.
 * On packaging, the name is the text with the tallest letters; small print (laboratory, legal notices) comes last.
 */
object BoxText {
    private const val MIN_CONFIDENCE = 40f
    private const val MIN_LETTERS = 3

    fun candidates(lines: List<OcrLine>, max: Int = 5): List<String> =
        mergeStacked(lines.asSequence()
            .filter { it.confidence >= MIN_CONFIDENCE }
            .map { it.copy(text = clean(it.text)) }
            .filter { isPlausible(it.text) }
            .toList())
            .asSequence()
            .sortedByDescending { it.height }
            .map { it.text }
            .distinctBy { it.lowercase() }
            .take(max)
            .toList()

    /**
     * Joins consecutive lines of about the same letter height that sit right under each other: a name set on two
     * lines ("MINI" / "FILETS") is one name.
     */
    internal fun mergeStacked(lines: List<OcrLine>): List<OcrLine> {
        val merged = mutableListOf<OcrLine>()
        for (line in lines.sortedBy { it.top }) {
            val prev = merged.lastOrNull()
            val similar = prev != null && line.height * 4 >= prev.height * 3 && line.height * 3 <= prev.height * 4
            val adjacent = prev != null && line.top - (prev.top + prev.height) <= prev.height / 2
            if (prev != null && similar && adjacent) {
                merged[merged.lastIndex] = prev.copy(
                    text = prev.text + " " + line.text, height = line.top + line.height - prev.top,
                    confidence = minOf(prev.confidence, line.confidence),
                )
            } else merged += line
        }
        return merged
    }

    /** Collapses spaces and drops the stray punctuation OCR often adds around a line. */
    internal fun clean(raw: String): String =
        raw.replace(Regex("\\s+"), " ").trim().trim { !it.isLetterOrDigit() && it != ')' && it != '%' }

    private fun isPlausible(text: String): Boolean {
        val letters = text.count { it.isLetter() }
        return letters >= MIN_LETTERS && letters * 10 >= text.length * 6
    }
}
