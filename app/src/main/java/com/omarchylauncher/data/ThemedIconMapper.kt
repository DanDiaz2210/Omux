package com.omarchylauncher.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import com.omarchylauncher.model.IconTintMode
import com.omarchylauncher.model.LauncherAppItem
import com.omarchylauncher.model.ProfileType
import com.omarchylauncher.ui.theme.OmarchyPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * Maps app icons for OmaLauncher across all supported modes:
 * - ICON_PACK (uses installed icon pack via appfilter.xml, with minimalist glyph/monogram fallback)
 * - GLYPH_ONLY (disc-free single-tone glyph tinted to profile accent)
 * - OUTLINE_ACCENT (disc-free contour outline tinted to profile accent)
 * - THEME_ADAPTIVE (perceptual luminance ramp into OmarchyPalette)
 * - MONOCHROME (perceptual luminance desaturated ramp)
 * - ORIGINAL (untouched icon)
 *
 * Results are cached on disk under cacheDir/themed_icons/ keyed by
 * (packageName, userHandle, themeId, iconPackPackage, mode).
 */
object ThemedIconMapper {

    private const val CACHE_DIR_NAME = "themed_icons"
    private const val CACHE_VERSION = "v3"
    private const val ICON_SIZE_PX = 96

    suspend fun mapIcons(
        context: Context,
        apps: List<LauncherAppItem>,
        palette: OmarchyPalette,
        mode: IconTintMode,
        iconPackPackage: String?
    ): Map<String, ImageBitmap> = withContext(Dispatchers.IO) {
        if (apps.isEmpty()) return@withContext emptyMap()

        if (mode == IconTintMode.ORIGINAL || mode == IconTintMode.SOFT_DARK) {
            return@withContext buildMap(apps.size) {
                for (app in apps) {
                    app.icon?.let { put(app.stableKey, it) }
                }
            }
        }

        val needsPack = mode == IconTintMode.ICON_PACK ||
            mode == IconTintMode.GLYPH_ONLY ||
            mode == IconTintMode.OUTLINE_ACCENT
        val loadedPack = if (needsPack && !iconPackPackage.isNullOrBlank()) {
            IconPackManager.loadIconPack(context, iconPackPackage)
        } else {
            null
        }
        val effectivePackKey = loadedPack?.packageName ?: "none"

        val cacheDir = File(context.cacheDir, CACHE_DIR_NAME).apply {
            if (!exists()) mkdirs()
        }
        val userManager = context.getSystemService(Context.USER_SERVICE) as UserManager

        buildMap(apps.size) {
            for (app in apps) {
                val mapped = mapSingleIcon(
                    cacheDir = cacheDir,
                    userManager = userManager,
                    app = app,
                    palette = palette,
                    mode = mode,
                    loadedPack = loadedPack,
                    effectivePackKey = effectivePackKey
                )
                if (mapped != null) {
                    put(app.stableKey, mapped)
                }
            }
        }
    }

    private fun mapSingleIcon(
        cacheDir: File,
        userManager: UserManager,
        app: LauncherAppItem,
        palette: OmarchyPalette,
        mode: IconTintMode,
        loadedPack: LoadedIconPack?,
        effectivePackKey: String
    ): ImageBitmap? {
        val userSerial = runCatching {
            userManager.getSerialNumberForUser(app.userHandle)
        }.getOrElse { app.userHandle.hashCode().toLong() }

        val cacheFile = File(
            cacheDir,
            buildCacheFileName(
                packageName = app.packageName,
                userSerial = userSerial,
                profileType = app.profileType,
                themeSlug = palette.id.name.lowercase(Locale.US),
                packKey = effectivePackKey,
                modeSlug = mode.name.lowercase(Locale.US)
            )
        )

        if (cacheFile.exists() && cacheFile.length() > 0L) {
            val cached = runCatching {
                BitmapFactory.decodeFile(cacheFile.absolutePath)?.asImageBitmap()
            }.getOrNull()
            if (cached != null) return cached
        }

        val accentArgb = when (app.profileType) {
            ProfileType.PERSONAL -> palette.personalAccent.toArgb()
            ProfileType.WORK -> palette.workAccent.toArgb()
        }
        val mutedArgb = palette.textMuted.toArgb()

        val mappedBitmap: Bitmap? = runCatching {
            when (mode) {
                IconTintMode.ICON_PACK -> renderIconPackMode(app, loadedPack, accentArgb, mutedArgb)
                IconTintMode.GLYPH_ONLY -> renderGlyphOnlyMode(app, loadedPack, accentArgb, mutedArgb)
                IconTintMode.OUTLINE_ACCENT -> renderOutlineAccentMode(app, loadedPack, accentArgb, mutedArgb)
                IconTintMode.THEME_ADAPTIVE,
                IconTintMode.MONOCHROME -> {
                    val src = app.icon?.asAndroidBitmap() ?: return@runCatching null
                    transformByPerceptualLuminance(src, palette, app.profileType, mode)
                }

                IconTintMode.ORIGINAL,
                IconTintMode.SOFT_DARK -> app.icon?.asAndroidBitmap()
            }
        }.getOrNull()

        if (mappedBitmap != null) {
            runCatching {
                FileOutputStream(cacheFile).use { out ->
                    mappedBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.flush()
                }
            }
            return mappedBitmap.asImageBitmap()
        }

        return app.icon
    }

    private fun renderIconPackMode(
        app: LauncherAppItem,
        loadedPack: LoadedIconPack?,
        accentArgb: Int,
        mutedArgb: Int
    ): Bitmap {
        if (loadedPack == null) {
            // Clean fallback to disc-free GLYPH_ONLY when no icon pack is available
            return renderGlyphOnlyMode(app, null, accentArgb, mutedArgb)
        }

        val packBitmap = loadedPack.loadBitmap(app, ICON_SIZE_PX)
        if (packBitmap != null) {
            return try {
                if (isMonochromeLike(packBitmap)) {
                    tintGlyphMask(extractCleanGlyphAlpha(packBitmap), packBitmap.width, packBitmap.height, accentArgb)
                } else {
                    packBitmap.copy(Bitmap.Config.ARGB_8888, false)
                }
            } finally {
                if (!packBitmap.isRecycled) packBitmap.recycle()
            }
        }

        // App has no entry in the selected icon pack -> minimalist terminal monogram fallback
        return renderMinimalMonogram(app.label, accentArgb, mutedArgb, outlineOnly = false)
    }

    private fun renderGlyphOnlyMode(
        app: LauncherAppItem,
        loadedPack: LoadedIconPack?,
        accentArgb: Int,
        mutedArgb: Int
    ): Bitmap {
        val packBitmap = loadedPack?.loadBitmap(app, ICON_SIZE_PX)
        val sourceBitmap = packBitmap
            ?: app.glyphIcon?.asAndroidBitmap()
            ?: app.icon?.asAndroidBitmap()

        try {
            if (sourceBitmap != null) {
                val mask = extractCleanGlyphAlpha(sourceBitmap)
                if (mask != null) {
                    return tintGlyphMask(mask, sourceBitmap.width, sourceBitmap.height, accentArgb)
                }
            }
        } finally {
            if (packBitmap != null && !packBitmap.isRecycled) {
                packBitmap.recycle()
            }
        }

        return renderMinimalMonogram(app.label, accentArgb, mutedArgb, outlineOnly = false)
    }

    private fun renderOutlineAccentMode(
        app: LauncherAppItem,
        loadedPack: LoadedIconPack?,
        accentArgb: Int,
        mutedArgb: Int
    ): Bitmap {
        val packBitmap = loadedPack?.loadBitmap(app, ICON_SIZE_PX)
        val sourceBitmap = packBitmap
            ?: app.glyphIcon?.asAndroidBitmap()
            ?: app.icon?.asAndroidBitmap()

        try {
            if (sourceBitmap != null) {
                val mask = extractCleanGlyphAlpha(sourceBitmap)
                if (mask != null) {
                    return renderContourOutline(mask, sourceBitmap.width, sourceBitmap.height, accentArgb, mutedArgb)
                }
            }
        } finally {
            if (packBitmap != null && !packBitmap.isRecycled) {
                packBitmap.recycle()
            }
        }

        return renderMinimalMonogram(app.label, accentArgb, mutedArgb, outlineOnly = true)
    }

    /**
     * Extracts a clean disc-free alpha mask (0..255 per pixel).
     * - If the icon already has transparent outer margins (e.g. icon pack or adaptive monochrome/foreground),
     *   uses its clean alpha directly (preserving subtle internal luminance contrast).
     * - If the icon is a solid opaque disc/square (legacy icon), separates the foreground glyph from the
     *   dominant perimeter background color; returns null if the icon is a full-bleed photo with no clear glyph.
     */
    private fun extractCleanGlyphAlpha(src: Bitmap): IntArray? {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        var transparentCount = 0
        var borderTransparent = 0
        var borderTotal = 0

        for (y in 0 until h) {
            for (x in 0 until w) {
                val a = (pixels[y * w + x] ushr 24) and 0xFF
                if (a < 32) transparentCount++
                if (x == 2 || x == w - 3 || y == 2 || y == h - 3) {
                    borderTotal++
                    if (a < 32) borderTransparent++
                }
            }
        }

        val total = (w * h).coerceAtLeast(1)
        val transparentRatio = transparentCount.toFloat() / total.toFloat()
        val borderTransparentRatio = borderTransparent.toFloat() / borderTotal.coerceAtLeast(1).toFloat()

        // Already a clean transparent glyph (no disc/background)
        if (borderTransparentRatio >= 0.65f && transparentRatio in 0.14f..0.985f) {
            val mask = IntArray(pixels.size)
            for (i in pixels.indices) {
                mask[i] = (pixels[i] ushr 24) and 0xFF
            }
            return mask
        }

        // Opaque disc or square: sample ring around edge to estimate background disc color
        val ringSamples = mutableListOf<Int>()
        val ringInset = max(4, min(w, h) / 7)
        for (i in 0 until 24) {
            val angle = (i * Math.PI * 2.0) / 24.0
            val sx = (w * 0.5 + kotlin.math.cos(angle) * (w * 0.5 - ringInset)).toInt().coerceIn(0, w - 1)
            val sy = (h * 0.5 + kotlin.math.sin(angle) * (h * 0.5 - ringInset)).toInt().coerceIn(0, h - 1)
            val px = pixels[sy * w + sx]
            if (((px ushr 24) and 0xFF) > 180) {
                ringSamples += px
            }
        }

        if (ringSamples.size < 8) return null

        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        for (px in ringSamples) {
            sumR += (px ushr 16) and 0xFF
            sumG += (px ushr 8) and 0xFF
            sumB += px and 0xFF
        }
        val bgR = (sumR / ringSamples.size).toInt()
        val bgG = (sumG / ringSamples.size).toInt()
        val bgB = (sumB / ringSamples.size).toInt()

        // Verify the perimeter is reasonably uniform (a disc/squircle background rather than a complex photo)
        var uniformMatches = 0
        for (px in ringSamples) {
            if (colorDistance(px, bgR, bgG, bgB) < 42f) uniformMatches++
        }
        if (uniformMatches < ringSamples.size * 0.55f) return null

        // Isolate foreground pixels that visually stand out from the disc background
        val mask = IntArray(pixels.size)
        var fgPixels = 0
        for (i in pixels.indices) {
            val px = pixels[i]
            val a = (px ushr 24) and 0xFF
            if (a < 24) {
                mask[i] = 0
                continue
            }
            val dist = colorDistance(px, bgR, bgG, bgB)
            val strength = ((dist - 24f) / 68f).coerceIn(0f, 1f)
            val outAlpha = ((a / 255f) * strength * 255f).roundToInt().coerceIn(0, 255)
            mask[i] = outAlpha
            if (outAlpha > 48) fgPixels++
        }

        val fgRatio = fgPixels.toFloat() / total.toFloat()
        return if (fgRatio in 0.025f..0.72f) mask else null
    }

    private fun tintGlyphMask(mask: IntArray?, w: Int, h: Int, tintArgb: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        if (mask == null) return out

        val r = (tintArgb ushr 16) and 0xFF
        val g = (tintArgb ushr 8) and 0xFF
        val b = tintArgb and 0xFF
        val outPixels = IntArray(mask.size)

        for (i in mask.indices) {
            val a = mask[i].coerceIn(0, 255)
            outPixels[i] = if (a == 0) 0 else (a shl 24) or (r shl 16) or (g shl 8) or b
        }

        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        return out
    }

    private fun renderContourOutline(
        mask: IntArray,
        w: Int,
        h: Int,
        accentArgb: Int,
        mutedArgb: Int
    ): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val outPixels = IntArray(w * h)

        val acR = (accentArgb ushr 16) and 0xFF
        val acG = (accentArgb ushr 8) and 0xFF
        val acB = accentArgb and 0xFF

        val muR = (mutedArgb ushr 16) and 0xFF
        val muG = (mutedArgb ushr 8) and 0xFF
        val muB = mutedArgb and 0xFF

        val radius = 2
        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                val centerA = mask[idx]
                if (centerA < 20) {
                    outPixels[idx] = 0
                    continue
                }

                var minNeighborA = 255
                for (dy in -radius..radius) {
                    val ny = y + dy
                    if (ny !in 0 until h) {
                        minNeighborA = 0
                        break
                    }
                    for (dx in -radius..radius) {
                        val nx = x + dx
                        if (nx !in 0 until w) {
                            minNeighborA = 0
                            break
                        }
                        val na = mask[ny * w + nx]
                        if (na < minNeighborA) minNeighborA = na
                    }
                }

                val edgeStrength = (centerA - minNeighborA).coerceIn(0, 255)
                if (edgeStrength > 28) {
                    val edgeAlpha = (edgeStrength * 1.15f).roundToInt().coerceIn(0, 255)
                    outPixels[idx] = (edgeAlpha shl 24) or (acR shl 16) or (acG shl 8) or acB
                } else {
                    val fillAlpha = (centerA * 0.10f).roundToInt().coerceIn(0, 255)
                    outPixels[idx] = if (fillAlpha == 0) 0 else (fillAlpha shl 24) or (muR shl 16) or (muG shl 8) or muB
                }
            }
        }

        out.setPixels(outPixels, 0, w, 0, 0, w, h)
        return out
    }

    /**
     * Minimalist 1-2 character terminal monogram fallback (zero circle, zero heavy border).
     */
    private fun renderMinimalMonogram(
        label: String,
        accentArgb: Int,
        mutedArgb: Int,
        outlineOnly: Boolean
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(ICON_SIZE_PX, ICON_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val text = extractMonogramText(label)

        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = accentArgb
            typeface = Typeface.MONOSPACE
            textAlign = Paint.Align.CENTER
            textSize = if (text.length == 1) ICON_SIZE_PX * 0.56f else ICON_SIZE_PX * 0.44f
            if (outlineOnly) {
                style = Paint.Style.STROKE
                strokeWidth = 3.2f
            } else {
                style = Paint.Style.FILL
                isFakeBoldText = true
            }
        }

        val fm = paint.fontMetrics
        val baseline = ICON_SIZE_PX * 0.50f - (fm.ascent + fm.descent) * 0.5f
        canvas.drawText(text, ICON_SIZE_PX * 0.5f, baseline, paint)

        // Subtle terminal cursor bar underneath (no box/circle)
        val underlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = (mutedArgb and 0x00FFFFFF) or (90 shl 24)
            strokeWidth = 3f
            strokeCap = Paint.Cap.ROUND
        }
        canvas.drawLine(
            ICON_SIZE_PX * 0.30f,
            ICON_SIZE_PX * 0.80f,
            ICON_SIZE_PX * 0.70f,
            ICON_SIZE_PX * 0.80f,
            underlinePaint
        )

        return bitmap
    }

    private fun extractMonogramText(label: String): String {
        val words = label
            .trim()
            .split(Regex("[\\s._-]+"))
            .map { it.filter { ch -> ch.isLetterOrDigit() } }
            .filter { it.isNotEmpty() }

        return when {
            words.size >= 2 -> "${words[0][0]}${words[1][0]}".uppercase(Locale.getDefault())
            words.size == 1 -> words[0].take(2).uppercase(Locale.getDefault())
            else -> ">_"
        }
    }

    private fun isMonochromeLike(bitmap: Bitmap): Boolean {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        var visibleCount = 0
        var colorfulCount = 0
        for (i in pixels.indices step 2) {
            val px = pixels[i]
            if (((px ushr 24) and 0xFF) < 40) continue
            visibleCount++
            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF
            val spread = max(r, max(g, b)) - min(r, min(g, b))
            if (spread > 36) colorfulCount++
        }
        if (visibleCount == 0) return true
        return colorfulCount.toFloat() / visibleCount.toFloat() < 0.14f
    }

    private fun colorDistance(px: Int, r2: Int, g2: Int, b2: Int): Float {
        val dr = ((px ushr 16) and 0xFF) - r2
        val dg = ((px ushr 8) and 0xFF) - g2
        val db = (px and 0xFF) - b2
        return sqrt((dr * dr + dg * dg + db * db).toFloat())
    }

    private fun transformByPerceptualLuminance(
        src: Bitmap,
        palette: OmarchyPalette,
        profileType: ProfileType,
        mode: IconTintMode
    ): Bitmap {
        val width = src.width
        val height = src.height
        val pixels = IntArray(width * height)
        src.getPixels(pixels, 0, width, 0, 0, width, height)

        val shadowColor: Int
        val midColor: Int
        val highlightColor: Int

        when (mode) {
            IconTintMode.THEME_ADAPTIVE -> {
                shadowColor = palette.surface.toArgb()
                midColor = palette.textMuted.toArgb()
                highlightColor = when (profileType) {
                    ProfileType.PERSONAL -> palette.personalAccent.toArgb()
                    ProfileType.WORK -> palette.workAccent.toArgb()
                }
            }

            IconTintMode.MONOCHROME -> {
                shadowColor = palette.surface.toArgb()
                midColor = palette.iconTint.toArgb()
                highlightColor = palette.textPrimary.toArgb()
            }

            else -> {
                return src.copy(Bitmap.Config.ARGB_8888, false)
            }
        }

        val shR = (shadowColor ushr 16) and 0xFF
        val shG = (shadowColor ushr 8) and 0xFF
        val shB = shadowColor and 0xFF

        val mdR = (midColor ushr 16) and 0xFF
        val mdG = (midColor ushr 8) and 0xFF
        val mdB = midColor and 0xFF

        val hiR = (highlightColor ushr 16) and 0xFF
        val hiG = (highlightColor ushr 8) and 0xFF
        val hiB = highlightColor and 0xFF

        val outPixels = IntArray(pixels.size)
        val midStop = 0.48f

        for (i in pixels.indices) {
            val px = pixels[i]
            val alpha = (px ushr 24) and 0xFF
            if (alpha == 0) {
                outPixels[i] = 0
                continue
            }

            val r = (px ushr 16) and 0xFF
            val g = (px ushr 8) and 0xFF
            val b = px and 0xFF

            val lum = ((0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f)
                .coerceIn(0f, 1f)
                .pow(0.88f)

            val outR: Int
            val outG: Int
            val outB: Int

            if (lum <= midStop) {
                val t = lum / midStop
                outR = lerpChannel(shR, mdR, t)
                outG = lerpChannel(shG, mdG, t)
                outB = lerpChannel(shB, mdB, t)
            } else {
                val t = (lum - midStop) / (1f - midStop)
                outR = lerpChannel(mdR, hiR, t)
                outG = lerpChannel(mdG, hiG, t)
                outB = lerpChannel(mdB, hiB, t)
            }

            outPixels[i] = (alpha shl 24) or (outR shl 16) or (outG shl 8) or outB
        }

        val output = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        output.setPixels(outPixels, 0, width, 0, 0, width, height)
        return output
    }

    private fun lerpChannel(start: Int, end: Int, fraction: Float): Int =
        (start + (end - start) * fraction).roundToInt().coerceIn(0, 255)

    private fun buildCacheFileName(
        packageName: String,
        userSerial: Long,
        profileType: ProfileType,
        themeSlug: String,
        packKey: String,
        modeSlug: String
    ): String {
        val safePkg = packageName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val safePack = packKey.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return "${CACHE_VERSION}_${safePkg}_u${userSerial}_${profileType.name.lowercase(Locale.US)}_${themeSlug}_${safePack}_${modeSlug}.png"
    }
}
