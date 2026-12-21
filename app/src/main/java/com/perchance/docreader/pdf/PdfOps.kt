package com.perchance.docreader.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix as AndroidMatrix
import android.graphics.Paint
import android.media.ExifInterface
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.perchance.docreader.data.formatSize
import com.tom_roush.pdfbox.multipdf.PDFMergerUtility
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.common.PDRectangle
import com.tom_roush.pdfbox.pdmodel.encryption.AccessPermission
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import com.tom_roush.pdfbox.pdmodel.encryption.StandardProtectionPolicy
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import com.tom_roush.pdfbox.pdmodel.graphics.image.LosslessFactory
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.graphics.state.PDExtendedGraphicsState
import com.tom_roush.pdfbox.pdmodel.interactive.action.PDActionGoTo
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.PDSignature
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.SignatureInterface
import com.tom_roush.pdfbox.pdmodel.interactive.digitalsignature.SignatureOptions
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.destination.PDPageDestination
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDAcroForm
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDCheckBox
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDChoice
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDField
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDFieldTree
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDRadioButton
import com.tom_roush.pdfbox.pdmodel.interactive.form.PDTextField
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import com.tom_roush.pdfbox.util.Matrix
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.io.OutputStream
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** A text-search hit, with normalized display-space highlight coordinates. */
data class SearchHit(
    val page: Int,
    val snippet: String,
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
)

/** A Table of Contents / bookmark outline entry inside a PDF. */
data class OutlineEntry(
    val title: String,
    val page: Int,
    val level: Int,
)

/** One fillable AcroForm field. */
data class FormFieldInfo(
    val name: String,
    val type: String,
    val value: String,
    val options: List<String> = emptyList(),
    val readOnly: Boolean = false,
)

/** A page in the Organize Pages editor. [sourceIndex] == -1 means a new blank page. */
data class PageRef(
    val id: String,
    val sourceIndex: Int,
    val rotation: Int = 0,
    val imageUri: Uri? = null,
)

/** Page sizing options when turning photos/scans into PDF pages. */
enum class PdfPageSize(val label: String) {
    FIT("Fit image"),
    A4("A4"),
    LETTER("Letter"),
}

/** Image enhancement filters for scans & photo-to-PDF conversion. */
enum class ScanFilter(val label: String) {
    ORIGINAL("Original"),
    ENHANCED("Magic Color"),
    GRAYSCALE("Grayscale"),
    BW_DOC("B&W Doc"),
}

/** Editable PDF metadata fields. */
data class PdfMetadata(
    val title: String = "",
    val author: String = "",
    val subject: String = "",
    val keywords: String = "",
    val creator: String = "",
)

/** Watermark configuration. */
data class WatermarkConfig(
    val text: String,
    val color: Long = 0xFFD92D3A,
    val opacity: Float = 0.22f,
    val fontSize: Float = 44f,
    val diagonal: Boolean = true,
)

/** Header / Footer / Page Numbering configuration. */
data class PageNumberConfig(
    val format: String = "Page {n} of {total}", // supports {n}, {total}
    val position: Int = 1, // 0=bottom-left, 1=bottom-center, 2=bottom-right, 3=top-center
    val fontSize: Float = 10f,
    val startNumber: Int = 1,
    val color: Long = 0xFF475569,
)

/**
 * Every PDF manipulation built on PDFBox-Android (100% offline).
 * Viewing uses thread-safe [PdfDocumentHandle].
 */
object PdfOps {

    // ---------------------------------------------------------------- helpers

    private fun cacheFile(ctx: Context, uri: Uri, prefix: String = "in"): File {
        val f = File.createTempFile("docreader_${prefix}_", ".pdf", ctx.cacheDir)
        try {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                f.outputStream().use { input.copyTo(it) }
            } ?: error("Could not read the document")
            return f
        } catch (t: Throwable) {
            f.delete()
            throw t
        }
    }

    private fun outStream(ctx: Context, dest: Uri): OutputStream =
        ctx.contentResolver.openOutputStream(dest) ?: error("Could not open the output file")

    private fun jpegBytes(bmp: Bitmap, quality: Int): ByteArray {
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(20, 100), out)
        return out.toByteArray()
    }

    private fun colorComponents(color: Long): Triple<Float, Float, Float> = Triple(
        ((color shr 16) and 0xFF) / 255f,
        ((color shr 8) and 0xFF) / 255f,
        (color and 0xFF) / 255f,
    )

    private fun norm(deg: Int): Int = ((deg % 360) + 360) % 360

    /** Maps a normalized display-space point onto unrotated PDF user space. */
    private fun toPdf(nx: Float, ny: Float, box: PDRectangle, rotation: Int): FloatArray {
        val ux: Float
        val uy: Float
        when (norm(rotation)) {
            90 -> {
                ux = ny
                uy = 1f - nx
            }
            180 -> {
                ux = 1f - nx
                uy = 1f - ny
            }
            270 -> {
                ux = 1f - ny
                uy = nx
            }
            else -> {
                ux = nx
                uy = ny
            }
        }
        return floatArrayOf(box.lowerLeftX + ux * box.width, box.lowerLeftY + (1f - uy) * box.height)
    }

    /** Replaces characters that PDType1Font (WinAnsiEncoding) cannot encode so PDFBox never throws. */
    private fun safeWinAnsi(text: String, font: PDType1Font = PDType1Font.HELVETICA): String {
        val normalized = text
            .replace("\u2018", "'").replace("\u2019", "'")
            .replace("\u201C", "\"").replace("\u201D", "\"")
            .replace("\u2013", "-").replace("\u2014", "--")
            .replace("\u2026", "...").replace("\u2022", "*")
            .replace("\u00A0", " ").replace("\t", "    ")
            .replace("\r\n", "\n").replace("\r", "\n")
        val sb = StringBuilder(normalized.length)
        for (ch in normalized) {
            if (ch == '\n') {
                sb.append(' ')
                continue
            }
            val s = ch.toString()
            val encodable = try {
                font.encode(s)
                true
            } catch (_: Throwable) {
                false
            }
            sb.append(if (encodable) ch else '?')
        }
        return sb.toString()
    }

    private fun wrapText(text: String, font: PDType1Font, fontSize: Float, maxWidth: Float): List<String> {
        val safeW = maxWidth.coerceAtLeast(24f)
        val result = mutableListOf<String>()
        val paragraphs = text.replace("\r\n", "\n").replace("\r", "\n").split("\n")
        for (para in paragraphs) {
            val clean = safeWinAnsi(para, font)
            if (clean.isBlank()) {
                result.add("")
                continue
            }
            val words = clean.split(Regex("\\s+"))
            var line = ""
            for (word in words) {
                val candidate = if (line.isEmpty()) word else "$line $word"
                val w = runCatching { font.getStringWidth(candidate) / 1000f * fontSize }.getOrDefault(candidate.length * fontSize * 0.5f)
                if (w <= safeW) {
                    line = candidate
                } else {
                    if (line.isNotEmpty()) result.add(line)
                    // Break overly long single words
                    val wordW = runCatching { font.getStringWidth(word) / 1000f * fontSize }.getOrDefault(0f)
                    if (wordW > safeW && word.length > 1) {
                        var chunk = ""
                        for (c in word) {
                            val test = chunk + c
                            val tw = runCatching { font.getStringWidth(test) / 1000f * fontSize }.getOrDefault(0f)
                            if (tw <= safeW || chunk.isEmpty()) {
                                chunk = test
                            } else {
                                result.add(chunk)
                                chunk = c.toString()
                            }
                        }
                        line = chunk
                    } else {
                        line = word
                    }
                }
            }
            if (line.isNotEmpty()) result.add(line)
        }
        return result.ifEmpty { listOf("") }
    }

    private fun createAlphaState(alpha: Float): PDExtendedGraphicsState =
        PDExtendedGraphicsState().apply {
            setNonStrokingAlphaConstant(alpha.coerceIn(0f, 1f))
            setStrokingAlphaConstant(alpha.coerceIn(0f, 1f))
        }

    /** Creates an XObject that preserves alpha transparency when possible. */
    private fun createImageXObject(doc: PDDocument, bmp: Bitmap, name: String): PDImageXObject =
        runCatching { LosslessFactory.createFromImage(doc, bmp) }
            .getOrElse {
                val flat = flattenOnWhite(bmp)
                val obj = PDImageXObject.createFromByteArray(doc, jpegBytes(flat, 92), name)
                if (flat !== bmp) flat.recycle()
                obj
            }

    /** Parses a human-entered page selection string like `"1, 3, 5-8"` into 0-based page indexes. */
    fun parsePageRanges(spec: String, maxPages: Int): List<Int> {
        if (maxPages <= 0) return emptyList()
        val result = linkedSetOf<Int>()
        for (raw in spec.split(',', ';', ' ')) {
            val token = raw.trim()
            if (token.isEmpty()) continue
            if (token.contains('-')) {
                val parts = token.split('-')
                if (parts.size == 2) {
                    val a = parts[0].trim().toIntOrNull()
                    val b = parts[1].trim().toIntOrNull()
                    if (a != null && b != null) {
                        val lo = min(a, b).coerceIn(1, maxPages)
                        val hi = max(a, b).coerceIn(1, maxPages)
                        for (p in lo..hi) result.add(p - 1)
                    }
                }
            } else {
                token.toIntOrNull()?.let { p ->
                    if (p in 1..maxPages) result.add(p - 1)
                }
            }
        }
        return result.toList()
    }

    // ---------------------------------------------------------------- creation & images

    /** Writes a brand-new blank A4 (or Letter) PDF to [dest]. */
    fun createBlank(ctx: Context, dest: Uri, pageSize: PdfPageSize = PdfPageSize.A4) {
        val rect = if (pageSize == PdfPageSize.LETTER) PDRectangle.LETTER else PDRectangle.A4
        PDDocument().use { doc ->
            doc.addPage(PDPage(rect))
            outStream(ctx, dest).use { doc.save(it) }
        }
    }

    /** Builds a PDF from image URIs with EXIF rotation, page sizing, margins, and scan filters. */
    fun createFromImages(
        ctx: Context,
        images: List<Uri>,
        dest: Uri,
        maxDimension: Int = 2200,
        pageSize: PdfPageSize = PdfPageSize.A4,
        marginPt: Float = 0f,
        filter: ScanFilter = ScanFilter.ORIGINAL,
        quality: Int = 86,
        rotations: List<Int> = emptyList(),
    ): Int {
        if (images.isEmpty()) error("Pick at least one image")
        val items = images.mapIndexed { i, u -> Triple<Uri?, Int, Unit>(u, rotations.getOrElse(i) { 0 }, Unit) }
        return createFromItems(ctx, items.map { it.first }, dest, maxDimension, pageSize, marginPt, filter, quality, items.map { it.second })
    }

    /**
     * Builds a new PDF from a mixed page list: a `null` entry becomes a blank page, any other
     * entry is treated as an image. Handles EXIF orientation & optional scan enhancement.
     */
    fun createFromItems(
        ctx: Context,
        items: List<Uri?>,
        dest: Uri,
        maxDimension: Int = 2200,
        pageSize: PdfPageSize = PdfPageSize.A4,
        marginPt: Float = 0f,
        filter: ScanFilter = ScanFilter.ORIGINAL,
        quality: Int = 86,
        rotations: List<Int> = emptyList(),
    ): Int {
        if (items.isEmpty()) error("Add at least one page")
        var pages = 0
        PDDocument().use { doc ->
            for ((i, u) in items.withIndex()) {
                val baseRect = if (pageSize == PdfPageSize.LETTER) PDRectangle.LETTER else PDRectangle.A4
                if (u == null) {
                    doc.addPage(PDPage(baseRect))
                    pages++
                    continue
                }
                val raw = decodeScaledWithExif(ctx, u, maxDimension, rotations.getOrElse(i) { 0 }) ?: continue
                val filtered = applyScanFilter(raw, filter)
                val bmp = flattenOnWhite(filtered)
                if (filtered !== raw && filtered !== bmp) filtered.recycle()
                if (raw !== bmp && raw !== filtered) raw.recycle()

                val img = PDImageXObject.createFromByteArray(doc, jpegBytes(bmp, quality), "img$i")
                val aspect = img.height.toFloat() / img.width.toFloat().coerceAtLeast(1f)

                val pageRect: PDRectangle
                val drawX: Float
                val drawY: Float
                val drawW: Float
                val drawH: Float

                when (pageSize) {
                    PdfPageSize.FIT -> {
                        val widthPt = PDRectangle.A4.width
                        val heightPt = widthPt * aspect
                        pageRect = PDRectangle(widthPt, heightPt)
                        drawX = marginPt
                        drawY = marginPt
                        drawW = (widthPt - 2 * marginPt).coerceAtLeast(10f)
                        drawH = (heightPt - 2 * marginPt).coerceAtLeast(10f)
                    }
                    PdfPageSize.A4, PdfPageSize.LETTER -> {
                        val isLandscape = img.width > img.height * 1.15f
                        pageRect = if (isLandscape) {
                            PDRectangle(baseRect.height, baseRect.width)
                        } else {
                            baseRect
                        }
                        val availW = (pageRect.width - 2 * marginPt).coerceAtLeast(10f)
                        val availH = (pageRect.height - 2 * marginPt).coerceAtLeast(10f)
                        val scale = min(availW / img.width.toFloat(), availH / img.height.toFloat())
                        drawW = img.width * scale
                        drawH = img.height * scale
                        drawX = (pageRect.width - drawW) / 2f
                        drawY = (pageRect.height - drawH) / 2f
                    }
                }

                val page = PDPage(pageRect)
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.drawImage(img, drawX, drawY, drawW, drawH)
                }
                bmp.recycle()
                pages++
            }
            if (pages == 0) error("None of the chosen pages could be read")
            outStream(ctx, dest).use { doc.save(it) }
        }
        return pages
    }

    /** Creates a clean typeset PDF from plain text or simple Markdown (headings, bullets, dividers). */
    fun createFromText(
        ctx: Context,
        title: String,
        body: String,
        dest: Uri,
        fontSize: Float = 11.5f,
        pageSize: PdfPageSize = PdfPageSize.A4,
    ): Int {
        val pageRect = if (pageSize == PdfPageSize.LETTER) PDRectangle.LETTER else PDRectangle.A4
        val margin = 52f
        val maxW = pageRect.width - margin * 2
        val lines = body.replace("\r\n", "\n").replace("\r", "\n").split("\n")

        PDDocument().use { doc ->
            if (title.isNotBlank()) doc.documentInformation.title = title
            var page = PDPage(pageRect)
            doc.addPage(page)
            var cs = PDPageContentStream(doc, page)
            var y = pageRect.height - margin

            fun newPage() {
                cs.close()
                page = PDPage(pageRect)
                doc.addPage(page)
                cs = PDPageContentStream(doc, page)
                y = pageRect.height - margin
            }

            if (title.isNotBlank()) {
                val titleFont = PDType1Font.HELVETICA_BOLD
                val titleLines = wrapText(title, titleFont, 20f, maxW)
                cs.setNonStrokingColor(0.08f, 0.09f, 0.11f)
                for (tl in titleLines) {
                    if (y - 26f < margin) newPage()
                    cs.beginText()
                    cs.setFont(titleFont, 20f)
                    cs.newLineAtOffset(margin, y)
                    cs.showText(tl)
                    cs.endText()
                    y -= 26f
                }
                // Accent rule under title
                cs.setStrokingColor(0.85f, 0.18f, 0.23f)
                cs.setLineWidth(1.5f)
                cs.moveTo(margin, y + 6f)
                cs.lineTo(margin + 72f, y + 6f)
                cs.stroke()
                y -= 14f
            }

            for (raw in lines) {
                val trimmed = raw.trimEnd()
                when {
                    trimmed == "---" || trimmed == "***" -> {
                        if (y - 16f < margin) newPage()
                        cs.setStrokingColor(0.82f, 0.84f, 0.88f)
                        cs.setLineWidth(0.75f)
                        cs.moveTo(margin, y)
                        cs.lineTo(pageRect.width - margin, y)
                        cs.stroke()
                        y -= 14f
                    }
                    trimmed.startsWith("### ") -> {
                        val h = trimmed.removePrefix("### ")
                        val f = PDType1Font.HELVETICA_BOLD
                        val sz = fontSize + 1.5f
                        y -= 6f
                        for (wl in wrapText(h, f, sz, maxW)) {
                            if (y - sz * 1.45f < margin) newPage()
                            cs.setNonStrokingColor(0.12f, 0.14f, 0.18f)
                            cs.beginText(); cs.setFont(f, sz); cs.newLineAtOffset(margin, y); cs.showText(wl); cs.endText()
                            y -= sz * 1.45f
                        }
                    }
                    trimmed.startsWith("## ") -> {
                        val h = trimmed.removePrefix("## ")
                        val f = PDType1Font.HELVETICA_BOLD
                        val sz = fontSize + 3.5f
                        y -= 10f
                        for (wl in wrapText(h, f, sz, maxW)) {
                            if (y - sz * 1.45f < margin) newPage()
                            cs.setNonStrokingColor(0.08f, 0.09f, 0.11f)
                            cs.beginText(); cs.setFont(f, sz); cs.newLineAtOffset(margin, y); cs.showText(wl); cs.endText()
                            y -= sz * 1.45f
                        }
                    }
                    trimmed.startsWith("# ") -> {
                        val h = trimmed.removePrefix("# ")
                        val f = PDType1Font.HELVETICA_BOLD
                        val sz = fontSize + 6f
                        y -= 12f
                        for (wl in wrapText(h, f, sz, maxW)) {
                            if (y - sz * 1.4f < margin) newPage()
                            cs.setNonStrokingColor(0.08f, 0.09f, 0.11f)
                            cs.beginText(); cs.setFont(f, sz); cs.newLineAtOffset(margin, y); cs.showText(wl); cs.endText()
                            y -= sz * 1.4f
                        }
                    }
                    trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                        val item = trimmed.drop(2)
                        val f = PDType1Font.HELVETICA
                        val wrapped = wrapText(item, f, fontSize, maxW - 16f)
                        wrapped.forEachIndexed { idx, wl ->
                            if (y - fontSize * 1.48f < margin) newPage()
                            cs.setNonStrokingColor(0.15f, 0.17f, 0.21f)
                            if (idx == 0) {
                                cs.beginText(); cs.setFont(f, fontSize); cs.newLineAtOffset(margin + 4f, y); cs.showText("*"); cs.endText()
                            }
                            cs.beginText(); cs.setFont(f, fontSize); cs.newLineAtOffset(margin + 16f, y); cs.showText(wl); cs.endText()
                            y -= fontSize * 1.48f
                        }
                    }
                    trimmed.isBlank() -> {
                        y -= fontSize * 0.9f
                        if (y < margin) newPage()
                    }
                    else -> {
                        val f = PDType1Font.HELVETICA
                        for (wl in wrapText(trimmed, f, fontSize, maxW)) {
                            if (y - fontSize * 1.5f < margin) newPage()
                            cs.setNonStrokingColor(0.15f, 0.17f, 0.21f)
                            cs.beginText(); cs.setFont(f, fontSize); cs.newLineAtOffset(margin, y); cs.showText(wl); cs.endText()
                            y -= fontSize * 1.5f
                        }
                    }
                }
            }
            cs.close()
            outStream(ctx, dest).use { doc.save(it) }
            return doc.numberOfPages
        }
    }

    /** Appends one page per image in [images] to an existing PDF. */
    fun insertImages(
        ctx: Context,
        uri: Uri,
        password: String?,
        images: List<Uri>,
        dest: Uri,
        maxDimension: Int = 2200,
    ): Int {
        if (images.isEmpty()) error("Pick at least one image")
        val src = cacheFile(ctx, uri, "edit")
        var added = 0
        try {
            PDDocument.load(src, password).use { doc ->
                for ((i, u) in images.withIndex()) {
                    val raw = decodeScaledWithExif(ctx, u, maxDimension, 0) ?: continue
                    val bmp = flattenOnWhite(raw)
                    if (bmp !== raw) raw.recycle()
                    val img = PDImageXObject.createFromByteArray(doc, jpegBytes(bmp, 86), "ins$i")
                    val widthPt = PDRectangle.A4.width
                    val heightPt = widthPt * (img.height.toFloat() / img.width.toFloat().coerceAtLeast(1f))
                    val page = PDPage(PDRectangle(widthPt, heightPt))
                    doc.addPage(page)
                    PDPageContentStream(doc, page).use { cs -> cs.drawImage(img, 0f, 0f, widthPt, heightPt) }
                    bmp.recycle()
                    added++
                }
                if (added == 0) error("None of the chosen images could be read")
                outStream(ctx, dest).use { doc.save(it) }
            }
        } finally {
            src.delete()
        }
        return added
    }

    private fun decodeScaledWithExif(
        ctx: Context,
        uri: Uri,
        maxDimension: Int,
        extraRotation: Int,
    ): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (bounds.outWidth / sample > maxDimension || bounds.outHeight / sample > maxDimension) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
        }.getOrNull() ?: return null

        val exifRot = runCatching {
            ctx.contentResolver.openInputStream(uri)?.use { input ->
                when (ExifInterface(input).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            } ?: 0
        }.getOrDefault(0)

        val totalRot = norm(exifRot + extraRotation)
        if (totalRot == 0) return decoded
        val matrix = AndroidMatrix().apply { postRotate(totalRot.toFloat()) }
        val rotated = runCatching {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        }.getOrDefault(decoded)
        if (rotated !== decoded) decoded.recycle()
        return rotated
    }

    fun applyScanFilter(src: Bitmap, filter: ScanFilter): Bitmap {
        if (filter == ScanFilter.ORIGINAL) return src
        val cm = ColorMatrix()
        when (filter) {
            ScanFilter.ENHANCED -> {
                // Boost contrast & brighten paper background slightly while keeping ink vivid.
                val contrast = 1.28f
                val brightness = -18f
                cm.set(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
            }
            ScanFilter.GRAYSCALE -> {
                cm.setSaturation(0f)
                val contrast = 1.15f
                val c = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, -10f,
                        0f, contrast, 0f, 0f, -10f,
                        0f, 0f, contrast, 0f, -10f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
                cm.postConcat(c)
            }
            ScanFilter.BW_DOC -> {
                cm.setSaturation(0f)
                // High-contrast threshold look for crisp document scans.
                val contrast = 3.2f
                val brightness = -260f
                val c = ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
                cm.postConcat(c)
            }
            ScanFilter.ORIGINAL -> return src
        }
        val out = Bitmap.createBitmap(src.width, src.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(cm)
        }
        canvas.drawBitmap(src, 0f, 0f, paint)
        return out
    }

    private fun flattenOnWhite(bmp: Bitmap): Bitmap {
        if (!bmp.hasAlpha()) return bmp
        val out = Bitmap.createBitmap(bmp.width, bmp.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(android.graphics.Color.WHITE)
        canvas.drawBitmap(bmp, 0f, 0f, null)
        return out
    }

    // ---------------------------------------------------------------- info, metadata & outline

    fun info(ctx: Context, uri: Uri, password: String? = null): Map<String, String> {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val di = doc.documentInformation
                return linkedMapOf(
                    "Pages" to doc.numberOfPages.toString(),
                    "Title" to (di.title?.takeIf { it.isNotBlank() } ?: "—"),
                    "Author" to (di.author?.takeIf { it.isNotBlank() } ?: "—"),
                    "Subject" to (di.subject?.takeIf { it.isNotBlank() } ?: "—"),
                    "Keywords" to (di.keywords?.takeIf { it.isNotBlank() } ?: "—"),
                    "Creator" to (di.creator?.takeIf { it.isNotBlank() } ?: "—"),
                    "Producer" to (di.producer?.takeIf { it.isNotBlank() } ?: "—"),
                    "PDF version" to String.format(Locale.US, "%.1f", doc.version),
                    "Encrypted" to if (doc.isEncrypted) "Yes" else "No",
                    "File size" to formatSize(f.length()),
                )
            }
        } finally {
            f.delete()
        }
    }

    fun readMetadata(ctx: Context, uri: Uri, password: String? = null): PdfMetadata {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val di = doc.documentInformation
                return PdfMetadata(
                    title = di.title ?: "",
                    author = di.author ?: "",
                    subject = di.subject ?: "",
                    keywords = di.keywords ?: "",
                    creator = di.creator ?: "",
                )
            }
        } finally {
            f.delete()
        }
    }

    fun updateMetadata(
        ctx: Context,
        uri: Uri,
        password: String?,
        meta: PdfMetadata,
        dest: Uri,
    ) {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val di = doc.documentInformation
                di.title = meta.title.ifBlank { null }
                di.author = meta.author.ifBlank { null }
                di.subject = meta.subject.ifBlank { null }
                di.keywords = meta.keywords.ifBlank { null }
                di.creator = meta.creator.ifBlank { null }
                outStream(ctx, dest).use { doc.save(it) }
            }
        } finally {
            f.delete()
        }
    }

    /** Extracts the PDF's embedded Table of Contents / outline tree. */
    fun getOutline(ctx: Context, uri: Uri, password: String? = null): List<OutlineEntry> {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val outline = doc.documentCatalog.documentOutline ?: return emptyList()
                val out = mutableListOf<OutlineEntry>()
                fun walk(item: PDOutlineItem?, level: Int) {
                    var node = item
                    while (node != null && out.size < 300) {
                        val pageIdx = resolveOutlinePage(doc, node)
                        val title = node.title?.trim().orEmpty()
                        if (title.isNotEmpty() && pageIdx >= 0) {
                            out.add(OutlineEntry(title = title, page = pageIdx, level = level.coerceAtMost(3)))
                        }
                        if (level < 3) walk(node.firstChild, level + 1)
                        node = node.nextSibling
                    }
                }
                walk(outline.firstChild, 0)
                return out
            }
        } catch (_: Throwable) {
            return emptyList()
        } finally {
            f.delete()
        }
    }

    private fun resolveOutlinePage(doc: PDDocument, item: PDOutlineItem): Int {
        runCatching {
            val dest = item.destination
            if (dest is PDPageDestination) {
                val p = dest.retrievePageNumber()
                if (p >= 0) return p
            }
            val action = item.action
            if (action is PDActionGoTo) {
                val adest = action.destination
                if (adest is PDPageDestination) {
                    val p = adest.retrievePageNumber()
                    if (p >= 0) return p
                }
            }
            val page = item.findDestinationPage(doc)
            if (page != null) {
                val idx = doc.pages.indexOf(page)
                if (idx >= 0) return idx
            }
        }
        return -1
    }

    // ---------------------------------------------------------------- watermark & page numbers

    fun addWatermark(
        ctx: Context,
        uri: Uri,
        password: String?,
        config: WatermarkConfig,
        dest: Uri,
    ) {
        require(config.text.isNotBlank()) { "Enter watermark text" }
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val font = PDType1Font.HELVETICA_BOLD
                val safeText = safeWinAnsi(config.text.trim(), font)
                val (cr, cg, cb) = colorComponents(config.color)
                val gs = createAlphaState(config.opacity.coerceIn(0.05f, 0.9f))
                val fontSize = config.fontSize.coerceIn(14f, 140f)
                val textWidth = runCatching { font.getStringWidth(safeText) / 1000f * fontSize }
                    .getOrDefault(safeText.length * fontSize * 0.55f)

                for (page in doc.pages) {
                    val box = page.cropBox
                    val cx = box.lowerLeftX + box.width / 2f
                    val cy = box.lowerLeftY + box.height / 2f
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.saveGraphicsState()
                        cs.setGraphicsStateParameters(gs)
                        cs.setNonStrokingColor(cr, cg, cb)
                        cs.beginText()
                        cs.setFont(font, fontSize)
                        val angle = if (config.diagonal) Math.toRadians(38.0) else 0.0
                        val cosA = cos(angle).toFloat()
                        val sinA = sin(angle).toFloat()
                        val tx = cx - (textWidth / 2f) * cosA + (fontSize / 3f) * sinA
                        val ty = cy - (textWidth / 2f) * sinA - (fontSize / 3f) * cosA
                        cs.setTextMatrix(Matrix.getRotateInstance(angle, tx, ty))
                        cs.showText(safeText)
                        cs.endText()
                        cs.restoreGraphicsState()
                    }
                }
                outStream(ctx, dest).use { doc.save(it) }
            }
        } finally {
            f.delete()
        }
    }

    fun addPageNumbers(
        ctx: Context,
        uri: Uri,
        password: String?,
        config: PageNumberConfig,
        dest: Uri,
    ) {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val font = PDType1Font.HELVETICA
                val (cr, cg, cb) = colorComponents(config.color)
                val total = doc.numberOfPages
                val sz = config.fontSize.coerceIn(7f, 24f)

                for (i in 0 until total) {
                    val page = doc.getPage(i)
                    val box = page.cropBox
                    val num = config.startNumber + i
                    val label = safeWinAnsi(
                        config.format
                            .replace("{n}", num.toString())
                            .replace("{total}", (config.startNumber + total - 1).toString()),
                        font,
                    )
                    val w = runCatching { font.getStringWidth(label) / 1000f * sz }.getOrDefault(label.length * sz * 0.5f)
                    val pad = 28f
                    val x = when (config.position) {
                        0 -> box.lowerLeftX + pad
                        2 -> box.upperRightX - pad - w
                        else -> box.lowerLeftX + (box.width - w) / 2f
                    }
                    val y = if (config.position == 3) box.upperRightY - pad else box.lowerLeftY + pad * 0.72f
                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        cs.saveGraphicsState()
                        cs.setNonStrokingColor(cr, cg, cb)
                        cs.beginText()
                        cs.setFont(font, sz)
                        cs.newLineAtOffset(x, y)
                        cs.showText(label)
                        cs.endText()
                        cs.restoreGraphicsState()
                    }
                }
                outStream(ctx, dest).use { doc.save(it) }
            }
        } finally {
            f.delete()
        }
    }

    // ---------------------------------------------------------------- search & text export

    private class PositionCapture : PDFTextStripper() {
        val lines = mutableListOf<Pair<String, List<TextPosition>>>()

        override fun writeString(text: String, textPositions: MutableList<TextPosition>) {
            lines.add(text to textPositions.toList())
            super.writeString(text, textPositions)
        }
    }

    fun search(
        ctx: Context,
        uri: Uri,
        query: String,
        password: String? = null,
        maxHits: Int = 400,
    ): List<SearchHit> {
        val hits = mutableListOf<SearchHit>()
        if (query.isBlank()) return hits
        val needle = query.lowercase(Locale.ROOT)
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                for (p in 0 until doc.numberOfPages) {
                    if (hits.size >= maxHits) break
                    val lines = readPageLines(doc, p)
                    if (lines.isEmpty()) continue
                    val box = doc.getPage(p).cropBox
                    val rot = norm(doc.getPage(p).rotation)
                    val displayW = if (rot == 90 || rot == 270) box.height else box.width
                    val displayH = if (rot == 90 || rot == 270) box.width else box.height
                    if (displayW <= 0f || displayH <= 0f) continue

                    for ((text, positions) in lines) {
                        val owners = ArrayList<TextPosition>(text.length)
                        for (tp in positions) {
                            val u = tp.unicode ?: continue
                            repeat(u.length) { owners.add(tp) }
                        }
                        val lower = text.lowercase(Locale.ROOT)
                        var at = lower.indexOf(needle)
                        while (at >= 0 && hits.size < maxHits) {
                            val first = owners.getOrNull(at)
                            val last = owners.getOrNull(at + needle.length - 1) ?: first
                            if (first != null && last != null) {
                                val x1 = min(first.xDirAdj, last.xDirAdj)
                                val x2 = max(
                                    first.xDirAdj + first.widthDirAdj,
                                    last.xDirAdj + last.widthDirAdj,
                                )
                                val base = max(first.yDirAdj, last.yDirAdj)
                                val h = max(first.heightDir, last.heightDir).coerceAtLeast(6f)
                                hits.add(
                                    SearchHit(
                                        page = p,
                                        snippet = snippetOf(text, at, needle.length),
                                        left = (x1 / displayW).coerceIn(0f, 1f),
                                        top = ((base - h) / displayH).coerceIn(0f, 1f),
                                        right = (x2 / displayW).coerceIn(0f, 1f),
                                        bottom = (base / displayH).coerceIn(0f, 1f),
                                    ),
                                )
                            }
                            at = lower.indexOf(needle, at + needle.length.coerceAtLeast(1))
                        }
                    }
                }
            }
        } finally {
            f.delete()
        }
        return hits
    }

    private fun readPageLines(doc: PDDocument, page: Int): List<Pair<String, List<TextPosition>>> {
        val capture = PositionCapture()
        capture.startPage = page + 1
        capture.endPage = page + 1
        capture.sortByPosition = true
        return runCatching {
            capture.getText(doc)
            capture.lines
        }.getOrDefault(emptyList())
    }

    private fun snippetOf(line: String, at: Int, len: Int): String {
        val from = (at - 28).coerceAtLeast(0)
        val to = (at + len + 28).coerceAtMost(line.length)
        return (if (from > 0) "…" else "") +
            line.substring(from, to).trim() +
            (if (to < line.length) "…" else "")
    }

    /** Extracts text from a single 0-based page (for quick copy in the reader). */
    fun extractPageText(ctx: Context, uri: Uri, pageIndex: Int, password: String? = null): String {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                if (pageIndex < 0 || pageIndex >= doc.numberOfPages) return ""
                val stripper = PDFTextStripper().apply {
                    startPage = pageIndex + 1
                    endPage = pageIndex + 1
                    sortByPosition = true
                }
                return stripper.getText(doc).trim()
            }
        } finally {
            f.delete()
        }
    }

    /** Exports extracted text layer as .txt or styled .html. Returns character count. */
    fun exportText(ctx: Context, uri: Uri, password: String?, dest: Uri, asHtml: Boolean): Int {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val text = PDFTextStripper().apply { sortByPosition = true }.getText(doc)
                val body = if (asHtml) {
                    val escaped = text
                        .replace("&", "&amp;")
                        .replace("<", "&lt;")
                        .replace(">", "&gt;")
                    val title = doc.documentInformation.title?.takeIf { it.isNotBlank() } ?: "Document"
                    """
                    <!doctype html>
                    <html>
                    <head>
                    <meta charset="utf-8">
                    <meta name="viewport" content="width=device-width,initial-scale=1">
                    <title>$title</title>
                    <style>
                      body { font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
                             max-width: 780px; margin: 24px auto; padding: 0 20px; line-height: 1.65;
                             color: #14161D; background: #FAFBFC; white-space: pre-wrap; }
                    </style>
                    </head>
                    <body>$escaped</body>
                    </html>
                    """.trimIndent()
                } else {
                    text
                }
                outStream(ctx, dest).use { it.write(body.toByteArray(Charsets.UTF_8)) }
                return body.length
            }
        } finally {
            f.delete()
        }
    }

    // ---------------------------------------------------------------- merge / split / organize

    fun merge(ctx: Context, uris: List<Uri>, password: String?, dest: Uri) {
        require(uris.isNotEmpty()) { "Pick at least two documents" }
        val srcs = ArrayList<File>()
        try {
            for ((i, u) in uris.withIndex()) {
                val f = runCatching { cacheFile(ctx, u, "merge${i}_") }
                    .getOrElse { throw IOException("Could not read document ${i + 1}: ${it.message ?: "unknown error"}") }
                srcs.add(f)
            }
            val merged = runCatching {
                outStream(ctx, dest).use { out ->
                    val merger = PDFMergerUtility()
                    for (f in srcs) merger.addSource(f)
                    merger.destinationStream = out
                    merger.mergeDocuments(null)
                }
            }
            merged.getOrElse { first -> importMerge(ctx, srcs, password, dest, first) }
        } finally {
            for (f in srcs) runCatching { f.delete() }
        }
    }

    private fun importMerge(
        ctx: Context,
        srcs: List<File>,
        password: String?,
        dest: Uri,
        firstFailure: Throwable,
    ) {
        val open = ArrayList<PDDocument>()
        try {
            for (f in srcs) {
                open.add(
                    runCatching { PDDocument.load(f, password) }.getOrElse {
                        throw IOException("Could not read one of the documents: ${it.message ?: firstFailure.message ?: "unknown error"}")
                    },
                )
            }
            PDDocument().use { out ->
                for (doc in open) {
                    for (i in 0 until doc.numberOfPages) out.importPage(doc.getPage(i))
                }
                if (out.numberOfPages == 0) throw IOException("The documents had no pages to merge")
                outStream(ctx, dest).use { out.save(it) }
            }
        } finally {
            for (doc in open) runCatching { doc.close() }
        }
    }

    fun extractRange(ctx: Context, uri: Uri, from: Int, to: Int, password: String?, dest: Uri) {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { src ->
                val lo = min(from, to).coerceIn(0, (src.numberOfPages - 1).coerceAtLeast(0))
                val hi = max(from, to).coerceIn(lo, (src.numberOfPages - 1).coerceAtLeast(0))
                extractPages(src, (lo..hi).toList(), ctx, dest)
            }
        } finally {
            f.delete()
        }
    }

    /** Extracts an arbitrary ordered list of 0-based page indexes into a new PDF. */
    fun extractSpecificPages(ctx: Context, uri: Uri, pageIndices: List<Int>, password: String?, dest: Uri) {
        require(pageIndices.isNotEmpty()) { "No matching pages selected" }
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { src ->
                val valid = pageIndices.filter { it in 0 until src.numberOfPages }
                if (valid.isEmpty()) error("No valid pages in that range")
                extractPages(src, valid, ctx, dest)
            }
        } finally {
            f.delete()
        }
    }

    private fun extractPages(src: PDDocument, indices: List<Int>, ctx: Context, dest: Uri) {
        PDDocument().use { out ->
            for (i in indices) out.importPage(src.getPage(i))
            outStream(ctx, dest).use { out.save(it) }
        }
    }

    fun splitToPages(ctx: Context, uri: Uri, password: String?, dir: Uri, baseName: String): List<String> {
        val names = mutableListOf<String>()
        val f = cacheFile(ctx, uri)
        try {
            val tree = DocumentFile.fromTreeUri(ctx, dir) ?: error("Could not open the chosen folder")
            PDDocument.load(f, password).use { src ->
                val safeBase = baseName.replace(".pdf", "", ignoreCase = true).ifBlank { "document" }
                for (i in 0 until src.numberOfPages) {
                    val name = "${safeBase}_page_${i + 1}.pdf"
                    tree.findFile(name)?.delete()
                    val df = tree.createFile("application/pdf", name) ?: continue
                    PDDocument().use { one ->
                        one.importPage(src.getPage(i))
                        ctx.contentResolver.openOutputStream(df.uri)?.use { one.save(it) }
                    }
                    names.add(name)
                }
            }
        } finally {
            f.delete()
        }
        return names
    }

    /** Rebuilds the document from [pages] (supports reorder, duplicate, rotate, delete, blank & image insert). */
    fun applyPageOps(ctx: Context, uri: Uri, pages: List<PageRef>, password: String?, dest: Uri) {
        if (pages.isEmpty()) error("The document would end up with no pages")
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { src ->
                PDDocument().use { out ->
                    var imgIdx = 0
                    for (p in pages) {
                        when {
                            p.imageUri != null -> {
                                val raw = decodeScaledWithExif(ctx, p.imageUri, 2200, p.rotation) ?: continue
                                val bmp = flattenOnWhite(raw)
                                if (bmp !== raw) raw.recycle()
                                val img = PDImageXObject.createFromByteArray(out, jpegBytes(bmp, 86), "org_img_${imgIdx++}")
                                val widthPt = PDRectangle.A4.width
                                val heightPt = widthPt * (img.height.toFloat() / img.width.toFloat().coerceAtLeast(1f))
                                val np = PDPage(PDRectangle(widthPt, heightPt))
                                out.addPage(np)
                                PDPageContentStream(out, np).use { cs -> cs.drawImage(img, 0f, 0f, widthPt, heightPt) }
                                bmp.recycle()
                            }
                            p.sourceIndex < 0 -> {
                                val blank = PDPage(PDRectangle.A4)
                                blank.rotation = norm(p.rotation)
                                out.addPage(blank)
                            }
                            p.sourceIndex in 0 until src.numberOfPages -> {
                                val originalPage = src.getPage(p.sourceIndex)
                                val baseRot = norm(originalPage.rotation)
                                val np = out.importPage(originalPage)
                                np.rotation = norm(baseRot + p.rotation)
                            }
                        }
                    }
                    if (out.numberOfPages == 0) error("No valid pages to save")
                    outStream(ctx, dest).use { out.save(it) }
                }
            }
        } finally {
            f.delete()
        }
    }

    // ---------------------------------------------------------------- encryption

    fun setPassword(
        ctx: Context,
        uri: Uri,
        password: String?,
        userPassword: String,
        ownerPassword: String,
        dest: Uri,
        allowPrint: Boolean = true,
        allowCopy: Boolean = true,
    ) {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val ap = AccessPermission().apply {
                    setCanPrint(allowPrint)
                    setCanPrintDegraded(allowPrint)
                    setCanExtractContent(allowCopy)
                    setCanExtractForAccessibility(true)
                    setCanModify(allowCopy)
                    setCanModifyAnnotations(true)
                    setCanFillInForm(true)
                    setCanAssembleDocument(allowCopy)
                }
                val policy = StandardProtectionPolicy(
                    ownerPassword.ifBlank { userPassword },
                    userPassword,
                    ap,
                )
                policy.encryptionKeyLength = 128
                doc.protect(policy)
                outStream(ctx, dest).use { doc.save(it) }
            }
        } finally {
            f.delete()
        }
    }

    fun removePassword(ctx: Context, uri: Uri, password: String?, dest: Uri) {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                doc.setAllSecurityToBeRemoved(true)
                outStream(ctx, dest).use { doc.save(it) }
            }
        } finally {
            f.delete()
        }
    }

    fun isEncrypted(ctx: Context, uri: Uri): Boolean {
        val f = cacheFile(ctx, uri)
        return try {
            runCatching { PDDocument.load(f).use { it.isEncrypted } }
                .getOrElse { it is InvalidPasswordException }
        } finally {
            f.delete()
        }
    }

    // ---------------------------------------------------------------- forms

    fun listFields(ctx: Context, uri: Uri, password: String? = null): List<FormFieldInfo> {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val form = doc.documentCatalog.acroForm ?: return emptyList()
                val out = mutableListOf<FormFieldInfo>()
                for (field in PDFieldTree(form)) {
                    val options: List<String> = when (field) {
                        is PDChoice -> field.optionsDisplayValues ?: emptyList()
                        is PDRadioButton -> field.exportValues ?: emptyList()
                        else -> emptyList()
                    }
                    out.add(
                        FormFieldInfo(
                            name = field.fullyQualifiedName ?: field.partialName ?: "field",
                            type = field.fieldType ?: "",
                            value = runCatching { field.valueAsString }.getOrNull() ?: "",
                            options = options,
                            readOnly = field.isReadOnly,
                        ),
                    )
                }
                return out
            }
        } finally {
            f.delete()
        }
    }

    fun fillForm(
        ctx: Context,
        uri: Uri,
        values: Map<String, String>,
        password: String?,
        dest: Uri,
        flatten: Boolean,
    ) {
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val form: PDAcroForm =
                    doc.documentCatalog.acroForm ?: error("This PDF has no fillable form fields")
                for ((name, value) in values) {
                    val field: PDField = form.getField(name) ?: continue
                    if (field.isReadOnly) continue
                    when (field) {
                        is PDTextField -> field.setValue(value)
                        is PDCheckBox ->
                            if (value.equals("true", true) || value == "1" || value.equals("yes", true)) {
                                field.check()
                            } else {
                                field.unCheck()
                            }
                        is PDRadioButton -> if (value.isNotBlank()) field.setValue(value)
                        is PDChoice -> if (value.isNotBlank()) field.setValue(value)
                        else -> runCatching { field.setValue(value) }
                    }
                }
                runCatching { form.refreshAppearances() }
                if (flatten) runCatching { form.flatten() }
                outStream(ctx, dest).use { doc.save(it) }
            }
        } finally {
            f.delete()
        }
    }

    // ---------------------------------------------------------------- compress

    /**
     * Rasterizes every page to JPEG while preserving the ORIGINAL page point dimensions!
     * Returns (beforeBytes, afterBytes).
     */
    fun compress(
        ctx: Context,
        uri: Uri,
        password: String?,
        targetWidth: Int,
        quality: Int,
        dest: Uri,
    ): Pair<Long, Long> {
        val source = cacheFile(ctx, uri, "cmp_src")
        var decrypted: File? = null
        val built = File.createTempFile("docreader_cmp_out_", ".pdf", ctx.cacheDir)
        try {
            val readable = if (password.isNullOrEmpty()) {
                source
            } else {
                val d = File.createTempFile("docreader_cmp_dec_", ".pdf", ctx.cacheDir)
                PDDocument.load(source, password).use { doc -> doc.save(d) }
                decrypted = d
                d
            }

            PdfDocumentHandle(ctx, Uri.fromFile(readable)).use { handle ->
                PDDocument().use { out ->
                    for (i in 0 until handle.pageCount) {
                        val origSize = handle.pageSize(i)
                        val bmp = handle.render(i, targetWidth, useCache = false) ?: continue
                        val pageW = origSize?.first?.toFloat()?.coerceAtLeast(10f) ?: PDRectangle.A4.width
                        val pageH = origSize?.second?.toFloat()?.coerceAtLeast(10f) ?: (pageW * bmp.height / bmp.width.coerceAtLeast(1))
                        val img = PDImageXObject.createFromByteArray(out, jpegBytes(bmp, quality), "page$i")
                        val page = PDPage(PDRectangle(pageW, pageH))
                        out.addPage(page)
                        PDPageContentStream(out, page).use { cs ->
                            cs.drawImage(img, 0f, 0f, pageW, pageH)
                        }
                        bmp.recycle()
                    }
                    built.outputStream().use { out.save(it) }
                }
            }

            val after = built.length()
            outStream(ctx, dest).use { stream -> built.inputStream().use { it.copyTo(stream) } }
            return source.length() to after
        } finally {
            source.delete()
            decrypted?.delete()
            built.delete()
        }
    }

    // ---------------------------------------------------------------- annotations (TRUE vector content-stream baking!)

    /**
     * Bakes [overlays] directly into each page's PDF content stream using real vector graphics,
     * alpha states, word-wrapped text, shapes, arrows, whiteout rectangles, and images.
     *
     * Unlike raw FreeText/Ink annotation dictionaries (which Android's PdfRenderer and many mobile
     * viewers ignore), content-stream baking renders crisply & identically everywhere!
     */
    fun writeAnnotations(
        ctx: Context,
        uri: Uri,
        overlays: List<Overlay>,
        password: String?,
        dest: Uri,
    ): Int {
        var written = 0
        val f = cacheFile(ctx, uri)
        try {
            PDDocument.load(f, password).use { doc ->
                val byPage = overlays.groupBy { it.page }
                for ((pageIndex, pageOverlays) in byPage) {
                    if (pageIndex < 0 || pageIndex >= doc.numberOfPages) continue
                    val page = doc.getPage(pageIndex)
                    val box = page.cropBox
                    val rot = norm(page.rotation)
                    val displayW = if (rot == 90 || rot == 270) box.height else box.width
                    val displayH = if (rot == 90 || rot == 270) box.width else box.height

                    PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                        for (rawOverlay in pageOverlays) {
                            val o = rawOverlay.withTightBounds()
                            val (cr, cg, cb) = colorComponents(o.color)
                            val p1 = toPdf(o.left, o.top, box, rot)
                            val p2 = toPdf(o.right, o.bottom, box, rot)
                            val l = min(p1[0], p2[0])
                            val r = max(p1[0], p2[0])
                            val b = min(p1[1], p2[1])
                            val t = max(p1[1], p2[1])
                            val strokePt = (o.width * displayW).coerceIn(0.6f, 36f)

                            cs.saveGraphicsState()
                            when (o.kind) {
                                AnnKind.WHITEOUT -> {
                                    cs.setNonStrokingColor(cr, cg, cb)
                                    cs.addRect(l, b, (r - l).coerceAtLeast(1f), (t - b).coerceAtLeast(1f))
                                    cs.fill()
                                    written++
                                }

                                AnnKind.HIGHLIGHT -> {
                                    val gs = createAlphaState(o.opacity.coerceIn(0.15f, 0.7f))
                                    cs.setGraphicsStateParameters(gs)
                                    cs.setNonStrokingColor(cr, cg, cb)
                                    val minH = (strokePt * 2.2f).coerceIn(6f, 96f)
                                    var qb = b
                                    var qt = t
                                    if (qt - qb < minH) {
                                        val mid = (qb + qt) / 2f
                                        qb = mid - minH / 2f
                                        qt = mid + minH / 2f
                                    }
                                    cs.addRect(l, qb, (r - l).coerceAtLeast(2f), (qt - qb).coerceAtLeast(2f))
                                    cs.fill()
                                    written++
                                }

                                AnnKind.UNDERLINE -> {
                                    cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                    cs.setStrokingColor(cr, cg, cb)
                                    cs.setLineWidth(strokePt)
                                    cs.setLineCapStyle(1)
                                    val s = toPdf(o.left, o.bottom, box, rot)
                                    val e = toPdf(o.right, o.bottom, box, rot)
                                    cs.moveTo(s[0], s[1])
                                    cs.lineTo(e[0], e[1])
                                    cs.stroke()
                                    written++
                                }

                                AnnKind.STRIKEOUT -> {
                                    cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                    cs.setStrokingColor(cr, cg, cb)
                                    cs.setLineWidth(strokePt)
                                    cs.setLineCapStyle(1)
                                    val midY = (o.top + o.bottom) / 2f
                                    val s = toPdf(o.left, midY, box, rot)
                                    val e = toPdf(o.right, midY, box, rot)
                                    cs.moveTo(s[0], s[1])
                                    cs.lineTo(e[0], e[1])
                                    cs.stroke()
                                    written++
                                }

                                AnnKind.PEN -> {
                                    if (o.points.size >= 4) {
                                        cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                        cs.setStrokingColor(cr, cg, cb)
                                        cs.setLineWidth(strokePt)
                                        cs.setLineCapStyle(1) // round cap
                                        cs.setLineJoinStyle(1) // round join
                                        val p0 = toPdf(o.points[0], o.points[1], box, rot)
                                        cs.moveTo(p0[0], p0[1])
                                        var i = 2
                                        while (i + 1 < o.points.size) {
                                            val pt = toPdf(o.points[i], o.points[i + 1], box, rot)
                                            cs.lineTo(pt[0], pt[1])
                                            i += 2
                                        }
                                        cs.stroke()
                                        written++
                                    }
                                }

                                AnnKind.RECT -> {
                                    cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                    cs.setStrokingColor(cr, cg, cb)
                                    cs.setLineWidth(strokePt)
                                    cs.setLineJoinStyle(1)
                                    cs.addRect(l, b, (r - l).coerceAtLeast(1f), (t - b).coerceAtLeast(1f))
                                    cs.stroke()
                                    written++
                                }

                                AnnKind.CIRCLE -> {
                                    cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                    cs.setStrokingColor(cr, cg, cb)
                                    cs.setLineWidth(strokePt)
                                    val w = (r - l).coerceAtLeast(1f)
                                    val h = (t - b).coerceAtLeast(1f)
                                    val cx = l + w / 2f
                                    val cy = b + h / 2f
                                    val rx = w / 2f
                                    val ry = h / 2f
                                    val k = 0.55228475f
                                    cs.moveTo(cx + rx, cy)
                                    cs.curveTo(cx + rx, cy + k * ry, cx + k * rx, cy + ry, cx, cy + ry)
                                    cs.curveTo(cx - k * rx, cy + ry, cx - rx, cy + k * ry, cx - rx, cy)
                                    cs.curveTo(cx - rx, cy - k * ry, cx - k * rx, cy - ry, cx, cy - ry)
                                    cs.curveTo(cx + k * rx, cy - ry, cx + rx, cy - k * ry, cx + rx, cy)
                                    cs.closePath()
                                    cs.stroke()
                                    written++
                                }

                                AnnKind.LINE -> {
                                    cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                    cs.setStrokingColor(cr, cg, cb)
                                    cs.setLineWidth(strokePt)
                                    cs.setLineCapStyle(1)
                                    val sx = if (o.points.size >= 4) o.points[0] else o.left
                                    val sy = if (o.points.size >= 4) o.points[1] else o.top
                                    val ex = if (o.points.size >= 4) o.points[2] else o.right
                                    val ey = if (o.points.size >= 4) o.points[3] else o.bottom
                                    val s = toPdf(sx, sy, box, rot)
                                    val e = toPdf(ex, ey, box, rot)
                                    cs.moveTo(s[0], s[1])
                                    cs.lineTo(e[0], e[1])
                                    cs.stroke()
                                    written++
                                }

                                AnnKind.ARROW -> {
                                    cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                    cs.setStrokingColor(cr, cg, cb)
                                    cs.setLineWidth(strokePt)
                                    cs.setLineCapStyle(1)
                                    cs.setLineJoinStyle(1)
                                    val sx = if (o.points.size >= 4) o.points[0] else o.left
                                    val sy = if (o.points.size >= 4) o.points[1] else o.top
                                    val ex = if (o.points.size >= 4) o.points[2] else o.right
                                    val ey = if (o.points.size >= 4) o.points[3] else o.bottom
                                    val s = toPdf(sx, sy, box, rot)
                                    val e = toPdf(ex, ey, box, rot)
                                    cs.moveTo(s[0], s[1])
                                    cs.lineTo(e[0], e[1])
                                    cs.stroke()
                                    val angle = atan2((e[1] - s[1]).toDouble(), (e[0] - s[0]).toDouble())
                                    val headLen = (strokePt * 4.5f).coerceIn(8f, 30f)
                                    val a1 = angle + Math.toRadians(150.0)
                                    val a2 = angle - Math.toRadians(150.0)
                                    cs.moveTo(e[0] + (headLen * cos(a1)).toFloat(), e[1] + (headLen * sin(a1)).toFloat())
                                    cs.lineTo(e[0], e[1])
                                    cs.lineTo(e[0] + (headLen * cos(a2)).toFloat(), e[1] + (headLen * sin(a2)).toFloat())
                                    cs.stroke()
                                    written++
                                }

                                AnnKind.TEXT -> {
                                    if (o.text.isNotBlank()) {
                                        val font = PDType1Font.HELVETICA
                                        val textSize = (o.fontSize * displayH).coerceIn(6f, 96f)
                                        val boxW = ((o.right - o.left) * displayW).coerceAtLeast(36f)
                                        val wrapped = wrapText(o.text, font, textSize, boxW)
                                        val startPt = toPdf(o.left, o.top, box, rot)
                                        cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                        cs.setNonStrokingColor(cr, cg, cb)
                                        val leading = textSize * 1.25f
                                        wrapped.forEachIndexed { idx, line ->
                                            val tx = startPt[0]
                                            val ty = startPt[1] - textSize - idx * leading
                                            cs.beginText()
                                            cs.setFont(font, textSize)
                                            cs.setTextMatrix(Matrix.getRotateInstance(Math.toRadians(rot.toDouble()), tx, ty))
                                            cs.showText(line)
                                            cs.endText()
                                        }
                                        written++
                                    }
                                }

                                AnnKind.IMAGE -> {
                                    val imgPath = o.imagePath
                                    if (!imgPath.isNullOrBlank()) {
                                        val imgFile = File(imgPath)
                                        if (imgFile.exists()) {
                                            val bmp = runCatching { BitmapFactory.decodeFile(imgFile.absolutePath) }.getOrNull()
                                            if (bmp != null) {
                                                val img = createImageXObject(doc, bmp, "ann_img_${written}")
                                                cs.setGraphicsStateParameters(createAlphaState(o.opacity))
                                                cs.drawImage(
                                                    img,
                                                    l,
                                                    b,
                                                    (r - l).coerceAtLeast(2f),
                                                    (t - b).coerceAtLeast(2f),
                                                )
                                                bmp.recycle()
                                                written++
                                            }
                                        }
                                    }
                                }
                            }
                            cs.restoreGraphicsState()
                        }
                    }
                }
                outStream(ctx, dest).use { doc.save(it) }
            }
        } finally {
            f.delete()
        }
        return written
    }

    // ---------------------------------------------------------------- image export

    fun exportImages(
        ctx: Context,
        uri: Uri,
        overlays: List<Overlay>,
        password: String?,
        pages: List<Int>,
        targetWidth: Int,
        dest: Uri,
        folder: Boolean,
        baseName: String,
        asJpeg: Boolean = false,
        onProgress: ((Int, Int) -> Unit)? = null,
    ): Int {
        var baked: File? = null
        var handle: PdfDocumentHandle? = null
        try {
            val src = if (overlays.isEmpty()) {
                uri
            } else {
                val f = File.createTempFile("docreader_img_", ".pdf", ctx.cacheDir)
                writeAnnotations(ctx, uri, overlays, password, Uri.fromFile(f))
                baked = f
                Uri.fromFile(f)
            }
            handle = PdfDocumentHandle(ctx, src, if (baked != null) null else password)
            val wanted = (if (pages.isEmpty()) (0 until handle.pageCount).toList() else pages)
                .filter { it >= 0 && it < handle.pageCount }
            val ext = if (asJpeg) "jpg" else "png"
            val mime = if (asJpeg) "image/jpeg" else "image/png"
            var written = 0
            wanted.forEachIndexed { i, page ->
                onProgress?.invoke(i + 1, wanted.size)
                val bmp = handle.render(page, targetWidth.coerceIn(240, 3000), useCache = false) ?: return@forEachIndexed
                val bytes = ByteArrayOutputStream().use { out ->
                    if (asJpeg) bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    else bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                    out.toByteArray()
                }
                bmp.recycle()
                val stem = baseName.replace(".pdf", "", ignoreCase = true).ifBlank { "page" }.take(60)
                val fileName = if (wanted.size == 1) "$stem.$ext" else "$stem-page${page + 1}.$ext"
                val ok = if (folder) {
                    writeImageToFolder(ctx, dest, fileName, mime, bytes)
                } else {
                    runCatching {
                        ctx.contentResolver.openOutputStream(dest)?.use { it.write(bytes) } != null
                    }.getOrDefault(false)
                }
                if (ok) written++
            }
            return written
        } finally {
            handle?.close()
            baked?.delete()
        }
    }

    private fun writeImageToFolder(ctx: Context, tree: Uri, name: String, mime: String, bytes: ByteArray): Boolean =
        runCatching {
            val dir = DocumentFile.fromTreeUri(ctx, tree)
            val doc = dir?.createFile(mime, name)
            val out = doc?.let { ctx.contentResolver.openOutputStream(it.uri) }
            if (out == null) false else out.use { stream -> stream.write(bytes); true }
        }.getOrDefault(false)

    // ---------------------------------------------------------------- signing

    /**
     * Stamps a transparent PNG signature onto [stampPage] and optionally applies a real
     * cryptographic detached CMS/PKCS#7 RSA-2048 SHA-256 signature.
     *
     * Uses a proper 2-step save when stamping + signing together so the stamp is never lost by
     * `saveIncremental`.
     */
    fun signDocument(
        ctx: Context,
        uri: Uri,
        password: String?,
        dest: Uri,
        signerName: String,
        reason: String,
        location: String,
        stampPage: Int = -1,
        stamp: Bitmap? = null,
        stampRect: FloatArray? = null,
        digitalCert: Boolean = true,
    ): String {
        val safeName = signerName.ifBlank { "DocReader User" }
        var src = cacheFile(ctx, uri, "sign_in")
        var stampedTmp: File? = null

        try {
            // Step 1: Stamp visible signature onto the page with lossless alpha transparency.
            if (stamp != null && stampRect != null && stampPage >= 0) {
                val outStamp = File.createTempFile("docreader_stamped_", ".pdf", ctx.cacheDir)
                PDDocument.load(src, password).use { doc ->
                    if (stampPage in 0 until doc.numberOfPages) {
                        val page = doc.getPage(stampPage)
                        val box = page.cropBox
                        val rot = norm(page.rotation)
                        val p1 = toPdf(stampRect[0], stampRect[1], box, rot)
                        val p2 = toPdf(stampRect[2], stampRect[3], box, rot)
                        val img = createImageXObject(doc, stamp, "signature")
                        PDPageContentStream(doc, page, PDPageContentStream.AppendMode.APPEND, true, true).use { cs ->
                            cs.drawImage(
                                img,
                                min(p1[0], p2[0]),
                                min(p1[1], p2[1]),
                                abs(p2[0] - p1[0]).coerceAtLeast(10f),
                                abs(p2[1] - p1[1]).coerceAtLeast(6f),
                            )
                        }
                    }
                    outStamp.outputStream().use { doc.save(it) }
                }
                if (!digitalCert) {
                    outStream(ctx, dest).use { out -> outStamp.inputStream().use { it.copyTo(out) } }
                    outStamp.delete()
                    return "Visual signature placed on page ${stampPage + 1}"
                }
                stampedTmp = outStamp
                src.delete()
                src = outStamp
            }

            if (!digitalCert) {
                outStream(ctx, dest).use { out -> src.inputStream().use { it.copyTo(out) } }
                return "Signed copy created"
            }

            // Step 2: Apply cryptographic detached CMS/PKCS#7 signature cleanly with escaped DN.
            val keyGen = java.security.KeyPairGenerator.getInstance("RSA")
            keyGen.initialize(2048)
            val keyPair = keyGen.generateKeyPair()

            val now = System.currentTimeMillis()
            val subject = org.bouncycastle.asn1.x500.X500NameBuilder(
                org.bouncycastle.asn1.x500.style.BCStyle.INSTANCE,
            )
                .addRDN(org.bouncycastle.asn1.x500.style.BCStyle.CN, safeName)
                .addRDN(org.bouncycastle.asn1.x500.style.BCStyle.O, "DocReader")
                .build()

            val certBuilder = org.bouncycastle.cert.jcajce.JcaX509v3CertificateBuilder(
                subject,
                java.math.BigInteger.valueOf(now),
                java.util.Date(now - 86_400_000L),
                java.util.Date(now + 3650L * 86_400_000L),
                subject,
                keyPair.public,
            )
            val contentSigner = org.bouncycastle.operator.jcajce.JcaContentSignerBuilder("SHA256withRSA")
                .build(keyPair.private)
            val holder = certBuilder.build(contentSigner)

            val loadPwd = if (stampedTmp != null) null else password
            PDDocument.load(src, loadPwd).use { doc ->
                val signature = PDSignature().apply {
                    setFilter(PDSignature.FILTER_ADOBE_PPKLITE)
                    setSubFilter(PDSignature.SUBFILTER_ADBE_PKCS7_DETACHED)
                    setName(safeName)
                    setLocation(location)
                    setReason(reason)
                    setSignDate(Calendar.getInstance())
                }

                val iface = SignatureInterface { content ->
                    val generator = org.bouncycastle.cms.CMSSignedDataGenerator()
                    val digestProvider =
                        org.bouncycastle.operator.jcajce.JcaDigestCalculatorProviderBuilder().build()
                    val signerInfo =
                        org.bouncycastle.cms.jcajce.JcaSignerInfoGeneratorBuilder(digestProvider)
                            .build(contentSigner, holder)
                    generator.addSignerInfoGenerator(signerInfo)
                    generator.addCertificates(org.bouncycastle.cert.jcajce.JcaCertStore(listOf(holder)))
                    val signed = generator.generate(
                        org.bouncycastle.cms.CMSProcessableByteArray(content.readBytes()),
                        false,
                    )
                    signed.encoded
                }

                val options = SignatureOptions()
                options.setPreferredSignatureSize(SignatureOptions.DEFAULT_SIGNATURE_SIZE * 2)
                doc.addSignature(signature, iface, options)
                outStream(ctx, dest).use { doc.saveIncremental(it) }
            }
            return "RSA-2048 / SHA-256 digital signature applied for \"$safeName\""
        } finally {
            runCatching { src.delete() }
            runCatching { stampedTmp?.delete() }
        }
    }
}
