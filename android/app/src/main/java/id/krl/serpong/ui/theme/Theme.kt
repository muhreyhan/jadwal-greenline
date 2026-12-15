package id.krl.serpong.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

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

/** Apakah tema Liquid Glass sedang aktif. */
val LocalGlass = compositionLocalOf { false }

/**
 * Skema warna kaca: semua permukaan translusen (putih berintensitas rendah) di atas
 * [GlassBackdrop], sehingga kartu yang memakai `colorScheme.surface` otomatis menjadi kaca.
 * Permukaan yang harus solid (sheet, dialog) memakai `surfaceContainer*`.
 */
private val GlassColors = darkColorScheme(
    primary = KrlColors.EmeraldBright,
    onPrimary = Color(0xFF052E1C),
    primaryContainer = KrlColors.EmeraldAccent.copy(alpha = 0.28f),
    onPrimaryContainer = Color(0xFFD1FAE5),
    secondary = KrlColors.EmeraldAccent,
    onSecondary = Color(0xFF052E1C),
    secondaryContainer = Color.White.copy(alpha = 0.16f),
    onSecondaryContainer = Color.White,
    tertiary = KrlColors.EmeraldBright,
    background = Color(0xFF04100B),
    onBackground = Color.White,
    surface = Color.White.copy(alpha = 0.09f),
    onSurface = Color(0xFFF4FBF7),
    surfaceVariant = Color.White.copy(alpha = 0.13f),
    onSurfaceVariant = Color(0xFFB4CCC0),
    outlineVariant = Color.White.copy(alpha = 0.20f),
    errorContainer = Color(0xFFFB7185).copy(alpha = 0.22f),
    onErrorContainer = Color(0xFFFFE4E6),
    surfaceContainerLow = Color(0xFF0C2118),
    surfaceContainer = Color(0xFF0E271C),
    surfaceContainerHigh = Color(0xFF123022)
)

/** Border kaca: kilau terang di sudut kiri-atas yang memudar (efek specular). */
@Composable
fun glassBorder(width: androidx.compose.ui.unit.Dp = 1.dp): BorderStroke =
    if (LocalGlass.current) {
        BorderStroke(
            width,
            Brush.linearGradient(
                listOf(
                    Color.White.copy(alpha = 0.60f),
                    Color.White.copy(alpha = 0.10f),
                    Color.White.copy(alpha = 0.04f),
                    Color.White.copy(alpha = 0.30f)
                )
            )
        )
    } else {
        BorderStroke(width, MaterialTheme.colorScheme.outlineVariant)
    }

/** Latar bergradien dengan "cairan" warna yang bergeser pelan; dibelakang semua kartu kaca. */
@Composable
fun GlassBackdrop(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "glassBackdrop")
    val phase = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(22_000, easing = LinearEasing), RepeatMode.Reverse),
        label = "phase"
    )
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF04100B))
    ) {
        // phase dibaca di dalam draw scope: hanya menggambar ulang, tanpa recomposition.
        val p = phase.value
        val w = size.width
        val h = size.height
        fun blob(color: Color, cx: Float, cy: Float, radius: Float) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(color, Color.Transparent),
                    center = Offset(cx, cy),
                    radius = radius
                ),
                radius = radius,
                center = Offset(cx, cy)
            )
        }
        blob(Color(0xFF10B981).copy(alpha = 0.55f), w * (0.15f + 0.30f * p), h * (0.12f + 0.10f * p), w * 0.95f)
        blob(Color(0xFF0891B2).copy(alpha = 0.40f), w * (0.95f - 0.35f * p), h * (0.38f + 0.12f * p), w * 0.85f)
        blob(Color(0xFF2563EB).copy(alpha = 0.30f), w * (0.10f + 0.25f * p), h * (0.80f - 0.15f * p), w * 0.90f)
        blob(Color(0xFF84CC16).copy(alpha = 0.18f), w * (0.85f - 0.30f * p), h * (0.95f - 0.10f * p), w * 0.70f)
    }
}

@Composable
fun KrlSerpongTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    glass: Boolean = false,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(LocalGlass provides glass) {
        MaterialTheme(
            colorScheme = when {
                glass -> GlassColors
                darkTheme -> DarkColors
                else -> LightColors
            },
            content = content
        )
    }
}
