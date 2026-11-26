package br.app.king.plateoff.core.geometry

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** Conversões entre máscaras normalizadas e pixels de uma imagem de tamanho [imageWidth]×[imageHeight]. */
object MaskGeometry {

    /** Tamanho mínimo de uma máscara, em pixels, para continuar selecionável e visível. */
    const val MIN_SIZE_PX = 12f

    fun center(mask: PlateMask, imageWidth: Int, imageHeight: Int) =
        PxPoint(mask.cx * imageWidth, mask.cy * imageHeight)

    fun halfSize(mask: PlateMask, imageWidth: Int, imageHeight: Int) =
        PxPoint(mask.w * imageWidth / 2f, mask.h * imageHeight / 2f)

    /** Cantos girados em pixels, na ordem: superior-esquerdo, superior-direito, inferior-direito, inferior-esquerdo. */
    fun corners(mask: PlateMask, imageWidth: Int, imageHeight: Int): List<PxPoint> {
        val c = center(mask, imageWidth, imageHeight)
        val hs = halfSize(mask, imageWidth, imageHeight)
        return listOf(
            PxPoint(-hs.x, -hs.y), PxPoint(hs.x, -hs.y), PxPoint(hs.x, hs.y), PxPoint(-hs.x, hs.y),
        ).map { rotate(it, mask.rotationDegrees).let { p -> PxPoint(p.x + c.x, p.y + c.y) } }
    }

    /** Retângulo alinhado aos eixos que contém a máscara girada. */
    fun bounds(mask: PlateMask, imageWidth: Int, imageHeight: Int): PxRect {
        val pts = corners(mask, imageWidth, imageHeight)
        return PxRect(pts.minOf { it.x }, pts.minOf { it.y }, pts.maxOf { it.x }, pts.maxOf { it.y })
    }

    /** Leva um ponto em pixels da imagem para o sistema local da máscara (origem no centro, sem rotação). */
    fun toLocal(mask: PlateMask, imageWidth: Int, imageHeight: Int, point: PxPoint): PxPoint {
        val c = center(mask, imageWidth, imageHeight)
        return rotate(PxPoint(point.x - c.x, point.y - c.y), -mask.rotationDegrees)
    }

    fun contains(mask: PlateMask, imageWidth: Int, imageHeight: Int, point: PxPoint, slopPx: Float = 0f): Boolean {
        val local = toLocal(mask, imageWidth, imageHeight, point)
        val hs = halfSize(mask, imageWidth, imageHeight)
        return abs(local.x) <= hs.x + slopPx && abs(local.y) <= hs.y + slopPx
    }

    /** Cria uma máscara a partir de uma caixa em pixels (ex.: saída do detector, já na imagem orientada). */
    fun fromPixelBox(
        id: String,
        box: PxRect,
        imageWidth: Int,
        imageHeight: Int,
        style: MaskStyle,
        source: MaskSource,
    ) = PlateMask(
        id = id,
        cx = (box.left + box.right) / 2f / imageWidth,
        cy = (box.top + box.bottom) / 2f / imageHeight,
        w = box.width / imageWidth,
        h = box.height / imageHeight,
        style = style,
        source = source,
    )

    /** Aumenta a máscara em [fraction] por dimensão (0,12 = 12%), preferindo cobertura a precisão visual. */
    fun expand(mask: PlateMask, fraction: Float) =
        mask.copy(w = mask.w * (1f + fraction), h = mask.h * (1f + fraction))

    /** Move a máscara em pixels. O centro fica dentro da imagem. */
    fun moveBy(mask: PlateMask, imageWidth: Int, imageHeight: Int, dxPx: Float, dyPx: Float) = mask.copy(
        cx = (mask.cx + dxPx / imageWidth).coerceIn(0f, 1f),
        cy = (mask.cy + dyPx / imageHeight).coerceIn(0f, 1f),
    )

    /**
     * Redimensiona simetricamente em torno do centro para que o canto fique sob [handle] (pixels da imagem),
     * respeitando a rotação da máscara.
     */
    fun resizeToHandle(mask: PlateMask, imageWidth: Int, imageHeight: Int, handle: PxPoint): PlateMask {
        val local = toLocal(mask, imageWidth, imageHeight, handle)
        val halfW = max(abs(local.x), MIN_SIZE_PX / 2f)
        val halfH = max(abs(local.y), MIN_SIZE_PX / 2f)
        return mask.copy(
            w = min(2f * halfW / imageWidth, 2f),
            h = min(2f * halfH / imageHeight, 2f),
        )
    }

    fun rotate(p: PxPoint, degrees: Float): PxPoint {
        if (degrees == 0f) return p
        val r = Math.toRadians(degrees.toDouble())
        val c = cos(r).toFloat()
        val s = sin(r).toFloat()
        return PxPoint(p.x * c - p.y * s, p.x * s + p.y * c)
    }
}
