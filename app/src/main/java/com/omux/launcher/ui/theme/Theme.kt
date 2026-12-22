package com.omux.launcher.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.sp

enum class LauncherThemeId(val label: String, val tagline: String) {
    ONE_DARK_PRO("One Dark Pro", "Base equilibrada, cero fatiga"),
    EVERFOREST("Everforest", "Orgánico y cálido para jornadas largas"),
    GRUVBOX_DARK("Gruvbox Dark", "Contraste clásico de terminal"),
    CATPPUCCIN_MOCHA("Catppuccin Mocha", "Oscuro suave con bordes limpios"),
    TOKYO_NIGHT("Tokyo Night", "Frío y nítido para baja luz")
}

@Immutable
data class OmarchyPalette(
    val id: LauncherThemeId,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val border: Color,
    val textPrimary: Color,
    val textMuted: Color,
    val personalAccent: Color,
    val workAccent: Color,
    val frictionAccent: Color,
    val iconTint: Color
) {
    fun toMaterialColorScheme(): ColorScheme = darkColorScheme(
        primary = personalAccent,
        onPrimary = background,
        secondary = workAccent,
        onSecondary = background,
        background = background,
        onBackground = textPrimary,
        surface = surface,
        onSurface = textPrimary,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = textMuted,
        outline = border,
        error = frictionAccent,
        onError = background
    )
}

object OmarchyPalettes {
    val OneDarkPro = OmarchyPalette(
        id = LauncherThemeId.ONE_DARK_PRO,
        background = Color(0xFF282C34),
        surface = Color(0xFF21252B),
        surfaceVariant = Color(0xFF323842),
        border = Color(0xFF3E4451),
        textPrimary = Color(0xFFABB2BF),
        textMuted = Color(0xFF5C6370),
        personalAccent = Color(0xFF61AFEF),
        workAccent = Color(0xFFE5C07B),
        frictionAccent = Color(0xFFE06C75),
        iconTint = Color(0xFF9DA5B4)
    )

    val Everforest = OmarchyPalette(
        id = LauncherThemeId.EVERFOREST,
        background = Color(0xFF2D353B),
        surface = Color(0xFF232A2E),
        surfaceVariant = Color(0xFF343F44),
        border = Color(0xFF475258),
        textPrimary = Color(0xFFD3C6AA),
        textMuted = Color(0xFF859289),
        personalAccent = Color(0xFFA7C080),
        workAccent = Color(0xFFE69875),
        frictionAccent = Color(0xFFE67E80),
        iconTint = Color(0xFFB9C4B6)
    )

    val GruvboxDark = OmarchyPalette(
        id = LauncherThemeId.GRUVBOX_DARK,
        background = Color(0xFF282828),
        surface = Color(0xFF1D2021),
        surfaceVariant = Color(0xFF32302F),
        border = Color(0xFF504945),
        textPrimary = Color(0xFFEBDBB2),
        textMuted = Color(0xFF928374),
        personalAccent = Color(0xFF83A598),
        workAccent = Color(0xFFFABD2F),
        frictionAccent = Color(0xFFFB4934),
        iconTint = Color(0xFFD5C4A1)
    )

    val CatppuccinMocha = OmarchyPalette(
        id = LauncherThemeId.CATPPUCCIN_MOCHA,
        background = Color(0xFF1E1E2E),
        surface = Color(0xFF181825),
        surfaceVariant = Color(0xFF313244),
        border = Color(0xFF45475A),
        textPrimary = Color(0xFFCDD6F4),
        textMuted = Color(0xFF7F849C),
        personalAccent = Color(0xFF89B4FA),
        workAccent = Color(0xFFF9E2AF),
        frictionAccent = Color(0xFFF38BA8),
        iconTint = Color(0xFFBAC2DE)
    )

    val TokyoNight = OmarchyPalette(
        id = LauncherThemeId.TOKYO_NIGHT,
        background = Color(0xFF1A1B26),
        surface = Color(0xFF16161E),
        surfaceVariant = Color(0xFF24283B),
        border = Color(0xFF3B4261),
        textPrimary = Color(0xFFC0CAF5),
        textMuted = Color(0xFF565F89),
        personalAccent = Color(0xFF7AA2F7),
        workAccent = Color(0xFFE0AF68),
        frictionAccent = Color(0xFFF7768E),
        iconTint = Color(0xFFA9B1D6)
    )

    val all: List<OmarchyPalette> = listOf(
        OneDarkPro, Everforest, GruvboxDark, CatppuccinMocha, TokyoNight
    )

    fun byId(id: LauncherThemeId): OmarchyPalette = when (id) {
        LauncherThemeId.ONE_DARK_PRO -> OneDarkPro
        LauncherThemeId.EVERFOREST -> Everforest
        LauncherThemeId.GRUVBOX_DARK -> GruvboxDark
        LauncherThemeId.CATPPUCCIN_MOCHA -> CatppuccinMocha
        LauncherThemeId.TOKYO_NIGHT -> TokyoNight
    }
}

val LocalOmarchyPalette = staticCompositionLocalOf { OmarchyPalettes.OneDarkPro }
val LocalUiScale = staticCompositionLocalOf { 1.0f }

private val LauncherTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 48.sp,
        letterSpacing = (-1).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 17.sp,
        lineHeight = 22.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.6.sp
    )
)

@Composable
fun OmarchyLauncherTheme(
    themeId: LauncherThemeId = LauncherThemeId.ONE_DARK_PRO,
    uiScale: Float = 1.0f,
    content: @Composable () -> Unit
) {
    val palette = OmarchyPalettes.byId(themeId)
    val clampedScale = uiScale.coerceIn(0.80f, 1.40f)
    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = baseDensity.fontScale * clampedScale
    )
    CompositionLocalProvider(
        LocalOmarchyPalette provides palette,
        LocalUiScale provides clampedScale,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = palette.toMaterialColorScheme(),
            typography = LauncherTypography,
            content = content
        )
    }
}
