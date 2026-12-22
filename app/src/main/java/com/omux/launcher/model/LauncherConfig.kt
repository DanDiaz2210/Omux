package com.omux.launcher.model

import com.omux.launcher.ui.theme.LauncherThemeId
import kotlinx.serialization.Serializable

enum class IconTintMode(
    val label: String,
    val shortLabel: String
) {
    ICON_PACK("Icon Pack", "Icon Pack"),
    GLYPH_ONLY("Solo glifo", "Glifo"),
    OUTLINE_ACCENT("Contorno acento", "Contorno"),
    SOFT_DARK("Suave oscuro", "Suave"),
    THEME_ADAPTIVE("Adaptativo al tema", "Tema"),
    MONOCHROME("Monocromático", "Mono"),
    ORIGINAL("Original", "Original")
}

enum class WallpaperStyle(
    val label: String,
    val subtitle: String,
    val assetSuffix: String
) {
    VIGNETTE("Glow / Viñeta", "Degradado radial suave", "vignette"),
    GRID("Grid / Terminal", "Rejilla fina minimalista", "grid"),
    SHAPES("Formas / Ondas", "Ondas y arcos topográficos", "shapes")
}

enum class WallpaperSource {
    THEME,
    GALLERY
}

@Serializable
data class LauncherConfig(
    val theme: String = LauncherThemeId.ONE_DARK_PRO.name,
    val showIcons: Boolean = true,
    val iconAlpha: Float = 0.55f,
    val iconTintMode: String = IconTintMode.ICON_PACK.name,
    val iconPackPackage: String? = null,
    val frictionSeconds: Int = 5,
    val doubleTapToLockEnabled: Boolean = true,
    val wallpaperStyle: String = WallpaperStyle.VIGNETTE.name,
    val wallpaperSource: String = WallpaperSource.THEME.name,
    val useSystemWallpaper: Boolean = false,
    val selectedWallpaperPath: String? = null,
    val customWallpaperPath: String? = null,
    val applyGalleryToSystemWallpaper: Boolean = true,
    val syncWallpaperWithTheme: Boolean = false,
    val backgroundOverlayAlpha: Float = 0.72f,
    val uiSurfaceAlpha: Float = 1.0f,
    val uiScale: Float = 1.0f,
    val pinnedPersonal: List<String> = emptyList(),
    val pinnedWork: List<String> = emptyList(),
    val frictionPackages: List<String> = emptyList()
) {
    fun resolveThemeId(): LauncherThemeId =
        LauncherThemeId.entries.firstOrNull { it.name.equals(theme, ignoreCase = true) }
            ?: LauncherThemeId.ONE_DARK_PRO

    fun resolveIconTintMode(): IconTintMode =
        IconTintMode.entries.firstOrNull { it.name.equals(iconTintMode, ignoreCase = true) }
            ?: IconTintMode.ICON_PACK

    fun resolveWallpaperStyle(): WallpaperStyle =
        WallpaperStyle.entries.firstOrNull { it.name.equals(wallpaperStyle, ignoreCase = true) }
            ?: WallpaperStyle.VIGNETTE

    fun resolveWallpaperSource(): WallpaperSource =
        WallpaperSource.entries.firstOrNull { it.name.equals(wallpaperSource, ignoreCase = true) }
            ?: WallpaperSource.THEME

    fun pinnedFor(profile: ProfileType): List<String> = when (profile) {
        ProfileType.PERSONAL -> pinnedPersonal
        ProfileType.WORK -> pinnedWork
    }

    fun isPinned(profile: ProfileType, packageName: String): Boolean =
        pinnedFor(profile).contains(packageName)

    fun hasFriction(packageName: String): Boolean =
        frictionPackages.contains(packageName)

    fun withTheme(themeId: LauncherThemeId): LauncherConfig =
        copy(theme = themeId.name)

    fun withIconTintMode(mode: IconTintMode): LauncherConfig =
        copy(iconTintMode = mode.name)

    fun withIconPack(packageName: String?): LauncherConfig =
        copy(iconPackPackage = packageName?.takeIf { it.isNotBlank() })

    fun isGalleryWallpaperActive(): Boolean {
        if (useSystemWallpaper) return false
        if (resolveWallpaperSource() == WallpaperSource.GALLERY) return true
        val path = selectedWallpaperPath ?: return false
        return !path.startsWith(BUILTIN_WALLPAPER_PREFIX)
    }

    fun isUsingBuiltInThemeWallpaper(): Boolean =
        !useSystemWallpaper && !isGalleryWallpaperActive()

    fun withWallpaperStyle(style: WallpaperStyle, themeId: LauncherThemeId = resolveThemeId()): LauncherConfig =
        copy(
            wallpaperStyle = style.name,
            wallpaperSource = WallpaperSource.THEME.name,
            useSystemWallpaper = false,
            selectedWallpaperPath = builtInAssetPath(themeId, style)
        )

    fun withGalleryWallpaper(filePath: String): LauncherConfig =
        copy(
            wallpaperSource = WallpaperSource.GALLERY.name,
            useSystemWallpaper = false,
            selectedWallpaperPath = filePath,
            customWallpaperPath = filePath
        )

    fun withSystemWallpaper(enabled: Boolean = true): LauncherConfig =
        copy(useSystemWallpaper = enabled)

    fun togglePin(profile: ProfileType, packageName: String, maxPinned: Int = 7): LauncherConfig {
        val current = pinnedFor(profile)
        val updated = if (current.contains(packageName)) {
            current.filterNot { it == packageName }
        } else {
            (current + packageName).takeLast(maxPinned)
        }
        return when (profile) {
            ProfileType.PERSONAL -> copy(pinnedPersonal = updated)
            ProfileType.WORK -> copy(pinnedWork = updated)
        }
    }

    fun toggleFriction(packageName: String): LauncherConfig {
        val updated = if (frictionPackages.contains(packageName)) {
            frictionPackages.filterNot { it == packageName }
        } else {
            frictionPackages + packageName
        }
        return copy(frictionPackages = updated)
    }

    fun sanitized(): LauncherConfig = copy(
        theme = resolveThemeId().name,
        iconAlpha = iconAlpha.coerceIn(0.15f, 1.0f),
        iconTintMode = resolveIconTintMode().name,
        iconPackPackage = iconPackPackage?.takeIf { it.isNotBlank() },
        frictionSeconds = frictionSeconds.coerceIn(1, 60),
        wallpaperStyle = resolveWallpaperStyle().name,
        wallpaperSource = resolveWallpaperSource().name,
        backgroundOverlayAlpha = backgroundOverlayAlpha.coerceIn(0.0f, 1.0f),
        uiSurfaceAlpha = uiSurfaceAlpha.coerceIn(0.0f, 1.0f),
        uiScale = uiScale.coerceIn(0.80f, 1.40f),
        pinnedPersonal = pinnedPersonal.distinct(),
        pinnedWork = pinnedWork.distinct(),
        frictionPackages = frictionPackages.distinct()
    )

    companion object {
        const val BUILTIN_WALLPAPER_PREFIX = "assets/wallpapers/"

        fun builtInAssetPath(themeId: LauncherThemeId, style: WallpaperStyle): String =
            "${BUILTIN_WALLPAPER_PREFIX}${themeId.name.lowercase()}_${style.assetSuffix}.png"
    }
}
