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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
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
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.omux.launcher.model.LauncherAppItem
import com.omux.launcher.model.LauncherConfig
import com.omux.launcher.model.ProfileType
import com.omux.launcher.ui.components.AppRow
import com.omux.launcher.ui.components.ProfileSwitcher
import com.omux.launcher.ui.theme.LocalOmarchyPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun DrawerScreen(
    activeProfile: ProfileType,
    personalApps: List<LauncherAppItem>,
    workApps: List<LauncherAppItem>,
    renderedIcons: Map<String, ImageBitmap>,
    homeWallpaper: ImageBitmap?,
    config: LauncherConfig,
    onSelectProfile: (ProfileType) -> Unit,
    onLaunchApp: (LauncherAppItem) -> Unit,
    onTogglePin: (ProfileType, LauncherAppItem) -> Unit,
    onToggleFriction: (LauncherAppItem) -> Unit,
    onClose: () -> Unit,
    autoFocusSearch: Boolean = false,
    modifier: Modifier = Modifier
) {
    val palette = LocalOmarchyPalette.current
    val coroutineScope = rememberCoroutineScope()
    val density = LocalDensity.current
    val swipeDownThresholdPx = remember(density) { with(density) { 44.dp.toPx() } }
    val currentOnClose by rememberUpdatedState(onClose)
    var query by remember { mutableStateOf("") }
    var searchFocused by remember { mutableStateOf(false) }
    val searchFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    LaunchedEffect(autoFocusSearch) {
        if (autoFocusSearch) {
            delay(180L)
            runCatching {
                searchFocusRequester.requestFocus()
                keyboardController?.show()
            }
        }
    }

    val profiles = ProfileType.entries
    val pagerState = rememberPagerState(
        initialPage = activeProfile.ordinal,
        pageCount = { profiles.size }
    )

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { page ->
                onSelectProfile(profiles[page])
            }
    }

    LaunchedEffect(activeProfile) {
        val targetIndex = activeProfile.ordinal
        if (pagerState.currentPage != targetIndex && !pagerState.isScrollInProgress) {
            pagerState.animateScrollToPage(targetIndex)
        }
    }

    BackHandler(onBack = onClose)

    fun filterApps(apps: List<LauncherAppItem>): List<LauncherAppItem> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            apps
        } else {
            apps.filter { app ->
                app.label.contains(trimmed, ignoreCase = true) ||
                    app.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    val filteredPersonal = remember(personalApps, query) { filterApps(personalApps) }
    val filteredWork = remember(workApps, query) { filterApps(workApps) }

    val displayedProfile = if (pagerState.isScrollInProgress) {
        profiles[pagerState.targetPage]
    } else {
        activeProfile
    }
    val displayedFilteredCount = when (displayedProfile) {
        ProfileType.PERSONAL -> filteredPersonal.size
        ProfileType.WORK -> filteredWork.size
    }

    val activeAccent = when (displayedProfile) {
        ProfileType.PERSONAL -> palette.personalAccent
        ProfileType.WORK -> palette.workAccent
    }
    val iconTintMode = config.resolveIconTintMode()
    val surfaceAlpha = config.uiSurfaceAlpha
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
                            .background(palette.surface.copy(alpha = surfaceAlpha))
                            .border(1.dp, palette.border.copy(alpha = surfaceAlpha), RoundedCornerShape(8.dp))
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
                        text = "${displayedProfile.tabLabel} · $displayedFilteredCount APPS",
                        style = MaterialTheme.typography.labelMedium,
                        color = activeAccent
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            HorizontalPager(
                state = pagerState,
                beyondViewportPageCount = 1,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) { pageIndex ->
                val pageProfile = profiles[pageIndex]
                val pageApps = when (pageProfile) {
                    ProfileType.PERSONAL -> filteredPersonal
                    ProfileType.WORK -> filteredWork
                }
                val pageListState = rememberLazyListState()

                // Intercept downward drag in onPreScroll BEFORE LazyColumn's OverscrollEffect consumes it
                val closeDrawerNestedScroll = remember(pageListState, swipeDownThresholdPx) {
                    object : NestedScrollConnection {
                        private var accumulatedDownPx = 0f
                        private var triggered = false

                        private fun isListAtTop(): Boolean =
                            pageListState.firstVisibleItemIndex == 0 &&
                                pageListState.firstVisibleItemScrollOffset == 0

                        private fun reset() {
                            accumulatedDownPx = 0f
                            triggered = false
                        }

                        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                            if (source != NestedScrollSource.UserInput || pagerState.isScrollInProgress) {
                                return Offset.Zero
                            }

                            if (available.y < 0f) {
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
                                return Offset(0f, available.y)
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

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .nestedScroll(closeDrawerNestedScroll)
                ) {
                    if (pageApps.isEmpty()) {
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
                                    "No hay aplicaciones en ${pageProfile.displayName}."
                                } else {
                                    "Sin resultados para \"$query\"."
                                },
                                style = MaterialTheme.typography.bodyLarge,
                                color = palette.textMuted
                            )
                        }
                    } else {
                        LazyColumn(
                            state = pageListState,
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(0.dp),
                            contentPadding = PaddingValues(bottom = 4.dp)
                        ) {
                            items(
                                items = pageApps,
                                key = { it.stableKey }
                            ) { app ->
                                AppRow(
                                    app = app,
                                    renderedIcon = renderedIcons[app.stableKey],
                                    showIcon = config.showIcons,
                                    iconAlpha = config.iconAlpha,
                                    iconTintMode = iconTintMode,
                                    isPinned = config.isPinned(pageProfile, app.packageName),
                                    hasFriction = config.hasFriction(app.packageName),
                                    frictionSeconds = config.frictionSeconds,
                                    showPinnedIndicator = true,
                                    onClick = { onLaunchApp(app) },
                                    onTogglePin = { onTogglePin(pageProfile, app) },
                                    onToggleFriction = { onToggleFriction(app) }
                                )
                            }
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
                    .background(palette.surface.copy(alpha = surfaceAlpha))
                    .border(
                        width = 1.dp,
                        color = if (searchFocused) activeAccent else palette.border.copy(alpha = surfaceAlpha),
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
                            text = "Filtrar ${displayedProfile.displayName.lowercase()}...",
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
                                val currentApps = when (displayedProfile) {
                                    ProfileType.PERSONAL -> filteredPersonal
                                    ProfileType.WORK -> filteredWork
                                }
                                currentApps.firstOrNull()?.let(onLaunchApp)
                            }
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(searchFocusRequester)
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
