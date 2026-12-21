package com.perchance.docreader.ui

import android.graphics.BitmapFactory
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.perchance.docreader.pdf.AnnKind
import com.perchance.docreader.pdf.Overlay
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders all annotation types (pen, highlight, underline, strike, text, whiteout, rect, circle,
 * line, arrow, image) plus search highlights in normalized display space.
 */
@Composable
fun AnnotationLayer(
    overlays: List<Overlay>,
    modifier: Modifier = Modifier.fillMaxSize(),
    searchHits: List<Overlay> = emptyList(),
    activeSearchHitId: String? = null,
    activeId: String? = null,
) {
    val measurer = rememberTextMeasurer()
    // Pre-decode any image overlays once per path list so Canvas never hits disk per frame.
    val imagePaths = remember(overlays) {
        overlays.mapNotNull { it.imagePath }.distinct()
    }
    val bitmaps = remember(imagePaths) {
        imagePaths.associateWith { path ->
            runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
        }
    }

    Canvas(modifier = modifier) {
        for (hit in searchHits) {
            val color = if (hit.id == activeSearchHitId) Color(0xFFFF6D00) else Color(0xFFFACC15)
            val alpha = if (hit.id == activeSearchHitId) 0.55f else 0.38f
            drawRect(
                color = color.copy(alpha = alpha),
                topLeft = Offset(hit.left * size.width, hit.top * size.height),
                size = Size(
                    ((hit.right - hit.left) * size.width).coerceAtLeast(2f),
                    ((hit.bottom - hit.top) * size.height).coerceAtLeast(2f),
                ),
            )
        }
        for (o in overlays) {
            drawAnnotation(measurer, bitmaps, o, o.id == activeId)
        }
    }
}

private fun DrawScope.drawAnnotation(
    measurer: androidx.compose.ui.text.TextMeasurer,
    bitmaps: Map<String, androidx.compose.ui.graphics.ImageBitmap?>,
    o: Overlay,
    active: Boolean,
) {
    val left = o.left * size.width
    val top = o.top * size.height
    val right = o.right * size.width
    val bottom = o.bottom * size.height
    val width = (right - left).coerceAtLeast(1f)
    val height = (bottom - top).coerceAtLeast(1f)
    val baseColor = Color(o.color)
    val stroke = (o.width * size.width).coerceIn(1.2f, 44f)
    val alpha = o.opacity.coerceIn(0.05f, 1f)

    when (o.kind) {
        AnnKind.WHITEOUT -> {
            drawRect(
                color = baseColor.copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = Size(width, height),
            )
        }

        AnnKind.HIGHLIGHT -> {
            val band = maxOf(height, (stroke * 2.2f).coerceIn(6f, 96f))
            drawRect(
                color = baseColor.copy(alpha = alpha.coerceIn(0.15f, 0.7f)),
                topLeft = Offset(left, top + (height - band) / 2f),
                size = Size(width, band),
            )
        }

        AnnKind.UNDERLINE -> drawLine(
            color = baseColor.copy(alpha = alpha),
            start = Offset(left, bottom),
            end = Offset(right, bottom),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )

        AnnKind.STRIKEOUT -> drawLine(
            color = baseColor.copy(alpha = alpha),
            start = Offset(left, top + height / 2f),
            end = Offset(right, top + height / 2f),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )

        AnnKind.PEN -> {
            val path = Path()
            var started = false
            var i = 0
            while (i + 1 < o.points.size) {
                val x = o.points[i] * size.width
                val y = o.points[i + 1] * size.height
                if (!started) {
                    path.moveTo(x, y)
                    started = true
                } else {
                    path.lineTo(x, y)
                }
                i += 2
            }
            if (started) {
                drawPath(
                    path = path,
                    color = baseColor.copy(alpha = alpha),
                    style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }

        AnnKind.RECT -> {
            drawRect(
                color = baseColor.copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = Size(width, height),
                style = Stroke(width = stroke, join = StrokeJoin.Round),
            )
        }

        AnnKind.CIRCLE -> {
            drawOval(
                color = baseColor.copy(alpha = alpha),
                topLeft = Offset(left, top),
                size = Size(width, height),
                style = Stroke(width = stroke),
            )
        }

        AnnKind.LINE -> {
            val sx = (if (o.points.size >= 4) o.points[0] else o.left) * size.width
            val sy = (if (o.points.size >= 4) o.points[1] else o.top) * size.height
            val ex = (if (o.points.size >= 4) o.points[2] else o.right) * size.width
            val ey = (if (o.points.size >= 4) o.points[3] else o.bottom) * size.height
            drawLine(
                color = baseColor.copy(alpha = alpha),
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
        }

        AnnKind.ARROW -> {
            val sx = (if (o.points.size >= 4) o.points[0] else o.left) * size.width
            val sy = (if (o.points.size >= 4) o.points[1] else o.top) * size.height
            val ex = (if (o.points.size >= 4) o.points[2] else o.right) * size.width
            val ey = (if (o.points.size >= 4) o.points[3] else o.bottom) * size.height
            drawLine(
                color = baseColor.copy(alpha = alpha),
                start = Offset(sx, sy),
                end = Offset(ex, ey),
                strokeWidth = stroke,
                cap = StrokeCap.Round,
            )
            val angle = atan2((ey - sy).toDouble(), (ex - sx).toDouble())
            val headLen = (stroke * 4.5f).coerceIn(14f, 44f)
            val a1 = angle + Math.toRadians(150.0)
            val a2 = angle - Math.toRadians(150.0)
            val head = Path().apply {
                moveTo(ex + (headLen * cos(a1)).toFloat(), ey + (headLen * sin(a1)).toFloat())
                lineTo(ex, ey)
                lineTo(ex + (headLen * cos(a2)).toFloat(), ey + (headLen * sin(a2)).toFloat())
            }
            drawPath(
                path = head,
                color = baseColor.copy(alpha = alpha),
                style = Stroke(width = stroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }

        AnnKind.IMAGE -> {
            val bmp = o.imagePath?.let { bitmaps[it] }
            if (bmp != null) {
                drawImage(
                    image = bmp,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(width.roundToInt().coerceAtLeast(1), height.roundToInt().coerceAtLeast(1)),
                    alpha = alpha,
                )
            }
        }

        AnnKind.TEXT -> {
            if (o.text.isNotBlank()) {
                drawText(
                    textMeasurer = measurer,
                    text = o.text,
                    topLeft = Offset(left + 2f, top + 2f),
                    style = TextStyle(
                        color = baseColor.copy(alpha = alpha),
                        fontSize = (o.fontSize * size.height).coerceAtLeast(6f).toSp(),
                    ),
                )
            }
        }
    }

    if (active && o.kind != AnnKind.TEXT) {
        drawRect(
            color = Color(0xFF2563EB),
            topLeft = Offset(left - 3f, top - 3f),
            size = Size(width + 6f, height + 6f),
            style = Stroke(
                width = 2.5f,
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 6f), 0f),
            ),
        )
        if (o.kind == AnnKind.IMAGE || o.kind == AnnKind.WHITEOUT || o.kind == AnnKind.RECT || o.kind == AnnKind.CIRCLE) {
            drawCircle(color = Color.White, radius = 8f, center = Offset(right, bottom))
            drawCircle(color = Color(0xFF2563EB), radius = 8f, center = Offset(right, bottom), style = Stroke(width = 2.5f))
        }
    }
}
