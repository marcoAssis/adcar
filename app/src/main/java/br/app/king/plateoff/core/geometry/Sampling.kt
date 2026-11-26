package br.app.king.plateoff.core.geometry

/** Maior potência de 2 que mantém o lado maior >= [maxSide] após a amostragem (o ajuste fino vem depois, por escala). */
fun inSampleSizeFor(width: Int, height: Int, maxSide: Int): Int {
    var sample = 1
    val longest = maxOf(width, height)
    while (longest / (sample * 2) >= maxSide) sample *= 2
    return sample
}
