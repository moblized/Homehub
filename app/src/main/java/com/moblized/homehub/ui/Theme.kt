package com.moblized.homehub.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.moblized.homehub.R
import com.moblized.homehub.supplements.Slot

private val Light = lightColorScheme(
    primary = Color(0xFF1F5FA8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFD3E4FB),
    onPrimaryContainer = Color(0xFF062A52),
    secondary = Color(0xFF4F6076),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD3E4FB),
    onSecondaryContainer = Color(0xFF062A52),
    error = Color(0xFFB3261E),
    background = Color(0xFFF3F6FB),
    onBackground = Color(0xFF141B24),
    surface = Color(0xFFF3F6FB),
    onSurface = Color(0xFF141B24),
    surfaceVariant = Color(0xFFDFE6F0),
    onSurfaceVariant = Color(0xFF4A5666),
    outline = Color(0xFF758294),
    outlineVariant = Color(0xFFC5CFDC),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFE9EFF7),
    surfaceContainerHigh = Color(0xFFFFFFFF),
    surfaceContainerHighest = Color(0xFFE1E8F2),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF9CC6FF),
    onPrimary = Color(0xFF05315F),
    primaryContainer = Color(0xFF1C4676),
    onPrimaryContainer = Color(0xFFD8E7FF),
    secondary = Color(0xFFB6C6DC),
    onSecondary = Color(0xFF203042),
    secondaryContainer = Color(0xFF1C4676),
    onSecondaryContainer = Color(0xFFD8E7FF),
    error = Color(0xFFFFB4AB),
    background = Color(0xFF0E1218),
    onBackground = Color(0xFFE2E8F0),
    surface = Color(0xFF0E1218),
    onSurface = Color(0xFFE2E8F0),
    surfaceVariant = Color(0xFF3A4452),
    onSurfaceVariant = Color(0xFFB3BFCE),
    outline = Color(0xFF808D9E),
    outlineVariant = Color(0xFF384250),
    surfaceContainerLowest = Color(0xFF090C11),
    surfaceContainerLow = Color(0xFF181E27),
    surfaceContainer = Color(0xFF161B23),
    surfaceContainerHigh = Color(0xFF1F2631),
    surfaceContainerHighest = Color(0xFF28303D),
)

private val Nunito = FontFamily(
    Font(R.font.nunito_medium, FontWeight.Normal),
    Font(R.font.nunito_medium, FontWeight.Medium),
    Font(R.font.nunito_semibold, FontWeight.SemiBold),
    Font(R.font.nunito_bold, FontWeight.Bold),
    Font(R.font.nunito_extrabold, FontWeight.ExtraBold),
)

private fun typography(): Typography {
    val t = Typography()
    fun TextStyle.of(weight: FontWeight) = copy(fontFamily = Nunito, fontWeight = weight)
    return Typography(
        displayLarge = t.displayLarge.of(FontWeight.ExtraBold),
        displayMedium = t.displayMedium.of(FontWeight.ExtraBold),
        displaySmall = t.displaySmall.of(FontWeight.ExtraBold),
        headlineLarge = t.headlineLarge.of(FontWeight.ExtraBold),
        headlineMedium = t.headlineMedium.of(FontWeight.ExtraBold),
        headlineSmall = t.headlineSmall.of(FontWeight.ExtraBold),
        titleLarge = t.titleLarge.of(FontWeight.ExtraBold),
        titleMedium = t.titleMedium.of(FontWeight.Bold),
        titleSmall = t.titleSmall.of(FontWeight.Bold),
        bodyLarge = t.bodyLarge.of(FontWeight.Medium),
        bodyMedium = t.bodyMedium.of(FontWeight.Medium),
        bodySmall = t.bodySmall.of(FontWeight.Medium),
        labelLarge = t.labelLarge.of(FontWeight.Bold),
        labelMedium = t.labelMedium.of(FontWeight.SemiBold),
        labelSmall = t.labelSmall.of(FontWeight.SemiBold),
    )
}

@Composable
fun HomeHubTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        typography = typography(),
        shapes = Shapes(
            extraSmall = RoundedCornerShape(10.dp),
            small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(28.dp),
        ),
        content = content,
    )
}

@Composable
@ReadOnlyComposable
fun isDark(): Boolean = MaterialTheme.colorScheme.background.luminance() < 0.5f

/** Each time of day has a light of its own: dawn, noon, dusk, night. */
@Composable
@ReadOnlyComposable
fun slotColor(slot: Slot): Color = when (slot) {
    Slot.MORNING -> if (isDark()) Color(0xFFFFC46B) else Color(0xFF9A5B00)
    Slot.MIDDAY -> if (isDark()) Color(0xFF7CD0F5) else Color(0xFF00688C)
    Slot.EVENING -> if (isDark()) Color(0xFFFFA98C) else Color(0xFFA8431F)
    Slot.BEDTIME -> if (isDark()) Color(0xFFBDB6FF) else Color(0xFF5349B0)
}

fun slotIcon(slot: Slot): Int = when (slot) {
    Slot.MORNING -> R.drawable.ic_sunrise
    Slot.MIDDAY -> R.drawable.ic_sun
    Slot.EVENING -> R.drawable.ic_sunset
    Slot.BEDTIME -> R.drawable.ic_moon
}

@Composable
@ReadOnlyComposable
fun doneColor(): Color = if (isDark()) Color(0xFF6FD8A0) else Color(0xFF1B7F4D)

@Composable
@ReadOnlyComposable
fun warningColors(): Pair<Color, Color> =
    if (isDark()) Color(0xFF3B2A0C) to Color(0xFFFFDDA6) else Color(0xFFFFEFD0) to Color(0xFF5A3A00)

/** The colors a supplement can have, for telling bottles apart. */
val PillColors = listOf(
    Color(0xFFF2B632), Color(0xFFEF7D57), Color(0xFFE0648C), Color(0xFF8F7BE0),
    Color(0xFF4A90E2), Color(0xFF2FB3B0), Color(0xFF56B870), Color(0xFF9A8577),
)

fun pillColor(index: Int): Color = PillColors[index.mod(PillColors.size)]
