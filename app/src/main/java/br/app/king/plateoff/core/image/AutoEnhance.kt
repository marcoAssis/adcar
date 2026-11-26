package br.app.king.plateoff.core.image

import kotlin.math.ceil
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt

/** Curvas por canal (R, G, B: 256 entradas cada) e intensidade da vibração. */
class EnhanceParams(val red: IntArray, val green: IntArray, val blue: IntArray, val vibrance: Float)

/**
 * Ajuste automático SUTIL para fotos de anúncio: corrige, não embeleza. Nada que esconda defeito (sem suavização,
 * nitidez ou filtro de estilo). Tudo com teto:
 * - níveis: estica preto/branco, ganho máximo [MAX_GAIN] (+0,5 EV) e preto no máximo [MAX_BLACK];
 * - sombras: gama só para clarear foto escura, nunca abaixo de [MIN_GAMMA];
 * - balanço de branco: "mundo cinza" nos tons médios, só [WB_STRENGTH] da correção e no máximo ±[WB_MAX] por canal
 *   (não muda a cor do carro);
 * - vibração: +[VIBRANCE] só nos tons pouco saturados.
 *
 * É pontual (cada pixel depende só dele mesmo), então pode rodar antes das máscaras de placa sem afetar a ocultação.
 * Puro Kotlin (sem Android) para testar na JVM; [PhotoEnhancer] aplica em Bitmap.
 */
object AutoEnhance {
    const val MAX_GAIN = 1.41f
    const val MAX_BLACK = 20
    const val MIN_GAMMA = 0.88f
    const val TARGET_MEAN = 0.45f
    const val WB_STRENGTH = 0.5f
    const val WB_MAX = 0.08f
    const val VIBRANCE = 0.10f
    private const val CLIP = 0.005

    private fun luma(r: Int, g: Int, b: Int) = (r * 77 + g * 150 + b * 29) shr 8

    /** Mede a foto (de preferência uma amostra reduzida) e monta as curvas. */
    fun analyze(pixels: IntArray, count: Int = pixels.size): EnhanceParams {
        val hist = IntArray(256)
        var sr = 0.0; var sg = 0.0; var sb = 0.0; var mid = 0
        for (i in 0 until count) {
            val p = pixels[i]
            val r = (p shr 16) and 0xFF; val g = (p shr 8) and 0xFF; val b = p and 0xFF
            val y = luma(r, g, b)
            hist[y]++
            if (y in 38..218) { sr += r; sg += g; sb += b; mid++ }
        }
        if (count == 0) return identity()

        val lo = percentile(hist, count, CLIP)
        val hi = percentile(hist, count, 1 - CLIP)
        val black = min(lo, MAX_BLACK)
        val white = max(hi, max(black + 1, ceil(black + (255 - black) / MAX_GAIN).toInt()))

        // Balanço de branco parcial: só com tons médios suficientes para medir.
        val gains = if (mid >= count / 20 && sr > 0 && sg > 0 && sb > 0) {
            val avg = (sr + sg + sb) / 3
            listOf(sr, sg, sb).map { (1 + WB_STRENGTH * (avg / it - 1)).toFloat().coerceIn(1 - WB_MAX, 1 + WB_MAX) }
        } else listOf(1f, 1f, 1f)

        // Brilho médio depois dos níveis decide o gama das sombras.
        var sum = 0.0
        for (y in 0..255) if (hist[y] > 0) sum += hist[y] * levels(y.toFloat(), black, white)
        val mean = (sum / count).toFloat()
        val gamma = if (mean in 0.01f..TARGET_MEAN) (ln(TARGET_MEAN) / ln(mean)).coerceIn(MIN_GAMMA, 1f) else 1f

        fun curve(gain: Float) = IntArray(256) { v -> (levels(v * gain, black, white).pow(gamma) * 255f).roundToInt().coerceIn(0, 255) }
        return EnhanceParams(curve(gains[0]), curve(gains[1]), curve(gains[2]), VIBRANCE)
    }

    fun identity() = IntArray(256) { it }.let { EnhanceParams(it, it, it, 0f) }

    private fun levels(v: Float, black: Int, white: Int) = ((v - black) / (white - black)).coerceIn(0f, 1f)

    private fun percentile(hist: IntArray, total: Int, q: Double): Int {
        val target = (total * q).toLong()
        var acc = 0L
        for (i in 0..255) { acc += hist[i]; if (acc > target) return i }
        return 255
    }

    /** Aplica no lugar em [pixels] (ARGB), preservando o alfa. */
    fun apply(pixels: IntArray, count: Int, p: EnhanceParams) {
        // Inteiros em ponto fixo (8 bits): fator = 1 + vib·(1 − saturação) = 1 + vib·mn/mx. Roda em fotos de 12 MP.
        val vib = (p.vibrance * 256).roundToInt()
        val red = p.red; val green = p.green; val blue = p.blue
        for (i in 0 until count) {
            val px = pixels[i]
            var r = red[(px shr 16) and 0xFF]; var g = green[(px shr 8) and 0xFF]; var b = blue[px and 0xFF]
            if (vib > 0) {
                val mx = max(r, max(g, b)); val mn = min(r, min(g, b))
                if (mx != mn) {
                    val f = 256 + vib * mn / mx
                    val y = luma(r, g, b)
                    r = (y + (((r - y) * f) shr 8)).coerceIn(0, 255)
                    g = (y + (((g - y) * f) shr 8)).coerceIn(0, 255)
                    b = (y + (((b - y) * f) shr 8)).coerceIn(0, 255)
                }
            }
            pixels[i] = (px and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
        }
    }
}
