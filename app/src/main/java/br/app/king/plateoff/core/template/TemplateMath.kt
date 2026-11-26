package br.app.king.plateoff.core.template

import kotlin.math.roundToInt

/** Contas de layout puras (testáveis sem Android). */
object TemplateMath {

    /** Recorte "cover" da origem para preencher [dstW]×[dstH] sem distorcer, centrado. Retorna (left, top, right, bottom). */
    fun coverCrop(srcW: Int, srcH: Int, dstW: Float, dstH: Float): IntArray {
        val srcAspect = srcW.toFloat() / srcH
        val dstAspect = dstW / dstH
        return if (srcAspect > dstAspect) {
            val cropW = (srcH * dstAspect).roundToInt().coerceIn(1, srcW)
            val left = (srcW - cropW) / 2
            intArrayOf(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / dstAspect).roundToInt().coerceIn(1, srcH)
            val top = (srcH - cropH) / 2
            intArrayOf(0, top, srcW, top + cropH)
        }
    }

    /** Luminância relativa (WCAG) de uma cor ARGB. */
    fun luminance(argb: Int): Double {
        fun ch(c: Int): Double {
            val s = c / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        return 0.2126 * ch((argb shr 16) and 0xFF) + 0.7152 * ch((argb shr 8) and 0xFF) + 0.0722 * ch(argb and 0xFF)
    }

    fun contrastRatio(a: Int, b: Int): Double {
        val la = luminance(a)
        val lb = luminance(b)
        return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
    }

    /**
     * Cor de destaque usada como TEXTO sobre [background]: escurece (ou clareia, em fundo escuro) até atingir
     * [minRatio]. Ex.: amarelo vira mostarda escura sobre branco, em vez de texto ilegível.
     */
    fun readableOn(color: Int, background: Int, minRatio: Double = 4.5): Int {
        var c = color
        val target = if (luminance(background) > 0.5) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
        var i = 0
        while (contrastRatio(c, background) < minRatio && i < 20) {
            c = mix(c, target, 0.1f)
            i++
        }
        return c
    }

    fun mix(a: Int, b: Int, t: Float): Int {
        fun ch(shift: Int) = (((a shr shift) and 0xFF) * (1 - t) + ((b shr shift) and 0xFF) * t).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }

    /** Branco ou quase-preto, o que der mais contraste sobre [background]. */
    fun onColor(background: Int): Int {
        val white = 0xFFFFFFFF.toInt()
        val dark = 0xFF111111.toInt()
        return if (contrastRatio(background, white) >= contrastRatio(background, dark)) white else dark
    }
}

/**
 * Área onde vai a informação essencial (preço, título, contato). Em Stories (9:16) usa as margens recomendadas
 * pelo Brand Kit — 64 px nas laterais, 240 px no topo e 300 px embaixo em 1080×1920 — para o texto não ficar
 * sob a interface dos apps de Stories. Nos outros formatos, a margem [m] do template. Fotos podem ocupar as bordas.
 */
data class SafeArea(val left: Float, val top: Float, val right: Float, val bottom: Float) {
    val width get() = right - left
    val height get() = bottom - top

    companion object {
        fun isStory(w: Float, h: Float) = h > w * 1.6f

        fun of(w: Float, h: Float, m: Float): SafeArea =
            if (isStory(w, h)) {
                val side = maxOf(m, w * 64f / 1080f)
                SafeArea(side, maxOf(m, h * 240f / 1920f), w - side, h - maxOf(m, h * 300f / 1920f))
            } else SafeArea(m, m, w - m, h - m)
    }
}
