package com.perchance.docreader.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.SaveAs
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.perchance.docreader.data.AnnotationStore
import com.perchance.docreader.data.BookmarkStore
import com.perchance.docreader.data.RecentStore
import com.perchance.docreader.data.formatSize
import com.perchance.docreader.data.queryFileMeta
import com.perchance.docreader.data.stemOf
import com.perchance.docreader.pdf.ANNOTATION_COLORS
import com.perchance.docreader.pdf.PageNumberConfig
import com.perchance.docreader.pdf.PdfMetadata
import com.perchance.docreader.pdf.PdfOps
import com.perchance.docreader.pdf.WatermarkConfig
import com.perchance.docreader.pdf.label
import com.perchance.docreader.ui.theme.BrandColors
import com.perchance.docreader.ui.theme.tintSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Password-aware File Tools hub: wraps every single PDF operation with DocumentGate so encrypted
 * PDFs work reliably everywhere.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FileMenuScreen(
    uri: String,
    name: String,
    onBack: () -> Unit,
    onOpenReader: () -> Unit,
    onOpenAnnotate: () -> Unit,
    onOpenOrganize: () -> Unit,
    onOpenFillForm: () -> Unit,
    onOpenSign: () -> Unit,
) {
    val context = LocalContext.current
    val store = remember { RecentStore(context.applicationContext) }
    val annStore = remember { AnnotationStore(context.applicationContext) }
    val bookmarkStore = remember { BookmarkStore(context.applicationContext) }
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val documentUri = remember(uri) { Uri.parse(uri) }

    val (_, size) = remember(uri) { queryFileMeta(context, documentUri) }
    var starred by remember(uri) { mutableStateOf(store.get(uri)?.starred == true) }
    var busy by remember { mutableStateOf<String?>(null) }
    var infoText by remember { mutableStateOf<String?>(null) }
    var annotationsOpen by remember { mutableStateOf(false) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var metaInitial by remember { mutableStateOf(PdfMetadata()) }

    val pendingResult = remember { mutableStateOf<File?>(null) }
    var pendingTitle by remember { mutableStateOf("") }
    var pendingSuggested by remember { mutableStateOf("") }
    var pendingMime by remember { mutableStateOf("application/pdf") }
    var pendingNote by remember { mutableStateOf<String?>(null) }

    DocumentGate(uri = uri, onAbort = onBack) { handle, password ->
        fun produce(
            title: String,
            suggested: String,
            mime: String = "application/pdf",
            op: (Uri) -> String?,
        ) {
            scope.launch {
                busy = "Processing…"
                val ext = when (mime) {
                    "text/plain" -> ".txt"
                    "text/html" -> ".html"
                    "image/png" -> ".png"
                    else -> ".pdf"
                }
                val out = File.createTempFile("docreader_result_", ext, context.cacheDir)
                val outcome = withContext(Dispatchers.IO) { runCatching { op(Uri.fromFile(out)) } }
                busy = null
                outcome.onSuccess { note ->
                    if (out.length() > 0L) {
                        pendingTitle = title
                        pendingSuggested = suggested
                        pendingMime = mime
                        pendingNote = note
                        pendingResult.value = out
                    } else {
                        out.delete()
                        snackbar.showSnackbar("Operation produced an empty file")
                    }
                }.onFailure { err ->
                    out.delete()
                    snackbar.showSnackbar(err.message ?: "Operation failed")
                }
            }
        }

        val mergePick = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
            if (uris.isNotEmpty()) {
                val sources = listOf(documentUri) + uris
                produce("Merged PDF", "${stemOf(name)}_merged.pdf") { dest ->
                    PdfOps.merge(context, sources, password, dest)
                    "Merged ${sources.size} PDFs"
                }
            }
        }
        val imagePagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            if (uris.isNotEmpty()) {
                produce("PDF with images", "${stemOf(name)}_with_images.pdf") { dest ->
                    val added = PdfOps.insertImages(context, documentUri, password, uris, dest)
                    "Appended $added page${if (added == 1) "" else "s"}"
                }
            }
        }
        val folderPick = rememberPickFolder { dir ->
            scope.launch {
                busy = "Splitting pages…"
                val outcome = withContext(Dispatchers.IO) {
                    runCatching { PdfOps.splitToPages(context, documentUri, password, dir, name) }
                }
                busy = null
                outcome.onSuccess { written ->
                    snackbar.showSnackbar("Wrote ${written.size} PDF file${if (written.size == 1) "" else "s"}")
                }.onFailure { err ->
                    snackbar.showSnackbar(err.message ?: "Split failed")
                }
            }
        }
        val exportAllImagesPick = rememberPickFolder { dir ->
            scope.launch {
                busy = "Exporting images…"
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        PdfOps.exportImages(
                            ctx = context,
                            uri = documentUri,
                            overlays = annStore.list(uri),
                            password = password,
                            pages = emptyList(),
                            targetWidth = 1600,
                            dest = dir,
                            folder = true,
                            baseName = stemOf(name),
                        )
                    }
                }
                busy = null
                outcome.onSuccess { n -> snackbar.showSnackbar("Exported $n PNG images") }
                    .onFailure { err -> snackbar.showSnackbar(err.message ?: "Export failed") }
            }
        }

        fun shareDoc() {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, documentUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share document"))
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    title = { Text("Document tools", style = MaterialTheme.typography.titleMedium) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = {
                            store.toggleStar(uri)
                            starred = !starred
                        }) {
                            Icon(
                                if (starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                                contentDescription = "Star",
                                tint = if (starred) BrandColors.GoldStar else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                )
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    // Document hero card
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            PdfPreviewThumb(
                                uri = uri,
                                modifier = Modifier.width(56.dp).height(74.dp),
                            )
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 2,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "${handle.pageCount} page${if (handle.pageCount == 1) "" else "s"}  ·  ${formatSize(size)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                if (!password.isNullOrEmpty()) {
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        "Encrypted (unlocked)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandColors.Amber,
                                    )
                                }
                            }
                        }
                    }

                    // Quick pill actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        QuickPill(Icons.Rounded.Edit, "Annotate", BrandColors.Crimson, Modifier.weight(1f)) { onOpenAnnotate() }
                        QuickPill(Icons.Rounded.Share, "Share", BrandColors.Blue, Modifier.weight(1f)) { shareDoc() }
                        QuickPill(Icons.Rounded.Print, "Print", BrandColors.Teal, Modifier.weight(1f)) {
                            scope.launch {
                                runCatching { printPdf(context, documentUri, name, password) }
                                    .onFailure { snackbar.showSnackbar(it.message ?: "Print failed") }
                            }
                        }
                        QuickPill(Icons.Rounded.SaveAs, "Save copy", BrandColors.Indigo, Modifier.weight(1f)) {
                            produce("Copy of $name", "${stemOf(name)}_copy.pdf") { dest ->
                                if (!password.isNullOrEmpty()) {
                                    PdfOps.removePassword(context, documentUri, password, dest)
                                    "Decrypted copy"
                                } else {
                                    context.contentResolver.openInputStream(documentUri)?.use { input ->
                                        context.contentResolver.openOutputStream(dest)?.use { output -> input.copyTo(output) }
                                    }
                                    null
                                }
                            }
                        }
                    }

                    ToolGroupCard("Edit & Markup") {
                        ToolRowItem(Icons.Rounded.Draw, "Edit & Annotate", "Pen, highlight, text, shapes, whiteout, image", BrandColors.Crimson) { onOpenAnnotate() }
                        ToolRowItem(Icons.Rounded.Assignment, "Fill form", "Interactive AcroForm fields & flatten", BrandColors.Indigo) { onOpenFillForm() }
                        ToolRowItem(Icons.Rounded.EditNote, "Sign document", "Transparent signature & PKCS#7 cert", BrandColors.Violet) { onOpenSign() }
                        ToolRowItem(Icons.Rounded.BrandingWatermark, "Add watermark", "Diagonal or flat stamp on all pages", BrandColors.Blue) { dialog = "watermark" }
                        ToolRowItem(Icons.Rounded.FormatListNumbered, "Add page numbers", "Header or footer numbering", BrandColors.Teal) { dialog = "pagenums" }
                        ToolRowItem(Icons.Rounded.Comment, "Annotations", "${annStore.count(uri)} saved locally", BrandColors.Amber, showDivider = false) { annotationsOpen = true }
                    }

                    ToolGroupCard("Pages & Optimize") {
                        ToolRowItem(Icons.Rounded.GridView, "Organize pages", "Rotate, reorder, duplicate, insert, delete", BrandColors.Teal) { onOpenOrganize() }
                        ToolRowItem(Icons.Rounded.MergeType, "Merge with PDFs", "Combine more PDFs onto the end", BrandColors.Indigo) { mergePick.launch(arrayOf("application/pdf")) }
                        ToolRowItem(Icons.Rounded.AddPhotoAlternate, "Add image pages", "Append photos as new PDF pages", BrandColors.Emerald) { imagePagePicker.launch("image/*") }
                        ToolRowItem(Icons.Rounded.ContentCut, "Split / Extract", "Custom range, odd/even, or every page", BrandColors.Amber) { dialog = "split" }
                        ToolRowItem(Icons.Rounded.Compress, "Compress PDF", "Shrink size with 3 quality levels", BrandColors.Crimson, showDivider = false) { dialog = "compress" }
                    }

                    ToolGroupCard("Convert & Export") {
                        ToolRowItem(Icons.Rounded.Image, "Export all as PNG", "Save every page as an image", BrandColors.Emerald) { exportAllImagesPick.launch(null) }
                        ToolRowItem(Icons.Rounded.TextSnippet, "Export text (.txt)", "Extract plain readable text", BrandColors.Blue) {
                            produce("Extracted text", "${stemOf(name)}.txt", "text/plain") { dest ->
                                val chars = PdfOps.exportText(context, documentUri, password, dest, false)
                                "$chars characters"
                            }
                        }
                        ToolRowItem(Icons.Rounded.Bookmark, "Add bookmark", "Bookmark any page", BrandColors.GoldStar, showDivider = false) { dialog = "bookmark" }
                    }

                    ToolGroupCard("Security & Info") {
                        ToolRowItem(Icons.Rounded.Lock, "Protect PDF", "AES-128 password & permissions", BrandColors.Crimson) { dialog = "password" }
                        ToolRowItem(Icons.Rounded.LockOpen, "Unlock PDF", "Remove password protection", BrandColors.Emerald) {
                            produce("Unlocked PDF", "${stemOf(name)}_unlocked.pdf") { dest ->
                                PdfOps.removePassword(context, documentUri, password, dest)
                                "Password removed"
                            }
                        }
                        ToolRowItem(Icons.Rounded.Edit, "Edit metadata", "Title, author, subject & keywords", BrandColors.Indigo) {
                            scope.launch {
                                busy = "Reading metadata…"
                                metaInitial = withContext(Dispatchers.IO) {
                                    runCatching { PdfOps.readMetadata(context, documentUri, password) }.getOrDefault(PdfMetadata())
                                }
                                busy = null
                                dialog = "metadata"
                            }
                        }
                        ToolRowItem(Icons.Rounded.Info, "Document info", "Pages, version, producer & size", BrandColors.Slate, showDivider = false) {
                            scope.launch {
                                busy = "Reading info…"
                                val info = withContext(Dispatchers.IO) {
                                    runCatching { PdfOps.info(context, documentUri, password) }.getOrNull()
                                }
                                busy = null
                                infoText = info?.entries?.joinToString("\n") { "${it.key}: ${it.value}" }
                                    ?: "Could not read info"
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                }
                BusyOverlay(busy)
            }
        }

        // ---- dialogs ----
        when (dialog) {
            "split" -> ExtractPagesDialog(
                maxPage = handle.pageCount,
                onDismiss = { dialog = null },
                onExtract = { indices, label ->
                    dialog = null
                    produce("Extracted PDF", "${stemOf(name)}_pages.pdf") { dest ->
                        PdfOps.extractSpecificPages(context, documentUri, indices, password, dest)
                        "$label · ${indices.size} pages"
                    }
                },
            )

            "compress" -> CompressPdfDialog(
                onConfirm = { width, quality, label ->
                    dialog = null
                    produce("Compressed PDF", "${stemOf(name)}_compressed.pdf") { dest ->
                        val (before, after) = PdfOps.compress(context, documentUri, password, width, quality, dest)
                        val pct = if (before > 0L) ((before - after) * 100L / before).coerceAtLeast(0L) else 0L
                        "$label: ${formatSize(before)} → ${formatSize(after)} (−$pct%)"
                    }
                },
                onDismiss = { dialog = null },
            )

            "watermark" -> WatermarkDialog(
                onApply = { cfg ->
                    dialog = null
                    produce("Watermarked PDF", "${stemOf(name)}_watermarked.pdf") { dest ->
                        PdfOps.addWatermark(context, documentUri, password, cfg, dest)
                        "Watermark: \"${cfg.text}\""
                    }
                },
                onDismiss = { dialog = null },
            )

            "pagenums" -> PageNumbersDialog(
                onApply = { cfg ->
                    dialog = null
                    produce("Numbered PDF", "${stemOf(name)}_numbered.pdf") { dest ->
                        PdfOps.addPageNumbers(context, documentUri, password, cfg, dest)
                        "Added page numbers"
                    }
                },
                onDismiss = { dialog = null },
            )

            "metadata" -> MetadataDialog(
                initial = metaInitial,
                onSave = { updated ->
                    dialog = null
                    produce("Updated PDF", "${stemOf(name)}_meta.pdf") { dest ->
                        PdfOps.updateMetadata(context, documentUri, password, updated, dest)
                        "Metadata updated"
                    }
                },
                onDismiss = { dialog = null },
            )

            "password" -> ProtectPdfDialog(
                onSet = { pwd, allowPrint, allowCopy ->
                    dialog = null
                    produce("Protected PDF", "${stemOf(name)}_protected.pdf") { dest ->
                        PdfOps.setPassword(context, documentUri, password, pwd, pwd, dest, allowPrint, allowCopy)
                        "Protected with AES-128"
                    }
                },
                onDismiss = { dialog = null },
            )

            "bookmark" -> {
                var pageStr by remember { mutableStateOf("1") }
                AlertDialog(
                    onDismissRequest = { dialog = null },
                    shape = RoundedCornerShape(22.dp),
                    title = { Text("Add bookmark", fontWeight = FontWeight.SemiBold) },
                    text = {
                        OutlinedTextField(
                            value = pageStr,
                            onValueChange = { pageStr = it.filter(Char::isDigit) },
                            label = { Text("Page (1 – ${handle.pageCount})") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    confirmButton = {
                        Button(onClick = {
                            val p = (pageStr.toIntOrNull() ?: 1).coerceIn(1, handle.pageCount)
                            bookmarkStore.addOrUpdate(uri, p - 1, "Page $p")
                            dialog = null
                            scope.launch { snackbar.showSnackbar("Bookmarked page $p") }
                        }) { Text("Add") }
                    },
                    dismissButton = { TextButton(onClick = { dialog = null }) { Text("Cancel") } },
                )
            }
        }

        infoText?.let { text ->
            AlertDialog(
                onDismissRequest = { infoText = null },
                shape = RoundedCornerShape(22.dp),
                title = { Text("Document info", fontWeight = FontWeight.SemiBold) },
                text = { Text(text, style = MaterialTheme.typography.bodyMedium) },
                confirmButton = { TextButton(onClick = { infoText = null }) { Text("Close") } },
            )
        }

        if (annotationsOpen) {
            var overlays by remember(uri, annotationsOpen) { mutableStateOf(annStore.list(uri)) }
            AlertDialog(
                onDismissRequest = { annotationsOpen = false },
                shape = RoundedCornerShape(22.dp),
                title = { Text("Annotations (${overlays.size})", fontWeight = FontWeight.SemiBold) },
                text = {
                    if (overlays.isEmpty()) {
                        Text("No annotations yet. Tap Edit & Annotate to mark up this document.")
                    } else {
                        LazyColumn(modifier = Modifier.fillMaxWidth().height(300.dp)) {
                            items(overlays.size) { i ->
                                val o = overlays[i]
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(modifier = Modifier.size(14.dp).background(Color(o.color), CircleShape))
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(o.kind.label(), style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "Page ${o.page + 1}${if (o.text.isNotBlank()) " · ${o.text}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                    IconButton(onClick = {
                                        annStore.remove(uri, o.id)
                                        overlays = annStore.list(uri)
                                    }) {
                                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                                    }
                                }
                            }
                        }
                    }
                },
                confirmButton = { TextButton(onClick = { annotationsOpen = false }) { Text("Close") } },
            )
        }

        pendingResult.value?.let { result ->
            ResultPreview(
                file = result,
                title = pendingTitle,
                suggestedName = pendingSuggested,
                mime = pendingMime,
                note = pendingNote,
                onDiscard = {
                    runCatching { result.delete() }
                    pendingResult.value = null
                },
            )
        }
    }
}

@Composable
private fun QuickPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .background(tintSurface(accent), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun ToolGroupCard(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 4.dp),
        )
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column { content() }
        }
    }
}

@Composable
private fun ToolRowItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    showDivider: Boolean = true,
    onClick: () -> Unit,
) {
    Column(modifier = Modifier.clickable(onClick = onClick)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(tintSurface(accent), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Icon(
                Icons.Rounded.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 66.dp),
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

// ---- Reusable dialogs also called from HomeScreen Tools tab ----

@Composable
fun CompressPdfDialog(
    onConfirm: (targetWidth: Int, quality: Int, label: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val presets = listOf(
        Triple("High quality", "1800 px · JPEG 84 · crisp text", 1800 to 84),
        Triple("Balanced", "1400 px · JPEG 70 · recommended", 1400 to 70),
        Triple("Extreme", "900 px · JPEG 50 · smallest size", 900 to 50),
    )
    var selected by remember { mutableStateOf(1) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Compress PDF", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Preserves original page dimensions. Great for scans & photo-heavy files (note: text becomes rasterized).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                presets.forEachIndexed { idx, (label, sub, _) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(
                            1.dp,
                            if (selected == idx) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        ),
                        modifier = Modifier.fillMaxWidth().clickable { selected = idx },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = selected == idx, onClick = { selected = idx })
                            Column {
                                Text(label, style = MaterialTheme.typography.titleSmall)
                                Text(sub, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val (label, _, cfg) = presets[selected]
                onConfirm(cfg.first, cfg.second, label)
            }) { Text("Compress") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun WatermarkDialog(onApply: (WatermarkConfig) -> Unit, onDismiss: () -> Unit) {
    var text by remember { mutableStateOf("CONFIDENTIAL") }
    var color by remember { mutableStateOf(ANNOTATION_COLORS.first()) }
    var opacity by remember { mutableStateOf(0.22f) }
    var size by remember { mutableStateOf(46f) }
    var diagonal by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Add watermark", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Watermark text") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ANNOTATION_COLORS.take(6).forEach { c ->
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(Color(c))
                                .border(if (c == color) 3.dp else 1.dp, if (c == color) MaterialTheme.colorScheme.onSurface else Color.Transparent, CircleShape)
                                .clickable { color = c },
                        )
                    }
                }
                Column {
                    Text("Opacity: ${(opacity * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(value = opacity, onValueChange = { opacity = it }, valueRange = 0.08f..0.75f)
                }
                Column {
                    Text("Font size: ${size.roundToInt()} pt", style = MaterialTheme.typography.labelMedium)
                    Slider(value = size, onValueChange = { size = it }, valueRange = 18f..96f)
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                    Text("Diagonal angle", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = diagonal, onCheckedChange = { diagonal = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onApply(WatermarkConfig(text, color, opacity, size, diagonal)) },
                enabled = text.isNotBlank(),
            ) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun PageNumbersDialog(onApply: (PageNumberConfig) -> Unit, onDismiss: () -> Unit) {
    val formats = listOf("Page {n} of {total}", "{n} / {total}", "{n}")
    val positions = listOf("Bottom left", "Bottom center", "Bottom right", "Top center")
    var fmtIdx by remember { mutableStateOf(0) }
    var posIdx by remember { mutableStateOf(1) }
    var startStr by remember { mutableStateOf("1") }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Add page numbers", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Format", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    formats.forEachIndexed { idx, f ->
                        FilterChip(
                            selected = fmtIdx == idx,
                            onClick = { fmtIdx = idx },
                            label = { Text(f.replace("{n}", "1").replace("{total}", "5")) },
                        )
                    }
                }
                Text("Position", style = MaterialTheme.typography.labelMedium)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = posIdx == 0, onClick = { posIdx = 0 }, label = { Text(positions[0]) })
                        FilterChip(selected = posIdx == 1, onClick = { posIdx = 1 }, label = { Text(positions[1]) })
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        FilterChip(selected = posIdx == 2, onClick = { posIdx = 2 }, label = { Text(positions[2]) })
                        FilterChip(selected = posIdx == 3, onClick = { posIdx = 3 }, label = { Text(positions[3]) })
                    }
                }
                OutlinedTextField(
                    value = startStr,
                    onValueChange = { startStr = it.filter(Char::isDigit) },
                    label = { Text("Start numbering at") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(onClick = {
                onApply(
                    PageNumberConfig(
                        format = formats[fmtIdx],
                        position = posIdx,
                        startNumber = (startStr.toIntOrNull() ?: 1).coerceAtLeast(1),
                    ),
                )
            }) { Text("Apply") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun MetadataDialog(initial: PdfMetadata, onSave: (PdfMetadata) -> Unit, onDismiss: () -> Unit) {
    var title by remember(initial) { mutableStateOf(initial.title) }
    var author by remember(initial) { mutableStateOf(initial.author) }
    var subject by remember(initial) { mutableStateOf(initial.subject) }
    var keywords by remember(initial) { mutableStateOf(initial.keywords) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Edit metadata", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(title, { title = it }, label = { Text("Title") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(author, { author = it }, label = { Text("Author") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(subject, { subject = it }, label = { Text("Subject") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
                OutlinedTextField(keywords, { keywords = it }, label = { Text("Keywords") }, singleLine = true, shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(initial.copy(title = title.trim(), author = author.trim(), subject = subject.trim(), keywords = keywords.trim()))
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
fun ProtectPdfDialog(
    onSet: (password: String, allowPrint: Boolean, allowCopy: Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    var pwd by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var allowPrint by remember { mutableStateOf(true) }
    var allowCopy by remember { mutableStateOf(true) }
    val mismatch = confirm.isNotEmpty() && pwd != confirm

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Protect PDF", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Encrypts a copy using AES-128 standard protection.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pwd,
                    onValueChange = { pwd = it },
                    label = { Text("Password") },
                    singleLine = true,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = null)
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = confirm,
                    onValueChange = { confirm = it },
                    label = { Text("Confirm password") },
                    singleLine = true,
                    isError = mismatch,
                    supportingText = if (mismatch) {
                        { Text("Passwords do not match") }
                    } else null,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Allow printing", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = allowPrint, onCheckedChange = { allowPrint = it })
                }
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Allow copying text", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = allowCopy, onCheckedChange = { allowCopy = it })
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSet(pwd, allowPrint, allowCopy) },
                enabled = pwd.isNotBlank() && pwd == confirm,
            ) { Text("Protect") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
