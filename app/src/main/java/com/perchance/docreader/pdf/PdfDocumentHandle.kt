package com.perchance.docreader.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.encryption.InvalidPasswordException
import java.io.Closeable
import java.io.File

/** Exception thrown when opening an encrypted PDF without the right password. */
class PdfPasswordException(val wrongPassword: Boolean, message: String) : Exception(message)

/**
 * Thread-safe wrapper around Android's built-in PdfRenderer with:
 * - Synchronization lock (PdfRenderer crashes if two pages render concurrently)
 * - Seekable temp-file fallback for non-seekable content:// providers
 * - Password decryption through PDFBox
 * - In-memory LRU bitmap cache for smooth scrolling & thumbnails
 */
class PdfDocumentHandle(context: Context, uri: Uri, password: String? = null) : Closeable {

    private val lock = Any()
    private var tempFile: File? = null
    private val descriptor: ParcelFileDescriptor
    private val renderer: PdfRenderer
    private val cache: LruCache<String, Bitmap>
    private val aspects = HashMap<Int, Float>()

    @Volatile
    private var closed = false

    val pageCount: Int

    init {
        val opened = openResources(context, uri, password)
        tempFile = opened.first
        descriptor = opened.second
        renderer = opened.third
        pageCount = renderer.pageCount

        val maxKb = (Runtime.getRuntime().maxMemory() / 1024L / 8L).toInt().coerceIn(8 * 1024, 64 * 1024)
        cache = object : LruCache<String, Bitmap>(maxKb) {
            override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    private fun openResources(
        context: Context,
        uri: Uri,
        password: String?,
    ): Triple<File?, ParcelFileDescriptor, PdfRenderer> {
        var tmp: File? = null
        var desc: ParcelFileDescriptor? = null
        try {
            if (!password.isNullOrEmpty()) {
                val decrypted = copyAndDecrypt(context, uri, password)
                tmp = decrypted
                val pfd = ParcelFileDescriptor.open(decrypted, ParcelFileDescriptor.MODE_READ_ONLY)
                desc = pfd
                return Triple(tmp, pfd, PdfRenderer(pfd))
            }

            // Fast path: try opening the URI's file descriptor directly.
            val direct = runCatching { context.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
            if (direct != null) {
                val directRenderer = runCatching { PdfRenderer(direct) }
                if (directRenderer.isSuccess) {
                    return Triple(null, direct, directRenderer.getOrThrow())
                }
                runCatching { direct.close() }
                val err = directRenderer.exceptionOrNull()
                if (err is SecurityException) {
                    throw PdfPasswordException(wrongPassword = false, "This PDF is password protected.")
                }
            }

            // Fallback: copy to a seekable private temp file (handles non-seekable streams).
            val copied = copyToCache(context, uri)
            tmp = copied
            if (isFileEncrypted(copied)) {
                copied.delete()
                tmp = null
                throw PdfPasswordException(wrongPassword = false, "This PDF is password protected.")
            }
            val pfd = ParcelFileDescriptor.open(copied, ParcelFileDescriptor.MODE_READ_ONLY)
            desc = pfd
            return Triple(tmp, pfd, PdfRenderer(pfd))
        } catch (t: Throwable) {
            runCatching { desc?.close() }
            runCatching { tmp?.delete() }
            if (t is PdfPasswordException) throw t
            if (t is SecurityException) {
                throw PdfPasswordException(wrongPassword = !password.isNullOrEmpty(), "Password required.")
            }
            throw t
        }
    }

    private fun copyToCache(context: Context, uri: Uri): File {
        val f = File.createTempFile("docreader_open_", ".pdf", context.cacheDir)
        try {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Could not read the document")
            stream.use { input -> f.outputStream().use { input.copyTo(it) } }
            return f
        } catch (t: Throwable) {
            f.delete()
            throw t
        }
    }

    private fun copyAndDecrypt(context: Context, uri: Uri, password: String): File {
        val src = copyToCache(context, uri)
        val decrypted = File.createTempFile("docreader_dec_", ".pdf", context.cacheDir)
        try {
            PDDocument.load(src, password).use { doc -> doc.save(decrypted) }
            return decrypted
        } catch (ipe: InvalidPasswordException) {
            decrypted.delete()
            throw PdfPasswordException(wrongPassword = true, "Incorrect password. Please try again.")
        } catch (t: Throwable) {
            decrypted.delete()
            throw t
        } finally {
            src.delete()
        }
    }

    private fun isFileEncrypted(file: File): Boolean = runCatching {
        PDDocument.load(file).use { it.isEncrypted }
    }.getOrElse { it is InvalidPasswordException }

    /** Page size in points (72 dpi). Thread-safe. */
    fun pageSize(index: Int): Pair<Int, Int>? = synchronized(lock) {
        if (closed || index < 0 || index >= pageCount) return null
        runCatching {
            renderer.openPage(index).use { it.width to it.height }
        }.getOrNull()
    }

    /** Height / width ratio of [index]'s page at its rendered orientation. Cached & thread-safe. */
    fun pageAspect(index: Int): Float = synchronized(lock) {
        aspects[index]?.let { return it }
        if (closed || index < 0 || index >= pageCount) return 1.4142f
        val ratio = runCatching {
            renderer.openPage(index).use { it.height.toFloat() / it.width.toFloat().coerceAtLeast(1f) }
        }.getOrDefault(1.4142f)
        aspects[index] = ratio
        ratio
    }

    /** Renders [index] scaled to [targetWidth] px wide. Thread-safe with LRU cache. */
    fun render(index: Int, targetWidth: Int, useCache: Boolean = true): Bitmap? {
        if (index < 0 || index >= pageCount) return null
        val width = targetWidth.coerceIn(64, 3000)
        val key = "$index@$width"
        if (useCache) {
            cache.get(key)?.let { cached ->
                if (!cached.isRecycled) return cached
            }
        }
        return synchronized(lock) {
            if (closed) return null
            if (useCache) {
                cache.get(key)?.let { cached ->
                    if (!cached.isRecycled) return cached
                }
            }
            runCatching {
                renderer.openPage(index).use { page ->
                    val height = (page.height * (width.toFloat() / page.width.coerceAtLeast(1))).toInt().coerceAtLeast(1)
                    val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    aspects[index] = page.height.toFloat() / page.width.toFloat().coerceAtLeast(1f)
                    if (useCache && width <= 2200) cache.put(key, bitmap)
                    bitmap
                }
            }.getOrNull()
        }
    }

    override fun close() {
        synchronized(lock) {
            if (closed) return
            closed = true
            runCatching { cache.evictAll() }
            runCatching { renderer.close() }
            runCatching { descriptor.close() }
            runCatching { tempFile?.delete() }
            tempFile = null
        }
    }
}
