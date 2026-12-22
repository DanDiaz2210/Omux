package com.omux.launcher.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.omux.launcher.model.ProfileType
import com.omux.launcher.ui.theme.LocalOmarchyPalette

@Composable
fun ProfileSwitcher(
    activeProfile: ProfileType,
    onSelectProfile: (ProfileType) -> Unit,
    modifier: Modifier = Modifier,
    surfaceAlpha: Float = 1f
) {
    val palette = LocalOmarchyPalette.current

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(palette.surface.copy(alpha = surfaceAlpha))
            .border(1.dp, palette.border.copy(alpha = surfaceAlpha), RoundedCornerShape(10.dp))
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        ProfileType.entries.forEach { profile ->
            val selected = profile == activeProfile
            val accent = when (profile) {
                ProfileType.PERSONAL -> palette.personalAccent
                ProfileType.WORK -> palette.workAccent
            }

            val containerColor by animateColorAsState(
                targetValue = if (selected) {
                    palette.surfaceVariant.copy(alpha = surfaceAlpha)
                } else {
                    palette.surface.copy(alpha = surfaceAlpha)
                },
                animationSpec = tween(durationMillis = 160),
                label = "profileContainer"
            )
            val borderColor by animateColorAsState(
                targetValue = if (selected) {
                    accent.copy(alpha = 0.65f * surfaceAlpha)
                } else {
                    palette.surface.copy(alpha = 0f)
                },
                animationSpec = tween(durationMillis = 160),
                label = "profileBorder"
            )
            val labelColor by animateColorAsState(
                targetValue = if (selected) accent else palette.textMuted,
                animationSpec = tween(durationMillis = 160),
                label = "profileLabel"
            )

            Row(
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(containerColor)
                    .border(1.dp, borderColor, RoundedCornerShape(8.dp))
                    .clickable { onSelectProfile(profile) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (selected) accent else palette.border)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = profile.tabLabel,
                    style = MaterialTheme.typography.titleMedium,
                    color = labelColor
                )
            }
        }
    }
}
