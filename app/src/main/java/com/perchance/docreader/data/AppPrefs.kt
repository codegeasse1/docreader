package com.perchance.docreader.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.util.UUID

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark"),
}

enum class ReadingMode(val label: String) {
    LIGHT("Paper"),
    SEPIA("Sepia"),
    NIGHT("Night"),
}

enum class ScrollMode(val label: String) {
    VERTICAL("Vertical"),
    HORIZONTAL("Page flip"),
}

/** A reusable signature saved by the user (normalized 0..1 stroke points). */
data class SavedSignature(
    val id: String,
    val label: String,
    val color: Long,
    val strokeWidth: Float,
    val strokes: List<List<Pair<Float, Float>>>,
    val createdAt: Long = System.currentTimeMillis(),
)

/** Global app preferences backed by SharedPreferences. */
class AppPrefs(context: Context) {

    private val prefs = context.getSharedPreferences("docreader_prefs", Context.MODE_PRIVATE)

    var themeMode: ThemeMode
        get() = runCatching { ThemeMode.valueOf(prefs.getString(KEY_THEME, ThemeMode.SYSTEM.name)!!) }
            .getOrDefault(ThemeMode.SYSTEM)
        set(value) = prefs.edit().putString(KEY_THEME, value.name).apply()

    var defaultReadingMode: ReadingMode
        get() = runCatching {
            ReadingMode.valueOf(prefs.getString(KEY_READING, ReadingMode.LIGHT.name)!!)
        }.getOrDefault(ReadingMode.LIGHT)
        set(value) = prefs.edit().putString(KEY_READING, value.name).apply()

    var defaultScrollMode: ScrollMode
        get() = runCatching {
            ScrollMode.valueOf(prefs.getString(KEY_SCROLL, ScrollMode.VERTICAL.name)!!)
        }.getOrDefault(ScrollMode.VERTICAL)
        set(value) = prefs.edit().putString(KEY_SCROLL, value.name).apply()

    var keepScreenOn: Boolean
        get() = prefs.getBoolean(KEY_KEEP_ON, false)
        set(value) = prefs.edit().putBoolean(KEY_KEEP_ON, value).apply()

    var gridView: Boolean
        get() = prefs.getBoolean(KEY_GRID_VIEW, false)
        set(value) = prefs.edit().putBoolean(KEY_GRID_VIEW, value).apply()

    var defaultSignerName: String
        get() = prefs.getString(KEY_SIGNER, "") ?: ""
        set(value) = prefs.edit().putString(KEY_SIGNER, value).apply()

    fun savedSignatures(): List<SavedSignature> {
        val raw = prefs.getString(KEY_SIGNATURES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.getJSONObject(i)
                val strokesArr = obj.optJSONArray("strokes") ?: return@mapNotNull null
                val strokes = mutableListOf<List<Pair<Float, Float>>>()
                for (s in 0 until strokesArr.length()) {
                    val pts = strokesArr.optJSONArray(s) ?: continue
                    val list = mutableListOf<Pair<Float, Float>>()
                    var j = 0
                    while (j + 1 < pts.length()) {
                        list.add(pts.optDouble(j, 0.0).toFloat() to pts.optDouble(j + 1, 0.0).toFloat())
                        j += 2
                    }
                    if (list.isNotEmpty()) strokes.add(list)
                }
                if (strokes.isEmpty()) return@mapNotNull null
                SavedSignature(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    label = obj.optString("label", "Signature"),
                    color = obj.optLong("color", 0xFF102A43),
                    strokeWidth = obj.optDouble("width", 6.0).toFloat(),
                    strokes = strokes,
                    createdAt = obj.optLong("createdAt", 0L),
                )
            }
        }.getOrDefault(emptyList())
    }

    fun addSignature(sig: SavedSignature) {
        val list = listOf(sig) + savedSignatures().filterNot { it.id == sig.id }
        writeSignatures(list.take(12))
    }

    fun removeSignature(id: String) {
        writeSignatures(savedSignatures().filterNot { it.id == id })
    }

    private fun writeSignatures(list: List<SavedSignature>) {
        val arr = JSONArray()
        list.forEach { sig ->
            val strokesArr = JSONArray()
            sig.strokes.forEach { stroke ->
                val pts = JSONArray()
                stroke.forEach { (x, y) ->
                    pts.put(x.toDouble())
                    pts.put(y.toDouble())
                }
                strokesArr.put(pts)
            }
            arr.put(
                JSONObject()
                    .put("id", sig.id)
                    .put("label", sig.label)
                    .put("color", sig.color)
                    .put("width", sig.strokeWidth.toDouble())
                    .put("strokes", strokesArr)
                    .put("createdAt", sig.createdAt),
            )
        }
        prefs.edit().putString(KEY_SIGNATURES, arr.toString()).apply()
    }

    companion object {
        private const val KEY_THEME = "theme_mode"
        private const val KEY_READING = "reading_mode"
        private const val KEY_SCROLL = "scroll_mode"
        private const val KEY_KEEP_ON = "keep_screen_on"
        private const val KEY_GRID_VIEW = "grid_view"
        private const val KEY_SIGNER = "signer_name"
        private const val KEY_SIGNATURES = "saved_signatures"
    }
}

/** Deterministic SHA-256 hex key for a document URI (avoids hashCode collisions). */
fun docKey(uri: String): String = runCatching {
    val digest = MessageDigest.getInstance("SHA-256").digest(uri.toByteArray(Charsets.UTF_8))
    "doc_" + digest.take(16).joinToString("") { "%02x".format(it) }
}.getOrElse { "doc_" + uri.hashCode().toUInt().toString(16) }

/** Total size of temporary files created by DocReader inside cacheDir. */
fun cacheSizeBytes(context: Context): Long = runCatching {
    folderSize(context.cacheDir)
}.getOrDefault(0L)

private fun folderSize(dir: File): Long {
    if (!dir.exists()) return 0L
    if (dir.isFile) return dir.length()
    return dir.listFiles()?.sumOf { folderSize(it) } ?: 0L
}

/** Deletes DocReader's temp files inside cacheDir (returns bytes freed). */
fun clearAppCache(context: Context): Long {
    val before = cacheSizeBytes(context)
    runCatching {
        context.cacheDir.listFiles()?.forEach { f ->
            if (f.name.startsWith("docreader_") || f.name == "scans") {
                f.deleteRecursively()
            }
        }
    }
    val after = cacheSizeBytes(context)
    return (before - after).coerceAtLeast(0L)
}
