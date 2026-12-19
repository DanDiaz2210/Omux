package com.omarchylauncher.data

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.omarchylauncher.model.LauncherConfig
import com.omarchylauncher.model.WallpaperStyle
import com.omarchylauncher.ui.theme.LauncherThemeId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class WallpaperTarget(
    val label: String,
    val subtitle: String,
    val wallpaperFlags: Int
) {
    HOME(
        label = "Pantalla principal",
        subtitle = "Actualiza OmaLauncher e inicio del sistema",
        wallpaperFlags = WallpaperManager.FLAG_SYSTEM
    ),
    LOCK(
        label = "Pantalla de bloqueo",
        subtitle = "Solo bloqueo, conserva tu fondo de inicio",
        wallpaperFlags = WallpaperManager.FLAG_LOCK
    ),
    BOTH(
        label = "Ambas pantallas",
        subtitle = "Aplica en inicio y pantalla de bloqueo",
        wallpaperFlags = WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
    )
}

data class GalleryWallpaperResult(
    val target: WallpaperTarget,
    val filePath: String? = null,
    val homeBitmap: ImageBitmap? = null,
    val appliedToSystem: Boolean = false,
    val systemWallpaperError: String? = null
)

object WallpaperHelper {

    private const val CUSTOM_WALLPAPER_PREFIX = "custom_wallpaper_"
    private const val LEGACY_CUSTOM_WALLPAPER = "custom_wallpaper.jpg"
    private const val TARGET_WIDTH = 1080
    private const val TARGET_HEIGHT = 2400

    fun assetPath(themeId: LauncherThemeId, style: WallpaperStyle): String =
        "wallpapers/${themeId.name.lowercase(Locale.US)}_${style.assetSuffix}.png"

    fun resolveCustomGalleryFile(context: Context, savedPath: String?): File? {
        if (!savedPath.isNullOrBlank()) {
            val fromConfig = File(savedPath)
            if (fromConfig.exists() && fromConfig.length() > 0L) return fromConfig
        }
        val latestTimestamped = context.filesDir
            .listFiles { file ->
                file.isFile &&
                    file.name.startsWith(CUSTOM_WALLPAPER_PREFIX) &&
                    file.name.endsWith(".jpg") &&
                    file.length() > 0L
            }
            ?.maxByOrNull { it.lastModified() }
        if (latestTimestamped != null) return latestTimestamped

        val legacy = File(context.filesDir, LEGACY_CUSTOM_WALLPAPER)
        return if (legacy.exists() && legacy.length() > 0L) legacy else null
    }

    suspend fun applyThemeWallpaper(
        context: Context,
        themeId: LauncherThemeId,
        style: WallpaperStyle
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = context.assets.open(assetPath(themeId, style)).use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: error("No se pudo decodificar el fondo del tema")

            try {
                WallpaperManager.getInstance(context).setBitmap(bitmap)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    /**
     * Decodes a user-selected gallery URI (supporting JPEG, PNG, WEBP, HEIC, and EXIF rotation via
     * ImageDecoder on API 28+, with BitmapFactory + inSampleSize fallback on API 26-27), scales it
     * safely to ~1080x2400, and applies it according to the chosen WallpaperTarget:
     * - HOME: saves to unique filesDir/custom_wallpaper_<timestamp>.jpg + WallpaperManager.FLAG_SYSTEM
     * - LOCK: leaves HomeScreen wallpaper untouched + WallpaperManager.FLAG_LOCK only
     * - BOTH: saves to unique filesDir/custom_wallpaper_<timestamp>.jpg + FLAG_SYSTEM or FLAG_LOCK
     */
    suspend fun importGalleryWallpaper(
        context: Context,
        uri: Uri,
        target: WallpaperTarget
    ): Result<GalleryWallpaperResult> = withContext(Dispatchers.IO) {
        runCatching {
            val scaledBitmap = decodeGalleryUriScaled(context, uri, TARGET_WIDTH, TARGET_HEIGHT)
                ?: error("No se pudo decodificar la imagen seleccionada")

            if (target == WallpaperTarget.LOCK) {
                try {
                    WallpaperManager.getInstance(context).setBitmap(
                        scaledBitmap,
                        null,
                        true,
                        WallpaperManager.FLAG_LOCK
                    )
                } finally {
                    if (!scaledBitmap.isRecycled) {
                        scaledBitmap.recycle()
                    }
                }
                return@runCatching GalleryWallpaperResult(
                    target = target,
                    filePath = null,
                    homeBitmap = null,
                    appliedToSystem = true
                )
            }

            val outFile = File(
                context.filesDir,
                "${CUSTOM_WALLPAPER_PREFIX}${System.currentTimeMillis()}.jpg"
            )

            // Persist compressed JPEG to unique timestamped path for HomeScreen/DrawerScreen
            FileOutputStream(outFile).use { out ->
                val ok = scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
                out.flush()
                if (!ok || outFile.length() == 0L) {
                    error("Error al guardar custom_wallpaper en almacenamiento interno")
                }
            }

            // Delete previous custom_wallpaper*.jpg files so storage stays clean
            cleanupOldCustomWallpapers(context.filesDir, keepFile = outFile)

            // Apply with explicit API 24+ flags so Lock screen is not overwritten when only HOME is chosen
            var appliedToSystem = false
            var systemError: String? = null
            val wpResult = runCatching {
                WallpaperManager.getInstance(context).setBitmap(
                    scaledBitmap,
                    null,
                    true,
                    target.wallpaperFlags
                )
            }
            if (wpResult.isSuccess) {
                appliedToSystem = true
            } else {
                systemError = wpResult.exceptionOrNull()?.message ?: "Error al aplicar WallpaperManager"
            }

            val uiBitmap = scaledBitmap.asImageBitmap()

            GalleryWallpaperResult(
                target = target,
                filePath = outFile.absolutePath,
                homeBitmap = uiBitmap,
                appliedToSystem = appliedToSystem,
                systemWallpaperError = systemError
            )
        }
    }

    suspend fun applySavedGalleryToSystem(
        context: Context,
        savedPath: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val file = resolveCustomGalleryFile(context, savedPath)
                ?: error("No hay imagen de galería guardada")
            val bitmap = decodeFileScaled(file, TARGET_WIDTH, TARGET_HEIGHT)
                ?: error("No se pudo leer la imagen guardada")
            try {
                WallpaperManager.getInstance(context).setBitmap(bitmap)
            } finally {
                if (!bitmap.isRecycled) {
                    bitmap.recycle()
                }
            }
        }
    }

    suspend fun loadActiveHomeWallpaper(
        context: Context,
        config: LauncherConfig
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            if (config.useSystemWallpaper) return@runCatching null

            if (config.isGalleryWallpaperActive()) {
                val galleryPath = config.selectedWallpaperPath
                    ?.takeUnless { it.startsWith(LauncherConfig.BUILTIN_WALLPAPER_PREFIX) }
                    ?: config.customWallpaperPath
                val custom = resolveCustomGalleryFile(context, galleryPath)
                if (custom != null) {
                    return@runCatching decodeFileScaled(custom, TARGET_WIDTH, TARGET_HEIGHT)
                        ?.asImageBitmap()
                }
            }

            val assetRelativePath = config.selectedWallpaperPath
                ?.takeIf { it.startsWith(LauncherConfig.BUILTIN_WALLPAPER_PREFIX) }
                ?.removePrefix("assets/")
                ?: assetPath(config.resolveThemeId(), config.resolveWallpaperStyle())

            decodeAssetScaled(
                context = context,
                path = assetRelativePath,
                maxW = TARGET_WIDTH,
                maxH = TARGET_HEIGHT
            )?.asImageBitmap()
        }.getOrNull()
    }

    suspend fun loadThemeThumbnail(
        context: Context,
        themeId: LauncherThemeId,
        style: WallpaperStyle
    ): ImageBitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val opts = BitmapFactory.Options().apply {
                inSampleSize = 4
            }
            context.assets.open(assetPath(themeId, style)).use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)?.asImageBitmap()
            }
        }.getOrNull()
    }

    fun openSystemWallpaperSettings(context: Context) {
        val candidates = listOf(
            Intent(Intent.ACTION_SET_WALLPAPER),
            Intent(Settings.ACTION_DISPLAY_SETTINGS)
        )
        for (intent in candidates) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)
            if (launched) return
        }
    }

    private fun decodeGalleryUriScaled(
        context: Context,
        uri: Uri,
        targetW: Int,
        targetH: Int
    ): Bitmap? {
        var primaryError: Throwable? = null

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decodedByImageDecoder = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    // Software allocator is required for JPEG compression & WallpaperManager.setBitmap()
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val srcW = info.size.width
                    val srcH = info.size.height
                    if (srcW > 0 && srcH > 0) {
                        val scale = computeDownscaleRatio(srcW, srcH, targetW, targetH)
                        if (scale < 1f) {
                            val outW = (srcW * scale).roundToInt().coerceAtLeast(1)
                            val outH = (srcH * scale).roundToInt().coerceAtLeast(1)
                            decoder.setTargetSize(outW, outH)
                        }
                    }
                }
            }
            decodedByImageDecoder.getOrNull()?.let { return it }
            primaryError = decodedByImageDecoder.exceptionOrNull()
        }

        // Fallback via BitmapFactory + inSampleSize (also handles API 26-27 or non-standard streams)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: throw (primaryError ?: IllegalStateException("No se pudo abrir el flujo de lectura de la galería"))

        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, max(targetW, targetH))
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        } ?: throw (primaryError ?: IllegalStateException("Formato de imagen no soportado"))

        return scaleDownIfNeeded(decoded, targetW, targetH)
    }

    private fun decodeAssetScaled(
        context: Context,
        path: String,
        maxW: Int,
        maxH: Int
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.assets.open(path).use { BitmapFactory.decodeStream(it, null, bounds) }
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, max(maxW, maxH))
        }
        return context.assets.open(path).use { BitmapFactory.decodeStream(it, null, opts) }
    }

    private fun decodeFileScaled(file: File, maxW: Int, maxH: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = computeSampleSize(bounds.outWidth, bounds.outHeight, max(maxW, maxH))
        }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    private fun scaleDownIfNeeded(src: Bitmap, targetW: Int, targetH: Int): Bitmap {
        val scale = computeDownscaleRatio(src.width, src.height, targetW, targetH)
        if (scale >= 1f) return src
        val outW = (src.width * scale).roundToInt().coerceAtLeast(1)
        val outH = (src.height * scale).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(src, outW, outH, true)
        if (scaled !== src && !src.isRecycled) {
            src.recycle()
        }
        return scaled
    }

    private fun computeDownscaleRatio(srcW: Int, srcH: Int, targetW: Int, targetH: Int): Float {
        // Keep enough resolution to fill targetW x targetH with ContentScale.Crop without huge memory
        val maxEdge = max(targetW, targetH).toFloat()
        val srcMax = max(srcW, srcH).toFloat()
        val srcMin = min(srcW, srcH).toFloat()
        val targetMin = min(targetW, targetH).toFloat()

        if (srcMax <= maxEdge && srcMin <= targetMin * 1.5f) return 1f
        val byMax = maxEdge / srcMax
        val byMin = (targetMin * 1.25f) / srcMin
        return min(1f, max(byMax, byMin))
    }

    private fun computeSampleSize(width: Int, height: Int, maxDim: Int): Int {
        if (width <= 0 || height <= 0) return 1
        var sample = 1
        var longest = max(width, height)
        while (longest / 2 >= maxDim) {
            sample *= 2
            longest /= 2
        }
        return sample
    }

    private fun cleanupOldCustomWallpapers(dir: File, keepFile: File) {
        dir.listFiles()?.forEach { file ->
            val isOldCustom = file.isFile &&
                file.absolutePath != keepFile.absolutePath &&
                (file.name.startsWith(CUSTOM_WALLPAPER_PREFIX) || file.name == LEGACY_CUSTOM_WALLPAPER)
            if (isOldCustom) {
                runCatching { file.delete() }
            }
        }
    }
}
