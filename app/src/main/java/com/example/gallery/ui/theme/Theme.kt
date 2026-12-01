package com.example.gallery.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.gallery.R

val Purple = Color(0xFF4B1F6F)
val PurpleLight = Color(0xFF7A4FA0)
val Lavender = Color(0xFFF3EEFA)

val Poppins = FontFamily(
    Font(R.font.poppins_regular, FontWeight.Normal),
    Font(R.font.poppins_medium, FontWeight.Medium),
    Font(R.font.poppins_semibold, FontWeight.SemiBold),
    Font(R.font.poppins_bold, FontWeight.Bold),
    Font(R.font.poppins_extrabold, FontWeight.ExtraBold),
)

val LightBg = Color(0xFFF7F4FB)
val DarkBg = Color(0xFF0F0B14)
private val InkLight = Color(0xFF1A1325)
private val InkLightSecondary = Color(0xFF6B6478)

private val LightColors = lightColorScheme(
    primary = Purple,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEADDF7),
    onPrimaryContainer = Purple,
    secondary = PurpleLight,
    background = LightBg,
    onBackground = InkLight,
    surface = Color.White,
    onSurface = InkLight,
    surfaceVariant = Color(0xFFF1ECF6),
    onSurfaceVariant = InkLightSecondary,
    inverseSurface = Color(0xFF2A2133),
    inverseOnSurface = Color(0xFFF7F4FB),
    inversePrimary = Color(0xFFD6B4F5),
    outline = Color(0xFFDCD4E4),
    error = Color(0xFFD0364B),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFB98CE0),
    onPrimary = Color(0xFF2A0D42),
    primaryContainer = Purple,
    onPrimaryContainer = Color(0xFFF0E4FB),
    secondary = Color(0xFFCDB3E3),
    background = DarkBg,
    onBackground = Color(0xFFF1ECF6),
    surface = Color(0xFF1D1A22),
    onSurface = Color(0xFFF1ECF6),
    surfaceVariant = Color(0xFF2A2531),
    onSurfaceVariant = Color(0xFFB7AEC2),
    outline = Color(0xFF3D3646),
    error = Color(0xFFFF6B7F),
)

/** App-specific colour tokens beyond Material's colorScheme. Read via [LocalAppColors]. */
@Immutable
data class AppColors(
    val backgroundBrush: Brush,
    val accent: Color,
    val onAccent: Color,
    val navSurface: Color,
    val shadow: Color,
    val isDark: Boolean,
    /** Frosted glass labels: fill over the blurred backdrop, top/bottom shade, rim and text. */
    val glassFill: Color,
    val glassFillNoBlur: Color,
    val glassShade: List<Color>,
    val glassRim: List<Color>,
    val onGlass: Color,
    val onGlassVariant: Color,
    val glassTextShadow: Shadow?,
    /** Text/icons drawn straight on photos (with [mediaScrim]); same in both themes for legibility. */
    val onMedia: Color,
    val mediaScrim: Color,
    val emptyArt: List<Color>,
    val splashBg: Color,
    val splashTitle: Color,
    val splashSubtitle: Color,
    val splashGlow: Color,
)

private val MediaShadow = Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 1.5f), 8f)

private val DarkAppColors = AppColors(
    backgroundBrush = Brush.verticalGradient(listOf(Color(0xFF17131C), Color(0xFF100E13))),
    accent = Color(0xFF6A3596),
    onAccent = Color.White,
    navSurface = Color(0xFF231F29),
    shadow = Color.Black,
    isDark = true,
    glassFill = Color.White.copy(alpha = 0.14f),
    glassFillNoBlur = Color.White.copy(alpha = 0.22f),
    glassShade = listOf(Color.Black.copy(alpha = 0.10f), Color.Black.copy(alpha = 0.26f)),
    glassRim = listOf(Color.White.copy(alpha = 0.7f), Color.White.copy(alpha = 0.15f)),
    onGlass = Color.White,
    onGlassVariant = Color.White.copy(alpha = 0.88f),
    glassTextShadow = MediaShadow,
    onMedia = Color.White,
    mediaScrim = Color.Black,
    emptyArt = listOf(Color(0xFF8E5BB8), Purple, Color(0xFF2B0F42)),
    splashBg = DarkBg,
    splashTitle = Color(0xFFF1ECF6),
    splashSubtitle = Color(0xFFB7AEC2),
    splashGlow = PurpleLight,
)

private val LightAppColors = AppColors(
    backgroundBrush = Brush.verticalGradient(listOf(LightBg, Color.White)),
    accent = Purple,
    onAccent = Color.White,
    navSurface = Color.White,
    shadow = Purple,
    isDark = false,
    glassFill = Color.White.copy(alpha = 0.58f),
    glassFillNoBlur = Color.White.copy(alpha = 0.78f),
    glassShade = listOf(Color.White.copy(alpha = 0.10f), Color.White.copy(alpha = 0.02f)),
    glassRim = listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.45f)),
    onGlass = InkLight,
    onGlassVariant = Color(0xFF4A4255),
    glassTextShadow = null,
    onMedia = Color.White,
    mediaScrim = Color.Black,
    emptyArt = listOf(Color(0xFFB58BDB), PurpleLight, Purple),
    splashBg = LightBg,
    splashTitle = Color(0xFF2A0D42),
    splashSubtitle = InkLightSecondary,
    splashGlow = Color(0xFFB98CE0),
)

val LocalAppColors = staticCompositionLocalOf { LightAppColors }

/** Shadow for text placed directly on photos (not on glass). */
val MediaTextShadow = MediaShadow

private fun typography(): Typography {
    val base = Typography()
    fun TextStyle.p(w: FontWeight = fontWeight ?: FontWeight.Normal) = copy(fontFamily = Poppins, fontWeight = w)
    return Typography(
        displayLarge = base.displayLarge.p(FontWeight.Bold),
        displayMedium = base.displayMedium.p(FontWeight.Bold),
        displaySmall = base.displaySmall.p(FontWeight.Bold),
        headlineLarge = base.headlineLarge.p(FontWeight.Bold),
        headlineMedium = base.headlineMedium.p(FontWeight.Bold).copy(fontSize = 26.sp, lineHeight = 32.sp, letterSpacing = 0.sp),
        headlineSmall = base.headlineSmall.p(FontWeight.Bold),
        titleLarge = base.titleLarge.p(FontWeight.SemiBold),
        titleMedium = base.titleMedium.p(FontWeight.SemiBold),
        titleSmall = base.titleSmall.p(FontWeight.SemiBold),
        bodyLarge = base.bodyLarge.p(),
        bodyMedium = base.bodyMedium.p(),
        bodySmall = base.bodySmall.p(),
        labelLarge = base.labelLarge.p(FontWeight.Medium),
        labelMedium = base.labelMedium.p(FontWeight.Medium),
        labelSmall = base.labelSmall.p(FontWeight.Medium),
    )
}

@Composable
fun GalleryTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    val colors = if (darkTheme) DarkColors else LightColors
    val extras = if (darkTheme) DarkAppColors else LightAppColors
    CompositionLocalProvider(LocalAppColors provides extras) {
        MaterialTheme(colorScheme = colors, typography = typography(), content = content)
    }
}
