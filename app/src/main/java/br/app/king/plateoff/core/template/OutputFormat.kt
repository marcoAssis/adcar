package br.app.king.plateoff.core.template

/** Formatos de saída do anúncio, em pixels de exportação. */
enum class OutputFormat(val width: Int, val height: Int, val label: String) {
    FEED_SQUARE(1080, 1080, "Feed 1:1"),
    FEED_PORTRAIT(1080, 1350, "Feed 4:5"),
    STORY(1080, 1920, "Stories 9:16"),
    MARKETPLACE(1600, 1200, "Marketplace 4:3");

    val aspect get() = width.toFloat() / height

    companion object {
        val DEFAULT = listOf(FEED_PORTRAIT, STORY)

        fun parse(names: List<String>): List<OutputFormat> =
            names.mapNotNull { n -> entries.firstOrNull { it.name == n } }.distinct().ifEmpty { DEFAULT }
    }
}
