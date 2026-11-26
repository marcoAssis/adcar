package br.app.king.plateoff.core.settings

import kotlin.math.sqrt

enum class ExportSize { COMPACT, STANDARD, ORIGINAL }

/** Lado maior da exportação, sem upscale e sem passar do que a memória do app comporta. */
object ExportSizePolicy {
    const val COMPACT_SIDE = 2048
    const val STANDARD_SIDE = 4096

    /**
     * ORIGINAL usa o tamanho da origem quando cabe na memória: a exportação mantém dois bitmaps ARGB (origem e
     * resultado), ~8 bytes/pixel; em 4:3, pixels ≈ 0,75·lado². Orçamento: metade do heap máximo.
     */
    fun maxSide(choice: ExportSize, sourceLongestSide: Int, maxHeapBytes: Long): Int {
        val memorySafe = sqrt((maxHeapBytes * 0.5) / (8 * 0.75)).toInt()
        val wanted = when (choice) {
            ExportSize.COMPACT -> COMPACT_SIDE
            ExportSize.STANDARD -> STANDARD_SIDE
            ExportSize.ORIGINAL -> sourceLongestSide
        }
        return minOf(wanted, sourceLongestSide, memorySafe).coerceAtLeast(1)
    }
}
