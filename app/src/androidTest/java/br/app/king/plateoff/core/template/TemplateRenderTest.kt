package br.app.king.plateoff.core.template

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import br.app.king.plateoff.core.geometry.MaskStyle
import br.app.king.plateoff.core.geometry.PlateMask
import br.app.king.plateoff.core.listing.ListingRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Privacidade dos templates: a "placa" (retângulo vermelho puro) coberta por máscara não pode aparecer em nenhum
 * template × formato. Também garante que nenhum template quebra com 1 ou 4 fotos e textos longos.
 */
@RunWith(AndroidJUnit4::class)
class TemplateRenderTest {
    private val app = InstrumentationRegistry.getInstrumentation().targetContext
    private val repo = ListingRepository(app)
    private var listingId: String? = null

    private val plateMask = PlateMask("p", cx = 600f / 1200f, cy = 630f / 900f, w = 240f / 1200f, h = 80f / 900f, style = MaskStyle.SOLID)

    private val text = TemplateText(
        title = "Volkswagen Gol 1.0 MPI Trendline Flex Completo Muito Bem Conservado 2020",
        price = "R$ 1.234.567",
        year = "2020", mileage = "123.456 km", city = "São José dos Campos",
        contact = "(12) 99999-0000",
        highlights = (1..8).map { "Destaque número $it com texto comprido" },
        labels = TemplateLabels("Carro", "Ano", "Quilometragem", "Cidade", "Contato"),
    )

    @After
    fun cleanup() { listingId?.let(repo::delete) }

    private fun createListing(photoCount: Int, masked: Boolean): String {
        val id = repo.create("BRL").id.also { listingId = it }
        repeat(photoCount) {
            val file = repo.newPhotoFile(id)
            val bmp = Bitmap.createBitmap(1200, 900, Bitmap.Config.ARGB_8888)
            Canvas(bmp).apply {
                drawColor(Color.rgb(120, 130, 140))
                drawRect(500f, 600f, 700f, 660f, Paint().apply { color = Color.rgb(255, 0, 0) })
            }
            file.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            val photoId = repo.addPhoto(id, file)!!.photos.last().id
            if (masked) repo.updatePhoto(id, photoId) { p -> p.copy(masks = listOf(plateMask)) }
        }
        return id
    }

    private fun redPixels(b: Bitmap): Int {
        val px = IntArray(b.width * b.height)
        b.getPixels(px, 0, b.width, 0, 0, b.width, b.height)
        // Critério relativo: a placa continua "vermelha dominante" mesmo sob degradês/escurecimentos dos templates.
        return px.count { p -> Color.red(p) > 60 && Color.red(p) > 2 * Color.green(p) + 20 && Color.red(p) > 2 * Color.blue(p) + 20 }
    }

    @Test
    fun maskedPlateNeverLeaksInAnyTemplateOrFormat() {
        for (count in listOf(1, 4)) {
            val id = createListing(count, masked = true)
            val photos = TemplatePhotos.loadMasked(repo, repo.get(id)!!)
            assertEquals(count, photos.size)
            val content = TemplateContent(text, photos, accent = 0xFF1F5BD8.toInt())
            for (template in Templates.all) for (format in OutputFormat.entries) {
                val out = TemplateRenderer.render(template, format, content)
                assertEquals(format.width, out.width)
                assertEquals(format.height, out.height)
                assertEquals("placa vazou em ${template.id}/${format.name} com $count foto(s)", 0, redPixels(out))
                out.recycle()
            }
            repo.delete(id)
        }
    }

    @Test
    fun controlWithoutMaskShowsThePlateEverywhere() {
        // Prova que o detector de vazamento enxerga a placa em todos os templates/formatos (inclusive sob degradê).
        val id = createListing(1, masked = false)
        val content = TemplateContent(text, TemplatePhotos.loadMasked(repo, repo.get(id)!!), accent = 0xFF1F5BD8.toInt())
        for (template in Templates.all) for (format in OutputFormat.entries) {
            val out = TemplateRenderer.render(template, format, content)
            assertTrue("o teste não enxergou a placa sem máscara em ${template.id}/${format.name}", redPixels(out) > 50)
            out.recycle()
        }
    }

    /**
     * Zonas seguras de Stories (Brand Kit: 64 px nas laterais, 240 no topo, 300 embaixo em 1080×1920). Renderiza cada
     * template com e sem texto sobre as mesmas fotos; os pixels que mudam são o texto e precisam ficar dentro da área.
     */
    @Test
    fun storyTextStaysInsideSafeArea() {
        val id = createListing(4, masked = true)
        val photos = TemplatePhotos.loadMasked(repo, repo.get(id)!!)
        val empty = TemplateText("", "", null, null, null, null, emptyList(), text.labels)
        val f = OutputFormat.STORY
        for (template in Templates.all) {
            val with = TemplateRenderer.render(template, f, TemplateContent(text, photos, 0xFF2458F5.toInt()))
            val without = TemplateRenderer.render(template, f, TemplateContent(empty, photos, 0xFF2458F5.toInt()))
            val a = IntArray(f.width * f.height); val b = IntArray(f.width * f.height)
            with.getPixels(a, 0, f.width, 0, 0, f.width, f.height)
            without.getPixels(b, 0, f.width, 0, 0, f.width, f.height)
            // Tolerância de 2 px: anti-aliasing/recuo lateral de glifos pesados pode passar um pixel da margem.
            val tol = 2
            var changed = 0; var outside = 0; var firstOut = ""
            for (i in a.indices) if (a[i] != b[i]) {
                changed++
                val x = i % f.width; val y = i / f.width
                if (x < 64 - tol || x >= 1016 + tol || y < 240 - tol || y >= 1620 + tol) { if (outside++ == 0) firstOut = "($x,$y)" }
            }
            assertTrue("${template.id}: texto não foi desenhado", changed > 1000)
            assertEquals("${template.id}: texto fora da área segura de Stories, 1º em $firstOut", 0, outside)
            with.recycle(); without.recycle()
        }
    }
}
