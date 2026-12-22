package com.omux.launcher

import android.app.Application
import android.net.Uri
import androidx.compose.ui.graphics.ImageBitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.omux.launcher.data.ConfigRepository
import com.omux.launcher.data.IconPackInfo
import com.omux.launcher.data.IconPackManager
import com.omux.launcher.data.LauncherAppsRepository
import com.omux.launcher.data.ThemedIconMapper
import com.omux.launcher.data.WallpaperHelper
import com.omux.launcher.data.WallpaperTarget
import com.omux.launcher.model.IconTintMode
import com.omux.launcher.model.LauncherAppItem
import com.omux.launcher.model.LauncherConfig
import com.omux.launcher.model.ProfileType
import com.omux.launcher.model.WallpaperSource
import com.omux.launcher.model.WallpaperStyle
import com.omux.launcher.ui.theme.LauncherThemeId
import com.omux.launcher.ui.theme.OmarchyPalettes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class LauncherUiState(
    val config: LauncherConfig = LauncherConfig(),
    val activeProfile: ProfileType = ProfileType.PERSONAL,
    val personalApps: List<LauncherAppItem> = emptyList(),
    val workApps: List<LauncherAppItem> = emptyList(),
    val personalFavorites: List<LauncherAppItem> = emptyList(),
    val workFavorites: List<LauncherAppItem> = emptyList(),
    val renderedIcons: Map<String, ImageBitmap> = emptyMap(),
    val availableIconPacks: List<IconPackInfo> = emptyList(),
    val homeWallpaper: ImageBitmap? = null,
    val wallpaperRevision: Long = 0L,
    val hasWorkProfile: Boolean = false,
    val isAppsLoaded: Boolean = false,
    val statusMessage: String? = null,
    val isApplyingWallpaper: Boolean = false
) {
    fun appsFor(profile: ProfileType): List<LauncherAppItem> = when (profile) {
        ProfileType.PERSONAL -> personalApps
        ProfileType.WORK -> workApps
    }

    fun favoritesFor(profile: ProfileType): List<LauncherAppItem> = when (profile) {
        ProfileType.PERSONAL -> personalFavorites
        ProfileType.WORK -> workFavorites
    }
}

/**
 * Holds cached app lists, precomputed favorites, installed icon packs, themed icon bitmaps,
 * active Home wallpaper, and config.json state in memory so Home gestures
 * (onNewIntent / onResume / BackHandler) never re-query LauncherApps or reload config.json.
 */
class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val appsRepository = LauncherAppsRepository(application.applicationContext)
    private val configRepository = ConfigRepository(application.applicationContext)
    private var unregisterPackageCallback: (() -> Unit)? = null
    private var iconMappingJob: Job? = null

    private val _uiState = MutableStateFlow(
        LauncherUiState(
            config = configRepository.load(),
            hasWorkProfile = appsRepository.hasWorkProfile()
        )
    )
    val uiState: StateFlow<LauncherUiState> = _uiState.asStateFlow()

    private val _toastEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastEvents: SharedFlow<String> = _toastEvents.asSharedFlow()

    init {
        reloadAppsAndPacksFromSystem()
        refreshCachedHomeWallpaper(_uiState.value.config)
        unregisterPackageCallback = appsRepository.observeChanges {
            IconPackManager.clearLoadedPackCache()
            reloadAppsAndPacksFromSystem()
        }
    }

    private fun reloadAppsAndPacksFromSystem() {
        viewModelScope.launch {
            val hasWork = appsRepository.hasWorkProfile()
            val packs = IconPackManager.getInstalledIconPacks(getApplication())
            val allApps = appsRepository.loadApps()
            val personal = allApps.filter { it.profileType == ProfileType.PERSONAL }
            val work = allApps.filter { it.profileType == ProfileType.WORK }

            // Auto-select first installed icon pack when ICON_PACK mode is active and none was saved yet
            var currentConfig = _uiState.value.config
            if (currentConfig.resolveIconTintMode() == IconTintMode.ICON_PACK &&
                currentConfig.iconPackPackage == null &&
                packs.isNotEmpty()
            ) {
                currentConfig = currentConfig.withIconPack(packs.first().packageName).sanitized()
                viewModelScope.launch(Dispatchers.IO) {
                    configRepository.save(currentConfig)
                }
            }

            _uiState.update { state ->
                state.copy(
                    config = currentConfig,
                    personalApps = personal,
                    workApps = work,
                    personalFavorites = resolveFavorites(personal, currentConfig.pinnedPersonal),
                    workFavorites = resolveFavorites(work, currentConfig.pinnedWork),
                    availableIconPacks = packs,
                    hasWorkProfile = hasWork,
                    isAppsLoaded = true
                )
            }

            refreshThemedIcons(allApps, currentConfig, packs)
        }
    }

    private fun refreshThemedIcons(
        apps: List<LauncherAppItem>,
        config: LauncherConfig,
        packs: List<IconPackInfo> = _uiState.value.availableIconPacks
    ) {
        if (apps.isEmpty()) return
        iconMappingJob?.cancel()
        iconMappingJob = viewModelScope.launch {
            val palette = OmarchyPalettes.byId(config.resolveThemeId())
            val mode = config.resolveIconTintMode()
            val effectivePack = resolveEffectiveIconPack(config, packs)
            val mapped = ThemedIconMapper.mapIcons(
                context = getApplication(),
                apps = apps,
                palette = palette,
                mode = mode,
                iconPackPackage = effectivePack
            )
            _uiState.update { it.copy(renderedIcons = mapped) }
        }
    }

    private fun resolveEffectiveIconPack(
        config: LauncherConfig,
        packs: List<IconPackInfo>
    ): String? {
        val selected = config.iconPackPackage
        if (!selected.isNullOrBlank() && packs.any { it.packageName == selected }) {
            return selected
        }
        return null
    }

    private fun refreshCachedHomeWallpaper(config: LauncherConfig) {
        if (config.useSystemWallpaper) {
            _uiState.update {
                it.copy(
                    homeWallpaper = null,
                    wallpaperRevision = it.wallpaperRevision + 1L
                )
            }
            return
        }
        viewModelScope.launch {
            val bitmap = WallpaperHelper.loadActiveHomeWallpaper(getApplication(), config)
            _uiState.update {
                it.copy(
                    homeWallpaper = bitmap,
                    wallpaperRevision = it.wallpaperRevision + 1L
                )
            }
        }
    }

    fun selectProfile(profile: ProfileType) {
        _uiState.update { state ->
            if (state.activeProfile == profile) state else state.copy(activeProfile = profile)
        }
    }

    fun launchApp(item: LauncherAppItem): Boolean = appsRepository.launchApp(item)

    fun togglePin(profile: ProfileType, app: LauncherAppItem) {
        updateConfig { it.togglePin(profile, app.packageName) }
    }

    fun toggleFriction(app: LauncherAppItem) {
        updateConfig { it.toggleFriction(app.packageName) }
    }

    fun selectTheme(themeId: LauncherThemeId) {
        val currentConfig = _uiState.value.config
        if (currentConfig.resolveThemeId() == themeId) return

        // Preserve system wallpaper and gallery wallpaper intact; only swap built-in wallpaper
        // when the user is currently using a built-in asset AND has syncWallpaperWithTheme enabled.
        val shouldSyncBuiltInWallpaper =
            currentConfig.isUsingBuiltInThemeWallpaper() && currentConfig.syncWallpaperWithTheme

        val updated = updateConfig { config ->
            val withNewTheme = config.withTheme(themeId)
            if (shouldSyncBuiltInWallpaper) {
                withNewTheme.withWallpaperStyle(withNewTheme.resolveWallpaperStyle(), themeId)
            } else {
                withNewTheme
            }
        }

        val state = _uiState.value
        refreshThemedIcons(state.personalApps + state.workApps, updated, state.availableIconPacks)

        if (shouldSyncBuiltInWallpaper) {
            refreshCachedHomeWallpaper(updated)
            applyThemeWallpaperInternal(
                themeId = themeId,
                style = updated.resolveWallpaperStyle(),
                successLabel = "Tema ${themeId.label} y fondo aplicados."
            )
        }
    }

    fun setShowIcons(show: Boolean) {
        updateConfig { it.copy(showIcons = show) }
    }

    fun setIconTintMode(mode: IconTintMode) {
        val state = _uiState.value
        if (state.config.resolveIconTintMode() == mode) return
        val updated = updateConfig { current ->
            val next = current.withIconTintMode(mode)
            if (mode == IconTintMode.ICON_PACK &&
                next.iconPackPackage == null &&
                state.availableIconPacks.isNotEmpty()
            ) {
                next.withIconPack(state.availableIconPacks.first().packageName)
            } else {
                next
            }
        }
        refreshThemedIcons(state.personalApps + state.workApps, updated, state.availableIconPacks)
    }

    fun selectIconPack(packageName: String?) {
        val state = _uiState.value
        val updated = updateConfig { current ->
            val withPack = current.withIconPack(packageName)
            when {
                packageName != null && current.resolveIconTintMode() in listOf(
                    IconTintMode.ORIGINAL,
                    IconTintMode.SOFT_DARK,
                    IconTintMode.MONOCHROME,
                    IconTintMode.THEME_ADAPTIVE
                ) -> withPack.withIconTintMode(IconTintMode.ICON_PACK)

                packageName == null && current.resolveIconTintMode() == IconTintMode.ICON_PACK ->
                    withPack.withIconTintMode(IconTintMode.GLYPH_ONLY)

                else -> withPack
            }
        }
        refreshThemedIcons(state.personalApps + state.workApps, updated, state.availableIconPacks)
    }

    fun setDoubleTapToLock(enabled: Boolean) {
        updateConfig { it.copy(doubleTapToLockEnabled = enabled) }
    }

    fun setBackgroundOverlayAlpha(alpha: Float, persist: Boolean = false) {
        val clamped = alpha.coerceIn(0.0f, 1.0f)
        _uiState.update { state ->
            state.copy(config = state.config.copy(backgroundOverlayAlpha = clamped))
        }
        if (persist) {
            val snapshot = _uiState.value.config.sanitized()
            viewModelScope.launch(Dispatchers.IO) {
                configRepository.save(snapshot)
            }
        }
    }

    fun setUiSurfaceAlpha(alpha: Float, persist: Boolean = false) {
        val clamped = alpha.coerceIn(0.0f, 1.0f)
        _uiState.update { state ->
            state.copy(config = state.config.copy(uiSurfaceAlpha = clamped))
        }
        if (persist) {
            val snapshot = _uiState.value.config.sanitized()
            viewModelScope.launch(Dispatchers.IO) {
                configRepository.save(snapshot)
            }
        }
    }

    fun setUiScale(scale: Float, persist: Boolean = false) {
        val clamped = scale.coerceIn(0.80f, 1.40f)
        _uiState.update { state ->
            state.copy(config = state.config.copy(uiScale = clamped))
        }
        if (persist) {
            val snapshot = _uiState.value.config.sanitized()
            viewModelScope.launch(Dispatchers.IO) {
                configRepository.save(snapshot)
            }
        }
    }

    fun selectAndApplyThemeWallpaper(style: WallpaperStyle) {
        val updated = updateConfig { it.withWallpaperStyle(style) }
        refreshCachedHomeWallpaper(updated)
        applyThemeWallpaperInternal(
            themeId = updated.resolveThemeId(),
            style = style,
            successLabel = "Fondo «${style.label}» aplicado."
        )
    }

    fun setUseSystemWallpaper(enabled: Boolean) {
        val updated = updateConfig { it.withSystemWallpaper(enabled) }
        refreshCachedHomeWallpaper(updated)
        _uiState.update {
            it.copy(
                statusMessage = if (enabled) {
                    "Mostrando el fondo de pantalla del sistema."
                } else {
                    "Usando fondo interno de Omux."
                }
            )
        }
    }

    fun setApplyGalleryToSystemWallpaper(apply: Boolean) {
        val updated = updateConfig { it.copy(applyGalleryToSystemWallpaper = apply) }
        if (apply && updated.resolveWallpaperSource() == WallpaperSource.GALLERY) {
            viewModelScope.launch {
                _uiState.update { it.copy(isApplyingWallpaper = true) }
                val res = WallpaperHelper.applySavedGalleryToSystem(
                    getApplication(),
                    updated.customWallpaperPath
                )
                _uiState.update { state ->
                    state.copy(
                        isApplyingWallpaper = false,
                        statusMessage = res.fold(
                            onSuccess = { "Fondo de galería aplicado al sistema." },
                            onFailure = { "Error al aplicar al sistema: ${it.message ?: "no disponible"}" }
                        )
                    )
                }
            }
        }
    }

    fun importGalleryWallpaper(uri: Uri, target: WallpaperTarget) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingWallpaper = true) }
            val result = WallpaperHelper.importGalleryWallpaper(
                context = getApplication(),
                uri = uri,
                target = target
            )
            result.fold(
                onSuccess = { imported ->
                    if (target == WallpaperTarget.LOCK) {
                        val message = "Fondo aplicado solo en la pantalla de bloqueo."
                        _uiState.update {
                            it.copy(
                                isApplyingWallpaper = false,
                                statusMessage = message
                            )
                        }
                        return@fold
                    }

                    val filePath = imported.filePath ?: error("Ruta de fondo de galería vacía")
                    val updated = _uiState.value.config
                        .withGalleryWallpaper(filePath)
                        .sanitized()
                    val saveResult = withContext(Dispatchers.IO) {
                        runCatching { configRepository.saveOrThrow(updated) }
                    }
                    val message = when {
                        saveResult.isFailure ->
                            "Fondo aplicado, error al guardar config.json: ${saveResult.exceptionOrNull()?.message}"
                        imported.systemWallpaperError != null ->
                            "Fondo aplicado en inicio (WallpaperManager: ${imported.systemWallpaperError})"
                        target == WallpaperTarget.BOTH ->
                            "Fondo de galería aplicado en inicio y pantalla de bloqueo."
                        else ->
                            "Fondo de galería aplicado en pantalla principal."
                    }
                    _uiState.update { state ->
                        state.copy(
                            config = updated,
                            homeWallpaper = imported.homeBitmap ?: state.homeWallpaper,
                            wallpaperRevision = state.wallpaperRevision + 1L,
                            isApplyingWallpaper = false,
                            statusMessage = message
                        )
                    }
                    if (saveResult.isFailure || imported.systemWallpaperError != null) {
                        _toastEvents.tryEmit(message)
                    }
                },
                onFailure = { err ->
                    val detail = err.message?.takeIf { it.isNotBlank() } ?: err::class.java.simpleName
                    val errorMsg = "Error al cargar foto de galería: $detail"
                    _uiState.update {
                        it.copy(
                            isApplyingWallpaper = false,
                            statusMessage = errorMsg
                        )
                    }
                    _toastEvents.tryEmit(errorMsg)
                }
            )
        }
    }

    fun setSyncWallpaperWithTheme(sync: Boolean) {
        val updated = updateConfig { it.copy(syncWallpaperWithTheme = sync) }
        if (sync && updated.isUsingBuiltInThemeWallpaper()) {
            val themeConfig = updateConfig {
                it.withWallpaperStyle(updated.resolveWallpaperStyle(), updated.resolveThemeId())
            }
            refreshCachedHomeWallpaper(themeConfig)
            applyThemeWallpaperInternal(
                themeId = themeConfig.resolveThemeId(),
                style = themeConfig.resolveWallpaperStyle(),
                successLabel = "Sincronización activada · fondo aplicado."
            )
        } else if (sync) {
            _uiState.update {
                it.copy(
                    statusMessage = "Sincronización guardada (se respeta tu fondo actual)."
                )
            }
        } else {
            _uiState.update { it.copy(statusMessage = "Sincronización automática desactivada.") }
        }
    }

    fun exportConfig(uri: Uri) {
        val currentConfig = _uiState.value.config
        viewModelScope.launch(Dispatchers.IO) {
            val result = configRepository.exportToUri(uri, currentConfig)
            val message = result.fold(
                onSuccess = { "config.json exportado correctamente." },
                onFailure = { "Error al exportar: ${it.message ?: "desconocido"}" }
            )
            _uiState.update { it.copy(statusMessage = message) }
        }
    }

    fun importConfig(uri: Uri) {
        viewModelScope.launch(Dispatchers.IO) {
            val result = configRepository.importFromUri(uri)
            result.fold(
                onSuccess = { imported ->
                    _uiState.update { state ->
                        state.copy(
                            config = imported,
                            personalFavorites = resolveFavorites(state.personalApps, imported.pinnedPersonal),
                            workFavorites = resolveFavorites(state.workApps, imported.pinnedWork),
                            statusMessage = "config.json importado y aplicado."
                        )
                    }
                    val state = _uiState.value
                    refreshThemedIcons(state.personalApps + state.workApps, imported, state.availableIconPacks)
                    refreshCachedHomeWallpaper(imported)
                    if (imported.syncWallpaperWithTheme && imported.isUsingBuiltInThemeWallpaper()) {
                        applyThemeWallpaperInternal(
                            themeId = imported.resolveThemeId(),
                            style = imported.resolveWallpaperStyle(),
                            successLabel = "config.json importado y fondo aplicado."
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(statusMessage = "JSON inválido: ${err.message ?: "error de lectura"}")
                    }
                }
            )
        }
    }

    fun clearStatusMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun updateConfig(transform: (LauncherConfig) -> LauncherConfig): LauncherConfig {
        val updated = transform(_uiState.value.config).sanitized()
        _uiState.update { state ->
            state.copy(
                config = updated,
                personalFavorites = resolveFavorites(state.personalApps, updated.pinnedPersonal),
                workFavorites = resolveFavorites(state.workApps, updated.pinnedWork)
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            configRepository.save(updated)
        }
        return updated
    }

    private fun applyThemeWallpaperInternal(
        themeId: LauncherThemeId,
        style: WallpaperStyle,
        successLabel: String
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isApplyingWallpaper = true) }
            val result = WallpaperHelper.applyThemeWallpaper(getApplication(), themeId, style)
            _uiState.update { state ->
                state.copy(
                    isApplyingWallpaper = false,
                    statusMessage = result.fold(
                        onSuccess = { successLabel },
                        onFailure = { err ->
                            val msg = "Error al aplicar fondo: ${err.message ?: err::class.java.simpleName}"
                            _toastEvents.tryEmit(msg)
                            msg
                        }
                    )
                )
            }
        }
    }

    override fun onCleared() {
        iconMappingJob?.cancel()
        unregisterPackageCallback?.invoke()
        unregisterPackageCallback = null
        super.onCleared()
    }

    companion object {
        private const val DEFAULT_FAVORITES_COUNT = 6

        private fun resolveFavorites(
            profileApps: List<LauncherAppItem>,
            pinnedPackages: List<String>
        ): List<LauncherAppItem> {
            if (profileApps.isEmpty()) return emptyList()
            if (pinnedPackages.isEmpty()) return profileApps.take(DEFAULT_FAVORITES_COUNT)
            val byPackage = profileApps.associateBy { it.packageName }
            val resolved = pinnedPackages.mapNotNull { byPackage[it] }
            return resolved.ifEmpty { profileApps.take(DEFAULT_FAVORITES_COUNT) }
        }
    }
}
