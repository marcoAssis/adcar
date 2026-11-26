package br.app.king.plateoff.core.template

import android.graphics.Canvas
import android.graphics.RectF
import android.text.Layout
import br.app.king.plateoff.R
import br.app.king.plateoff.core.template.Draw.Weight

/**
 * Template de anúncio: desenha em qualquer tamanho/proporção usando medidas relativas
 * (u = 1% do menor lado; m = margem). Mesmo código para prévia e exportação.
 * Texto essencial fica dentro de [SafeArea] (margens de Stories do Brand Kit); fotos podem ir até as bordas.
 */
interface ListingTemplate {
    val id: String
    val nameRes: Int
    fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent)
}

private const val WHITE = 0xFFFFFFFF.toInt()
private const val INK = 0xFF141B26.toInt()     // grafite da marca
private const val MUTED = 0xFF526074.toInt()
private const val LINE = 0xFFD9DFE8.toInt()
private const val ICE = 0xFFF6F8FA.toInt()     // branco gelo da marca
private const val MINT = 0xFFC4F4D2.toInt()    // menta da marca (texto grafite por cima)

private fun unit(w: Float, h: Float) = minOf(w, h) / 100f
private fun portrait(w: Float, h: Float) = h > w * 1.1f
private fun landscape(w: Float, h: Float) = w > h * 1.1f

/** Selo de preço menta (kit); sobre fundo claro demais para a menta aparecer, vira grafite. */
private fun priceSeal(background: Int): Pair<Int, Int> =
    if (TemplateMath.contrastRatio(MINT, background) < 1.3) INK to WHITE else MINT to INK

// ——— Templates do Brand Kit (prancha aprovada) ———

/** Impacto: fundo na cor de destaque, manchete forte, preço em selo menta, foto hero. */
object ImpactTemplate : ListingTemplate {
    override val id = "impact"
    override val nameRes = R.string.template_impact
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 5.5f * u
        val s = SafeArea.of(w, h, m)
        val fg = TemplateMath.onColor(t.accent)
        Draw.rect(c, RectF(0f, 0f, w, h), t.accent)
        val text: SafeArea
        if (landscape(w, h)) {
            Draw.photo(c, t.photo(0), RectF(w * 0.46f, 0f, w, h))
            text = SafeArea(s.left, s.top, w * 0.46f - m, s.bottom)
        } else {
            val photoTop = if (SafeArea.isStory(w, h)) h * 0.5f else h * 0.47f
            Draw.photo(c, t.photo(0), RectF(0f, photoTop, w, h))
            text = SafeArea(s.left, s.top, s.right, photoTop - 3f * u)
        }
        var y = text.top
        val title = Draw.fit(t.text.title, text.width, text.height * 0.42f, 2, 10f * u, 5f * u, fg, Weight.BLACK)
        Draw.draw(c, title, text.left, y); y += title.height + 2.4f * u
        if (t.text.price.isNotEmpty()) {
            val (bg, ink) = priceSeal(t.accent)
            val r = Draw.pill(c, t.text.price, text.left, y, 8.4f * u, 4.5f * u, text.width, bg, ink)
            y = r.bottom + 2.4f * u
        }
        val lines = listOfNotNull(t.text.facts.joinToString("  ·  ").ifEmpty { null }, t.text.contact?.let { "${t.text.labels.contact}: $it" })
        for (line in lines) {
            val room = text.bottom - y
            if (room < 3.5f * u) break
            val l = Draw.fit(line, text.width, room, 2, 4.6f * u, 3f * u, Draw.withAlpha(fg, 0.92f))
            Draw.draw(c, l, text.left, y); y += l.height + 1.2f * u
        }
    }
}

/** Mosaico: até 3 fotos (frente, lateral, interior) em cartões limpos + área própria com modelo e preço. */
object MosaicTemplate : ListingTemplate {
    override val id = "mosaic"
    override val nameRes = R.string.template_mosaic
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 4.5f * u; val gap = 1.6f * u; val r = 2.4f * u
        val s = SafeArea.of(w, h, m)
        Draw.rect(c, RectF(0f, 0f, w, h), ICE)
        val n = t.photos.size.coerceIn(1, 3)
        val info: RectF
        if (landscape(w, h)) {
            info = RectF(s.left, s.top, w * 0.36f, s.bottom)
            val area = RectF(w * 0.36f + m, m, w - m, h - m)
            when (n) {
                1 -> Draw.photo(c, t.photo(0), area, r)
                2 -> {
                    val mid = (area.top + area.bottom) / 2
                    Draw.photo(c, t.photo(0), RectF(area.left, area.top, area.right, mid - gap / 2), r)
                    Draw.photo(c, t.photo(1), RectF(area.left, mid + gap / 2, area.right, area.bottom), r)
                }
                else -> {
                    val bigW = area.width() * 0.6f
                    val mid = (area.top + area.bottom) / 2
                    Draw.photo(c, t.photo(0), RectF(area.left, area.top, area.left + bigW - gap / 2, area.bottom), r)
                    Draw.photo(c, t.photo(1), RectF(area.left + bigW + gap / 2, area.top, area.right, mid - gap / 2), r)
                    Draw.photo(c, t.photo(2), RectF(area.left + bigW + gap / 2, mid + gap / 2, area.right, area.bottom), r)
                }
            }
        } else {
            // Informação em cima, dentro da área segura; fotos empilhadas abaixo até a borda inferior (não essenciais).
            val infoH = h * (if (SafeArea.isStory(w, h)) 0.2f else 0.24f)
            info = RectF(s.left, s.top, s.right, s.top + infoH)
            val top = info.bottom + 2f * u
            val bottom = h - m
            val ph = (bottom - top - (n - 1) * gap) / n
            for (i in 0 until n) {
                val y0 = top + i * (ph + gap)
                Draw.photo(c, t.photo(i), RectF(m, y0, w - m, y0 + ph), r)
            }
        }
        var y = info.top
        val title = Draw.fit(t.text.title, info.width(), info.height() * 0.4f, 2, 7.4f * u, 4f * u, INK, Weight.BOLD)
        Draw.draw(c, title, info.left, y); y += title.height + 1.6f * u
        if (t.text.price.isNotEmpty()) {
            val rect = Draw.pill(c, t.text.price, info.left, y, 7.4f * u, 4f * u, info.width(), t.accent, TemplateMath.onColor(t.accent))
            y = rect.bottom + 1.6f * u
        }
        val facts = t.text.facts.joinToString("  ·  ")
        if (facts.isNotEmpty() && info.bottom - y > 3f * u) {
            Draw.draw(c, Draw.fit(facts, info.width(), info.bottom - y, 2, 4.2f * u, 2.8f * u, MUTED), info.left, y)
        }
    }
}

/** Editorial: foto ampla, faixa branco gelo com título, preço em cobalto e dados separados por “|”. */
object EditorialTemplate : ListingTemplate {
    override val id = "editorial"
    override val nameRes = R.string.template_editorial
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 5f * u
        val s = SafeArea.of(w, h, m)
        Draw.rect(c, RectF(0f, 0f, w, h), ICE)
        val band: SafeArea
        if (landscape(w, h)) {
            Draw.photo(c, t.photo(0), RectF(0f, 0f, w * 0.58f, h))
            band = SafeArea(w * 0.58f + m, s.top, s.right, s.bottom)
        } else {
            val ph = h * (if (SafeArea.isStory(w, h)) 0.56f else if (portrait(w, h)) 0.6f else 0.56f)
            Draw.photo(c, t.photo(0), RectF(0f, 0f, w, ph))
            band = SafeArea(s.left, ph + 4f * u, s.right, s.bottom)
        }
        val accentInk = TemplateMath.readableOn(t.accent, ICE)
        var y = band.top
        Draw.rect(c, RectF(band.left, y, band.left + 10f * u, y + 0.9f * u), accentInk)
        y += 3f * u
        val title = Draw.fit(t.text.title, band.width, band.height * 0.3f, 2, 7.2f * u, 4f * u, INK, Weight.BOLD)
        Draw.draw(c, title, band.left, y); y += title.height + 1f * u
        if (t.text.price.isNotEmpty()) {
            val price = Draw.fit(t.text.price, band.width, band.height * 0.24f, 1, 10f * u, 5f * u, accentInk, Weight.BLACK)
            Draw.draw(c, price, band.left, y); y += price.height + 2f * u
        }
        val lines = listOfNotNull(t.text.facts.joinToString("   |   ").ifEmpty { null }, t.text.contact?.let { "${t.text.labels.contact}: $it" })
        for ((i, line) in lines.withIndex()) {
            val room = band.bottom - y
            if (room < 3.5f * u) break
            val l = Draw.fit(line, band.width, room, 2, 4.4f * u, 3f * u, if (i == 0) INK else MUTED, if (i == 0) Weight.BOLD else Weight.REGULAR)
            Draw.draw(c, l, band.left, y); y += l.height + 1.2f * u
        }
    }
}

// ——— Templates anteriores (ajustados à área segura de Stories) ———

/** Capa: foto inteira, degradê e textos sobre a foto. */
object ClassicTemplate : ListingTemplate {
    override val id = "classic"
    override val nameRes = R.string.template_classic
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 5f * u
        val s = SafeArea.of(w, h, m)
        Draw.photo(c, t.photo(0), RectF(0f, 0f, w, h))
        Draw.gradient(c, RectF(0f, h * 0.42f, w, h), 0x00000000, 0xE6000000.toInt())
        var bottom = s.bottom
        val facts = t.text.facts.joinToString("  ·  ")
        if (facts.isNotEmpty()) {
            val l = Draw.fit(facts, s.width, 8f * u, 1, 4.4f * u, 3f * u, Draw.withAlpha(WHITE, 0.92f))
            bottom -= l.height; Draw.draw(c, l, s.left, bottom); bottom -= 2.2f * u
        }
        if (t.text.price.isNotEmpty()) {
            val probe = Draw.pill(c, t.text.price, 0f, 0f, 9f * u, 5f * u, s.width, 0, 0, measureOnly = true)
            val r = Draw.pill(c, t.text.price, s.left, bottom - probe.height(), 9f * u, 5f * u, s.width, t.accent, TemplateMath.onColor(t.accent))
            bottom = r.top - 2.5f * u
        }
        val title = Draw.fit(t.text.title, s.width, h * 0.24f, 2, 7.6f * u, 4.5f * u, WHITE, Weight.BOLD)
        Draw.draw(c, title, s.left, bottom - title.height)
    }
}

/** Foto em cima, faixa colorida embaixo com preço grande. */
object PriceTagTemplate : ListingTemplate {
    override val id = "price_tag"
    override val nameRes = R.string.template_price_tag
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 5f * u
        val s = SafeArea.of(w, h, m)
        val photoH = h * (if (SafeArea.isStory(w, h)) 0.5f else if (portrait(w, h)) 0.66f else 0.6f)
        Draw.photo(c, t.photo(0), RectF(0f, 0f, w, photoH))
        Draw.rect(c, RectF(0f, photoH, w, h), t.accent)
        val fg = TemplateMath.onColor(t.accent)
        val bandH = s.bottom - photoH
        var y = photoH + m * 0.8f
        val title = Draw.fit(t.text.title, s.width, bandH * 0.3f, 2, 6.6f * u, 4f * u, fg, Weight.BOLD)
        Draw.draw(c, title, s.left, y); y += title.height + 0.8f * u
        if (t.text.price.isNotEmpty()) {
            val price = Draw.fit(t.text.price, s.width, bandH * 0.32f, 1, 12f * u, 6f * u, fg, Weight.BLACK)
            Draw.draw(c, price, s.left, y); y += price.height + 1f * u
        }
        val lines = listOfNotNull(t.text.facts.joinToString("  ·  ").ifEmpty { null }, t.text.contact?.let { "${t.text.labels.contact}: $it" })
        for (line in lines) {
            val room = s.bottom - y
            if (room < 3f * u) break
            val l = Draw.fit(line, s.width, room, 1, 4.3f * u, 3f * u, Draw.withAlpha(fg, 0.9f))
            Draw.draw(c, l, s.left, y); y += l.height + 0.8f * u
        }
    }
}

/** Colagem de até 4 fotos + barra de informações. */
object CollageTemplate : ListingTemplate {
    override val id = "collage"
    override val nameRes = R.string.template_collage
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 4.5f * u; val gap = 1.2f * u
        val s = SafeArea.of(w, h, m)
        val tall = portrait(w, h)
        // Em Stories a barra de informação sobe para terminar na área segura.
        val infoH = (h - s.bottom - m) + h * (if (tall) 0.2f else 0.25f)
        val areaH = h - infoH
        Draw.rect(c, RectF(0f, 0f, w, h), WHITE)
        val n = t.photos.size
        when {
            n >= 3 && !tall -> {
                val bigW = w * 0.64f
                Draw.photo(c, t.photo(0), RectF(0f, 0f, bigW - gap / 2, areaH))
                Draw.photo(c, t.photo(1), RectF(bigW + gap / 2, 0f, w, areaH / 2 - gap / 2))
                Draw.photo(c, t.photo(2), RectF(bigW + gap / 2, areaH / 2 + gap / 2, w, areaH))
            }
            n >= 3 && tall -> {
                val bigH = areaH * 0.62f
                Draw.photo(c, t.photo(0), RectF(0f, 0f, w, bigH - gap / 2))
                val k = minOf(3, n - 1)
                val cw = (w - (k - 1) * gap) / k
                for (i in 0 until k) {
                    val x = i * (cw + gap)
                    Draw.photo(c, t.photo(i + 1), RectF(x, bigH + gap / 2, x + cw, areaH))
                }
            }
            n == 2 -> if (tall) {
                Draw.photo(c, t.photo(0), RectF(0f, 0f, w, areaH / 2 - gap / 2))
                Draw.photo(c, t.photo(1), RectF(0f, areaH / 2 + gap / 2, w, areaH))
            } else {
                Draw.photo(c, t.photo(0), RectF(0f, 0f, w / 2 - gap / 2, areaH))
                Draw.photo(c, t.photo(1), RectF(w / 2 + gap / 2, 0f, w, areaH))
            }
            else -> Draw.photo(c, t.photo(0), RectF(0f, 0f, w, areaH))
        }
        val textH = s.bottom - areaH
        var y = areaH + m * 0.7f
        val title = Draw.fit(t.text.title, s.width, textH * 0.3f, 1, 6f * u, 3.6f * u, INK, Weight.BOLD)
        Draw.draw(c, title, s.left, y); y += title.height + 0.6f * u
        if (t.text.price.isNotEmpty()) {
            val price = Draw.fit(t.text.price, s.width, textH * 0.36f, 1, 9f * u, 5f * u, TemplateMath.readableOn(t.accent, WHITE), Weight.BLACK)
            Draw.draw(c, price, s.left, y); y += price.height + 0.6f * u
        }
        val facts = t.text.facts.joinToString("  ·  ")
        if (facts.isNotEmpty() && s.bottom - y > 3f * u) {
            Draw.draw(c, Draw.fit(facts, s.width, s.bottom - y, 1, 4f * u, 2.8f * u, MUTED), s.left, y)
        }
    }
}

/** Ficha técnica: foto + cartão com título, preço e linhas rótulo/valor + destaques. */
object SpecSheetTemplate : ListingTemplate {
    override val id = "spec_sheet"
    override val nameRes = R.string.template_spec_sheet
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 5f * u
        val s = SafeArea.of(w, h, m)
        Draw.rect(c, RectF(0f, 0f, w, h), WHITE)
        val card = if (landscape(w, h)) {
            Draw.photo(c, t.photo(0), RectF(0f, 0f, w * 0.5f, h)); RectF(w * 0.5f + m, m, w - m, h - m)
        } else {
            // Stories: foto até perto do meio; o cartão termina na área segura.
            val ph = h * (if (SafeArea.isStory(w, h)) 0.44f else if (portrait(w, h)) 0.46f else 0.44f)
            Draw.photo(c, t.photo(0), RectF(0f, 0f, w, ph)); RectF(s.left, ph + m * 0.8f, s.right, s.bottom)
        }
        var y = card.top
        val cw = card.width()
        val title = Draw.fit(t.text.title, cw, card.height() * 0.22f, 2, 6.2f * u, 4f * u, INK, Weight.BOLD)
        Draw.draw(c, title, card.left, y); y += title.height + 0.6f * u
        if (t.text.price.isNotEmpty()) {
            val price = Draw.fit(t.text.price, cw, card.height() * 0.2f, 1, 9.5f * u, 5f * u, TemplateMath.readableOn(t.accent, WHITE), Weight.BLACK)
            Draw.draw(c, price, card.left, y); y += price.height + 1.6f * u
        }
        val L = t.text.labels
        val rows = listOfNotNull(
            t.text.year?.let { L.year to it }, t.text.mileage?.let { L.mileage to it },
            t.text.city?.let { L.city to it }, t.text.contact?.let { L.contact to it },
        )
        val rowH = (if (SafeArea.isStory(w, h)) 8.4f else 7.2f) * u
        for ((label, value) in rows) {
            if (y + rowH > card.bottom) return
            Draw.line(c, card.left, y, card.right, LINE, 0.25f * u)
            val lab = Draw.fit(label, cw * 0.45f, rowH, 1, 3.8f * u, 2.8f * u, MUTED)
            val v = Draw.fit(value, cw * 0.55f, rowH, 1, 4.4f * u, 3f * u, INK, Weight.BOLD, Layout.Alignment.ALIGN_OPPOSITE)
            Draw.draw(c, lab, card.left, y + (rowH - lab.height) / 2)
            Draw.draw(c, v, card.left + cw * 0.45f, y + (rowH - v.height) / 2)
            y += rowH
        }
        if (rows.isNotEmpty()) Draw.line(c, card.left, y, card.right, LINE, 0.25f * u)
        y += 1.6f * u
        for (hl in t.text.highlights) {
            val l = Draw.fit("✓  $hl", cw, 6f * u, 1, 4.2f * u, 3f * u, INK)
            if (y + l.height > card.bottom) return
            Draw.draw(c, l, card.left, y); y += l.height + 0.8f * u
        }
    }
}

/** Foto escurecida com lista de destaques e preço. */
object HighlightsTemplate : ListingTemplate {
    override val id = "highlights"
    override val nameRes = R.string.template_highlights
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 5.5f * u
        val s = SafeArea.of(w, h, m)
        Draw.photo(c, t.photo(0), RectF(0f, 0f, w, h))
        Draw.rect(c, RectF(0f, 0f, w, h), 0x99000000.toInt())
        var y = s.top
        val title = Draw.fit(t.text.title, s.width, h * 0.22f, 2, 7.4f * u, 4.5f * u, WHITE, Weight.BOLD)
        Draw.draw(c, title, s.left, y); y += title.height + 3f * u
        val probe = if (t.text.price.isNotEmpty()) Draw.pill(c, t.text.price, 0f, 0f, 9f * u, 5f * u, s.width, 0, 0, measureOnly = true) else null
        val limit = s.bottom - (probe?.height() ?: 0f) - 3f * u
        val items = t.text.highlights.ifEmpty { t.text.facts }
        for (item in items) {
            val l = Draw.fit("✓  $item", s.width, 9f * u, 1, 5.2f * u, 3.4f * u, WHITE)
            if (y + l.height > limit) break
            Draw.draw(c, l, s.left, y); y += l.height + 1.6f * u
        }
        if (probe != null) {
            Draw.pill(c, t.text.price, s.left, s.bottom - probe.height(), 9f * u, 5f * u, s.width, t.accent, TemplateMath.onColor(t.accent))
        }
    }
}

/** Moldura branca, foto com cantos arredondados e preço em selo. */
object MinimalTemplate : ListingTemplate {
    override val id = "minimal"
    override val nameRes = R.string.template_minimal
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val m = 4.5f * u
        val s = SafeArea.of(w, h, m)
        Draw.rect(c, RectF(0f, 0f, w, h), WHITE)
        val infoH = h * (if (portrait(w, h)) 0.15f else 0.2f)
        val photo = RectF(m, m, w - m, s.bottom - infoH)
        Draw.photo(c, t.photo(0), photo, radius = 2.5f * u)
        if (t.text.price.isNotEmpty()) {
            val inset = 2.5f * u
            Draw.pill(c, t.text.price, maxOf(photo.left + inset, s.left), maxOf(photo.top + inset, s.top), 7f * u, 4f * u, photo.width() - 2 * inset, t.accent, TemplateMath.onColor(t.accent))
        }
        var y = photo.bottom + 2.2f * u
        val title = Draw.fit(t.text.title, s.width, infoH * 0.45f, 1, 6f * u, 3.6f * u, INK, Weight.BOLD)
        Draw.draw(c, title, s.left, y); y += title.height + 0.6f * u
        val facts = t.text.facts.joinToString("  ·  ")
        if (facts.isNotEmpty() && s.bottom - y > 3f * u) {
            Draw.draw(c, Draw.fit(facts, s.width, s.bottom - y, 1, 4.2f * u, 2.8f * u, MUTED), s.left, y)
        }
    }
}

/** Capa só com fotos (sem texto): 1 grande + 2 menores, com respiro branco gelo entre elas. */
object PhotoGridCoverTemplate : ListingTemplate {
    override val id = "cover_photos"
    override val nameRes = R.string.cover_art_photos_only
    override fun draw(c: Canvas, w: Float, h: Float, t: TemplateContent) {
        val u = unit(w, h); val gap = 1.4f * u; val r = 1.8f * u
        Draw.rect(c, RectF(0f, 0f, w, h), ICE)
        val area = RectF(gap, gap, w - gap, h - gap)
        when (t.photos.size.coerceAtMost(3)) {
            0, 1 -> Draw.photo(c, t.photo(0), area, r)
            2 -> {
                val mid = (area.left + area.right) / 2
                Draw.photo(c, t.photo(0), RectF(area.left, area.top, mid - gap / 2, area.bottom), r)
                Draw.photo(c, t.photo(1), RectF(mid + gap / 2, area.top, area.right, area.bottom), r)
            }
            else -> {
                val bigR = area.left + area.width() * 0.64f
                val mid = (area.top + area.bottom) / 2
                Draw.photo(c, t.photo(0), RectF(area.left, area.top, bigR - gap / 2, area.bottom), r)
                Draw.photo(c, t.photo(1), RectF(bigR + gap / 2, area.top, area.right, mid - gap / 2), r)
                Draw.photo(c, t.photo(2), RectF(bigR + gap / 2, mid + gap / 2, area.right, area.bottom), r)
            }
        }
    }
}

/** Arte de capa do pacote (opcional): formato de marketplace, com ou sem os dados do anúncio. */
object CoverArt {
    val format = OutputFormat.MARKETPLACE
    fun template(withInfo: Boolean): ListingTemplate = if (withInfo) MosaicTemplate else PhotoGridCoverTemplate
}

object Templates {
    /** Os 3 do Brand Kit primeiro (o primeiro é o padrão de anúncios novos). */
    val all: List<ListingTemplate> = listOf(
        ImpactTemplate, MosaicTemplate, EditorialTemplate,
        ClassicTemplate, PriceTagTemplate, CollageTemplate, SpecSheetTemplate, HighlightsTemplate, MinimalTemplate,
    )
    fun byId(id: String?) = all.firstOrNull { it.id == id } ?: all.first()
}
