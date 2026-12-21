package com.perchance.docreader.ui

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DriveFileRenameOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.perchance.docreader.data.formatSize
import com.perchance.docreader.pdf.PdfDocumentHandle
import com.perchance.docreader.ui.theme.BrandColors
import com.perchance.docreader.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/** Copies a private cache file out to a SAF destination Uri. */
fun copyFileTo(context: Context, src: File, dest: Uri): Boolean = runCatching {
    context.contentResolver.openOutputStream(dest)?.use { out ->
        src.inputStream().use { it.copyTo(out) }
    } != null
}.getOrDefault(false)

/** Shares a private file via FileProvider. */
fun shareFile(context: Context, file: File, mime: String, title: String): Boolean = runCatching {
    val uri = FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mime
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, title))
    true
}.getOrDefault(false)

/**
 * Full-screen preview shown before saving any generated PDF, image, or text export.
 * Features: editable filename, pinch/double-tap zoom, page scrubber, one-tap Save to Downloads
 * (API 29+), Save as… (SAF), Share, Open directly, and Discard.
 */
@Composable
fun ResultPreview(
    file: File,
    title: String,
    suggestedName: String,
    mime: String = "application/pdf",
    note: String? = null,
    onOpen: ((Uri, String) -> Unit)? = null,
    onSaved: (() -> Unit)? = null,
    onDiscard: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dark = LocalIsDarkTheme.current
    val snackbar = remember { SnackbarHostState() }
    val isPdf = mime == "application/pdf"
    val isImage = mime.startsWith("image/")

    var fileName by remember(suggestedName) { mutableStateOf(suggestedName) }
    var renameOpen by remember { mutableStateOf(false) }

    val handle by produceState<PdfDocumentHandle?>(initialValue = null, file, isPdf) {
        value = if (isPdf) {
            withContext(Dispatchers.IO) {
                runCatching { PdfDocumentHandle(context, Uri.fromFile(file)) }.getOrNull()
            }
        } else null
    }
    DisposableEffect(handle) {
        onDispose { handle?.close() }
    }

    var pageIndex by remember(file) { mutableStateOf(0) }
    val pageCount = (handle?.pageCount ?: 1).coerceAtLeast(1)
    val bitmap by produceState<Bitmap?>(initialValue = null, handle, pageIndex) {
        value = handle?.let { h -> withContext(Dispatchers.IO) { h.render(pageIndex, 1200) } }
    }
    val text by produceState<String?>(initialValue = null, file, isPdf, isImage) {
        value = if (isPdf || isImage) null else withContext(Dispatchers.IO) {
            runCatching { file.readText() }.getOrDefault("")
        }
    }
    val image by produceState<Bitmap?>(initialValue = null, file, isImage) {
        value = if (isImage) withContext(Dispatchers.IO) {
            runCatching { BitmapFactory.decodeFile(file.absolutePath) }.getOrNull()
        } else null
    }

    var savedUri by remember { mutableStateOf<Uri?>(null) }
    var savedLocationLabel by remember { mutableStateOf("the folder you chose") }

    val saveSaf = rememberCreateDocument(mime) { dest ->
        scope.launch {
            val ok = withContext(Dispatchers.IO) { copyFileTo(context, file, dest) }
            if (ok) {
                savedLocationLabel = "the folder you chose"
                savedUri = dest
                onSaved?.invoke()
            } else {
                snackbar.showSnackbar("Could not save the file")
            }
        }
    }

    fun quickSaveToDownloads() {
        scope.launch {
            val uri = withContext(Dispatchers.IO) {
                saveFileToDownloads(context, file, fileName.ifBlank { suggestedName }, mime)
            }
            if (uri != null) {
                savedLocationLabel = "Downloads/DocReader"
                savedUri = uri
                onSaved?.invoke()
            } else {
                saveSaf.launch(fileName.ifBlank { suggestedName })
            }
        }
    }

    var scale by remember(pageIndex, file) { mutableStateOf(1f) }
    var offset by remember(pageIndex, file) { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val next = (scale * zoomChange).coerceIn(1f, 4f)
        scale = next
        offset = if (next > 1.01f) offset + panChange else Offset.Zero
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 10.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                    )
                    Text(
                        fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
                IconButton(onClick = { renameOpen = true }) {
                    Icon(Icons.Rounded.DriveFileRenameOutline, contentDescription = "Rename file")
                }
                IconButton(onClick = onDiscard) {
                    Icon(Icons.Rounded.Close, contentDescription = "Discard")
                }
            }

            if (note != null) {
                Spacer(Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                ) {
                    Text(
                        note,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }

            Spacer(Modifier.height(10.dp))

            // Preview Stage
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (dark) Color(0xFF181B24) else Color(0xFFE4E6ED))
                    .pointerInput(pageIndex, file) {
                        detectTapGestures(
                            onDoubleTap = {
                                if (scale > 1.2f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.4f
                                }
                            },
                        )
                    }
                    .transformable(state = transformState, enabled = isPdf || isImage),
                contentAlignment = Alignment.Center,
            ) {
                when {
                    isImage -> {
                        val bmp = image
                        if (bmp == null) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        } else {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Image preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offset.x,
                                        translationY = offset.y,
                                    ),
                            )
                        }
                    }

                    isPdf -> {
                        val bmp = bitmap
                        if (bmp == null) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        } else {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Preview page ${pageIndex + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(10.dp)
                                    .graphicsLayer(
                                        scaleX = scale,
                                        scaleY = scale,
                                        translationX = offset.x,
                                        translationY = offset.y,
                                    ),
                            )
                        }
                    }

                    else -> {
                        val body = text
                        if (body == null) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        } else {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxSize().padding(10.dp),
                            ) {
                                Text(
                                    text = body.take(40_000).ifBlank { "(no readable text)" },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .verticalScroll(rememberScrollState())
                                        .padding(14.dp),
                                )
                            }
                        }
                    }
                }

                // Floating meta pill
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xBB14161D),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 12.dp),
                ) {
                    Text(
                        buildString {
                            if (isPdf) append("${pageIndex + 1} / $pageCount")
                            else if (isImage) append("Image")
                            else append("Text")
                            append("  ·  ")
                            append(formatSize(file.length()))
                        },
                        color = Color.White,
                        style = MaterialTheme.typography.labelMedium,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }

            // Multi-page scrubber
            if (isPdf && pageCount > 1) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = { pageIndex = (pageIndex - 1).coerceAtLeast(0) },
                        enabled = pageIndex > 0,
                    ) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous page")
                    }
                    Slider(
                        value = pageIndex.toFloat(),
                        onValueChange = { pageIndex = it.roundToInt().coerceIn(0, pageCount - 1) },
                        valueRange = 0f..(pageCount - 1).toFloat(),
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = { pageIndex = (pageIndex + 1).coerceAtMost(pageCount - 1) },
                        enabled = pageIndex < pageCount - 1,
                    ) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page")
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(Modifier.height(10.dp))

            // Primary action bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FilledTonalButton(
                    onClick = {
                        if (!shareFile(context, file, mime, title)) {
                            scope.launch { snackbar.showSnackbar("Could not share the file") }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Share")
                }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    FilledTonalButton(
                        onClick = { saveSaf.launch(fileName.ifBlank { suggestedName }) },
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("As…")
                    }
                    Button(
                        onClick = { quickSaveToDownloads() },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save", maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = { saveSaf.launch(fileName.ifBlank { suggestedName }) },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Save")
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (renameOpen) {
        var draft by remember(fileName) { mutableStateOf(fileName) }
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Rename file", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { draft = it },
                    label = { Text("File name") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = draft.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
                        if (cleaned.isNotEmpty()) fileName = cleaned
                        renameOpen = false
                    },
                    shape = RoundedCornerShape(10.dp),
                ) { Text("Apply") }
            },
            dismissButton = {
                TextButton(onClick = { renameOpen = false }) { Text("Cancel") }
            },
        )
    }

    savedUri?.let { dest ->
        AlertDialog(
            onDismissRequest = {
                savedUri = null
                onDiscard()
            },
            shape = RoundedCornerShape(22.dp),
            icon = {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(BrandColors.Emerald.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = BrandColors.Emerald)
                }
            },
            title = { Text("Saved successfully", fontWeight = FontWeight.SemiBold) },
            text = { Text("\"$fileName\" was saved to $savedLocationLabel.") },
            confirmButton = {
                Button(
                    onClick = {
                        savedUri = null
                        if (onOpen != null && isPdf) onOpen(dest, fileName) else onDiscard()
                    },
                    shape = RoundedCornerShape(10.dp),
                ) {
                    Text(if (onOpen != null && isPdf) "Open PDF" else "Done")
                }
            },
            dismissButton = if (onOpen != null && isPdf) {
                {
                    TextButton(onClick = { savedUri = null; onDiscard() }) { Text("Done") }
                }
            } else null,
        )
    }
}
