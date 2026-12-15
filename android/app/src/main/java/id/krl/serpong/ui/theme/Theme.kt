package id.krl.serpong.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object KrlColors {
    val EmeraldDeep = Color(0xFF0A4D32)
    val EmeraldPrimary = Color(0xFF0E6B45)
    val EmeraldAccent = Color(0xFF10B981)
    val EmeraldBright = Color(0xFF34D399)
    val EmeraldSoft = Color(0xFFD1FAE5)
    val EmeraldMuted = Color(0xFF064E3B)

    val LightBg = Color(0xFFF3F6F4)
    val LightSurface = Color(0xFFFFFFFF)
    val LightSurfaceVariant = Color(0xFFE9F0EC)
    val LightBorder = Color(0xFFDDE6E1)

    val DarkBg = Color(0xFF0B1410)
    val DarkSurface = Color(0xFF13201A)
    val DarkSurfaceVariant = Color(0xFF1B2D24)
    val DarkBorder = Color(0xFF263D31)
}

private val LightColors = lightColorScheme(
    primary = KrlColors.EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = KrlColors.EmeraldSoft,
    onPrimaryContainer = KrlColors.EmeraldMuted,
    secondary = KrlColors.EmeraldAccent,
    onSecondary = Color.White,
    secondaryContainer = KrlColors.EmeraldSoft,
    onSecondaryContainer = KrlColors.EmeraldMuted,
    tertiary = KrlColors.EmeraldPrimary,
    background = KrlColors.LightBg,
    onBackground = Color(0xFF0F172A),
    surface = KrlColors.LightSurface,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = KrlColors.LightSurfaceVariant,
    onSurfaceVariant = Color(0xFF475569),
    outlineVariant = KrlColors.LightBorder
)

private val DarkColors = darkColorScheme(
    primary = KrlColors.EmeraldBright,
    onPrimary = Color(0xFF052E1C),
    primaryContainer = Color(0xFF134E36),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = KrlColors.EmeraldAccent,
    onSecondary = Color(0xFF052E1C),
    secondaryContainer = Color(0xFF1F4D39),
    onSecondaryContainer = Color(0xFFD1FAE5),
    tertiary = KrlColors.EmeraldBright,
    background = KrlColors.DarkBg,
    onBackground = Color(0xFFF1F5F9),
    surface = KrlColors.DarkSurface,
    onSurface = Color(0xFFF1F5F9),
    surfaceVariant = KrlColors.DarkSurfaceVariant,
    onSurfaceVariant = Color(0xFF94A3B8),
    outlineVariant = KrlColors.DarkBorder
)

@Composable
fun KrlSerpongTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        content = content
    )
}
