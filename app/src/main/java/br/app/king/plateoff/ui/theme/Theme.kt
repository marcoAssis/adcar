package br.app.king.plateoff.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import br.app.king.plateoff.R

/**
 * Identidade AdCar (Brand Kit v1.0, conceito 05 — Movimento; tokens em AdCar-Brand-Kit/design/adcar-tokens.json).
 * Sem cores dinâmicas: a marca precisa ser estável. Cobalto = ação principal; grafite = texto; menta = destaque pontual.
 */
object AdCarColors {
    val Cobalt = Color(0xFF2458F5)
    val Graphite = Color(0xFF141B26)
    val Ice = Color(0xFFF6F8FA)
    val Mint = Color(0xFFC4F4D2)
    val White = Color(0xFFFFFFFF)
    val CobaltLight = Color(0xFF9AB4FF)
}

private val Light = lightColorScheme(
    primary = AdCarColors.Cobalt,
    onPrimary = AdCarColors.White,
    primaryContainer = Color(0xFFDFE6FF),
    onPrimaryContainer = Color(0xFF10286E),
    secondary = Color(0xFF41566B),
    onSecondary = AdCarColors.White,
    secondaryContainer = AdCarColors.Mint,
    onSecondaryContainer = AdCarColors.Graphite,
    tertiary = Color(0xFF24613B),
    onTertiary = AdCarColors.White,
    tertiaryContainer = Color(0xFFDDF8E4),
    onTertiaryContainer = Color(0xFF10351D),
    background = AdCarColors.Ice,
    onBackground = AdCarColors.Graphite,
    surface = AdCarColors.White,
    onSurface = AdCarColors.Graphite,
    surfaceVariant = Color(0xFFE9EDF3),
    onSurfaceVariant = Color(0xFF526074),
    // Superfícies elevadas (cards, menus, diálogos) neutras, sem o lilás padrão do Material.
    surfaceContainerLowest = AdCarColors.White,
    surfaceContainerLow = Color(0xFFF9FAFC),
    surfaceContainer = Color(0xFFF0F3F7),
    surfaceContainerHigh = Color(0xFFEAEEF3),
    surfaceContainerHighest = Color(0xFFE4E9EF),
    outline = Color(0xFF747E8D),
    outlineVariant = Color(0xFFD9DFE8),
    error = Color(0xFFB42318),
    onError = AdCarColors.White,
    errorContainer = Color(0xFFFEE4E2),
    onErrorContainer = Color(0xFF7A271A),
)

private val Dark = darkColorScheme(
    primary = AdCarColors.CobaltLight,
    onPrimary = Color(0xFF08236E),
    primaryContainer = Color(0xFF173C9B),
    onPrimaryContainer = Color(0xFFE1E8FF),
    secondary = Color(0xFFB6C9E0),
    onSecondary = Color(0xFF203449),
    secondaryContainer = Color(0xFF254532),
    onSecondaryContainer = Color(0xFFD1F8D9),
    tertiary = AdCarColors.Mint,
    onTertiary = Color(0xFF10351D),
    tertiaryContainer = Color(0xFF254532),
    onTertiaryContainer = Color(0xFFD1F8D9),
    background = Color(0xFF10151D),
    onBackground = Color(0xFFF4F6FA),
    surface = AdCarColors.Graphite,
    onSurface = Color(0xFFF4F6FA),
    surfaceVariant = Color(0xFF303A47),
    onSurfaceVariant = Color(0xFFCFD7E3),
    surfaceContainerLowest = Color(0xFF0B0F15),
    surfaceContainerLow = Color(0xFF141B26),
    surfaceContainer = Color(0xFF18202C),
    surfaceContainerHigh = Color(0xFF212A37),
    surfaceContainerHighest = Color(0xFF2B3542),
    outline = Color(0xFF919BAA),
    outlineVariant = Color(0xFF47515F),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
)

private val AdCarShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/**
 * Plus Jakarta Sans embutida (fonte variável, OFL — ver THIRD_PARTY_NOTICES.md), sem download em runtime.
 * Glifos ausentes (ex.: devanágari, para idiomas futuros) caem no sans-serif do sistema.
 */
private fun jakarta(weight: Int) = Font(
    R.font.plus_jakarta_sans,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight)),
)

val PlusJakartaSans = FontFamily(jakarta(400), jakarta(500), jakarta(600), jakarta(700), jakarta(800))

/** Pesos do kit: 400 corpo; 500/600 rótulos; 700 títulos; 800 hero/preço. */
private fun adCarTypography(font: FontFamily): Typography {
    val t = Typography()
    fun TextStyle.w(weight: Int) = copy(fontFamily = font, fontWeight = FontWeight(weight))
    return Typography(
        displayLarge = t.displayLarge.w(800),
        displayMedium = t.displayMedium.w(800),
        displaySmall = t.displaySmall.w(800),
        headlineLarge = t.headlineLarge.w(700),
        headlineMedium = t.headlineMedium.w(700),
        headlineSmall = t.headlineSmall.w(700),
        titleLarge = t.titleLarge.w(700),
        titleMedium = t.titleMedium.w(600),
        titleSmall = t.titleSmall.w(600),
        bodyLarge = t.bodyLarge.w(400),
        bodyMedium = t.bodyMedium.w(400),
        bodySmall = t.bodySmall.w(400),
        labelLarge = t.labelLarge.w(600),
        labelMedium = t.labelMedium.w(500),
        labelSmall = t.labelSmall.w(500),
    )
}

@Composable
fun AdCarTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) Dark else Light,
        typography = adCarTypography(PlusJakartaSans),
        shapes = AdCarShapes,
        content = content,
    )
}

/** Seleção principal em cobalto (kit: cobalto = seleção; menta só para destaques pontuais, não para chips). */
@Composable
fun adCarChipColors() = androidx.compose.material3.FilterChipDefaults.filterChipColors(
    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
)
