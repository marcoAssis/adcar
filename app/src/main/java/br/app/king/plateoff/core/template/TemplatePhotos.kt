package br.app.king.plateoff.core.template

import android.graphics.Bitmap
import br.app.king.plateoff.core.image.ImageLoader
import br.app.king.plateoff.core.image.MaskRenderer
import br.app.king.plateoff.core.image.PhotoEnhancer
import br.app.king.plateoff.core.listing.Listing
import br.app.king.plateoff.core.listing.ListingPhoto
import br.app.king.plateoff.core.listing.ListingRepository

/**
 * Única porta de entrada de fotos para os templates: carrega na ordem do anúncio e aplica as máscaras de placa
 * ANTES de devolver (e o ajuste automático, se ligado). Nenhum template tem acesso à foto original.
 */
object TemplatePhotos {
    const val MAX_PHOTOS = 4

    fun loadMasked(repository: ListingRepository, listing: Listing, maxSide: Int = 1600, maxPhotos: Int = MAX_PHOTOS): List<Bitmap> =
        listing.photos.take(maxPhotos).mapNotNull { photo -> runCatching { loadMasked(repository, listing, photo, maxSide) }.getOrNull() }

    /** Uma foto com as máscaras aplicadas (também usada na exportação das fotos do anúncio). */
    fun loadMasked(repository: ListingRepository, listing: Listing, photo: ListingPhoto, maxSide: Int): Bitmap {
        val loaded = ImageLoader.load(repository.photoFile(listing.id, photo), maxSide)
        // Ajuste de luz/cor ANTES das máscaras (é pontual: não reexpõe a placa). O detector usa a foto original.
        val base = if (listing.autoEnhance) PhotoEnhancer.apply(loaded.bitmap) else loaded.bitmap
        if (base !== loaded.bitmap) loaded.bitmap.recycle()
        return MaskRenderer.render(base, photo.masks).also { if (it !== base) base.recycle() }
    }
}
