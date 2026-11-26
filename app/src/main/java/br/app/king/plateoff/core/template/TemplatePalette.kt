package br.app.king.plateoff.core.template

/** Cores de destaque oferecidas (todas com contraste >= 4,5:1 para o texto escolhido por onColor). */
object TemplatePalette {
    val accents = listOf(
        0xFF2458F5.toInt(), // cobalto (marca AdCar)
        0xFF141B26.toInt(), // grafite (marca)
        0xFFC4F4D2.toInt(), // menta (marca; texto grafite por cima)
        0xFFC62839.toInt(), // vermelho
        0xFF0F7B6C.toInt(), // verde
        0xFFE86A1C.toInt(), // laranja
    )
    val default get() = accents.first()
}
