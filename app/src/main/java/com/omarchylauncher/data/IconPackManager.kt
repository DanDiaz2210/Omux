package com.omarchylauncher.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.os.Build
import androidx.compose.runtime.Immutable
import androidx.core.content.res.ResourcesCompat
import androidx.core.graphics.drawable.toBitmap
import com.omarchylauncher.model.LauncherAppItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.util.concurrent.ConcurrentHashMap

@Immutable
data class IconPackInfo(
    val packageName: String,
    val label: String
)

class LoadedIconPack(
    val packageName: String,
    private val resources: Resources,
    private val componentToDrawable: Map<String, String>,
    private val packageToDrawable: Map<String, String>
) {
    fun loadDrawable(app: LauncherAppItem): Drawable? {
        val fullKey = "${app.packageName}/${app.activityName}"
        val shortKey = app.componentName.flattenToShortString()
        val drawableName = componentToDrawable[fullKey]
            ?: componentToDrawable[shortKey]
            ?: packageToDrawable[app.packageName]
            ?: return null

        val drawableId = resolveResourceId(drawableName)
        if (drawableId == 0) return null

        return runCatching {
            ResourcesCompat.getDrawable(resources, drawableId, null)
        }.getOrNull()
    }

    fun loadBitmap(app: LauncherAppItem, sizePx: Int = 96): Bitmap? {
        val drawable = loadDrawable(app) ?: return null
        return runCatching {
            drawable.toBitmap(width = sizePx, height = sizePx, config = Bitmap.Config.ARGB_8888)
        }.getOrNull()
    }

    private fun resolveResourceId(name: String): Int {
        val clean = name.trim()
        if (clean.isEmpty()) return 0
        val fromDrawable = resources.getIdentifier(clean, "drawable", packageName)
        if (fromDrawable != 0) return fromDrawable
        return resources.getIdentifier(clean, "mipmap", packageName)
    }
}

/**
 * Discovers installed Android icon packs and parses their appfilter.xml
 * (supporting res/xml/appfilter.xml and assets/appfilter.xml).
 */
object IconPackManager {

    private val ICON_PACK_ACTIONS = listOf(
        "org.andstatus.launcher.THEMES",
        "com.fede.launcher.theme_iconpack",
        "org.adw.launcher.THEMES",
        "com.novalauncher.THEME",
        "com.anddoes.launcher.THEME",
        "com.gau.go.launcherex.theme"
    )

    private val loadedCache = ConcurrentHashMap<String, LoadedIconPack>()

    suspend fun getInstalledIconPacks(context: Context): List<IconPackInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val seen = LinkedHashMap<String, IconPackInfo>()

            for (action in ICON_PACK_ACTIONS) {
                val intent = Intent(action)
                val resolved = runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.queryIntentActivities(
                            intent,
                            PackageManager.ResolveInfoFlags.of(PackageManager.GET_META_DATA.toLong())
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        pm.queryIntentActivities(intent, PackageManager.GET_META_DATA)
                    }
                }.getOrDefault(emptyList())

                for (info in resolved) {
                    val pkg = info.activityInfo?.packageName ?: continue
                    if (pkg == context.packageName || seen.containsKey(pkg)) continue
                    if (!hasAppFilter(pm, pkg)) continue

                    val label = runCatching {
                        info.loadLabel(pm).toString().trim()
                    }.getOrDefault("").ifEmpty {
                        runCatching {
                            val appInfo = pm.getApplicationInfo(pkg, 0)
                            pm.getApplicationLabel(appInfo).toString().trim()
                        }.getOrDefault(pkg)
                    }

                    seen[pkg] = IconPackInfo(packageName = pkg, label = label)
                }
            }

            seen.values.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        }

    suspend fun loadIconPack(context: Context, packageName: String?): LoadedIconPack? =
        withContext(Dispatchers.IO) {
            val pkg = packageName?.takeIf { it.isNotBlank() } ?: return@withContext null
            loadedCache[pkg]?.let { return@withContext it }

            val loaded = runCatching {
                val resources = context.packageManager.getResourcesForApplication(pkg)
                val componentMap = HashMap<String, String>()
                val packageMap = HashMap<String, String>()

                parseAppFilter(resources, pkg, componentMap, packageMap)
                if (componentMap.isEmpty() && packageMap.isEmpty()) {
                    null
                } else {
                    LoadedIconPack(
                        packageName = pkg,
                        resources = resources,
                        componentToDrawable = componentMap,
                        packageToDrawable = packageMap
                    )
                }
            }.getOrNull()

            if (loaded != null) {
                loadedCache[pkg] = loaded
            }
            loaded
        }

    fun clearLoadedPackCache() {
        loadedCache.clear()
    }

    private fun hasAppFilter(pm: PackageManager, pkg: String): Boolean = runCatching {
        val res = pm.getResourcesForApplication(pkg)
        if (res.getIdentifier("appfilter", "xml", pkg) != 0) return@runCatching true
        res.assets.open("appfilter.xml").use { true }
    }.getOrDefault(false)

    private fun parseAppFilter(
        resources: Resources,
        pkg: String,
        componentMap: MutableMap<String, String>,
        packageMap: MutableMap<String, String>
    ) {
        val xmlResId = resources.getIdentifier("appfilter", "xml", pkg)
        if (xmlResId != 0) {
            runCatching {
                resources.getXml(xmlResId).use { parser ->
                    readAppFilterEntries(parser, componentMap, packageMap)
                }
            }
            if (componentMap.isNotEmpty() || packageMap.isNotEmpty()) return
        }

        runCatching {
            resources.assets.open("appfilter.xml").use { stream ->
                val factory = XmlPullParserFactory.newInstance()
                val parser = factory.newPullParser()
                parser.setInput(stream, "UTF-8")
                readAppFilterEntries(parser, componentMap, packageMap)
            }
        }
    }

    private fun readAppFilterEntries(
        parser: XmlPullParser,
        componentMap: MutableMap<String, String>,
        packageMap: MutableMap<String, String>
    ) {
        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT) {
            if (eventType == XmlPullParser.START_TAG && parser.name.equals("item", ignoreCase = true)) {
                val componentRaw = parser.getAttributeValue(null, "component")?.trim()
                val drawable = parser.getAttributeValue(null, "drawable")?.trim()
                if (!componentRaw.isNullOrEmpty() && !drawable.isNullOrEmpty()) {
                    val inner = extractComponentInner(componentRaw)
                    if (inner != null) {
                        val slash = inner.indexOf('/')
                        if (slash > 0 && slash < inner.length - 1) {
                            val itemPkg = inner.substring(0, slash)
                            val itemClassRaw = inner.substring(slash + 1)
                            val itemClassFull = if (itemClassRaw.startsWith(".")) {
                                itemPkg + itemClassRaw
                            } else {
                                itemClassRaw
                            }
                            componentMap["$itemPkg/$itemClassFull"] = drawable
                            componentMap[inner] = drawable
                            packageMap.putIfAbsent(itemPkg, drawable)
                        } else if (inner.isNotBlank()) {
                            packageMap.putIfAbsent(inner, drawable)
                        }
                    }
                }
            }
            eventType = parser.next()
        }
    }

    private fun extractComponentInner(raw: String): String? {
        val start = raw.indexOf('{')
        val end = raw.lastIndexOf('}')
        if (start >= 0 && end > start + 1) {
            return raw.substring(start + 1, end).trim()
        }
        return raw.takeIf { it.contains('/') || it.contains('.') }
    }
}
