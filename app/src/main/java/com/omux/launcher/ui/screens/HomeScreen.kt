package com.omux.launcher.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.omux.launcher.LauncherUiState
import com.omux.launcher.model.LauncherAppItem
import com.omux.launcher.model.ProfileType
import com.omux.launcher.ui.components.AppRow
import com.omux.launcher.ui.components.ProfileSwitcher
import com.omux.launcher.ui.components.StatusHeader
import com.omux.launcher.ui.theme.LocalOmarchyPalette
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun HomeScreen(
    uiState: LauncherUiState,
    onSelectProfile: (ProfileType) -> Unit,
    onLaunchApp: (LauncherAppItem) -> Unit,
    onTogglePin: (ProfileType, LauncherAppItem) -> Unit,
    onToggleFriction: (LauncherAppItem) -> Unit,
    onOpenDrawer: () -> Unit,
    onOpenDrawerWithSearch: () -> Unit,
    onOpenThemeSheet: () -> Unit,
    onDoubleTapLock: () -> Unit,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmarchyPalette.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeUpThresholdPx = remember(density) { with(density) { 60.dp.toPx() } }
    val currentOnOpenDrawer by rememberUpdatedState(onOpenDrawer)
    val currentOnDoubleTapLock by rememberUpdatedState(onDoubleTapLock)

    val profiles = ProfileType.entries
    val pagerState = rememberPagerState(
        initialPage = uiState.activeProfile.ordinal,
        pageCount = { profiles.size }
    )

    // Sync swipe gestures to activeProfile without re-querying apps
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                onSelectProfile(profiles[page])
            }
    }

    // Sync external profile changes (e.g. from DrawerScreen) to pager
    LaunchedEffect(uiState.activeProfile) {
        val targetIndex = uiState.activeProfile.ordinal
        if (pagerState.currentPage != targetIndex && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    // Handles upward swipe starting over the LazyColumn when there is no remaining downward scroll
    val drawerNestedScrollConnection = remember(swipeUpThresholdPx) {
        object : NestedScrollConnection {
            private var accumulatedUpPx = 0f
            private var triggered = false

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source == NestedScrollSource.UserInput && available.y > 0f) {
                    accumulatedUpPx = 0f
                    triggered = false
                }
                return Offset.Zero
            }

            override fun onPostScroll(
                consumed: Offset,
                available: Offset,
                source: NestedScrollSource
            ): Offset {
                if (source == NestedScrollSource.UserInput && !triggered && !pagerState.isScrollInProgress) {
                    val verticalUp = -available.y
                    if (verticalUp > 0f && verticalUp > abs(available.x)) {
                        accumulatedUpPx += verticalUp
                        if (accumulatedUpPx >= swipeUpThresholdPx) {
                            triggered = true
                            accumulatedUpPx = 0f
                            currentOnOpenDrawer()
                        }
                    } else if (available.y > 0f) {
                        accumulatedUpPx = 0f
                    }
                }
                return Offset.Zero
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                accumulatedUpPx = 0f
                triggered = false
                return Velocity.Zero
            }

            override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
                accumulatedUpPx = 0f
                triggered = false
                return Velocity.Zero
            }
        }
    }

    val displayedProfile = if (pagerState.isScrollInProgress) {
        profiles[pagerState.targetPage]
    } else {
        uiState.activeProfile
    }
    val activeProfileApps = uiState.appsFor(displayedProfile)
    val activeWallpaper = uiState.homeWallpaper
    val iconTintMode = uiState.config.resolveIconTintMode()

    Box(modifier = modifier.fillMaxSize()) {
        if (uiState.config.useSystemWallpaper) {
            // Transparent base lets Android's real system wallpaper render behind the window
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = uiState.config.backgroundOverlayAlpha))
            )
        } else if (activeWallpaper != null) {
            key(uiState.wallpaperRevision, uiState.config.customWallpaperPath) {
                Image(
                    bitmap = activeWallpaper,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.background.copy(alpha = uiState.config.backgroundOverlayAlpha))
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
                .nestedScroll(drawerNestedScrollConnection)
                .pointerInput(uiState.config.doubleTapToLockEnabled) {
                    if (uiState.config.doubleTapToLockEnabled) {
                        detectTapGestures(
                            onDoubleTap = { currentOnDoubleTapLock() }
                        )
                    }
                }
                .pointerInput(swipeUpThresholdPx) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var totalDx = 0f
                        var totalDy = 0f
                        var triggered = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (!change.pressed) break

                            if (!change.isConsumed) {
                                val delta = change.positionChange()
                                totalDx += delta.x
                                totalDy += delta.y

                                val verticalUp = -totalDy
                                if (!triggered &&
                                    verticalUp >= swipeUpThresholdPx &&
                                    verticalUp > abs(totalDx) * 1.25f
                                ) {
                                    triggered = true
                                    change.consume()
                                    currentOnOpenDrawer()
                                    break
                                }
                            }
                        }
                    }
                }
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 6.dp)
        ) {
            StatusHeader(
                activeProfile = displayedProfile,
                onOpenThemeSheet = onOpenThemeSheet,
                surfaceAlpha = uiState.config.uiSurfaceAlpha
            )

            Spacer(modifier = Modifier.height(12.dp))

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val pageProfile = profiles[pageIndex]
                val pageApps = uiState.appsFor(pageProfile)
                val pageFavorites = uiState.favoritesFor(pageProfile)
                val isUsingSuggestions =
                    uiState.config.pinnedFor(pageProfile).isEmpty() && pageFavorites.isNotEmpty()

                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isUsingSuggestions) {
                                "ACCESO RÁPIDO · ${pageProfile.displayName.uppercase()}"
                            } else {
                                "FAVORITOS · ${pageProfile.displayName.uppercase()}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )

                        if (pageFavorites.isNotEmpty()) {
                            Text(
                                text = "${pageFavorites.size}/${pageApps.size}",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        if (pageFavorites.isEmpty()) {
                            EmptyProfileMessage(
                                profile = pageProfile,
                                hasWorkProfile = uiState.hasWorkProfile,
                                isAppsLoaded = uiState.isAppsLoaded,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        } else {
                            LazyColumn(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(0.dp),
                                contentPadding = PaddingValues(bottom = 4.dp)
                            ) {
                                items(
                                    items = pageFavorites,
                                    key = { it.stableKey }
                                ) { app ->
                                    AppRow(
                                        app = app,
                                        renderedIcon = uiState.renderedIcons[app.stableKey],
                                        showIcon = uiState.config.showIcons,
                                        iconAlpha = uiState.config.iconAlpha,
                                        iconTintMode = iconTintMode,
                                        isPinned = uiState.config.isPinned(pageProfile, app.packageName),
                                        hasFriction = uiState.config.hasFriction(app.packageName),
                                        frictionSeconds = uiState.config.frictionSeconds,
                                        onClick = { onLaunchApp(app) },
                                        onTogglePin = { onTogglePin(pageProfile, app) },
                                        onToggleFriction = { onToggleFriction(app) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Bottom Search / Drawer trigger bar (one-handed thumb zone, 30% slimmer height)
            val surfaceAlpha = uiState.config.uiSurfaceAlpha
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface.copy(alpha = surfaceAlpha))
                    .border(1.dp, palette.border.copy(alpha = surfaceAlpha), RoundedCornerShape(10.dp))
                    .padding(start = 14.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenDrawerWithSearch)
                        .padding(vertical = 2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Buscar aplicaciones",
                        tint = palette.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = "Buscar apps (${activeProfileApps.size})...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = palette.textMuted
                    )
                }

                Text(
                    text = "TODAS",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOpenDrawer)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            ProfileSwitcher(
                activeProfile = displayedProfile,
                onSelectProfile = { profile ->
                    onSelectProfile(profile)
                    coroutineScope.launch {
                        pagerState.animateScrollToPage(profile.ordinal)
                    }
                },
                surfaceAlpha = surfaceAlpha
            )
        }
    }
}

@Composable
private fun EmptyProfileMessage(
    profile: ProfileType,
    hasWorkProfile: Boolean,
    isAppsLoaded: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmarchyPalette.current
    val title = when {
        !isAppsLoaded ->
            "Cargando aplicaciones..."
        profile == ProfileType.WORK && !hasWorkProfile ->
            "Sin perfil de Trabajo activo"
        profile == ProfileType.WORK ->
            "No hay apps en Trabajo"
        else ->
            "No hay apps disponibles"
    }
    val subtitle = when {
        !isAppsLoaded ->
            "Enumerando perfiles activos con LauncherApps."
        profile == ProfileType.WORK && !hasWorkProfile ->
            "Cuando configures un perfil laboral en Android, sus apps aparecerán aquí sin pausar ni alterar el perfil."
        profile == ProfileType.WORK ->
            "Aún no se detectaron apps lanzables en el perfil laboral."
        else ->
            "Instala o habilita aplicaciones para verlas aquí."
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 12.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = palette.textPrimary
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyLarge,
            color = palette.textMuted
        )
    }
}
