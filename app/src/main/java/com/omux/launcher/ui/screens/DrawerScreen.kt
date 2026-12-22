package com.omux.launcher.ui.screens

import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.omux.launcher.model.LauncherAppItem
import com.omux.launcher.model.LauncherConfig
import com.omux.launcher.model.ProfileType
import com.omux.launcher.ui.components.AppRow
import com.omux.launcher.ui.components.ProfileSwitcher
import com.omux.launcher.ui.theme.LocalOmarchyPalette
import kotlin.math.abs

@Composable
fun DrawerScreen(
    activeProfile: ProfileType,
    profileApps: List<LauncherAppItem>,
    renderedIcons: Map<String, ImageBitmap>,
    homeWallpaper: ImageBitmap?,
    config: LauncherConfig,
    onSelectProfile: (ProfileType) -> Unit,
    onLaunchApp: (LauncherAppItem) -> Unit,
    onTogglePin: (LauncherAppItem) -> Unit,
    onToggleFriction: (LauncherAppItem) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmarchyPalette.current
    val density = LocalDensity.current
    val swipeDownThresholdPx = remember(density) { with(density) { 44.dp.toPx() } }
    val currentOnClose by rememberUpdatedState(onClose)
    val listState = rememberLazyListState()
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }

    BackHandler(onBack = onClose)

    val filteredApps = remember(profileApps, query) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            profileApps
        } else {
            profileApps.filter { app ->
                app.label.contains(trimmed, ignoreCase = true) ||
                    app.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    // Closes drawer when user drags downward while the list is at the top (even from mid-screen)
    val closeDrawerNestedScroll = remember(listState, swipeDownThresholdPx) {
        object : NestedScrollConnection {
            private var accumulatedDownPx = 0f
            private var triggered = false

            private fun isListAtTop(): Boolean =
                listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0

            private fun reset() {
                accumulatedDownPx = 0f
                triggered = false
            }

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y < 0f) {
                    accumulatedDownPx = 0f
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source != NestedScrollSource.UserInput) return Offset.Zero

                if (consumed.y < 0f) {
                    accumulatedDownPx = 0f
                    return Offset.Zero
                }

                if (!triggered &&
                    isListAtTop() &&
                    available.y > 0f &&
                    available.y > abs(available.x)
                ) {
                    accumulatedDownPx += available.y
                    if (accumulatedDownPx >= swipeDownThresholdPx) {
                        triggered = true
                        accumulatedDownPx = 0f
                        currentOnClose()
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                reset()
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                reset()
                return Velocity.Zero
            }
        }
    }

    val activeAccent = when (activeProfile) {
        ProfileType.PERSONAL -> palette.personalAccent
        ProfileType.WORK -> palette.workAccent
    }
    val iconTintMode = config.resolveIconTintMode()
    val drawerVeilAlpha = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        maxOf(config.backgroundOverlayAlpha, 0.72f).coerceAtMost(0.88f)
    } else {
        maxOf(config.backgroundOverlayAlpha, 0.84f)
    }

    val systemDrawerVeilAlpha = maxOf(config.backgroundOverlayAlpha, 0.84f).coerceAtMost(0.94f)

    Box(modifier = modifier.fillMaxSize()) {
        if (config.useSystemWallpaper) {
            // Keep base transparent for system wallpaper with a clean readable veil on top
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = systemDrawerVeilAlpha))
            )
        } else if (homeWallpaper != null) {
            Image(
                bitmap = homeWallpaper,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            Modifier.blur(radius = 24.dp)
                        } else {
                            Modifier
                        }
                    )
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = drawerVeilAlpha))
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 6.dp)
        ) {
            // Header supports downward swipe anytime to close the drawer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .pointerInput(swipeDownThresholdPx) {
                        var dragDownPx = 0f
                        var triggered = false
                        detectVerticalDragGestures(
                            onDragStart = {
                                dragDownPx = 0f
                                triggered = false
                            },
                            onDragEnd = {
                                dragDownPx = 0f
                                triggered = false
                            },
                            onDragCancel = {
                                dragDownPx = 0f
                                triggered = false
                            },
                            onVerticalDrag = { _, dragAmount ->
                                if (dragAmount > 0f) {
                                    dragDownPx += dragAmount
                                    if (!triggered && dragDownPx >= swipeDownThresholdPx) {
                                        triggered = true
                                        currentOnClose()
                                    }
                                } else {
                                    dragDownPx = 0f
                                }
                            }
                        )
                    }
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 10.dp)
                        .width(36.dp)
                        .height(3.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(palette.border)
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surface)
                            .border(1.dp, palette.border, RoundedCornerShape(8.dp))
                            .clickable(onClick = onClose)
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Volver al inicio",
                            tint = palette.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "INICIO",
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textPrimary
                        )
                    }

                    Text(
                        text = "${activeProfile.tabLabel} · ${filteredApps.size} APPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = activeAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .nestedScroll(closeDrawerNestedScroll)
            ) {
                if (filteredApps.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(swipeDownThresholdPx) {
                                var dragDownPx = 0f
                                var triggered = false
                                detectVerticalDragGestures(
                                    onDragStart = {
                                        dragDownPx = 0f
                                        triggered = false
                                    },
                                    onDragEnd = {
                                        dragDownPx = 0f
                                        triggered = false
                                    },
                                    onDragCancel = {
                                        dragDownPx = 0f
                                        triggered = false
                                    },
                                    onVerticalDrag = { _, dragAmount ->
                                        if (dragAmount > 0f) {
                                            dragDownPx += dragAmount
                                            if (!triggered && dragDownPx >= swipeDownThresholdPx) {
                                                triggered = true
                                                currentOnClose()
                                            }
                                        } else {
                                            dragDownPx = 0f
                                        }
                                    }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (query.isBlank()) {
                                "No hay aplicaciones en ${activeProfile.displayName}."
                            } else {
                                "Sin resultados para \"$query\"."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textMuted
                        )
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(0.dp),
                        contentPadding = PaddingValues(bottom = 4.dp)
                    ) {
                        items(
                            items = filteredApps,
                            key = { it.stableKey }
                        ) { app ->
                            AppRow(
                                app = app,
                                renderedIcon = renderedIcons[app.stableKey],
                                showIcon = config.showIcons,
                                iconAlpha = config.iconAlpha,
                                iconTintMode = iconTintMode,
                                isPinned = config.isPinned(activeProfile, app.packageName),
                                hasFriction = config.hasFriction(app.packageName),
                                frictionSeconds = config.frictionSeconds,
                                showPinnedIndicator = true,
                                onClick = { onLaunchApp(app) },
                                onTogglePin = { onTogglePin(app) },
                                onToggleFriction = { onToggleFriction(app) }
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
                    .border(
                        width = 1.dp,
                        color = if (searchFocused) activeAccent else palette.border,
                        shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = palette.textMuted,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (query.isEmpty()) {
                        Text(
                            text = "Filtrar ${activeProfile.displayName.lowercase()}...",
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textMuted
                        )
                    }
                    BasicTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyLarge.copy(color = palette.textPrimary),
                        cursorBrush = SolidColor(activeAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                filteredApps.firstOrNull()?.let(onLaunchApp)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onFocusChanged { searchFocused = it.isFocused }
                    )
                }
                if (query.isNotEmpty()) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Limpiar búsqueda",
                        tint = palette.textMuted,
                        modifier = Modifier
                            .size(18.dp)
                            .clickable { query = "" }
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            ProfileSwitcher(
                activeProfile = activeProfile,
                onSelectProfile = onSelectProfile
            )
        }
    }
}
