package br.app.king.plateoff.core.storage

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import br.app.king.plateoff.R
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Exporter {

    /** Nome neutro: marca + data; nunca contém caracteres da placa nem o nome do arquivo original. */
    fun neutralName(brand: String, now: Date = Date()) =
        brand.filter { it.isLetterOrDigit() } + "_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(now) + ".jpg"

    /**
     * Nome de um arquivo do pacote do anúncio: marca + data + posição + tipo ("AdCar_20261126_075400_01_story.jpg").
     * A posição mantém a ordem do anúncio na galeria e nos apps que ordenam por nome.
     */
    fun packageName(brand: String, now: Date, index: Int, tag: String) =
        neutralName(brand, now).removeSuffix(".jpg") + "_" + String.format(Locale.US, "%02d", index) + "_" +
            tag.lowercase(Locale.US).filter { it.isLetterOrDigit() || it == '_' } + ".jpg"

    private fun album(context: Context) = context.getString(R.string.app_name).filter { it.isLetterOrDigit() || it == ' ' }

    fun needsLegacyPermission() = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q

    /** Copia o JPEG processado para a galeria (Pictures/<nome do app>). No Android 8–9 exige WRITE_EXTERNAL_STORAGE. */
    @Throws(IOException::class)
    fun saveToGallery(context: Context, processed: File): Uri {
        val name = processed.name
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val resolver = context.contentResolver
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, name)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/${album(context)}")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
            val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            val uri = resolver.insert(collection, values) ?: throw IOException("MediaStore recusou o arquivo")
            try {
                resolver.openOutputStream(uri)?.use { out -> processed.inputStream().use { it.copyTo(out) } }
                    ?: throw IOException("Sem acesso de escrita")
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            } catch (e: Exception) {
                resolver.delete(uri, null, null)
                throw IOException(e)
            }
            return uri
        }
        @Suppress("DEPRECATION")
        val dir = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), album(context))
        if (!dir.exists() && !dir.mkdirs()) throw IOException("Não foi possível criar a pasta")
        val target = File(dir, name)
        processed.copyTo(target, overwrite = true)
        MediaScannerConnection.scanFile(context, arrayOf(target.path), arrayOf("image/jpeg"), null)
        return Uri.fromFile(target)
    }

    /**
     * Compartilha várias imagens de uma vez, com o texto do anúncio em EXTRA_TEXT (WhatsApp usa como legenda;
     * apps que ignoram o texto recebem só as imagens).
     */
    fun shareAllIntent(context: Context, files: List<File>, text: String?, chooserTitle: String): Intent {
        require(files.isNotEmpty())
        val uris = files.map { FileProvider.getUriForFile(context, "${context.packageName}.files", it) }
        val send = Intent(if (uris.size == 1) Intent.ACTION_SEND else Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/jpeg"
            if (uris.size == 1) putExtra(Intent.EXTRA_STREAM, uris[0]) else putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uris))
            if (!text.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, text)
            clipData = android.content.ClipData.newRawUri(null, uris[0]).apply { uris.drop(1).forEach { addItem(android.content.ClipData.Item(it)) } }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, chooserTitle)
    }

    /** Intent de compartilhamento apenas do arquivo processado, com leitura temporária. */
    fun shareIntent(context: Context, processed: File, chooserTitle: String): Intent {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", processed)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = android.content.ClipData.newRawUri(null, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, chooserTitle)
    }
}
