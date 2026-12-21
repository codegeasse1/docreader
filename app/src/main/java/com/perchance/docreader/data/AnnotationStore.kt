package com.perchance.docreader.data

import android.content.Context
import com.perchance.docreader.pdf.AnnKind
import com.perchance.docreader.pdf.DEFAULT_TEXT_SIZE
import com.perchance.docreader.pdf.Overlay
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Per-document annotation storage keyed by SHA-256. Supports fast batch writes (`saveAll`) so
 * continuous dragging / erasing and Undo/Redo never stall the UI thread.
 */
class AnnotationStore(context: Context) {

    private val prefs = context.getSharedPreferences("docreader_annotations", Context.MODE_PRIVATE)

    fun newId(): String = UUID.randomUUID().toString()

    fun list(uri: String): List<Overlay> {
        val raw = prefs.getString(docKey(uri), null)
            ?: prefs.getString("doc:" + uri.hashCode().toString(16), null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i -> fromJson(arr.getJSONObject(i)) }
        }.getOrDefault(emptyList())
    }

    fun count(uri: String): Int = list(uri).size

    fun forPage(uri: String, page: Int): List<Overlay> = list(uri).filter { it.page == page }

    fun saveAll(uri: String, overlays: List<Overlay>) = write(uri, overlays)

    fun add(uri: String, overlay: Overlay) = write(uri, list(uri) + overlay)

    fun replace(uri: String, overlay: Overlay) =
        write(uri, list(uri).map { if (it.id == overlay.id) overlay else it })

    fun remove(uri: String, id: String) = write(uri, list(uri).filterNot { it.id == id })

    fun clearPage(uri: String, page: Int) = write(uri, list(uri).filterNot { it.page == page })

    fun clear(uri: String) {
        prefs.edit()
            .remove(docKey(uri))
            .remove("doc:" + uri.hashCode().toString(16))
            .apply()
    }

    private fun write(uri: String, overlays: List<Overlay>) {
        val arr = JSONArray()
        overlays.forEach { arr.put(toJson(it)) }
        prefs.edit().putString(docKey(uri), arr.toString()).apply()
    }

    private fun toJson(o: Overlay): JSONObject = JSONObject()
        .put("id", o.id)
        .put("page", o.page)
        .put("kind", o.kind.name)
        .put("color", o.color)
        .put("width", o.width.toDouble())
        .put("opacity", o.opacity.toDouble())
        .put("left", o.left.toDouble())
        .put("top", o.top.toDouble())
        .put("right", o.right.toDouble())
        .put("bottom", o.bottom.toDouble())
        .put("text", o.text)
        .put("fontSize", o.fontSize.toDouble())
        .put("imagePath", o.imagePath ?: "")
        .put("points", JSONArray().apply { o.points.forEach { put(it.toDouble()) } })

    private fun fromJson(o: JSONObject): Overlay {
        val pts = mutableListOf<Float>()
        o.optJSONArray("points")?.let { arr ->
            for (i in 0 until arr.length()) pts.add(arr.optDouble(i, 0.0).toFloat())
        }
        val kind = runCatching { AnnKind.valueOf(o.optString("kind", "PEN")) }.getOrDefault(AnnKind.PEN)
        val img = o.optString("imagePath", "").takeIf { it.isNotBlank() }
        return Overlay(
            id = o.optString("id"),
            page = o.optInt("page", 0),
            kind = kind,
            color = o.optLong("color", 0xFFD92D3A),
            width = o.optDouble("width", 0.012).toFloat(),
            opacity = o.optDouble("opacity", if (kind == AnnKind.HIGHLIGHT) 0.36 else 1.0).toFloat(),
            left = o.optDouble("left", 0.0).toFloat(),
            top = o.optDouble("top", 0.0).toFloat(),
            right = o.optDouble("right", 0.0).toFloat(),
            bottom = o.optDouble("bottom", 0.0).toFloat(),
            points = pts,
            text = o.optString("text", ""),
            fontSize = o.optDouble("fontSize", DEFAULT_TEXT_SIZE.toDouble()).toFloat(),
            imagePath = img,
        )
    }
}
