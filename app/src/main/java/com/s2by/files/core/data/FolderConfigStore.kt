package com.s2by.files.core.data

import androidx.compose.runtime.mutableIntStateOf
import com.s2by.files.core.model.BackgroundMode
import com.s2by.files.core.model.SortBy
import com.s2by.files.core.model.SortOrder
import java.io.File
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put

/**
 * Settings that belong to a single folder. They live inside that folder, in a hidden
 * ".s2byfiles" directory next to the images they use, so they travel with the folder.
 * Image paths here are absolute; on disk they are stored as plain file names.
 */
data class FolderConfig(
    val sort: SortOrder? = null,
    val bgMode: BackgroundMode = BackgroundMode.NONE,
    val bgColor: Int = 0xFF1B1B1F.toInt(),
    val bgColor2: Int = 0xFF3B5BA9.toInt(),
    val bgImage: String = "",
    val bgDim: Float = 0.4f,
    val bgBlur: Float = 0f,
    val iconImage: String = "",
    val iconColor: Int = 0,
    val iconTint: Boolean = false,
) {
    val isEmpty: Boolean
        get() = sort == null && bgMode == BackgroundMode.NONE && iconImage.isBlank() && iconColor == 0
}

object FolderConfigStore {
    const val DIR_NAME = ".s2byfiles"
    private const val FILE_NAME = "folder.json"
    private const val NO_MEDIA = ".nomedia"

    /** Bumped whenever a folder's settings change, so screens showing them refresh. */
    val version = mutableIntStateOf(0)

    private class Entry(val config: FolderConfig?)

    private val cache = object : LinkedHashMap<String, Entry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Entry>?): Boolean = size > 500
    }

    fun hiddenDir(folder: String): File = File(folder, DIR_NAME)

    @Synchronized
    private fun remember(path: String, config: FolderConfig?) {
        cache[path] = Entry(config)
    }

    /** Returns true if this folder has already been looked up (even if it has no settings). */
    @Synchronized
    fun isCached(path: String): Boolean = cache.containsKey(path)

    @Synchronized
    fun cached(path: String): FolderConfig? = cache[path]?.config

    /** Reads a folder's settings from disk. Returns null when it has none. Call off the main thread. */
    fun load(path: String): FolderConfig? {
        val config = readFromDisk(path)
        remember(path, config)
        return config
    }

    private fun readFromDisk(path: String): FolderConfig? {
        try {
            val dir = hiddenDir(path)
            val file = File(dir, FILE_NAME)
            if (!file.isFile) return null
            return parse(Json.parseToJsonElement(file.readText()).jsonObject, dir)
        } catch (e: Exception) {
            return null
        }
    }

    private fun parse(root: JsonObject, dir: File): FolderConfig {
        val defaults = FolderConfig()
        val sort = root["sort"]?.jsonObject?.let { o ->
            val by = runCatching { SortBy.valueOf(o["by"]?.jsonPrimitive?.contentOrNull ?: "") }.getOrNull()
            if (by == null) null else SortOrder(by, o["desc"]?.jsonPrimitive?.booleanOrNull ?: false, o["dirs"]?.jsonPrimitive?.booleanOrNull ?: true)
        }
        val bg = root["bg"]?.jsonObject
        val icon = root["icon"]?.jsonObject
        fun resolve(name: String?): String = if (name.isNullOrBlank()) "" else File(dir, File(name).name).absolutePath
        val mode = bg?.get("mode")?.jsonPrimitive?.contentOrNull?.let { m -> runCatching { BackgroundMode.valueOf(m) }.getOrNull() }
        return FolderConfig(
            sort = sort,
            bgMode = mode ?: BackgroundMode.NONE,
            bgColor = bg?.get("color")?.jsonPrimitive?.intOrNull ?: defaults.bgColor,
            bgColor2 = bg?.get("color2")?.jsonPrimitive?.intOrNull ?: defaults.bgColor2,
            bgImage = resolve(bg?.get("image")?.jsonPrimitive?.contentOrNull),
            bgDim = (bg?.get("dim")?.jsonPrimitive?.floatOrNull ?: defaults.bgDim).coerceIn(0f, 0.9f),
            bgBlur = (bg?.get("blur")?.jsonPrimitive?.floatOrNull ?: defaults.bgBlur).coerceIn(0f, 1f),
            iconImage = resolve(icon?.get("image")?.jsonPrimitive?.contentOrNull),
            iconColor = icon?.get("color")?.jsonPrimitive?.intOrNull ?: 0,
            iconTint = icon?.get("tint")?.jsonPrimitive?.booleanOrNull ?: false,
        )
    }

    private fun fileName(path: String): String = if (path.isBlank()) "" else File(path).name

    /** Writes a folder's settings. An empty config removes the hidden directory. Call off the main thread. */
    fun save(path: String, config: FolderConfig): Boolean {
        try {
            if (config.isEmpty) return clear(path)
            val dir = hiddenDir(path)
            dir.mkdirs()
            if (!dir.isDirectory) return false
            val json = buildJsonObject {
                put("v", 1)
                config.sort?.let { s ->
                    put("sort", buildJsonObject { put("by", s.by.name); put("desc", s.descending); put("dirs", s.dirsFirst) })
                }
                if (config.bgMode != BackgroundMode.NONE) {
                    put("bg", buildJsonObject {
                        put("mode", config.bgMode.name)
                        put("color", config.bgColor)
                        put("color2", config.bgColor2)
                        put("image", fileName(config.bgImage))
                        put("dim", config.bgDim)
                        put("blur", config.bgBlur)
                    })
                }
                if (config.iconImage.isNotBlank() || config.iconColor != 0) {
                    put("icon", buildJsonObject {
                        put("image", fileName(config.iconImage))
                        put("color", config.iconColor)
                        put("tint", config.iconTint)
                    })
                }
            }
            File(dir, FILE_NAME).writeText(json.toString())
            File(dir, NO_MEDIA).createNewFile()
            val keep = setOf(FILE_NAME, NO_MEDIA, fileName(config.bgImage), fileName(config.iconImage))
            dir.listFiles()?.forEach { if (it.name !in keep) it.delete() }
            remember(path, config)
            version.intValue++
            return true
        } catch (e: Exception) {
            return false
        }
    }

    /** Deletes all of a folder's settings and their images. Call off the main thread. */
    fun clear(path: String): Boolean {
        val dir = hiddenDir(path)
        val ok = !dir.exists() || dir.deleteRecursively()
        remember(path, null)
        version.intValue++
        return ok
    }
}
