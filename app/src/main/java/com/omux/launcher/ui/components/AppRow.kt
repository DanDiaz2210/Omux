package com.omux.launcher.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.omux.launcher.model.IconTintMode
import com.omux.launcher.model.LauncherAppItem
import com.omux.launcher.model.ProfileType
import com.omux.launcher.ui.theme.LocalOmarchyPalette
import com.omux.launcher.ui.theme.LocalUiScale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun AppRow(
    app: LauncherAppItem,
    renderedIcon: ImageBitmap?,
    showIcon: Boolean,
    iconAlpha: Float,
    iconTintMode: IconTintMode,
    isPinned: Boolean,
    hasFriction: Boolean,
    frictionSeconds: Int,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleFriction: () -> Unit,
    modifier: Modifier = Modifier,
    showPinnedIndicator: Boolean = false
) {
    val palette = LocalOmarchyPalette.current
    val uiScale = LocalUiScale.current
    var menuExpanded by remember { mutableStateOf(false) }

    val profileAccent = when (app.profileType) {
        ProfileType.PERSONAL -> palette.personalAccent
        ProfileType.WORK -> palette.workAccent
    }
    val softDarkFilter = remember {
        val matrix = ColorMatrix().apply {
            setToSaturation(0.60f)
        }
        val dim = ColorMatrix().apply {
            setToScale(0.80f, 0.80f, 0.80f, 1.0f)
        }
        matrix.timesAssign(dim)
        ColorFilter.colorMatrix(matrix)
    }
    val activeColorFilter = if (iconTintMode == IconTintMode.SOFT_DARK) softDarkFilter else null
    val effectiveAlpha = when (iconTintMode) {
        IconTintMode.ORIGINAL,
        IconTintMode.ICON_PACK -> 0.96f
        IconTintMode.SOFT_DARK -> 0.84f
        IconTintMode.GLYPH_ONLY,
        IconTintMode.OUTLINE_ACCENT,
        IconTintMode.THEME_ADAPTIVE -> 0.94f
        IconTintMode.MONOCHROME -> iconAlpha.coerceIn(0.15f, 1.0f)
    }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 31.dp)
                .clip(RoundedCornerShape(8.dp))
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { menuExpanded = true }
                )
                .padding(horizontal = 4.dp, vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val bitmap = if (iconTintMode == IconTintMode.SOFT_DARK || iconTintMode == IconTintMode.ORIGINAL) {
                    app.icon
                } else {
                    renderedIcon ?: app.icon
                }
                if (showIcon && bitmap != null) {
                    Image(
                        bitmap = bitmap,
                        contentDescription = null,
                        colorFilter = activeColorFilter,
                        modifier = Modifier
                            .size((20f * uiScale).dp)
                            .alpha(effectiveAlpha)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                } else {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(profileAccent.copy(alpha = 0.75f))
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                }

                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (hasFriction) {
                    Text(
                        text = "${frictionSeconds}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = palette.frictionAccent
                    )
                }

                if (showPinnedIndicator && isPinned) {
                    Box(
                        modifier = Modifier
                            .size(5.dp)
                            .clip(CircleShape)
                            .background(profileAccent)
                    )
                }
            }
        }

        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
            containerColor = palette.surfaceVariant
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (isPinned) "Quitar de favoritos" else "Fijar en favoritos",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textPrimary
                    )
                },
                onClick = {
                    menuExpanded = false
                    onTogglePin()
                }
            )
            DropdownMenuItem(
                text = {
                    Text(
                        text = if (hasFriction) {
                            "Quitar pausa (${frictionSeconds}s)"
                        } else {
                            "Añadir pausa (${frictionSeconds}s)"
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (hasFriction) palette.textPrimary else palette.frictionAccent
                    )
                },
                onClick = {
                    menuExpanded = false
                    onToggleFriction()
                }
            )
        }
    }
}
