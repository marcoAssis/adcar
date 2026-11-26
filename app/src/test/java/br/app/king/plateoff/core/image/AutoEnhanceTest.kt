package br.app.king.plateoff.core.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.random.Random

class AutoEnhanceTest {

    private fun rgb(r: Int, g: Int, b: Int) = (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    private fun r(p: Int) = (p shr 16) and 0xFF
    private fun g(p: Int) = (p shr 8) and 0xFF
    private fun b(p: Int) = p and 0xFF

    /** Foto "boa": tons do preto ao branco, cinza neutro em média. */
    private fun wellExposed(n: Int = 20_000): IntArray {
        val rnd = Random(1)
        return IntArray(n) { val v = rnd.nextInt(256); rgb(v, v, v) }
    }

    private fun enhance(px: IntArray): IntArray {
        val params = AutoEnhance.analyze(px)
        return px.copyOf().also { AutoEnhance.apply(it, it.size, params) }
    }

    @Test fun wellExposedNeutralPhotoBarelyChanges() {
        val src = wellExposed()
        val out = enhance(src)
        val maxDiff = src.indices.maxOf { abs(r(src[it]) - r(out[it])) }
        assertTrue("mudou demais: $maxDiff", maxDiff <= 6)
    }

    @Test fun darkPhotoIsBrightenedButCapped() {
        val rnd = Random(2)
        val src = IntArray(20_000) { val v = rnd.nextInt(10, 90); rgb(v, v, v) }
        val out = enhance(src)
        val before = src.map { r(it) }.average()
        val after = out.map { r(it) }.average()
        assertTrue("não clareou: $before -> $after", after > before)
        // Ganho dos níveis limitado a +0,5 EV, mais gama leve: nunca vira foto clara.
        assertTrue("clareou demais: $before -> $after", after < before * 2.0)
    }

    @Test fun warmCastIsOnlyPartiallyCorrected() {
        val rnd = Random(3)
        val src = IntArray(20_000) { val v = rnd.nextInt(40, 200); rgb((v * 1.25).toInt().coerceAtMost(255), v, (v * 0.8).toInt()) }
        val out = enhance(src)
        val ratioBefore = src.map { r(it) }.average() / src.map { b(it) }.average()
        val ratioAfter = out.map { r(it) }.average() / out.map { b(it) }.average()
        assertTrue("não corrigiu: $ratioBefore -> $ratioAfter", ratioAfter < ratioBefore)
        // Correção parcial: continua mais quente que neutro (não muda a cor do carro).
        assertTrue("corrigiu demais: $ratioAfter", ratioAfter > 1.15)
    }

    @Test fun strongColorStaysTheSameHue() {
        // Carro vermelho saturado ocupando a foto: o vermelho não pode virar outra cor.
        val rnd = Random(4)
        val src = IntArray(20_000) { if (it % 3 == 0) { val v = rnd.nextInt(256); rgb(v, v, v) } else rgb(190, 25, 30) }
        val out = enhance(src)
        val red = out[1]
        assertTrue(r(red) > 150 && g(red) < 60 && b(red) < 60)
    }

    @Test fun alphaIsPreserved() {
        val px = intArrayOf((0x80 shl 24) or 0x404040, (0x10 shl 24) or 0xC0C0C0)
        AutoEnhance.apply(px, px.size, AutoEnhance.analyze(px))
        assertEquals(0x80, px[0] ushr 24)
        assertEquals(0x10, px[1] ushr 24)
    }

    @Test fun uniformImageDoesNotCrash() {
        val px = IntArray(100) { rgb(0, 0, 0) }
        AutoEnhance.apply(px, px.size, AutoEnhance.analyze(px))
        val white = IntArray(100) { rgb(255, 255, 255) }
        AutoEnhance.apply(white, white.size, AutoEnhance.analyze(white))
        assertEquals(255, r(white[0]))
    }
}
