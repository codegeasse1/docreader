package com.perchance.docreader.pdf

/** All annotation & visual editing tools available in the editor. */
enum class AnnKind {
    TEXT,
    PEN,
    HIGHLIGHT,
    UNDERLINE,
    STRIKEOUT,
    RECT,
    CIRCLE,
    LINE,
    ARROW,
    WHITEOUT,
    IMAGE,
}

/**
 * One user annotation, stored in normalized display space (0..1 relative to the rendered page,
 * origin top-left). Coordinates stay identical at every zoom level and map cleanly onto unrotated
 * PDF user space when exported or baked into the page stream.
 */
data class Overlay(
    val id: String,
    val page: Int,
    val kind: AnnKind,
    val color: Long,
    val width: Float,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val points: List<Float> = emptyList(),
    val text: String = "",
    val fontSize: Float = DEFAULT_TEXT_SIZE,
    val opacity: Float = 1f,
    val imagePath: String? = null,
)

/** Computes the exact bounding box for a freehand pen stroke (or returns the overlay unchanged). */
fun Overlay.withTightBounds(): Overlay {
    if (kind != AnnKind.PEN || points.size < 2) return this
    var minX = 1f
    var minY = 1f
    var maxX = 0f
    var maxY = 0f
    var i = 0
    while (i + 1 < points.size) {
        val x = points[i].coerceIn(0f, 1f)
        val y = points[i + 1].coerceIn(0f, 1f)
        if (x < minX) minX = x
        if (x > maxX) maxX = x
        if (y < minY) minY = y
        if (y > maxY) maxY = y
        i += 2
    }
    return copy(left = minX, top = minY, right = maxX, bottom = maxY)
}

/** Human-friendly display label for an annotation kind. */
fun AnnKind.label(): String = when (this) {
    AnnKind.TEXT -> "Text note"
    AnnKind.PEN -> "Ink stroke"
    AnnKind.HIGHLIGHT -> "Highlight"
    AnnKind.UNDERLINE -> "Underline"
    AnnKind.STRIKEOUT -> "Strikethrough"
    AnnKind.RECT -> "Rectangle"
    AnnKind.CIRCLE -> "Circle"
    AnnKind.LINE -> "Line"
    AnnKind.ARROW -> "Arrow"
    AnnKind.WHITEOUT -> "Whiteout"
    AnnKind.IMAGE -> "Image"
}

const val DEFAULT_TEXT_SIZE = 0.032f
const val MIN_TEXT_SIZE = 0.010f
const val MAX_TEXT_SIZE = 0.18f

const val DEFAULT_STROKE_WIDTH = 0.008f
const val MIN_STROKE_WIDTH = 0.002f
const val MAX_STROKE_WIDTH = 0.08f

const val DEFAULT_ERASER_SIZE = 0.045f
const val MIN_ERASER_SIZE = 0.015f
const val MAX_ERASER_SIZE = 0.25f

/** Curated editorial color palette for markup and drawing. */
val ANNOTATION_COLORS = listOf(
    0xFFD92D3A, // crimson
    0xFFFACC15, // highlight yellow
    0xFF10B981, // emerald
    0xFF2563EB, // royal blue
    0xFF7C3AED, // violet
    0xFFF97316, // coral orange
    0xFFEC4899, // rose pink
    0xFF14161D, // ink black
    0xFFFFFFFF, // white
)

/** Ink colors for the signature pad. */
val SIGNATURE_COLORS = listOf(
    0xFF102A43, // midnight navy
    0xFF14161D, // obsidian black
    0xFF1D4ED8, // fountain blue
    0xFF991B1B, // burgundy
)
