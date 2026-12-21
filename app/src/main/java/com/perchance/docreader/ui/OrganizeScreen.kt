package com.perchance.docreader.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.RotateLeft
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.perchance.docreader.data.stemOf
import com.perchance.docreader.pdf.PageRef
import com.perchance.docreader.pdf.PdfDocumentHandle
import com.perchance.docreader.pdf.PdfOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

/** Spacious 2-column visual page organizer with stable keys, rotate, reorder, duplicate, insert & split. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OrganizeScreen(
    uri: String,
    name: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    DocumentGate(uri = uri, onAbort = onBack) { handle, password ->
        var pages by remember(handle) {
            mutableStateOf(List(handle.pageCount) { PageRef(id = "src_$it", sourceIndex = it, rotation = 0) })
        }
        var busy by remember { mutableStateOf<String?>(null) }
        var extractOpen by remember { mutableStateOf(false) }
        val pendingResult = remember { mutableStateOf<File?>(null) }
        var pendingTitle by remember { mutableStateOf("") }
        var pendingSuggested by remember { mutableStateOf("") }
        var pendingNote by remember { mutableStateOf<String?>(null) }

        val addImagesLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
            if (uris.isNotEmpty()) {
                val added = uris.map {
                    PageRef(id = UUID.randomUUID().toString(), sourceIndex = -2, rotation = 0, imageUri = it)
                }
                pages = pages + added
                scope.launch { snackbar.showSnackbar("Added ${added.size} image page${if (added.size == 1) "" else "s"}") }
            }
        }

        fun produce(title: String, suggested: String, note: String? = null, op: (Uri) -> Unit) {
            scope.launch {
                busy = "Building PDF…"
                val out = File.createTempFile("docreader_org_", ".pdf", context.cacheDir)
                val outcome = withContext(Dispatchers.IO) { runCatching { op(Uri.fromFile(out)) } }
                busy = null
                outcome.onSuccess {
                    if (out.length() > 0L) {
                        pendingTitle = title
                        pendingSuggested = suggested
                        pendingNote = note
                        pendingResult.value = out
                    } else {
                        out.delete()
                        snackbar.showSnackbar("Could not create the file")
                    }
                }.onFailure { err ->
                    out.delete()
                    snackbar.showSnackbar(err.message ?: "Operation failed")
                }
            }
        }

        val splitFolder = rememberPickFolder { dir ->
            scope.launch {
                busy = "Splitting pages…"
                val outcome = withContext(Dispatchers.IO) {
                    runCatching { PdfOps.splitToPages(context, Uri.parse(uri), password, dir, name) }
                }
                busy = null
                outcome.onSuccess { names ->
                    snackbar.showSnackbar("Split into ${names.size} PDF file${if (names.size == 1) "" else "s"}")
                }.onFailure { err ->
                    snackbar.showSnackbar(err.message ?: "Split failed")
                }
            }
        }

        fun move(from: Int, to: Int) {
            if (to !in pages.indices || from !in pages.indices) return
            val list = pages.toMutableList()
            val item = list.removeAt(from)
            list.add(to, item)
            pages = list
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    title = {
                        Column {
                            Text("Organize pages", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "${pages.size} page${if (pages.size == 1) "" else "s"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { extractOpen = true }) {
                            Icon(Icons.Rounded.ContentCut, contentDescription = "Extract pages")
                        }
                        IconButton(onClick = { splitFolder.launch(null) }) {
                            Icon(Icons.Rounded.FolderCopy, contentDescription = "Split into folder")
                        }
                        Button(
                            onClick = {
                                produce(
                                    title = "Organized PDF",
                                    suggested = "${stemOf(name)}_organized.pdf",
                                    note = "${pages.size} page${if (pages.size == 1) "" else "s"}",
                                ) { dest ->
                                    PdfOps.applyPageOps(context, Uri.parse(uri), pages, password, dest)
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Save")
                        }
                    },
                )
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        AssistChip(
                            onClick = {
                                pages = pages + PageRef(id = UUID.randomUUID().toString(), sourceIndex = -1)
                            },
                            label = { Text("Blank page") },
                            leadingIcon = { Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                        AssistChip(
                            onClick = { addImagesLauncher.launch("image/*") },
                            label = { Text("Add images") },
                            leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp)) },
                        )
                        Spacer(Modifier.weight(1f))
                        TextButton(onClick = { extractOpen = true }) { Text("Extract") }
                    }
                }
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    itemsIndexed(pages, key = { _, ref -> ref.id }) { i, ref ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            tonalElevation = 1.dp,
                        ) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(0.74f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color(0xFFECEEF3)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    when {
                                        ref.imageUri != null -> OrgImageThumb(
                                            uri = ref.imageUri,
                                            rotation = ref.rotation,
                                        )
                                        ref.sourceIndex < 0 -> Text(
                                            "Blank A4",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = Color(0xFF667085),
                                        )
                                        else -> OrgPageThumb(
                                            handle = handle,
                                            sourceIndex = ref.sourceIndex,
                                            rotation = ref.rotation,
                                        )
                                    }

                                    // Page number pill
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = Color(0xCC14161D),
                                        modifier = Modifier
                                            .align(Alignment.TopStart)
                                            .padding(6.dp),
                                    ) {
                                        Text(
                                            "${i + 1}",
                                            color = Color.White,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                        )
                                    }

                                    if (ref.rotation != 0) {
                                        val normRot = ((ref.rotation % 360) + 360) % 360
                                        if (normRot != 0) {
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp),
                                            ) {
                                                Text(
                                                    "$normRot°",
                                                    color = Color.White,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(Modifier.height(6.dp))
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                Spacer(Modifier.height(2.dp))

                                // Clean 2-row action bar (never overflows!)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    CardAction(Icons.Rounded.RotateLeft, "Rotate left") {
                                        pages = pages.toMutableList().also { it[i] = ref.copy(rotation = ref.rotation - 90) }
                                    }
                                    CardAction(Icons.Rounded.RotateRight, "Rotate right") {
                                        pages = pages.toMutableList().also { it[i] = ref.copy(rotation = ref.rotation + 90) }
                                    }
                                    CardAction(Icons.Rounded.ContentCopy, "Duplicate") {
                                        pages = pages.toMutableList().also {
                                            it.add(i + 1, ref.copy(id = UUID.randomUUID().toString()))
                                        }
                                    }
                                    CardAction(
                                        Icons.Rounded.DeleteOutline,
                                        "Delete",
                                        enabled = pages.size > 1,
                                        tint = if (pages.size > 1) MaterialTheme.colorScheme.error else null,
                                    ) {
                                        pages = pages.toMutableList().also { it.removeAt(i) }
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    IconButton(
                                        onClick = { move(i, i - 1) },
                                        enabled = i > 0,
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Move earlier", modifier = Modifier.size(18.dp))
                                    }
                                    Text(
                                        when {
                                            ref.imageUri != null -> "New image"
                                            ref.sourceIndex < 0 -> "Blank"
                                            else -> "Orig #${ref.sourceIndex + 1}"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    IconButton(
                                        onClick = { move(i, i + 1) },
                                        enabled = i < pages.lastIndex,
                                        modifier = Modifier.size(30.dp),
                                    ) {
                                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Move later", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                        }
                    }
                }
                BusyOverlay(busy)
            }
        }

        if (extractOpen) {
            ExtractPagesDialog(
                maxPage = handle.pageCount,
                onDismiss = { extractOpen = false },
                onExtract = { indices, label ->
                    extractOpen = false
                    produce(
                        title = "Extracted PDF",
                        suggested = "${stemOf(name)}_extracted.pdf",
                        note = "$label · ${indices.size} page${if (indices.size == 1) "" else "s"}",
                    ) { dest ->
                        PdfOps.extractSpecificPages(context, Uri.parse(uri), indices, password, dest)
                    }
                },
            )
        }

        pendingResult.value?.let { result ->
            ResultPreview(
                file = result,
                title = pendingTitle,
                suggestedName = pendingSuggested,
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
private fun OrgPageThumb(handle: PdfDocumentHandle, sourceIndex: Int, rotation: Int) {
    val bitmap by produceState<Bitmap?>(initialValue = null, handle, sourceIndex) {
        value = withContext(Dispatchers.IO) { handle.render(sourceIndex, 340) }
    }
    val bmp = bitmap
    if (bmp == null) {
        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
    } else {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Page ${sourceIndex + 1}",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .rotate(rotation.toFloat()),
        )
    }
}

@Composable
private fun OrgImageThumb(uri: Uri, rotation: Int) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
                var s = 1
                while (b.outWidth / s > 360 || b.outHeight / s > 360) s *= 2
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
                }
            }.getOrNull()
        }
    }
    val bmp = bitmap
    if (bmp == null) {
        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
    } else {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = "Inserted image",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .rotate(rotation.toFloat()),
        )
    }
}

@Composable
private fun CardAction(
    icon: ImageVector,
    description: String,
    enabled: Boolean = true,
    tint: Color? = null,
    onClick: () -> Unit,
) {
    IconButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier.size(34.dp),
    ) {
        Icon(
            icon,
            contentDescription = description,
            modifier = Modifier.size(18.dp),
            tint = tint ?: if (enabled) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
        )
    }
}

@Composable
fun ExtractPagesDialog(
    maxPage: Int,
    onDismiss: () -> Unit,
    onExtract: (List<Int>, String) -> Unit,
) {
    var mode by remember { mutableStateOf(0) } // 0=custom, 1=odd, 2=even
    var spec by remember { mutableStateOf("1-$maxPage") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text("Extract pages", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Document has $maxPage page${if (maxPage == 1) "" else "s"}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = mode == 0, onClick = { mode = 0; error = null }, label = { Text("Custom") })
                    FilterChip(selected = mode == 1, onClick = { mode = 1; error = null }, label = { Text("Odd") })
                    FilterChip(selected = mode == 2, onClick = { mode = 2; error = null }, label = { Text("Even") })
                }
                if (mode == 0) {
                    OutlinedTextField(
                        value = spec,
                        onValueChange = { spec = it; error = null },
                        label = { Text("e.g. 1, 3, 5-8") },
                        singleLine = true,
                        isError = error != null,
                        supportingText = if (error != null) {
                            { Text(error!!) }
                        } else null,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val indices = when (mode) {
                        1 -> (0 until maxPage).filter { it % 2 == 0 }
                        2 -> (0 until maxPage).filter { it % 2 == 1 }
                        else -> PdfOps.parsePageRanges(spec, maxPage)
                    }
                    if (indices.isEmpty()) {
                        error = "Enter valid page numbers between 1 and $maxPage"
                    } else {
                        val label = when (mode) {
                            1 -> "Odd pages"
                            2 -> "Even pages"
                            else -> "Pages $spec"
                        }
                        onExtract(indices, label)
                    }
                },
                shape = RoundedCornerShape(10.dp),
            ) { Text("Extract") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
