package com.omux.launcher.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omux.launcher.data.IconPackInfo
import com.omux.launcher.data.WallpaperHelper
import com.omux.launcher.model.IconTintMode
import com.omux.launcher.model.LauncherConfig
import com.omux.launcher.model.WallpaperSource
import com.omux.launcher.model.WallpaperStyle
import com.omux.launcher.service.ScreenLock
import com.omux.launcher.ui.theme.LauncherThemeId
import com.omux.launcher.ui.theme.LocalOmarchyPalette
import com.omux.launcher.ui.theme.OmarchyPalette
import com.omux.launcher.ui.theme.OmarchyPalettes
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemePickerSheet(
    config: LauncherConfig,
    availableIconPacks: List<IconPackInfo>,
    statusMessage: String?,
    isApplyingWallpaper: Boolean,
    onSelectTheme: (LauncherThemeId) -> Unit,
    onApplyThemeWallpaper: (WallpaperStyle) -> Unit,
    onPickGalleryWallpaper: () -> Unit,
    onToggleUseSystemWallpaper: (Boolean) -> Unit,
    onToggleApplyGalleryToSystem: (Boolean) -> Unit,
    onOpenSystemWallpaperSettings: () -> Unit,
    onChangeOverlayAlpha: (Float) -> Unit,
    onCommitOverlayAlpha: () -> Unit,
    onChangeUiSurfaceAlpha: (Float) -> Unit,
    onCommitUiSurfaceAlpha: () -> Unit,
    onCommitUiScale: (Float) -> Unit,
    onToggleSyncWallpaper: (Boolean) -> Unit,
    onToggleDoubleTapLock: (Boolean) -> Unit,
    lockPermissionRefreshTick: Int,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleShowIcons: (Boolean) -> Unit,
    onSelectIconTintMode: (IconTintMode) -> Unit,
    onSelectIconPack: (String?) -> Unit,
    onExportConfig: () -> Unit,
    onImportConfig: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalOmarchyPalette.current
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val selectedTheme = config.resolveThemeId()
    val selectedWallpaperStyle = config.resolveWallpaperStyle()
    val selectedWallpaperSource = config.resolveWallpaperSource()
    val selectedIconMode = config.resolveIconTintMode()
    val accessibilityActive = remember(lockPermissionRefreshTick) {
        ScreenLock.isEnabled(context)
    }

    var thumbnails by remember(selectedTheme) {
        mutableStateOf<Map<WallpaperStyle, ImageBitmap?>>(emptyMap())
    }

    LaunchedEffect(selectedTheme) {
        thumbnails = WallpaperStyle.entries.associateWith { style ->
            WallpaperHelper.loadThemeThumbnail(context, selectedTheme, style)
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = palette.surface,
        contentColor = palette.textPrimary
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            Text(
                text = "TEMAS OMARCHY",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OmarchyPalettes.all.forEach { option ->
                    ThemeOptionRow(
                        option = option,
                        selected = option.id == selectedTheme,
                        onClick = { onSelectTheme(option.id) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FONDOS DE OMUX · ${palette.id.label.uppercase()}",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (isApplyingWallpaper) {
                    Text(
                        text = "APLICANDO...",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.personalAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 3 minimalist wallpaper variants per theme
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WallpaperStyle.entries.forEach { style ->
                    val cardAssetPath = LauncherConfig.builtInAssetPath(selectedTheme, style)
                    val isSelected = config.isUsingBuiltInThemeWallpaper() &&
                        (config.selectedWallpaperPath == cardAssetPath ||
                            (config.selectedWallpaperPath == null && style == selectedWallpaperStyle))

                    WallpaperThumbnailCard(
                        palette = palette,
                        style = style,
                        thumbnail = thumbnails[style],
                        selected = isSelected,
                        enabled = !isApplyingWallpaper,
                        onClick = { onApplyThemeWallpaper(style) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val gallerySelected = config.isGalleryWallpaperActive()
                OutlinedButton(
                    onClick = onPickGalleryWallpaper,
                    enabled = !isApplyingWallpaper,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (gallerySelected) palette.personalAccent else palette.textPrimary
                    )
                ) {
                    Text(
                        text = if (gallerySelected) "Galería · Activo" else "Galería",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onOpenSystemWallpaperSettings,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = if (config.useSystemWallpaper) palette.personalAccent else palette.textPrimary
                    )
                ) {
                    Text(
                        text = "Estilo sistema",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Usar fondo del sistema",
                subtitle = "Muestra tu fondo real de Android / One UI detrás del inicio",
                subtitleColor = if (config.useSystemWallpaper) palette.personalAccent else null,
                checked = config.useSystemWallpaper,
                onCheckedChange = onToggleUseSystemWallpaper
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Aplicar galería al sistema",
                subtitle = "Usa también WallpaperManager al elegir foto",
                checked = config.applyGalleryToSystemWallpaper,
                onCheckedChange = onToggleApplyGalleryToSystem
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Overlay opacity slider behind HomeScreen
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Velo sobre el fondo",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${(config.backgroundOverlayAlpha * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.personalAccent
                    )
                }
                Slider(
                    value = config.backgroundOverlayAlpha,
                    onValueChange = onChangeOverlayAlpha,
                    onValueChangeFinished = onCommitOverlayAlpha,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.personalAccent,
                        activeTrackColor = palette.personalAccent,
                        inactiveTrackColor = palette.surfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Surface opacity slider for date/theme pills, search bar, and profile tabs
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Opacidad de botones y barras",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${(config.uiSurfaceAlpha * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.personalAccent
                    )
                }
                Slider(
                    value = config.uiSurfaceAlpha,
                    onValueChange = onChangeUiSurfaceAlpha,
                    onValueChangeFinished = onCommitUiSurfaceAlpha,
                    valueRange = 0f..1f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.personalAccent,
                        activeTrackColor = palette.personalAccent,
                        inactiveTrackColor = palette.surfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Global zoom / text scale slider (apply on release so LocalDensity doesn't reset the drag)
            var pendingUiScale by remember(config.uiScale) { mutableStateOf(config.uiScale) }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.background)
                    .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tamaño de texto e íconos",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${(pendingUiScale * 100f).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.personalAccent
                    )
                }
                Slider(
                    value = pendingUiScale,
                    onValueChange = { pendingUiScale = it },
                    onValueChangeFinished = { onCommitUiScale(pendingUiScale) },
                    valueRange = 0.80f..1.40f,
                    colors = SliderDefaults.colors(
                        thumbColor = palette.personalAccent,
                        activeTrackColor = palette.personalAccent,
                        inactiveTrackColor = palette.surfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Sincronizar fondo con el tema",
                subtitle = "Aplica el fondo PNG al cambiar de tema",
                checked = config.syncWallpaperWithTheme,
                onCheckedChange = onToggleSyncWallpaper
            )

            Spacer(modifier = Modifier.height(18.dp))
            HorizontalDivider(color = palette.border)
            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "ICONOS, GESTOS Y DOTFILES (config.json)",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )

            Spacer(modifier = Modifier.height(12.dp))

            SettingSwitchRow(
                title = "Mostrar iconos",
                subtitle = "Modo actual: ${selectedIconMode.label}",
                checked = config.showIcons,
                onCheckedChange = onToggleShowIcons
            )

            Spacer(modifier = Modifier.height(10.dp))

            IconModeSelector(
                selectedMode = selectedIconMode,
                enabled = config.showIcons,
                onSelectMode = onSelectIconTintMode
            )

            Spacer(modifier = Modifier.height(10.dp))

            IconPackSelector(
                availablePacks = availableIconPacks,
                selectedPackPackage = config.iconPackPackage,
                enabled = config.showIcons,
                onSelectPack = onSelectIconPack
            )

            Spacer(modifier = Modifier.height(10.dp))

            SettingSwitchRow(
                title = "Doble toque para bloquear",
                subtitle = if (accessibilityActive) {
                    "Permiso de bloqueo activo"
                } else {
                    "Toca aquí para autorizar el bloqueo"
                },
                subtitleColor = if (accessibilityActive) palette.personalAccent else palette.workAccent,
                checked = config.doubleTapToLockEnabled,
                onCheckedChange = onToggleDoubleTapLock,
                onRowClick = if (!accessibilityActive) onOpenAccessibilitySettings else null
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onExportConfig,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textPrimary
                    )
                ) {
                    Text(
                        text = "Exportar JSON",
                        style = MaterialTheme.typography.labelMedium
                    )
                }

                OutlinedButton(
                    onClick = onImportConfig,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textPrimary
                    )
                ) {
                    Text(
                        text = "Importar JSON",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.personalAccent
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun IconModeSelector(
    selectedMode: IconTintMode,
    enabled: Boolean,
    onSelectMode: (IconTintMode) -> Unit
) {
    val palette = LocalOmarchyPalette.current
    val rows = remember { IconTintMode.entries.chunked(3) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "ESTILO DE ICONOS (SIN CÍRCULOS)",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted
        )

        rows.forEach { rowModes ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rowModes.forEach { mode ->
                    val selected = mode == selectedMode
                    val borderColor = if (selected) palette.personalAccent else palette.border
                    val bgColor = if (selected) palette.surfaceVariant else palette.surface
                    val textColor = when {
                        !enabled -> palette.textMuted.copy(alpha = 0.5f)
                        selected -> palette.personalAccent
                        else -> palette.textPrimary
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 40.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(bgColor)
                            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
                            .clickable(enabled = enabled) { onSelectMode(mode) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mode.shortLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = textColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                repeat(3 - rowModes.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun IconPackSelector(
    availablePacks: List<IconPackInfo>,
    selectedPackPackage: String?,
    enabled: Boolean,
    onSelectPack: (String?) -> Unit
) {
    val palette = LocalOmarchyPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.background)
            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "ICON PACKS INSTALADOS (${availablePacks.size})",
            style = MaterialTheme.typography.labelMedium,
            color = palette.textMuted
        )

        if (availablePacks.isEmpty()) {
            Text(
                text = "No se detectaron Icon Packs instalados · usando glifo limpio",
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted
            )
        } else {
            IconPackOptionRow(
                label = "Sin pack (Glifo limpio)",
                subtitle = "Usa glifos adaptativos sin círculos",
                selected = selectedPackPackage == null,
                enabled = enabled,
                onClick = { onSelectPack(null) }
            )

            availablePacks.forEach { pack ->
                IconPackOptionRow(
                    label = pack.label,
                    subtitle = pack.packageName,
                    selected = selectedPackPackage == pack.packageName,
                    enabled = enabled,
                    onClick = { onSelectPack(pack.packageName) }
                )
            }
        }
    }
}

@Composable
private fun IconPackOptionRow(
    label: String,
    subtitle: String,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalOmarchyPalette.current
    val borderColor = if (selected) palette.personalAccent else palette.border
    val bgColor = if (selected) palette.surfaceVariant else palette.surface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 46.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) palette.personalAccent else palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (selected) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = Icons.Outlined.Check,
                contentDescription = "Icon pack activo",
                tint = palette.personalAccent,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    subtitleColor: Color? = null,
    onRowClick: (() -> Unit)? = null
) {
    val palette = LocalOmarchyPalette.current
    val baseModifier = Modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(palette.background)
        .border(1.dp, palette.border, RoundedCornerShape(10.dp))
        .let { mod -> if (onRowClick != null) mod.clickable(onClick = onRowClick) else mod }
        .padding(horizontal = 14.dp, vertical = 8.dp)

    Row(
        modifier = baseModifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = subtitleColor ?: palette.textMuted
            )
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = palette.background,
                checkedTrackColor = palette.personalAccent,
                uncheckedThumbColor = palette.textMuted,
                uncheckedTrackColor = palette.surfaceVariant,
                uncheckedBorderColor = palette.border
            )
        )
    }
}

@Composable
private fun WallpaperThumbnailCard(
    palette: OmarchyPalette,
    style: WallpaperStyle,
    thumbnail: ImageBitmap?,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val borderColor = if (selected) palette.personalAccent else palette.border

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(palette.background)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .clip(RoundedCornerShape(7.dp))
                .background(palette.surface)
                .border(1.dp, palette.border.copy(alpha = 0.6f), RoundedCornerShape(7.dp))
        ) {
            if (thumbnail != null) {
                Image(
                    bitmap = thumbnail,
                    contentDescription = style.label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

            if (selected) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(5.dp)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(palette.personalAccent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Check,
                        contentDescription = "Fondo seleccionado",
                        tint = palette.background,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = style.label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) palette.personalAccent else palette.textPrimary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ThemeOptionRow(
    option: OmarchyPalette,
    selected: Boolean,
    onClick: () -> Unit
) {
    val activePalette = LocalOmarchyPalette.current
    val borderColor = if (selected) option.personalAccent else activePalette.border

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(option.background)
            .border(if (selected) 1.5.dp else 1.dp, borderColor, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = option.id.label,
                style = MaterialTheme.typography.titleMedium,
                color = option.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = option.id.tagline,
                style = MaterialTheme.typography.labelMedium,
                color = option.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ColorDot(option.personalAccent)
            ColorDot(option.workAccent)
            ColorDot(option.frictionAccent)
            if (selected) {
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Outlined.Check,
                    contentDescription = "Tema activo",
                    tint = option.personalAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun ColorDot(color: Color) {
    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color)
    )
}
