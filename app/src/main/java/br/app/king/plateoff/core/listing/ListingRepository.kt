package br.app.king.plateoff.core.listing

import android.content.Context
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.util.UUID

/**
 * Rascunhos de anúncio no armazenamento privado: `<root>/<id>/listing.json` + as fotos em `<root>/<id>/photos/`.
 * Operações bloqueantes (chamar fora da main thread). Escritas serializadas e atômicas (arquivo temporário + rename),
 * para um crash no meio não corromper o rascunho.
 */
class ListingRepository(private val root: File) {

    constructor(context: Context) : this(File(context.filesDir, "listings"))

    companion object {
        const val MAX_PHOTOS = 10
        /** Mínimo para seguir do passo de fotos: capa + laterais + interior/painel, o básico que o comprador espera. */
        const val MIN_PHOTOS = 4
        private const val FILE = "listing.json"
        private val lock = Any()
    }

    fun list(): List<Listing> =
        root.listFiles { f -> f.isDirectory }?.mapNotNull { get(it.name) }?.sortedByDescending { it.updatedAt } ?: emptyList()

    fun get(id: String): Listing? {
        val f = File(dir(id), FILE)
        if (!f.exists()) return null
        return runCatching { ListingJson.decode(f.readText()) }.getOrNull()
    }

    fun create(currency: String, now: Long = System.currentTimeMillis(), goal: ListingGoal = ListingGoal.FULL): Listing {
        val base = Listing(id = UUID.randomUUID().toString(), createdAt = now, updatedAt = now, vehicle = VehicleInfo(currency = currency), goal = goal)
        // Story: já começa só com o formato 9:16 e o template de impacto (o usuário pode mudar no visual).
        val listing = if (goal == ListingGoal.STORY) base.copy(formats = listOf("STORY"), templateId = "impact") else base
        photosDir(listing.id).mkdirs()
        return write(listing)
    }

    /** Lê, transforma e grava sob o mesmo lock (sem perder escritas concorrentes de telas diferentes). */
    fun update(id: String, now: Long = System.currentTimeMillis(), transform: (Listing) -> Listing): Listing? = synchronized(lock) {
        val current = get(id) ?: return null
        write(transform(current).copy(updatedAt = now))
    }

    fun photoFile(listingId: String, photo: ListingPhoto) = File(photosDir(listingId), photo.fileName)

    /** Arquivo novo (ainda não registrado) para a câmera gravar direto na pasta do anúncio. */
    fun newPhotoFile(listingId: String): File = File(photosDir(listingId).apply { mkdirs() }, "${UUID.randomUUID()}.jpg")

    /** Registra um arquivo já gravado em [newPhotoFile]. Retorna null se o anúncio não existe ou está cheio. */
    /**
     * Adiciona a foto. Com [angle]: refazer um ângulo que já tem foto substitui a antiga na mesma posição (a antiga é
     * apagada) e tira o ângulo da lista de pulados; um ângulo novo entra ao fim.
     */
    fun addPhoto(listingId: String, file: File, angle: String? = null): Listing? {
        require(file.parentFile?.canonicalPath == photosDir(listingId).canonicalPath) { "foto fora da pasta do anúncio" }
        var added = false
        var replaced: ListingPhoto? = null
        val result = update(listingId) { l ->
            val photo = ListingPhoto(id = file.nameWithoutExtension, fileName = file.name, angle = angle)
            val old = angle?.let { a -> l.photos.indexOfFirst { it.angle == a } } ?: -1
            when {
                old >= 0 -> {
                    replaced = l.photos[old]
                    added = true
                    l.copy(photos = l.photos.toMutableList().also { it[old] = photo }, skippedAngles = l.skippedAngles - angle!!)
                }
                l.photos.size >= MAX_PHOTOS -> l
                else -> {
                    added = true
                    // Recomendadas entram na posição do roteiro (a dianteira ¾ esquerda vira capa), antes das fotos
                    // livres/extras; o resto vai para o fim. O usuário pode reordenar depois.
                    val route = PhotoGuide.recommended(l.vehicle.type).map { it.id }
                    val rank = route.indexOf(angle)
                    // A capa escolhida pelo usuário continua em 1º.
                    val pinned = if (l.coverPhotoId != null && l.photos.firstOrNull()?.id == l.coverPhotoId) 1 else 0
                    val at = if (rank < 0) -1 else l.photos.withIndex().firstOrNull { (i, p) -> i >= pinned && route.indexOf(p.angle).let { r -> r < 0 || r > rank } }?.index ?: -1
                    val photos = if (at < 0) l.photos + photo else l.photos.toMutableList().also { it.add(at, photo) }
                    l.copy(photos = photos, skippedAngles = if (angle == null) l.skippedAngles else l.skippedAngles - angle)
                }
            }
        }
        if (!added) file.delete()
        replaced?.let { File(photosDir(listingId), it.fileName).delete() }
        return result.takeIf { added }
    }

    /** Marca/desmarca um ângulo recomendado como pulado. */
    fun setSkipped(listingId: String, angle: String, skipped: Boolean): Listing? = update(listingId) { l ->
        l.copy(skippedAngles = if (skipped) (l.skippedAngles + angle).distinct() else l.skippedAngles - angle)
    }

    /** Copia uma foto importada (Photo Picker) para o anúncio. */
    @Throws(IOException::class)
    fun importPhoto(listingId: String, input: InputStream): Listing? {
        val target = newPhotoFile(listingId)
        try {
            target.outputStream().use { input.copyTo(it) }
        } catch (e: IOException) {
            target.delete()
            throw e
        }
        return addPhoto(listingId, target)
    }

    fun removePhoto(listingId: String, photoId: String): Listing? {
        var removed: ListingPhoto? = null
        val result = update(listingId) { l ->
            removed = l.photos.firstOrNull { it.id == photoId }
            l.copy(photos = l.photos.filterNot { it.id == photoId }, coverPhotoId = l.coverPhotoId.takeIf { it != photoId })
        }
        removed?.let { photoFile(listingId, it).delete() }
        return result
    }

    fun movePhoto(listingId: String, photoId: String, toIndex: Int): Listing? = update(listingId) { l ->
        val from = l.photos.indexOfFirst { it.id == photoId }
        if (from < 0) return@update l
        val list = l.photos.toMutableList()
        val item = list.removeAt(from)
        list.add(toIndex.coerceIn(0, list.size), item)
        l.copy(photos = list)
    }

    /** O usuário escolhe a capa: a foto vai para o 1º lugar e fica marcada. */
    fun setCover(listingId: String, photoId: String): Listing? = update(listingId) { l ->
        val photo = l.photos.firstOrNull { it.id == photoId } ?: return@update l
        l.copy(photos = listOf(photo) + l.photos.filterNot { it.id == photoId }, coverPhotoId = photoId)
    }

    fun updatePhoto(listingId: String, photoId: String, transform: (ListingPhoto) -> ListingPhoto): Listing? = update(listingId) { l ->
        l.copy(photos = l.photos.map { if (it.id == photoId) transform(it) else it })
    }

    /** Apaga o anúncio inteiro: dados, máscaras e fotos. */
    fun delete(id: String): Boolean = synchronized(lock) { dir(id).deleteRecursively() }

    private fun write(listing: Listing): Listing = synchronized(lock) {
        val d = dir(listing.id).apply { mkdirs() }
        val tmp = File(d, "$FILE.tmp")
        tmp.writeText(ListingJson.encode(listing))
        if (!tmp.renameTo(File(d, FILE))) throw IOException("falha ao gravar anúncio ${listing.id}")
        listing
    }

    private fun dir(id: String): File {
        require(id.isNotBlank() && !id.contains('/') && !id.contains("..")) { "id inválido" }
        return File(root, id)
    }

    private fun photosDir(id: String) = File(dir(id), "photos")
}
