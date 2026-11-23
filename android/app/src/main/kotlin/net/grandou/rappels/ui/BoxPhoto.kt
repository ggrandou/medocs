package net.grandou.rappels.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import java.io.File
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.launch
import net.grandou.rappels.BuildConfig
import net.grandou.rappels.R
import net.grandou.rappels.ocr.BoxOcr
import net.grandou.rappels.ocr.OcrWord

/**
 * "Photographier la boîte": the system camera takes a photo (no CAMERA permission), the OCR reads it on the phone,
 * and the photo is shown full screen with a frame on every word, to touch the ones that make up the name.
 * The photo file is deleted right after reading; the picture only lives in memory while it is shown.
 */
@Composable
fun BoxPhotoButton(onName: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reading by remember { mutableStateOf(false) }
    var scan by remember { mutableStateOf<BoxOcr.Scan?>(null) }
    var message by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<File?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val photo = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (!taken) { photo.delete(); return@rememberLauncherForActivityResult }
        reading = true
        message = null
        scope.launch {
            val result = try { BoxOcr.scan(context, photo) } catch (e: Exception) { android.util.Log.e("BoxOcr", "OCR failed", e); null } finally { if (!BuildConfig.DEBUG) photo.delete() }
            if (result == null || result.words.isEmpty()) {
                result?.bitmap?.recycle()
                message = "Aucun texte lisible. Réessayez de plus près et bien éclairé, ou saisissez le nom."
            } else scan = result
            reading = false
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                val photo = File(File(context.cacheDir, "photos").apply { mkdirs() }, "box.jpg")
                pending = photo
                try {
                    camera.launch(FileProvider.getUriForFile(context, "${context.packageName}.photos", photo))
                } catch (e: ActivityNotFoundException) {
                    pending = null
                    message = "Aucune application photo n'est disponible."
                }
            },
            enabled = !reading, modifier = Modifier.fillMaxWidth(),
        ) {
            if (reading) {
                CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                Text("  Lecture de la photo…")
            } else {
                Icon(painterResource(R.drawable.ic_camera), contentDescription = null, Modifier.size(18.dp))
                Text("  Photographier la boîte")
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }

    scan?.let { s ->
        DisposableEffect(s) { onDispose { s.bitmap.recycle() } }
        WordPicker(s, onDone = { onName(it); scan = null }, onCancel = { scan = null })
    }
}

/** Full-screen photo with a frame on each word; touching words builds the name in the order touched. */
@Composable
private fun WordPicker(scan: BoxOcr.Scan, onDone: (String) -> Unit, onCancel: () -> Unit) {
    var selection by remember { mutableStateOf(emptyList<Int>()) }
    val name = selection.joinToString(" ") { scan.words[it].text }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
            Column {
                Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onCancel) { Icon(painterResource(R.drawable.ic_close), contentDescription = "Fermer") }
                    Text("Touchez les mots du nom", style = MaterialTheme.typography.titleMedium)
                }
                Text(
                    name.ifEmpty { "Pincez pour zoomer sur un petit texte." },
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (name.isEmpty()) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                PhotoWords(
                    scan, selection, Modifier.weight(1f).fillMaxWidth(),
                    onToggle = { i -> selection = if (i in selection) selection - i else selection + i },
                )
                Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { selection = emptyList() }, enabled = selection.isNotEmpty()) { Text("Effacer") }
                    Button(onClick = { onDone(name) }, enabled = selection.isNotEmpty(), modifier = Modifier.weight(1f)) {
                        Text("Utiliser ce nom")
                    }
                }
            }
        }
    }
}

/** The photo, fitted in its area, that can be zoomed and moved, with a touchable frame on each word. */
@Composable
private fun PhotoWords(scan: BoxOcr.Scan, selection: List<Int>, modifier: Modifier, onToggle: (Int) -> Unit) {
    val image = remember(scan) { scan.bitmap.asImageBitmap() }
    val words = scan.words
    var zoom by remember { mutableFloatStateOf(1f) }
    var pan by remember { mutableStateOf(Offset.Zero) }
    var area by remember { mutableStateOf(IntSize.Zero) }
    val measurer = rememberTextMeasurer()
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    // Photo fitted and centered in the area, before the user's zoom and pan
    val fit = if (area == IntSize.Zero) 1f else min(area.width / image.width.toFloat(), area.height / image.height.toFloat())
    val base = Offset((area.width - image.width * fit) / 2f, (area.height - image.height * fit) / 2f)
    val center = Offset(area.width / 2f, area.height / 2f)

    Canvas(
        modifier.clipToBounds().onSizeChanged { area = it }
            .pointerInput(Unit) {
                detectTransformGestures { centroid, panDelta, zoomDelta, _ ->
                    val z = (zoom * zoomDelta).coerceIn(1f, 6f)
                    // Zoom around the fingers: keep the photo point under them where it is
                    pan = if (z == 1f) Offset.Zero else centroid - center - (centroid - center - pan) * (z / zoom) + panDelta
                    zoom = z
                }
            }
            .pointerInput(words) {
                detectTapGestures { tap ->
                    val photoPoint = ((tap - center - pan) / zoom + center - base) / fit
                    val slop = 8.dp.toPx() / (zoom * fit)
                    val hit = words.withIndex()
                        .filter { (_, w) ->
                            photoPoint.x in (w.left - slop)..(w.right + slop) && photoPoint.y in (w.top - slop)..(w.bottom + slop)
                        }
                        .minByOrNull { (_, w) -> w.width.toLong() * w.height }
                    if (hit != null) onToggle(hit.index)
                }
            },
    ) {
        withTransform({
            translate(pan.x, pan.y)
            scale(zoom, zoom, pivot = center)
        }) {
            drawImage(
                image, dstOffset = IntOffset(base.x.roundToInt(), base.y.roundToInt()),
                dstSize = IntSize((image.width * fit).roundToInt(), (image.height * fit).roundToInt()),
            )
            val line = 1.5.dp.toPx() / zoom
            words.forEachIndexed { i, w -> w.frame(base, fit).let { (topLeft, size) ->
                val order = selection.indexOf(i)
                if (order >= 0) {
                    drawRect(primary.copy(alpha = 0.45f), topLeft, size, style = Fill)
                    drawRect(primary, topLeft, size, style = Stroke(line * 2))
                    // Number of the word in the name, so the order is readable without color
                    val badge = 11.dp.toPx() / zoom
                    drawCircle(primary, badge, topLeft)
                    val label = measurer.measure("${order + 1}", TextStyle(color = onPrimary, fontSize = (13f / zoom).sp))
                    drawText(label, topLeft = topLeft - Offset(label.size.width / 2f, label.size.height / 2f))
                } else {
                    drawRect(primary.copy(alpha = 0.18f), topLeft, size, style = Fill)
                    drawRect(primary.copy(alpha = if (w.confidence >= 60f) 0.9f else 0.45f), topLeft, size, style = Stroke(line))
                }
            } }
        }
    }
}

private fun OcrWord.frame(base: Offset, fit: Float): Pair<Offset, Size> =
    Offset(base.x + left * fit, base.y + top * fit) to Size(width * fit, height * fit)
