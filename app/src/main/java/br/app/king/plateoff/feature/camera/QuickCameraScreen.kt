package br.app.king.plateoff.feature.camera

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import br.app.king.plateoff.R
import br.app.king.plateoff.core.storage.TempStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Ferramenta rápida: uma foto avulsa (câmera ou galeria) direto para o editor de placas, sem criar anúncio. */
@Composable
fun QuickCameraScreen(onImageReady: (File) -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tempStore = remember { TempStore(context.applicationContext) }
    val message = remember { mutableStateOf<Int?>(null) }
    var importing by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            importing = true
            runCatching { withContext(Dispatchers.IO) { tempStore.importFrom(uri) } }
                .onSuccess(onImageReady)
                .onFailure { message.value = R.string.image_load_failed }
            importing = false
        }
    }

    CameraView(
        newCaptureFile = tempStore::newCaptureFile,
        onCaptured = onImageReady,
        onGallery = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        message = message,
        working = importing,
        topStart = {
            IconButton(onClick = onClose, modifier = Modifier.background(ScrimColor, CircleShape)) {
                Icon(Icons.Outlined.Close, stringResource(R.string.close), tint = Color.White)
            }
        },
    )
}
