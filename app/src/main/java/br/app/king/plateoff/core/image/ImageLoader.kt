package br.app.king.plateoff.core.image

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ColorSpace
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import br.app.king.plateoff.core.geometry.ExifTransform
import br.app.king.plateoff.core.geometry.inSampleSizeFor
import java.io.File
import java.io.IOException
import kotlin.math.max

/** Imagem decodificada já orientada; [reduced] indica que a origem era maior que o limite pedido. */
class LoadedImage(val bitmap: Bitmap, val sourceLongestSide: Int, val reduced: Boolean)

/**
 * Decodifica um arquivo do cache privado com amostragem (evita OOM) e aplica a orientação EXIF nos pixels.
 * As coordenadas das máscaras referem-se sempre à imagem retornada aqui, em qualquer resolução.
 */
object ImageLoader {

    @Throws(IOException::class)
    fun load(file: File, maxSide: Int): LoadedImage {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) throw IOException("Formato de imagem não suportado")

        val options = BitmapFactory.Options().apply {
            inSampleSize = inSampleSizeFor(bounds.outWidth, bounds.outHeight, maxSide)
            inPreferredConfig = Bitmap.Config.ARGB_8888
            // Converte perfis ICC embutidos (câmeras, Adobe RGB, P3) para sRGB, como o treino (ml/plateoff_ml/data.py).
            // Sem isso o detector vê cores diferentes das do treino e a exportação herda o perfil da origem.
            inPreferredColorSpace = ColorSpace.get(ColorSpace.Named.SRGB)
        }
        val sampled = BitmapFactory.decodeFile(file.path, options) ?: throw IOException("Falha ao decodificar imagem")

        val orientation = try {
            ExifInterface(file).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        } catch (_: IOException) {
            ExifInterface.ORIENTATION_NORMAL
        }
        val exif = ExifTransform.fromOrientation(orientation)

        val longest = max(sampled.width, sampled.height)
        val scale = if (longest > maxSide) maxSide.toFloat() / longest else 1f

        val matrix = Matrix().apply {
            if (scale != 1f) postScale(scale, scale)
            if (exif.rotationDegrees != 0) postRotate(exif.rotationDegrees.toFloat())
            if (exif.flipHorizontal) postScale(-1f, 1f)
        }
        val result = if (matrix.isIdentity) {
            sampled
        } else {
            Bitmap.createBitmap(sampled, 0, 0, sampled.width, sampled.height, matrix, true).also {
                if (it !== sampled) sampled.recycle()
            }
        }
        val sourceLongest = max(bounds.outWidth, bounds.outHeight)
        return LoadedImage(result, sourceLongest, reduced = sourceLongest > max(result.width, result.height) + 1)
    }
}
