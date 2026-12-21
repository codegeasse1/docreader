package com.perchance.docreader.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** A single entry in the recent-files library. */
data class RecentFile(
    val uri: String,
    val name: String,
    val size: Long,
    val lastOpened: Long,
    val starred: Boolean = false,
    val pageCount: Int = 0,
    val lastPage: Int = 0,
)

/** Persistent library of recently opened documents (SharedPreferences + JSON). */
class RecentStore(context: Context) {

    private val prefs = context.getSharedPreferences("docreader_recents", Context.MODE_PRIVATE)

    fun list(): List<RecentFile> = read().sortedByDescending { it.lastOpened }

    fun starred(): List<RecentFile> = list().filter { it.starred }

    fun get(uri: String): RecentFile? = read().firstOrNull { it.uri == uri }

    /** Adds or updates a recent entry, preserving existing star/pageCount/lastPage unless supplied. */
    fun add(file: RecentFile) {
        val current = read()
        val existing = current.firstOrNull { it.uri == file.uri }
        val mergedEntry = if (existing != null) {
            file.copy(
                starred = file.starred || existing.starred,
                pageCount = if (file.pageCount > 0) file.pageCount else existing.pageCount,
                lastPage = if (file.lastPage > 0) file.lastPage else existing.lastPage,
                size = if (file.size > 0L) file.size else existing.size,
            )
        } else {
            file
        }
        val merged = listOf(mergedEntry) + current.filterNot { it.uri == file.uri }
        write(merged.take(MAX_ENTRIES))
    }

    /** Updates reading progress (current 0-based page and total page count) for [uri]. */
    fun updateProgress(uri: String, lastPage: Int, pageCount: Int) {
        val current = read()
        if (current.none { it.uri == uri }) return
        write(
            current.map {
                if (it.uri == uri) {
                    it.copy(
                        lastPage = lastPage.coerceAtLeast(0),
                        pageCount = if (pageCount > 0) pageCount else it.pageCount,
                    )
                } else it
            },
        )
    }

    fun toggleStar(uri: String) {
        write(read().map { if (it.uri == uri) it.copy(starred = !it.starred) else it })
    }

    fun remove(uri: String) {
        write(read().filterNot { it.uri == uri })
    }

    fun clearAll() {
        prefs.edit().remove(KEY).apply()
    }

    private fun read(): List<RecentFile> {
        val raw = prefs.getString(KEY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                RecentFile(
                    uri = o.getString("uri"),
                    name = o.optString("name", "document.pdf"),
                    size = o.optLong("size", 0L),
                    lastOpened = o.optLong("lastOpened", 0L),
                    starred = o.optBoolean("starred", false),
                    pageCount = o.optInt("pageCount", 0),
                    lastPage = o.optInt("lastPage", 0),
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun write(files: List<RecentFile>) {
        val arr = JSONArray()
        files.forEach { f ->
            arr.put(
                JSONObject()
                    .put("uri", f.uri)
                    .put("name", f.name)
                    .put("size", f.size)
                    .put("lastOpened", f.lastOpened)
                    .put("starred", f.starred)
                    .put("pageCount", f.pageCount)
                    .put("lastPage", f.lastPage),
            )
        }
        prefs.edit().putString(KEY, arr.toString()).apply()
    }

    companion object {
        private const val KEY = "files"
        private const val MAX_ENTRIES = 120
    }
}

/** Reads the display name + size for a content Uri picked from the system file picker. */
fun queryFileMeta(context: Context, uri: Uri): Pair<String, Long> {
    var name = uri.lastPathSegment?.substringAfterLast('/') ?: "document.pdf"
    var size = 0L
    runCatching {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                if (nameIdx >= 0) name = cursor.getString(nameIdx)?.takeIf { it.isNotBlank() } ?: name
                if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
            }
        }
    }
    if (!name.contains('.') && uri.scheme == "content") name = "$name.pdf"
    return name to size
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0) return "—"
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1 -> String.format(Locale.US, "%.2f MB", mb)
        kb >= 1 -> String.format(Locale.US, "%.1f KB", kb)
        else -> "$bytes B"
    }
}

fun formatDate(millis: Long): String {
    if (millis <= 0L) return "—"
    val now = System.currentTimeMillis()
    val diff = now - millis
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        diff < 7 * 86_400_000L -> "${diff / 86_400_000L}d ago"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date(millis))
    }
}

fun stemOf(name: String): String = name.substringBeforeLast('.').ifBlank { "document" }
