package com.omux.launcher

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.view.WindowCompat
import androidx.lifecycle.ViewModelProvider
import com.omux.launcher.data.WallpaperHelper
import com.omux.launcher.data.WallpaperTarget
import com.omux.launcher.model.LauncherAppItem
import com.omux.launcher.service.ScreenLock
import com.omux.launcher.ui.components.FrictionDialog
import com.omux.launcher.ui.screens.DrawerScreen
import com.omux.launcher.ui.screens.HomeScreen
import com.omux.launcher.ui.screens.ThemePickerSheet
import com.omux.launcher.ui.theme.LocalOmarchyPalette
import com.omux.launcher.ui.theme.OmarchyLauncherTheme
import com.omux.launcher.ui.theme.OmarchyPalettes

class MainActivity : ComponentActivity() {

    private lateinit var viewModel: LauncherViewModel
    private var homeResetSignal by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        viewModel = ViewModelProvider(this)[LauncherViewModel::class.java]

        val initialConfig = viewModel.uiState.value.config
        val initialBg = OmarchyPalettes
            .byId(initialConfig.resolveThemeId())
            .background
            .toArgb()
        applySystemBarColors(initialBg, transparentWindow = initialConfig.useSystemWallpaper)

        setContent {
            OmuxRoot(
                viewModel = viewModel,
                homeResetSignal = homeResetSignal,
                onThemeSurfaceChanged = ::applySystemBarColors
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Only collapses overlays; cached apps, favorites, and wallpaper stay in memory.
        homeResetSignal += 1
    }

    private fun applySystemBarColors(bgArgb: Int, transparentWindow: Boolean) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        window.decorView.setBackgroundColor(
            if (transparentWindow) android.graphics.Color.TRANSPARENT else bgArgb
        )
        @Suppress("DEPRECATION")
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = false
        controller.isAppearanceLightNavigationBars = false
    }
}

@Composable
private fun OmuxRoot(
    viewModel: LauncherViewModel,
    homeResetSignal: Int,
    onThemeSurfaceChanged: (Int, Boolean) -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    var drawerOpen by remember { mutableStateOf(false) }
    var focusSearchOnOpen by remember { mutableStateOf(false) }
    var themeSheetOpen by remember { mutableStateOf(false) }
    var pendingFrictionApp by remember { mutableStateOf<LauncherAppItem?>(null) }
    var pendingGalleryWallpaperUri by remember { mutableStateOf<Uri?>(null) }
    var showAccessibilityDialog by remember { mutableStateOf(false) }

    // Intercept Back across overlays and consume on HomeScreen so MainActivity is never finished/recreated
    BackHandler(enabled = true) {
        when {
            pendingGalleryWallpaperUri != null -> pendingGalleryWallpaperUri = null
            showAccessibilityDialog -> showAccessibilityDialog = false
            pendingFrictionApp != null -> pendingFrictionApp = null
            themeSheetOpen -> themeSheetOpen = false
            drawerOpen -> {
                drawerOpen = false
                focusSearchOnOpen = false
            }
            else -> Unit
        }
    }

    // Collapse overlays when the user triggers Home gesture while already on Omux
    LaunchedEffect(homeResetSignal) {
        if (homeResetSignal > 0) {
            drawerOpen = false
            themeSheetOpen = false
            pendingFrictionApp = null
            pendingGalleryWallpaperUri = null
            showAccessibilityDialog = false
        }
    }

    // Surface non-silenced error/status Toast messages on the main thread
    LaunchedEffect(viewModel) {
        viewModel.toastEvents.collect { message ->
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportConfig(uri)
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importConfig(uri)
        }
    }

    val galleryWallpaperLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingGalleryWallpaperUri = uri
        }
    }

    var lockPermissionRefreshTick by remember { mutableIntStateOf(0) }

    val deviceAdminLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        lockPermissionRefreshTick += 1
        if (ScreenLock.isEnabled(context)) {
            Toast.makeText(
                context,
                "Bloqueo con doble toque activado.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun requestDeviceAdminPermission() {
        runCatching {
            deviceAdminLauncher.launch(ScreenLock.createAddAdminIntent(context))
        }.onFailure {
            ScreenLock.openSecuritySettings(context)
        }
    }

    fun requestLaunch(app: LauncherAppItem) {
        if (uiState.config.hasFriction(app.packageName)) {
            pendingFrictionApp = app
        } else {
            viewModel.launchApp(app)
            drawerOpen = false
            focusSearchOnOpen = false
        }
    }

    fun handleDoubleTapLock() {
        if (!uiState.config.doubleTapToLockEnabled) return
        val locked = ScreenLock.lockScreen(context)
        if (!locked) {
            showAccessibilityDialog = true
        }
    }

    OmarchyLauncherTheme(
        themeId = uiState.config.resolveThemeId(),
        uiScale = uiState.config.uiScale
    ) {
        val palette = LocalOmarchyPalette.current
        LaunchedEffect(palette.background, uiState.config.useSystemWallpaper) {
            onThemeSurfaceChanged(palette.background.toArgb(), uiState.config.useSystemWallpaper)
        }

        Crossfade(
            targetState = drawerOpen,
            animationSpec = tween(durationMillis = 150),
            label = "launcherScreenTransition"
        ) { isDrawer ->
            if (isDrawer) {
                DrawerScreen(
                    activeProfile = uiState.activeProfile,
                    personalApps = uiState.personalApps,
                    workApps = uiState.workApps,
                    renderedIcons = uiState.renderedIcons,
                    homeWallpaper = uiState.homeWallpaper,
                    config = uiState.config,
                    onSelectProfile = viewModel::selectProfile,
                    onLaunchApp = ::requestLaunch,
                    onTogglePin = { profile, app ->
                        viewModel.togglePin(profile, app)
                    },
                    onToggleFriction = viewModel::toggleFriction,
                    autoFocusSearch = focusSearchOnOpen,
                    onClose = {
                        drawerOpen = false
                        focusSearchOnOpen = false
                    }
                )
            } else {
                HomeScreen(
                    uiState = uiState,
                    onSelectProfile = viewModel::selectProfile,
                    onLaunchApp = ::requestLaunch,
                    onTogglePin = viewModel::togglePin,
                    onToggleFriction = viewModel::toggleFriction,
                    onOpenDrawer = {
                        focusSearchOnOpen = false
                        drawerOpen = true
                    },
                    onOpenDrawerWithSearch = {
                        focusSearchOnOpen = true
                        drawerOpen = true
                    },
                    onOpenThemeSheet = {
                        viewModel.clearStatusMessage()
                        themeSheetOpen = true
                    },
                    onDoubleTapLock = ::handleDoubleTapLock
                )
            }
        }

        if (themeSheetOpen) {
            ThemePickerSheet(
                config = uiState.config,
                availableIconPacks = uiState.availableIconPacks,
                statusMessage = uiState.statusMessage,
                isApplyingWallpaper = uiState.isApplyingWallpaper,
                onSelectTheme = viewModel::selectTheme,
                onApplyThemeWallpaper = viewModel::selectAndApplyThemeWallpaper,
                onPickGalleryWallpaper = {
                    galleryWallpaperLauncher.launch(
                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                    )
                },
                onToggleUseSystemWallpaper = viewModel::setUseSystemWallpaper,
                onToggleApplyGalleryToSystem = viewModel::setApplyGalleryToSystemWallpaper,
                onOpenSystemWallpaperSettings = {
                    viewModel.setUseSystemWallpaper(true)
                    WallpaperHelper.openSystemWallpaperSettings(context)
                },
                onChangeOverlayAlpha = { alpha ->
                    viewModel.setBackgroundOverlayAlpha(alpha, persist = false)
                },
                onCommitOverlayAlpha = {
                    viewModel.setBackgroundOverlayAlpha(
                        uiState.config.backgroundOverlayAlpha,
                        persist = true
                    )
                },
                onChangeUiSurfaceAlpha = { alpha ->
                    viewModel.setUiSurfaceAlpha(alpha, persist = false)
                },
                onCommitUiSurfaceAlpha = {
                    viewModel.setUiSurfaceAlpha(
                        uiState.config.uiSurfaceAlpha,
                        persist = true
                    )
                },
                onChangeUiScale = { scale ->
                    viewModel.setUiScale(scale, persist = false)
                },
                onCommitUiScale = {
                    viewModel.setUiScale(
                        uiState.config.uiScale,
                        persist = true
                    )
                },
                onToggleSyncWallpaper = viewModel::setSyncWallpaperWithTheme,
                onToggleDoubleTapLock = viewModel::setDoubleTapToLock,
                lockPermissionRefreshTick = lockPermissionRefreshTick,
                onOpenAccessibilitySettings = ::requestDeviceAdminPermission,
                onToggleShowIcons = viewModel::setShowIcons,
                onSelectIconTintMode = viewModel::setIconTintMode,
                onSelectIconPack = viewModel::selectIconPack,
                onExportConfig = {
                    exportLauncher.launch("omux-config.json")
                },
                onImportConfig = {
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                },
                onDismiss = { themeSheetOpen = false }
            )
        }

        pendingFrictionApp?.let { app ->
            FrictionDialog(
                app = app,
                seconds = uiState.config.frictionSeconds,
                onDismiss = { pendingFrictionApp = null },
                onConfirmLaunch = {
                    pendingFrictionApp = null
                    viewModel.launchApp(app)
                    drawerOpen = false
                }
            )
        }

        if (showAccessibilityDialog) {
            AccessibilityLockPromptDialog(
                onDismiss = { showAccessibilityDialog = false },
                onOpenSettings = {
                    showAccessibilityDialog = false
                    requestDeviceAdminPermission()
                }
            )
        }

        pendingGalleryWallpaperUri?.let { uri ->
            GalleryWallpaperTargetDialog(
                onDismiss = { pendingGalleryWallpaperUri = null },
                onSelectTarget = { target ->
                    pendingGalleryWallpaperUri = null
                    viewModel.importGalleryWallpaper(uri, target)
                }
            )
        }
    }
}

@Composable
private fun GalleryWallpaperTargetDialog(
    onDismiss: () -> Unit,
    onSelectTarget: (WallpaperTarget) -> Unit
) {
    val palette = LocalOmarchyPalette.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(20.dp)
        ) {
            Text(
                text = "APLICAR FONDO DE GALERÍA",
                style = MaterialTheme.typography.labelMedium,
                color = palette.personalAccent
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "¿Dónde quieres usar esta imagen?",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WallpaperTarget.entries.forEach { target ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.background)
                            .border(1.dp, palette.border, RoundedCornerShape(10.dp))
                            .clickable { onSelectTarget(target) }
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Text(
                            text = target.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary
                        )
                        Text(
                            text = target.subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = palette.textMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = palette.textMuted
                )
            ) {
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
private fun AccessibilityLockPromptDialog(
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val palette = LocalOmarchyPalette.current

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(palette.surface)
                .border(1.dp, palette.border, RoundedCornerShape(14.dp))
                .padding(20.dp)
        ) {
            Text(
                text = "DOBLE TOQUE PARA BLOQUEAR",
                style = MaterialTheme.typography.labelMedium,
                color = palette.personalAccent
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "Autoriza el bloqueo de pantalla",
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Activa Omux como administrador de dispositivo (solo permiso de bloquear pantalla) para bloquear al instante con doble toque. No usa accesibilidad ni lee tu pantalla.",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = palette.textPrimary
                    )
                ) {
                    Text(
                        text = "Ahora no",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
                Button(
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.personalAccent,
                        contentColor = palette.background
                    )
                ) {
                    Text(
                        text = "Activar",
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            }
        }
    }
}
