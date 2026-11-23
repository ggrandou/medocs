package net.grandou.rappels.ocr

/** A word read on a photo: its text, its box in the photo's pixels and the OCR confidence (0–100). */
data class OcrWord(val text: String, val left: Int, val top: Int, val right: Int, val bottom: Int, val confidence: Float) {
    val width get() = right - left
    val height get() = bottom - top
}

/** Keeps the words of a photographed box that are worth offering: OCR also reads logos, textures and QR codes as noise. */
object BoxText {
    private const val MIN_CONFIDENCE = 35f
    private const val SURE_CONFIDENCE = 70f

    fun usableWords(raw: List<OcrWord>): List<OcrWord> =
        raw.map { it.copy(text = clean(it.text)) }.filter { isUsable(it) }

    /** Drops the stray punctuation OCR often glues around a word ("Santé,", "|Voie"). */
    internal fun clean(raw: String): String = raw.trim().trim { !it.isLetterOrDigit() }

    /** A lone character is only trusted when the OCR is sure of it. */
    private fun isUsable(word: OcrWord): Boolean =
        word.text.isNotEmpty() && word.width > 0 && word.height > 0 && word.confidence >= MIN_CONFIDENCE &&
            (word.text.length >= 2 || word.confidence >= SURE_CONFIDENCE)
}
