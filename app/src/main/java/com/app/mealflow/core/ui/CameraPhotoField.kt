package com.app.mealflow.core.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import java.io.File
import kotlinx.coroutines.launch

/**
 * A photo of the problem, taken with the phone's own camera.
 *
 * The picture goes to the server the moment it is taken, so the form only carries a short path and the person never
 * sees a link field. [upload] receives the JPEG bytes and returns the path the server gave back.
 */
@Composable
fun CameraPhotoField(
    photoUrl: String,
    onPhoto: (String) -> Unit,
    label: String,
    upload: suspend (ByteArray) -> String,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var failure by remember { mutableStateOf<String?>(null) }
    var pending by remember { mutableStateOf<File?>(null) }

    fun newTarget(): Uri {
        val dir = File(context.cacheDir, "photos").apply { mkdirs() }
        val file = File.createTempFile("shot-", ".jpg", dir)
        pending = file
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    val takePicture = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val file = pending
        if (!ok || file == null || !file.exists() || file.length() == 0L) return@rememberLauncherForActivityResult
        busy = true
        scope.launch {
            try {
                onPhoto(upload(file.readBytes()))
                failure = null
            } catch (e: Throwable) {
                failure = e.message ?: e.javaClass.simpleName
            } finally {
                busy = false
                file.delete()
            }
        }
    }

    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge)
        if (photoUrl.isNotBlank()) {
            AsyncImage(
                model = photoUrl, contentDescription = label,
                modifier = Modifier.fillMaxWidth().height(160.dp), contentScale = ContentScale.Crop,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(enabled = !busy, onClick = { takePicture.launch(newTarget()) }) {
                Text(
                    when {
                        busy -> t("Uploading the picture…", "بنرفع الصورة…")
                        photoUrl.isBlank() -> t("Take a picture", "صوّر المشكلة")
                        else -> t("Take another picture", "صوّر تاني")
                    }
                )
            }
        }
        failure?.let {
            Text(t("The picture did not upload: ", "الصورة مرفعتش: ") + it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
