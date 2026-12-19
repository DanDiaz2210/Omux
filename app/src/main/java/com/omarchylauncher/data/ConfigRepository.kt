package com.omarchylauncher.data

import android.content.Context
import android.net.Uri
import com.omarchylauncher.model.LauncherConfig
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class ConfigRepository(private val context: Context) {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val configFile: File
        get() = File(context.filesDir, CONFIG_FILE_NAME)

    fun load(): LauncherConfig {
        if (!configFile.exists()) {
            val defaultConfig = loadDefaultFromAssets()
            save(defaultConfig)
            return defaultConfig
        }
        return runCatching {
            val raw = configFile.readText(Charsets.UTF_8)
            json.decodeFromString<LauncherConfig>(raw).sanitized()
        }.getOrElse {
            val fallback = loadDefaultFromAssets()
            save(fallback)
            fallback
        }
    }

    fun save(config: LauncherConfig) {
        runCatching { saveOrThrow(config) }
    }

    fun saveOrThrow(config: LauncherConfig) {
        val clean = config.sanitized()
        configFile.writeText(json.encodeToString(clean), Charsets.UTF_8)
    }

    fun exportToJson(config: LauncherConfig): String =
        json.encodeToString(config.sanitized())

    fun exportToUri(uri: Uri, config: LauncherConfig): Result<Unit> = runCatching {
        val content = exportToJson(config)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
            stream.flush()
        } ?: error("No se pudo abrir destino de exportación")
    }

    fun importFromUri(uri: Uri): Result<LauncherConfig> = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        } ?: error("No se pudo leer el archivo seleccionado")
        val parsed = json.decodeFromString<LauncherConfig>(raw).sanitized()
        save(parsed)
        parsed
    }

    private fun loadDefaultFromAssets(): LauncherConfig = runCatching {
        val raw = context.assets.open(DEFAULT_ASSET_NAME).use { stream ->
            stream.bufferedReader(Charsets.UTF_8).readText()
        }
        json.decodeFromString<LauncherConfig>(raw).sanitized()
    }.getOrElse {
        LauncherConfig()
    }

    companion object {
        const val CONFIG_FILE_NAME = "config.json"
        private const val DEFAULT_ASSET_NAME = "config.default.json"
    }
}
