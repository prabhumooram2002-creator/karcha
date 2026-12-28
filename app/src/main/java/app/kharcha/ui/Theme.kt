package app.kharcha.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF0F5257), onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBE8), onPrimaryContainer = Color(0xFF00201F),
    secondary = Color(0xFFB86E00), onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFDDB3), onSecondaryContainer = Color(0xFF2A1700),
    background = Color(0xFFF7F7F4), onBackground = Color(0xFF1A1C1B),
    surface = Color(0xFFFFFFFF), onSurface = Color(0xFF1A1C1B),
    surfaceVariant = Color(0xFFE6ECEA), onSurfaceVariant = Color(0xFF414948),
    error = Color(0xFFB3261E),
)

private val Dark = darkColorScheme(
    primary = Color(0xFF7FD3CC), onPrimary = Color(0xFF003734),
    primaryContainer = Color(0xFF0F5257), onPrimaryContainer = Color(0xFFCDEBE8),
    secondary = Color(0xFFFFB955), onSecondary = Color(0xFF462A00),
    secondaryContainer = Color(0xFF643F00), onSecondaryContainer = Color(0xFFFFDDB3),
    background = Color(0xFF101413), onBackground = Color(0xFFE0E3E1),
    surface = Color(0xFF171C1B), onSurface = Color(0xFFE0E3E1),
    surfaceVariant = Color(0xFF26302E), onSurfaceVariant = Color(0xFFBFC9C6),
    error = Color(0xFFF2B8B5),
)

/** Category colours, picked by index. */
val Palette = listOf(
    Color(0xFFE4572E), Color(0xFF17BEBB), Color(0xFF3F88C5), Color(0xFFF2A007), Color(0xFF9B5DE5),
    Color(0xFF2E933C), Color(0xFFD7263D), Color(0xFF1B998B), Color(0xFFFF8C42), Color(0xFF6C757D),
    Color(0xFF8338EC), Color(0xFFEF476F), Color(0xFF06D6A0), Color(0xFF118AB2), Color(0xFFB5838D),
    Color(0xFF7D8F69), Color(0xFF5E60CE), Color(0xFF8D99AE), Color(0xFF2A9D8F), Color(0xFF52B788),
    Color(0xFFE9C46A), Color(0xFF4EA8DE), Color(0xFF90BE6D),
)

fun paletteColor(i: Int): Color = Palette[((i % Palette.size) + Palette.size) % Palette.size]

val ExpenseColor @Composable get() = if (isSystemInDarkTheme()) Color(0xFFFF8A80) else Color(0xFFB3261E)
val IncomeColor @Composable get() = if (isSystemInDarkTheme()) Color(0xFF7DDE92) else Color(0xFF1E7B34)

@Composable
fun KharchaTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
}
