package com.omarchylauncher.data

import android.content.Context
import android.content.pm.LauncherApps
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Rect
import android.graphics.drawable.AdaptiveIconDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap
import com.omarchylauncher.model.LauncherAppItem
import com.omarchylauncher.model.ProfileType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Enumerates and launches apps across all active Android profiles (Personal + Work).
 *
 * Non-negotiable rule: NEVER pauses, disables, or toggles quiet mode on the work profile.
 */
class LauncherAppsRepository(private val context: Context) {

    private val launcherApps =
        context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as LauncherApps
    private val userManager =
        context.getSystemService(Context.USER_SERVICE) as UserManager
    private val personalHandle: UserHandle = Process.myUserHandle()

    fun hasWorkProfile(): Boolean =
        userManager.userProfiles.any { it != personalHandle }

    suspend fun loadApps(): List<LauncherAppItem> = withContext(Dispatchers.IO) {
        val profiles = userManager.userProfiles
        val selfPackage = context.packageName
        val items = mutableListOf<LauncherAppItem>()

        for (userHandle in profiles) {
            val profileType = if (userHandle == personalHandle) {
                ProfileType.PERSONAL
            } else {
                ProfileType.WORK
            }

            val activities = runCatching {
                launcherApps.getActivityList(null, userHandle)
            }.getOrDefault(emptyList())

            for (info in activities) {
                val component = info.componentName
                if (component.packageName == selfPackage) continue

                val rawDrawable = runCatching { info.getIcon(0) }.getOrNull()
                val iconBitmap: ImageBitmap? = runCatching {
                    rawDrawable
                        ?.toBitmap(width = ICON_SIZE_PX, height = ICON_SIZE_PX, config = Bitmap.Config.ARGB_8888)
                        ?.asImageBitmap()
                }.getOrNull()

                val glyphBitmap: ImageBitmap? = runCatching {
                    rawDrawable?.let { extractDiscFreeGlyph(it, ICON_SIZE_PX) }?.asImageBitmap()
                }.getOrNull()

                items += LauncherAppItem(
                    label = info.label?.toString()?.trim().orEmpty().ifEmpty { component.packageName },
                    packageName = component.packageName,
                    activityName = component.className,
                    componentName = component,
                    userHandle = userHandle,
                    profileType = profileType,
                    icon = iconBitmap,
                    glyphIcon = glyphBitmap
                )
            }
        }

        items.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    fun launchApp(item: LauncherAppItem, sourceBounds: Rect? = null): Boolean = runCatching {
        launcherApps.startMainActivity(
            item.componentName,
            item.userHandle,
            sourceBounds,
            null
        )
        true
    }.getOrDefault(false)

    fun observeChanges(onChanged: () -> Unit): () -> Unit {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) = onChanged()
            override fun onPackageAdded(packageName: String, user: UserHandle) = onChanged()
            override fun onPackageChanged(packageName: String, user: UserHandle) = onChanged()
            override fun onPackagesAvailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean
            ) = onChanged()

            override fun onPackagesUnavailable(
                packageNames: Array<out String>,
                user: UserHandle,
                replacing: Boolean
            ) = onChanged()
        }

        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        return {
            runCatching { launcherApps.unregisterCallback(callback) }
        }
    }

    /**
     * Extracts the pure foreground or monochrome glyph layer from an AdaptiveIconDrawable
     * without its circular/squircle background disc, cropping the 18dp safe-zone inset so
     * the glyph fills the target bitmap cleanly.
     */
    private fun extractDiscFreeGlyph(drawable: Drawable, sizePx: Int): Bitmap? {
        if (drawable !is AdaptiveIconDrawable) return null

        val layer: Drawable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            drawable.monochrome ?: drawable.foreground
        } else {
            drawable.foreground
        } ?: return null

        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val expand = (sizePx * 0.24f).toInt()
        layer.setBounds(-expand, -expand, sizePx + expand, sizePx + expand)
        layer.draw(canvas)
        return bitmap
    }

    companion object {
        private const val ICON_SIZE_PX = 96
    }
}
