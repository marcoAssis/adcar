package br.app.king.plateoff.core.image

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import br.app.king.plateoff.core.geometry.PlateMask
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Miniatura com as máscaras já aplicadas (mesmo renderizador da exportação), decodificada fora da main thread. */
@Composable
fun MaskedThumbnail(file: File, masks: List<PlateMask>, modifier: Modifier = Modifier, maxSide: Int = 384) {
    val bitmap by produceState<ImageBitmap?>(null, file, masks, maxSide) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val loaded = ImageLoader.load(file, maxSide)
                val rendered = MaskRenderer.render(loaded.bitmap, masks)
                loaded.bitmap.recycle()
                rendered.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(modifier.background(MaterialTheme.colorScheme.surfaceVariant)) {
        bitmap?.let { Image(it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize()) }
    }
}
