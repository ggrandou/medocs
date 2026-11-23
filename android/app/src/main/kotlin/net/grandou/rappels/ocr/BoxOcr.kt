package net.grandou.rappels.ocr

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.media.ExifInterface
import android.util.Log
import net.grandou.rappels.BuildConfig
import com.googlecode.tesseract.android.TessBaseAPI
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads the text of a photographed box with Tesseract (offline). The photo is decoded at a reduced size,
 * rotated according to its EXIF orientation, and never leaves the phone.
 */
object BoxOcr {
    private const val LANGUAGE = "fra"
    private const val MAX_SIDE = 1600

    /** Likely product names found on the photo, best first; empty if nothing readable. */
    suspend fun productNames(context: Context, photo: File): List<String> = withContext(Dispatchers.Default) {
        val bitmap = decode(photo) ?: return@withContext emptyList()
        try {
            val lines = recognize(context.applicationContext, bitmap)
            if (BuildConfig.DEBUG) {
                Log.d("BoxOcr", "bitmap ${bitmap.width}x${bitmap.height}, ${lines.size} lines")
                lines.forEach { Log.d("BoxOcr", "line h=${it.height} conf=${it.confidence} '${it.text.trim()}'") }
            }
            BoxText.candidates(lines)
        } finally { bitmap.recycle() }
    }

    private fun recognize(context: Context, bitmap: Bitmap): List<OcrLine> {
        val dataDir = installLanguageData(context)
        val tess = TessBaseAPI()
        try {
            check(tess.init(dataDir.path, LANGUAGE)) { "Tesseract init failed" }
            tess.pageSegMode = TessBaseAPI.PageSegMode.PSM_AUTO
            tess.setImage(grayscale(bitmap)) // in colour, Tesseract's page analysis often misses large dark titles
            tess.utF8Text // runs the recognition; the iterator below reads its result
            val it = tess.resultIterator ?: return emptyList()
            val level = TessBaseAPI.PageIteratorLevel.RIL_TEXTLINE
            val lines = mutableListOf<OcrLine>()
            it.begin()
            do {
                val text = it.getUTF8Text(level) ?: continue
                val box = it.getBoundingRect(level)
                lines += OcrLine(text, box.height(), it.confidence(level), box.top)
            } while (it.next(level))
            it.delete()
            return lines
        } finally {
            tess.recycle()
        }
    }

    /** Tesseract reads its data from a real directory: copy `assets/tessdata` there once (per app version). */
    private fun installLanguageData(context: Context): File {
        val root = File(context.filesDir, "ocr")
        val file = File(root, "tessdata/$LANGUAGE.traineddata")
        val size = context.assets.openFd("tessdata/$LANGUAGE.traineddata").use { it.length }
        if (!file.exists() || file.length() != size) {
            file.parentFile!!.mkdirs()
            context.assets.open("tessdata/$LANGUAGE.traineddata").use { input -> file.outputStream().use { input.copyTo(it) } }
        }
        return root
    }

    private fun grayscale(source: Bitmap): Bitmap {
        val gray = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(ColorMatrix().apply { setSaturation(0f) }) }
        Canvas(gray).drawBitmap(source, 0f, 0f, paint)
        return gray
    }

    private fun decode(photo: File): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(photo.path, bounds)
        if (bounds.outWidth <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
        val raw = BitmapFactory.decodeFile(photo.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        val degrees = when (ExifInterface(photo.path).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> 0f
        }
        if (degrees == 0f) return raw
        val rotated = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, Matrix().apply { postRotate(degrees) }, true)
        if (rotated !== raw) raw.recycle()
        return rotated
    }
}
