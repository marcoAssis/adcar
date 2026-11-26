package br.app.king.plateoff.core.image

import android.graphics.Bitmap
import java.io.File
import java.io.IOException

object JpegWriter {
    /**
     * Grava o bitmap achatado como JPEG. `Bitmap.compress` não escreve EXIF: sem GPS, câmera ou thumbnail original.
     * A orientação já está nos pixels.
     */
    @Throws(IOException::class)
    fun write(bitmap: Bitmap, file: File, quality: Int) {
        file.parentFile?.mkdirs()
        file.outputStream().use { out ->
            if (!bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)) throw IOException("Falha ao codificar JPEG")
        }
    }
}
