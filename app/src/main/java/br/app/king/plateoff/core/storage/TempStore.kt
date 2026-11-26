package br.app.king.plateoff.core.storage

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Arquivos temporários no cache privado do app. Capturas e importações nunca vão para a galeria;
 * só a cópia processada sai do app.
 */
class TempStore(private val context: Context) {

    val capturesDir get() = File(context.cacheDir, "captures").apply { mkdirs() }
    val exportsDir get() = File(context.cacheDir, "exports").apply { mkdirs() }

    fun newCaptureFile() = File(capturesDir, "${UUID.randomUUID()}.jpg")

    fun newExportFile(name: String) = File(exportsDir, name)

    /** Pasta do pacote de um anúncio; recriada vazia a cada exportação (sobras de pacotes antigos não vazam). */
    fun freshPackageDir(listingId: String): File {
        require(listingId.matches(Regex("[A-Za-z0-9-]+")))
        return File(exportsDir, "pkg-$listingId").apply { deleteRecursively(); mkdirs() }
    }

    /** Copia a imagem escolhida no Photo Picker: o acesso à URI não sobrevive à morte do processo. */
    @Throws(IOException::class)
    fun importFrom(uri: Uri): File {
        val target = File(capturesDir, "${UUID.randomUUID()}.img")
        context.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { input.copyTo(it) }
        } ?: throw IOException("Não foi possível abrir a imagem")
        return target
    }

    fun delete(file: File) {
        if (file.canonicalPath.startsWith(context.cacheDir.canonicalPath)) file.delete()
    }

    /** Limpa sobras de sessões anteriores (crash, abandono). */
    fun cleanup(olderThanMillis: Long = 24 * 60 * 60 * 1000L) {
        val limit = System.currentTimeMillis() - olderThanMillis
        listOf(capturesDir, exportsDir).forEach { dir ->
            dir.listFiles()?.filter { it.lastModified() < limit }?.forEach { it.deleteRecursively() }
        }
    }
}
