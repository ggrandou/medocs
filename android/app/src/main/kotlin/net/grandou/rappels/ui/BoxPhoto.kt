package net.grandou.rappels.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.FilterChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import java.io.File
import kotlinx.coroutines.launch
import net.grandou.rappels.BuildConfig
import net.grandou.rappels.R
import net.grandou.rappels.ocr.BoxOcr

/**
 * "Photographier la boîte": the system camera takes a photo (no CAMERA permission), the OCR reads it on the phone,
 * and the lines most likely to be the product name are offered as chips. The photo is deleted right after reading.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BoxPhotoSuggestions(name: String, onNameChange: (String) -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var reading by remember { mutableStateOf(false) }
    var suggestions by rememberSaveable { mutableStateOf(emptyList<String>()) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<File?>(null) }

    val camera = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val photo = pending ?: return@rememberLauncherForActivityResult
        pending = null
        if (!taken) { photo.delete(); return@rememberLauncherForActivityResult }
        reading = true
        scope.launch {
            val names = try { BoxOcr.productNames(context, photo) } catch (e: Exception) { android.util.Log.e("BoxOcr", "OCR failed", e); emptyList() } finally { if (!BuildConfig.DEBUG) photo.delete() }
            suggestions = names
            message = if (names.isEmpty()) "Aucun texte lisible. Réessayez de plus près, ou saisissez le nom." else null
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
        if (suggestions.isNotEmpty()) {
            Text("Touchez les mots à garder :", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                suggestions.forEach { s ->
                    val used = name.contains(s, ignoreCase = true)
                    FilterChip(
                        selected = used, onClick = { onNameChange(toggleWord(name, s)) }, label = { Text(s) },
                        leadingIcon = if (used) ({ Icon(painterResource(R.drawable.ic_check), contentDescription = null, Modifier.size(18.dp)) }) else null,
                    )
                }
            }
        }
        message?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Adds [word] at the end of [name], or removes it if it is already there (each chip is a toggle). */
internal fun toggleWord(name: String, word: String): String {
    val at = name.indexOf(word, ignoreCase = true)
    if (at < 0) return if (name.isBlank()) word else name.trimEnd() + " " + word
    return (name.removeRange(at, at + word.length)).replace(Regex("\\s+"), " ").trim()
}
