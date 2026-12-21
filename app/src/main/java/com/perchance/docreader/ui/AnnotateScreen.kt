@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.perchance.docreader.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.AutoFixNormal
import androidx.compose.material.icons.rounded.BorderColor
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FormatStrikethrough
import androidx.compose.material.icons.rounded.FormatUnderlined
import androidx.compose.material.icons.rounded.HorizontalRule
import androidx.compose.material.icons.rounded.LayersClear
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Photo
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Redo
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.perchance.docreader.data.AnnotationStore
import com.perchance.docreader.data.stemOf
import com.perchance.docreader.pdf.ANNOTATION_COLORS
import com.perchance.docreader.pdf.AnnKind
import com.perchance.docreader.pdf.DEFAULT_ERASER_SIZE
import com.perchance.docreader.pdf.DEFAULT_STROKE_WIDTH
import com.perchance.docreader.pdf.DEFAULT_TEXT_SIZE
import com.perchance.docreader.pdf.MAX_ERASER_SIZE
import com.perchance.docreader.pdf.MAX_STROKE_WIDTH
import com.perchance.docreader.pdf.MAX_TEXT_SIZE
import com.perchance.docreader.pdf.MIN_ERASER_SIZE
import com.perchance.docreader.pdf.MIN_STROKE_WIDTH
import com.perchance.docreader.pdf.MIN_TEXT_SIZE
import com.perchance.docreader.pdf.Overlay
import com.perchance.docreader.pdf.PdfDocumentHandle
import com.perchance.docreader.pdf.PdfOps
import com.perchance.docreader.pdf.withTightBounds
import com.perchance.docreader.ui.theme.BrandColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class AnnTool(val label: String) {
    MOVE("Select"),
    PEN("Pen"),
    HIGHLIGHT("Highlight"),
    UNDERLINE("Underline"),
    STRIKEOUT("Strike"),
    TEXT("Text"),
    WHITEOUT("Whiteout"),
    RECT("Rect"),
    CIRCLE("Circle"),
    LINE("Line"),
    ARROW("Arrow"),
    ERASER("Eraser"),
}

private data class TextSpot(val x: Float, val y: Float)

private const val DEFAULT_NOTE_W = 0.42f
private const val DEFAULT_NOTE_H = 0.08f
private const val MIN_NOTE_W = 0.07f
private const val MIN_NOTE_H = 0.025f
private const val MAX_NOTE_ZOOM = 5f

private val StudioSurface = Color(0xFF171A22)
private val StudioChip = Color(0xFF252A36)
private val StudioCanvasBg = Color(0xFF101218)

/**
 * Pro PDF annotation & visual editor:
 * - 12 tools + Insert Image/Logo
 * - Full Undo/Redo history stack
 * - Accurate bounding boxes & segment hit-testing
 * - Expandable contextual toolbar (color, thickness, opacity, text size)
 * - Vector content-stream baking on export (renders cleanly in every PDF viewer)
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnotateScreen(
    uri: String,
    name: String,
    initialPage: Int,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    DocumentGate(uri = uri, onAbort = onBack) { handle, password ->
        val annStore = remember { AnnotationStore(context.applicationContext) }
        var overlays by remember(uri) { mutableStateOf(annStore.list(uri)) }
        var undoStack by remember(uri) { mutableStateOf<List<List<Overlay>>>(emptyList()) }
        var redoStack by remember(uri) { mutableStateOf<List<List<Overlay>>>(emptyList()) }

        val pagerState = rememberPagerState(
            initialPage = initialPage.coerceIn(0, (handle.pageCount - 1).coerceAtLeast(0)),
        ) { handle.pageCount }

        var tool by remember { mutableStateOf(AnnTool.PEN) }
        var color by remember { mutableStateOf(ANNOTATION_COLORS.first()) }
        var strokeWidth by remember { mutableStateOf(DEFAULT_STROKE_WIDTH) }
        var opacity by remember { mutableStateOf(1f) }
        var eraserSize by remember { mutableStateOf(DEFAULT_ERASER_SIZE) }
        var textSize by remember { mutableStateOf(DEFAULT_TEXT_SIZE) }
        var showOptions by remember { mutableStateOf(true) }

        var selectedId by remember { mutableStateOf<String?>(null) }
        var pageAspect by remember { mutableStateOf(0.72f) }
        var pendingText by remember { mutableStateOf<TextSpot?>(null) }
        var editing by remember { mutableStateOf<Overlay?>(null) }
        var clearDialogOpen by remember { mutableStateOf(false) }
        var moreMenuOpen by remember { mutableStateOf(false) }

        var busy by remember { mutableStateOf<String?>(null) }
        val pendingResult = remember { mutableStateOf<File?>(null) }
        val pendingImage = remember { mutableStateOf<File?>(null) }
        var notice by remember { mutableStateOf<String?>(null) }

        val page = pagerState.currentPage
        val selected = overlays.firstOrNull { it.id == selectedId }

        fun applyMutation(next: List<Overlay>, pushUndo: Boolean = true) {
            if (pushUndo) {
                undoStack = (undoStack + listOf(overlays)).takeLast(40)
                redoStack = emptyList()
            }
            overlays = next
            annStore.saveAll(uri, next)
        }

        fun undo() {
            if (undoStack.isEmpty()) return
            val prev = undoStack.last()
            redoStack = (redoStack + listOf(overlays)).takeLast(40)
            undoStack = undoStack.dropLast(1)
            overlays = prev
            selectedId = selectedId?.takeIf { id -> prev.any { it.id == id } }
            annStore.saveAll(uri, prev)
        }

        fun redo() {
            if (redoStack.isEmpty()) return
            val next = redoStack.last()
            undoStack = (undoStack + listOf(overlays)).takeLast(40)
            redoStack = redoStack.dropLast(1)
            overlays = next
            annStore.saveAll(uri, next)
        }

        fun commit(overlay: Overlay) {
            val clean = overlay.withTightBounds()
            applyMutation(overlays + clean)
        }

        fun updateOverlay(overlay: Overlay, pushUndo: Boolean = true) {
            val clean = overlay.withTightBounds()
            applyMutation(overlays.map { if (it.id == clean.id) clean else it }, pushUndo)
        }

        fun deleteOverlay(id: String) {
            if (overlays.none { it.id == id }) return
            applyMutation(overlays.filterNot { it.id == id })
            if (selectedId == id) selectedId = null
        }

        fun selectTool(next: AnnTool) {
            tool = next
            if (next == AnnTool.HIGHLIGHT) {
                if (color == ANNOTATION_COLORS.first() || color == 0xFF14161D || color == 0xFFFFFFFF) {
                    color = 0xFFFACC15 // yellow default for highlighter
                }
                opacity = 0.36f
            } else if (next == AnnTool.WHITEOUT) {
                color = 0xFFFFFFFF
                opacity = 1f
            } else if (opacity < 0.8f && next != AnnTool.HIGHLIGHT) {
                opacity = 1f
            }
        }

        // Image insertion launcher
        val insertImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { picked ->
            if (picked != null) {
                scope.launch {
                    busy = "Adding image…"
                    val savedFile = withContext(Dispatchers.IO) {
                        runCatching {
                            val dir = File(context.filesDir, "ann_images").apply { mkdirs() }
                            val dst = File(dir, "img_${System.currentTimeMillis()}.png")
                            val raw = context.contentResolver.openInputStream(picked)?.use {
                                BitmapFactory.decodeStream(it)
                            } ?: return@runCatching null
                            val maxDim = 1200f
                            val scale = minOf(1f, maxDim / maxOf(raw.width, raw.height).coerceAtLeast(1))
                            val resized = if (scale < 0.99f) {
                                Bitmap.createScaledBitmap(
                                    raw,
                                    (raw.width * scale).roundToInt().coerceAtLeast(1),
                                    (raw.height * scale).roundToInt().coerceAtLeast(1),
                                    true,
                                ).also { raw.recycle() }
                            } else raw
                            FileOutputStream(dst).use { out -> resized.compress(Bitmap.CompressFormat.PNG, 95, out) }
                            val aspect = resized.width.toFloat() / resized.height.toFloat().coerceAtLeast(1f)
                            resized.recycle()
                            dst to aspect
                        }.getOrNull()
                    }
                    busy = null
                    if (savedFile != null) {
                        val (file, imgAspect) = savedFile
                        val w = 0.36f
                        val h = (w * pageAspect / imgAspect.coerceAtLeast(0.1f)).coerceIn(0.08f, 0.55f)
                        val created = Overlay(
                            id = annStore.newId(),
                            page = page,
                            kind = AnnKind.IMAGE,
                            color = 0xFFFFFFFF,
                            width = 0.005f,
                            opacity = 1f,
                            left = (0.5f - w / 2f).coerceIn(0f, 1f - w),
                            top = (0.5f - h / 2f).coerceIn(0f, 1f - h),
                            right = (0.5f + w / 2f).coerceAtMost(1f),
                            bottom = (0.5f + h / 2f).coerceAtMost(1f),
                            imagePath = file.absolutePath,
                        )
                        commit(created)
                        selectedId = created.id
                        tool = AnnTool.MOVE
                    } else {
                        notice = "Could not load the selected image."
                    }
                }
            }
        }

        fun stepTextSize(factor: Float) {
            val target = selected?.takeIf { it.kind == AnnKind.TEXT }
            if (target == null) {
                textSize = (textSize * factor).coerceIn(MIN_TEXT_SIZE, MAX_TEXT_SIZE)
                return
            }
            val newFont = (target.fontSize * factor).coerceIn(MIN_TEXT_SIZE, MAX_TEXT_SIZE)
            val scale = newFont / target.fontSize.coerceAtLeast(0.0001f)
            val w = ((target.right - target.left) * scale).coerceIn(MIN_NOTE_W, 1f)
            val h = ((target.bottom - target.top) * scale).coerceIn(MIN_NOTE_H, 1f)
            val left = target.left.coerceIn(0f, (1f - w).coerceAtLeast(0f))
            val top = target.top.coerceIn(0f, (1f - h).coerceAtLeast(0f))
            textSize = newFont
            updateOverlay(target.copy(left = left, top = top, right = left + w, bottom = top + h, fontSize = newFont))
        }

        fun exportPdf() {
            scope.launch {
                busy = "Baking annotations into PDF…"
                val out = File.createTempFile("docreader_annotated_", ".pdf", context.cacheDir)
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        PdfOps.writeAnnotations(context, Uri.parse(uri), overlays, password, Uri.fromFile(out))
                    }
                }
                busy = null
                outcome.onSuccess {
                    if (out.length() > 0L) pendingResult.value = out
                    else {
                        out.delete()
                        notice = "Exported PDF was empty."
                    }
                }.onFailure { err ->
                    out.delete()
                    notice = err.message ?: "Could not export annotated PDF."
                }
            }
        }

        fun exportPageImage() {
            scope.launch {
                busy = "Rendering page ${page + 1}…"
                val out = File.createTempFile("docreader_page_", ".png", context.cacheDir)
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        val written = PdfOps.exportImages(
                            ctx = context,
                            uri = Uri.parse(uri),
                            overlays = overlays,
                            password = password,
                            pages = listOf(page),
                            targetWidth = 1800,
                            dest = Uri.fromFile(out),
                            folder = false,
                            baseName = stemOf(name),
                        )
                        if (written <= 0) error("Could not render page")
                    }
                }
                busy = null
                outcome.onSuccess {
                    if (out.length() > 0L) pendingImage.value = out
                }.onFailure { err ->
                    out.delete()
                    notice = err.message ?: "Could not export image."
                }
            }
        }

        Scaffold(
            containerColor = StudioCanvasBg,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = StudioSurface,
                        titleContentColor = Color.White,
                        navigationIconContentColor = Color.White,
                        actionIconContentColor = Color.White,
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (page > 0) scope.launch { pagerState.animateScrollToPage(page - 1) } },
                                enabled = page > 0,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Rounded.ChevronLeft, contentDescription = "Prev page", modifier = Modifier.size(20.dp))
                            }
                            Text(
                                "${page + 1} / ${handle.pageCount}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                            )
                            IconButton(
                                onClick = { if (page < handle.pageCount - 1) scope.launch { pagerState.animateScrollToPage(page + 1) } },
                                enabled = page < handle.pageCount - 1,
                                modifier = Modifier.size(30.dp),
                            ) {
                                Icon(Icons.Rounded.ChevronRight, contentDescription = "Next page", modifier = Modifier.size(20.dp))
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        IconButton(onClick = { undo() }, enabled = undoStack.isNotEmpty()) {
                            Icon(
                                Icons.Rounded.Undo,
                                contentDescription = "Undo",
                                tint = if (undoStack.isNotEmpty()) Color.White else Color(0x55FFFFFF),
                            )
                        }
                        IconButton(onClick = { redo() }, enabled = redoStack.isNotEmpty()) {
                            Icon(
                                Icons.Rounded.Redo,
                                contentDescription = "Redo",
                                tint = if (redoStack.isNotEmpty()) Color.White else Color(0x55FFFFFF),
                            )
                        }
                        Button(
                            onClick = { exportPdf() },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.height(34.dp),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save", fontSize = 12.sp)
                        }
                        Box {
                            IconButton(onClick = { moreMenuOpen = true }) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                            }
                            DropdownMenu(expanded = moreMenuOpen, onDismissRequest = { moreMenuOpen = false }) {
                                DropdownMenuItem(
                                    text = { Text("Insert image / logo") },
                                    leadingIcon = { Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null) },
                                    onClick = { moreMenuOpen = false; insertImagePicker.launch("image/*") },
                                )
                                DropdownMenuItem(
                                    text = { Text("Export page as PNG") },
                                    leadingIcon = { Icon(Icons.Rounded.Photo, contentDescription = null) },
                                    onClick = { moreMenuOpen = false; exportPageImage() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Clear annotations…") },
                                    leadingIcon = { Icon(Icons.Rounded.LayersClear, contentDescription = null) },
                                    onClick = { moreMenuOpen = false; clearDialogOpen = true },
                                )
                            }
                        }
                    },
                )
            },
            bottomBar = {
                Surface(
                    color = StudioSurface,
                    border = BorderStroke(1.dp, Color(0xFF282D3B)),
                ) {
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                        // Selected overlay quick delete/edit bar
                        AnimatedVisibility(visible = selected != null) {
                            val sel = selected
                            if (sel != null) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        if (sel.kind == AnnKind.TEXT) "Selected note" else "Selected item",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF93C5FD),
                                    )
                                    Spacer(Modifier.weight(1f))
                                    if (sel.kind == AnnKind.TEXT) {
                                        MiniPill("Edit") { editing = sel }
                                    }
                                    MiniPill("Delete", tint = Color(0xFFFF6B6B)) { deleteOverlay(sel.id) }
                                }
                            }
                        }

                        // Expandable contextual controls (color, thickness, opacity, text size)
                        AnimatedVisibility(visible = showOptions) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                if (tool != AnnTool.ERASER) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState())
                                            .padding(horizontal = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ANNOTATION_COLORS.forEach { c ->
                                            val sel = c == color
                                            Box(
                                                modifier = Modifier
                                                    .size(if (sel) 30.dp else 26.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(c))
                                                    .border(
                                                        width = if (sel) 2.5.dp else 1.dp,
                                                        color = if (sel) Color(0xFF60A5FA) else Color(0x44FFFFFF),
                                                        shape = CircleShape,
                                                    )
                                                    .clickable {
                                                        color = c
                                                        selected?.let { updateOverlay(it.copy(color = c)) }
                                                    },
                                            )
                                        }
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    when (tool) {
                                        AnnTool.TEXT -> {
                                            Text("Text", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                                            MiniPill("A−") { stepTextSize(1f / 1.2f) }
                                            MiniPill("A+") { stepTextSize(1.2f) }
                                            MiniPill("Reset") {
                                                textSize = DEFAULT_TEXT_SIZE
                                                selected?.takeIf { it.kind == AnnKind.TEXT }?.let {
                                                    updateOverlay(it.copy(fontSize = DEFAULT_TEXT_SIZE))
                                                }
                                            }
                                            Spacer(Modifier.weight(1f))
                                            val curSz = selected?.takeIf { it.kind == AnnKind.TEXT }?.fontSize ?: textSize
                                            Text("${(curSz / DEFAULT_TEXT_SIZE * 100).roundToInt()}%", color = Color(0xFF93C5FD), fontSize = 11.sp)
                                        }
                                        AnnTool.ERASER -> {
                                            Text("Eraser", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                                            Slider(
                                                value = eraserSize,
                                                onValueChange = { eraserSize = it },
                                                valueRange = MIN_ERASER_SIZE..MAX_ERASER_SIZE,
                                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = BrandColors.CrimsonBright),
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text("${(eraserSize / DEFAULT_ERASER_SIZE * 100).roundToInt()}%", color = Color(0xFF93C5FD), fontSize = 11.sp)
                                        }
                                        AnnTool.WHITEOUT, AnnTool.MOVE -> {
                                            Text("Opacity", color = Color(0xCCFFFFFF), fontSize = 11.sp)
                                            Slider(
                                                value = selected?.opacity ?: opacity,
                                                onValueChange = { v ->
                                                    opacity = v
                                                    selected?.let { updateOverlay(it.copy(opacity = v), pushUndo = false) }
                                                },
                                                valueRange = 0.2f..1f,
                                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = BrandColors.CrimsonBright),
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text("${((selected?.opacity ?: opacity) * 100).roundToInt()}%", color = Color(0xFF93C5FD), fontSize = 11.sp)
                                        }
                                        else -> {
                                            // Live stroke preview dot
                                            Box(
                                                modifier = Modifier.size(26.dp),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                val dot = (strokeWidth * 650f).coerceIn(4f, 22f).dp
                                                Box(
                                                    modifier = Modifier
                                                        .size(dot)
                                                        .clip(CircleShape)
                                                        .background(Color(color).copy(alpha = opacity)),
                                                )
                                            }
                                            Slider(
                                                value = strokeWidth,
                                                onValueChange = { strokeWidth = it },
                                                valueRange = MIN_STROKE_WIDTH..MAX_STROKE_WIDTH,
                                                colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = BrandColors.CrimsonBright),
                                                modifier = Modifier.weight(1f),
                                            )
                                            Text("${(strokeWidth / DEFAULT_STROKE_WIDTH * 100).roundToInt()}%", color = Color(0xFF93C5FD), fontSize = 11.sp)
                                        }
                                    }
                                }
                            }
                        }

                        // Compact primary tool strip
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            IconButton(
                                onClick = { showOptions = !showOptions },
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (showOptions) Color(0xFF334155) else StudioChip),
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Toggle options", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                            AnnTool.entries.forEach { t ->
                                ToolChip(t, t == tool) { selectTool(t) }
                            }
                            ToolChipIcon(Icons.Rounded.AddPhotoAlternate, "Image") {
                                insertImagePicker.launch("image/*")
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                    userScrollEnabled = tool == AnnTool.MOVE,
                ) { pageIndex ->
                    AnnotatedPage(
                        handle = handle,
                        pageIndex = pageIndex,
                        overlays = overlays.filter { it.page == pageIndex },
                        tool = tool,
                        color = color,
                        width = strokeWidth,
                        opacity = if (tool == AnnTool.HIGHLIGHT) opacity.coerceIn(0.15f, 0.7f) else opacity,
                        eraser = eraserSize,
                        selectedId = selectedId,
                        onSelect = { selectedId = it },
                        onCommit = { commit(it) },
                        onUpdate = { updateOverlay(it) },
                        onEraseBatch = { ids ->
                            if (ids.isNotEmpty()) {
                                applyMutation(overlays.filterNot { it.id in ids })
                                if (selectedId in ids) selectedId = null
                            }
                        },
                        onTapText = { pendingText = it },
                        onEditText = { editing = it },
                        onAspect = { if (abs(pageAspect - it) > 0.001f) pageAspect = it },
                    )
                }
                BusyOverlay(busy)
            }
        }

        // Add note dialog
        pendingText?.let { spot ->
            NoteEditorDialog(
                title = "Add text",
                initial = "",
                onSave = { text ->
                    if (text.isNotBlank()) {
                        val w = DEFAULT_NOTE_W
                        val h = noteHeightFor(text, w, textSize, pageAspect).coerceAtLeast(DEFAULT_NOTE_H)
                        val x = spot.x.coerceIn(0f, (1f - w).coerceAtLeast(0f))
                        val y = spot.y.coerceIn(0f, (1f - h).coerceAtLeast(0f))
                        val created = Overlay(
                            id = annStore.newId(),
                            page = page,
                            kind = AnnKind.TEXT,
                            color = color,
                            width = strokeWidth,
                            opacity = opacity,
                            left = x,
                            top = y,
                            right = x + w,
                            bottom = y + h,
                            text = text,
                            fontSize = textSize,
                        )
                        commit(created)
                        selectedId = created.id
                    }
                    pendingText = null
                },
                onDismiss = { pendingText = null },
            )
        }

        // Edit note dialog
        editing?.let { note ->
            val freshest = overlays.firstOrNull { it.id == note.id } ?: note
            NoteEditorDialog(
                title = "Edit text",
                initial = freshest.text,
                onSave = { text ->
                    if (text.isBlank()) {
                        deleteOverlay(freshest.id)
                    } else {
                        val h = noteHeightFor(text, freshest.right - freshest.left, freshest.fontSize, pageAspect)
                            .coerceAtLeast(freshest.bottom - freshest.top)
                        updateOverlay(freshest.copy(text = text, bottom = (freshest.top + h).coerceAtMost(1f)))
                        selectedId = freshest.id
                    }
                    editing = null
                },
                onDelete = {
                    deleteOverlay(freshest.id)
                    editing = null
                },
                onDismiss = { editing = null },
            )
        }

        // Safe clear confirmation dialog
        if (clearDialogOpen) {
            AlertDialog(
                onDismissRequest = { clearDialogOpen = false },
                shape = RoundedCornerShape(22.dp),
                icon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                title = { Text("Clear annotations?", fontWeight = FontWeight.SemiBold) },
                text = { Text("Choose whether to remove annotations on page ${page + 1} only or across the entire document.") },
                confirmButton = {
                    Button(onClick = {
                        applyMutation(overlays.filterNot { it.page == page })
                        selectedId = null
                        clearDialogOpen = false
                    }) { Text("This page") }
                },
                dismissButton = {
                    Row {
                        TextButton(onClick = {
                            applyMutation(emptyList())
                            selectedId = null
                            clearDialogOpen = false
                        }) { Text("All pages", color = MaterialTheme.colorScheme.error) }
                        TextButton(onClick = { clearDialogOpen = false }) { Text("Cancel") }
                    }
                },
            )
        }

        pendingResult.value?.let { result ->
            ResultPreview(
                file = result,
                title = "Annotated PDF",
                suggestedName = "${stemOf(name)}_edited.pdf",
                note = "${overlays.size} annotation${if (overlays.size == 1) "" else "s"} baked in",
                onSaved = {
                    applyMutation(emptyList(), pushUndo = false)
                    selectedId = null
                },
                onDiscard = {
                    runCatching { result.delete() }
                    pendingResult.value = null
                },
            )
        }

        pendingImage.value?.let { result ->
            ResultPreview(
                file = result,
                title = "Page image",
                suggestedName = "${stemOf(name)}_page${page + 1}.png",
                mime = "image/png",
                note = "Page ${page + 1} of ${handle.pageCount} · edits included",
                onDiscard = {
                    runCatching { result.delete() }
                    pendingImage.value = null
                },
            )
        }

        notice?.let { message ->
            AlertDialog(
                onDismissRequest = { notice = null },
                shape = RoundedCornerShape(20.dp),
                title = { Text("Notice", fontWeight = FontWeight.SemiBold) },
                text = { Text(message) },
                confirmButton = { TextButton(onClick = { notice = null }) { Text("OK") } },
            )
        }
    }
}

@Composable
private fun NoteEditorDialog(
    title: String,
    initial: String,
    onSave: (String) -> Unit,
    onDelete: (() -> Unit)? = null,
    onDismiss: () -> Unit,
) {
    var text by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(22.dp),
        title = { Text(title, fontWeight = FontWeight.SemiBold) },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                label = { Text("Note text") },
                minLines = 2,
                maxLines = 6,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            Button(onClick = { onSave(text) }, shape = RoundedCornerShape(10.dp)) { Text("Save") }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                }
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        },
    )
}

@Composable
private fun AnnotatedPage(
    handle: PdfDocumentHandle,
    pageIndex: Int,
    overlays: List<Overlay>,
    tool: AnnTool,
    color: Long,
    width: Float,
    opacity: Float,
    eraser: Float,
    selectedId: String?,
    onSelect: (String?) -> Unit,
    onCommit: (Overlay) -> Unit,
    onUpdate: (Overlay) -> Unit,
    onEraseBatch: (Set<String>) -> Unit,
    onTapText: (TextSpot) -> Unit,
    onEditText: (Overlay) -> Unit,
    onAspect: (Float) -> Unit,
) {
    val density = LocalDensity.current
    val bitmap by produceState<Bitmap?>(initialValue = null, handle, pageIndex) {
        value = withContext(Dispatchers.IO) { handle.render(pageIndex, 1600) }
    }
    var draft by remember(pageIndex) { mutableStateOf<Overlay?>(null) }
    var ghost by remember(pageIndex) { mutableStateOf<Overlay?>(null) }
    var zoom by remember(pageIndex) { mutableStateOf(1f) }
    var pan by remember(pageIndex) { mutableStateOf(Offset.Zero) }
    var viewport by remember(pageIndex) { mutableStateOf(IntSize.Zero) }

    val currentOverlays by rememberUpdatedState(overlays)
    val currentSelectedId by rememberUpdatedState(selectedId)
    val currentTool by rememberUpdatedState(tool)
    val currentColor by rememberUpdatedState(color)
    val currentWidth by rememberUpdatedState(width)
    val currentOpacity by rememberUpdatedState(opacity)
    val currentEraser by rememberUpdatedState(eraser)
    val currentOnEraseBatch by rememberUpdatedState(onEraseBatch)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .onSizeChanged { viewport = it },
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        val aspect = if (bmp != null && bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 0.72f
        val vW = viewport.width.toFloat()
        val vH = viewport.height.toFloat()
        val baseW = if (vW > 1f && vH > 1f) minOf(vW, vH * aspect) else 1f
        val baseH = (baseW / aspect).coerceAtLeast(1f)
        val pageW = baseW * zoom
        val pageH = baseH * zoom

        LaunchedEffect(aspect) { onAspect(aspect) }

        if (bmp == null) {
            CircularProgressIndicator(color = Color.White)
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset { androidx.compose.ui.unit.IntOffset(pan.x.roundToInt(), pan.y.roundToInt()) }
                    .requiredSize(with(density) { pageW.toDp() }, with(density) { pageH.toDp() })
                    .background(Color.White)
                    .pointerInput(pageIndex, aspect, viewport) {
                        val pageWpx = size.width.toFloat().coerceAtLeast(1f)
                        val pageHpx = size.height.toFloat().coerceAtLeast(1f)
                        val normX = { x: Float -> (x / pageWpx).coerceIn(0f, 1f) }
                        val normY = { y: Float -> (y / pageHpx).coerceIn(0f, 1f) }
                        val handleTolX = 64f / pageWpx
                        val handleTolY = 64f / pageHpx

                        fun clampPan(candidate: Offset, z: Float): Offset {
                            val pw = baseW * z
                            val ph = baseH * z
                            val x = if (pw <= vW + 0.5f) 0f else candidate.x.coerceIn((vW - pw) / 2f, (pw - vW) / 2f)
                            val y = if (ph <= vH + 0.5f) 0f else candidate.y.coerceIn((vH - ph) / 2f, (ph - vH) / 2f)
                            return Offset(x, y)
                        }

                        fun zoomTo(target: Float, focal: Offset) {
                            val z0 = zoom
                            val z1 = target.coerceIn(1f, MAX_NOTE_ZOOM)
                            if (abs(z1 - z0) < 0.0001f) return
                            val p0 = pan
                            pan = clampPan(
                                Offset(
                                    p0.x + (z1 - z0) * (baseW / 2f - focal.x / z0),
                                    p0.y + (z1 - z0) * (baseH / 2f - focal.y / z0),
                                ),
                                z1,
                            )
                            zoom = z1
                        }

                        fun findErasedIds(nx: Float, ny: Float): Set<String> {
                            val r = currentEraser
                            val ry = r * (pageWpx / pageHpx)
                            return currentOverlays.filter { o ->
                                when (o.kind) {
                                    AnnKind.PEN -> hitPenStroke(o, nx, ny, maxOf(r, o.width))
                                    AnnKind.LINE, AnnKind.ARROW -> hitLineSegment(o, nx, ny, maxOf(r, o.width))
                                    else -> nx >= o.left - r && nx <= o.right + r && ny >= o.top - ry && ny <= o.bottom + ry
                                }
                            }.map { it.id }.toSet()
                        }

                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            val startPos = down.position
                            val downX = normX(startPos.x)
                            val downY = normY(startPos.y)
                            var last = startPos
                            var multi = false
                            var moved = false
                            var changed = false
                            var transformed = false

                            val erasing = currentTool == AnnTool.ERASER
                            val selObj = currentOverlays.firstOrNull { it.id == currentSelectedId }
                            val resizable = selObj != null && (
                                selObj.kind == AnnKind.TEXT ||
                                    selObj.kind == AnnKind.IMAGE ||
                                    selObj.kind == AnnKind.WHITEOUT ||
                                    selObj.kind == AnnKind.RECT ||
                                    selObj.kind == AnnKind.CIRCLE
                                )
                            val onHandle = !erasing && resizable && selObj != null &&
                                downX >= selObj.right - handleTolX &&
                                downY >= selObj.bottom - handleTolY
                            var resizing = onHandle
                            val downNote = if (erasing) null else hitNote(currentOverlays, downX, downY)
                            var moving: Overlay? = when {
                                erasing -> null
                                onHandle -> selObj
                                downNote != null && (
                                    currentTool == AnnTool.MOVE ||
                                        currentTool == AnnTool.TEXT ||
                                        downNote.id == currentSelectedId
                                    ) -> downNote
                                currentTool == AnnTool.MOVE -> hitAnyShape(currentOverlays, downX, downY)
                                else -> null
                            }
                            if (moving != null && !onHandle) onSelect(moving.id)

                            val erasedSet = mutableSetOf<String>()
                            if (erasing) erasedSet.addAll(findErasedIds(downX, downY))
                            var sketch: Overlay? = null

                            while (true) {
                                val event = awaitPointerEvent()
                                val pressed = event.changes.filter { it.pressed }
                                if (pressed.isEmpty()) {
                                    event.changes.forEach { it.consume() }
                                    break
                                }
                                if (pressed.size >= 2) {
                                    if (!transformed) {
                                        transformed = true
                                        moving = null
                                        resizing = false
                                        sketch = null
                                        draft = null
                                        ghost = null
                                        erasedSet.clear()
                                    }
                                    multi = true
                                    val zoomChange = event.calculateZoom()
                                    val panDelta = event.calculatePan()
                                    val focal = event.calculateCentroid(useCurrent = true)
                                    if (zoomChange != 1f) {
                                        zoomTo(zoom * zoomChange, focal)
                                    } else if (panDelta != Offset.Zero) {
                                        pan = clampPan(pan + panDelta, zoom)
                                    }
                                    last = pressed.first().position
                                    event.changes.forEach { it.consume() }
                                    continue
                                }

                                val change = pressed.firstOrNull { it.id == down.id } ?: pressed.first()
                                if (multi) {
                                    multi = false
                                    last = change.position
                                }
                                if (erasing) {
                                    erasedSet.addAll(findErasedIds(normX(change.position.x), normY(change.position.y)))
                                    last = change.position
                                    change.consume()
                                    continue
                                }
                                val dx = change.position.x - last.x
                                val dy = change.position.y - last.y
                                if (abs(dx) + abs(dy) > 2f) moved = true

                                val live = moving
                                if (live != null) {
                                    if (moved) {
                                        val next = if (resizing) {
                                            resizeOverlay(live, normX(change.position.x), normY(change.position.y))
                                        } else {
                                            translateOverlay(live, dx / pageWpx, dy / pageHpx)
                                        }
                                        moving = next
                                        ghost = next
                                        changed = true
                                    }
                                } else if (moved && currentTool != AnnTool.MOVE && currentTool != AnnTool.TEXT) {
                                    val cx = normX(change.position.x)
                                    val cy = normY(change.position.y)
                                    val sx = normX(startPos.x)
                                    val sy = normY(startPos.y)
                                    val kind = toolToKind(currentTool)
                                    val fresh = sketch
                                    sketch = if (fresh == null) {
                                        Overlay(
                                            id = "draft_${draftSeq++}",
                                            page = pageIndex,
                                            kind = kind,
                                            color = currentColor,
                                            width = currentWidth,
                                            opacity = currentOpacity,
                                            left = minOf(sx, cx),
                                            top = minOf(sy, cy),
                                            right = maxOf(sx, cx),
                                            bottom = maxOf(sy, cy),
                                            points = if (kind == AnnKind.PEN || kind == AnnKind.LINE || kind == AnnKind.ARROW) {
                                                listOf(sx, sy, cx, cy)
                                            } else emptyList(),
                                        )
                                    } else when (fresh.kind) {
                                        AnnKind.PEN -> fresh.copy(points = fresh.points + listOf(cx, cy)).withTightBounds()
                                        AnnKind.LINE, AnnKind.ARROW -> fresh.copy(
                                            left = minOf(sx, cx),
                                            top = minOf(sy, cy),
                                            right = maxOf(sx, cx),
                                            bottom = maxOf(sy, cy),
                                            points = listOf(sx, sy, cx, cy),
                                        )
                                        else -> fresh.copy(
                                            left = minOf(sx, cx),
                                            top = minOf(sy, cy),
                                            right = maxOf(sx, cx),
                                            bottom = maxOf(sy, cy),
                                        )
                                    }
                                    draft = sketch
                                }

                                last = change.position
                                change.consume()
                            }

                            val finished = moving
                            if (!transformed) {
                                if (erasing) {
                                    if (erasedSet.isNotEmpty()) currentOnEraseBatch(erasedSet)
                                } else if (finished != null) {
                                    if (changed) onUpdate(finished)
                                    else if (finished.kind == AnnKind.TEXT) onEditText(finished)
                                } else if (sketch != null) {
                                    if (isValidOverlay(sketch!!)) onCommit(sketch!!)
                                } else if (!moved && currentTool == AnnTool.TEXT) {
                                    onTapText(TextSpot(downX, downY))
                                } else if (!moved && downNote != null) {
                                    onSelect(downNote.id)
                                } else if (!moved && currentTool == AnnTool.MOVE) {
                                    onSelect(null)
                                }
                            }
                            draft = null
                            ghost = null
                        }
                    },
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Page ${pageIndex + 1}",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )

                val nonText = overlays.filter { it.kind != AnnKind.TEXT }.map { o ->
                    if (ghost?.id == o.id) ghost!! else o
                } + listOfNotNull(draft?.takeIf { it.kind != AnnKind.TEXT })
                AnnotationLayer(
                    overlays = nonText,
                    activeId = ghost?.id ?: draft?.id ?: selectedId,
                )

                overlays.filter { it.kind == AnnKind.TEXT }.forEach { note ->
                    val shown = if (ghost?.id == note.id) ghost!! else note
                    TextNoteVisual(
                        note = shown,
                        pageWidthPx = pageW,
                        pageHeightPx = pageH,
                        selected = shown.id == selectedId,
                    )
                }
            }

            // Zoom reset badge
            if (zoom > 1.01f) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(0xCC14161D),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                        .clickable { zoom = 1f; pan = Offset.Zero },
                ) {
                    Text(
                        "${(zoom * 100).roundToInt()}% · Reset",
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun TextNoteVisual(
    note: Overlay,
    pageWidthPx: Float,
    pageHeightPx: Float,
    selected: Boolean,
) {
    val density = LocalDensity.current
    val widthNorm = (note.right - note.left).coerceAtLeast(MIN_NOTE_W)
    val heightNorm = (note.bottom - note.top).coerceAtLeast(MIN_NOTE_H)
    val boxWidth = (widthNorm * pageWidthPx).coerceAtLeast(28f)
    val boxHeight = (heightNorm * pageHeightPx).coerceAtLeast(22f)
    val fontSp = with(density) { (note.fontSize * pageHeightPx).coerceAtLeast(6f).toSp() }.value.coerceIn(7f, 160f).sp

    Box(
        modifier = Modifier
            .offset(
                x = with(density) { (note.left * pageWidthPx).toDp() },
                y = with(density) { (note.top * pageHeightPx).toDp() },
            )
            .size(
                width = with(density) { boxWidth.toDp() },
                height = with(density) { boxHeight.toDp() },
            )
            .then(
                if (selected) {
                    Modifier
                        .background(Color(0x142563EB), RoundedCornerShape(4.dp))
                        .border(1.5.dp, Color(0xFF2563EB), RoundedCornerShape(4.dp))
                } else Modifier,
            )
            .padding(horizontal = 3.dp, vertical = 1.dp),
    ) {
        Text(
            text = note.text.ifBlank { "Note" },
            color = Color(note.color).copy(alpha = note.opacity),
            fontSize = fontSp,
            fontWeight = FontWeight.Medium,
        )
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(14.dp)
                    .background(Color.White, CircleShape)
                    .border(2.dp, Color(0xFF2563EB), CircleShape),
            )
        }
    }
}

@Composable
private fun ToolChip(tool: AnnTool, selected: Boolean, onClick: () -> Unit) {
    val icon = when (tool) {
        AnnTool.MOVE -> Icons.Rounded.PanTool
        AnnTool.PEN -> Icons.Rounded.Brush
        AnnTool.HIGHLIGHT -> Icons.Rounded.BorderColor
        AnnTool.UNDERLINE -> Icons.Rounded.FormatUnderlined
        AnnTool.STRIKEOUT -> Icons.Rounded.FormatStrikethrough
        AnnTool.TEXT -> Icons.Rounded.TextFields
        AnnTool.WHITEOUT -> Icons.Rounded.AutoFixNormal
        AnnTool.RECT -> Icons.Rounded.CropSquare
        AnnTool.CIRCLE -> Icons.Rounded.RadioButtonUnchecked
        AnnTool.LINE -> Icons.Rounded.HorizontalRule
        AnnTool.ARROW -> Icons.Rounded.ArrowOutward
        AnnTool.ERASER -> Icons.Rounded.AutoFixNormal
    }
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) BrandColors.Crimson else StudioChip)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = tool.label, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(tool.label, color = Color.White, fontSize = 11.5.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal)
    }
}

@Composable
private fun ToolChipIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(StudioChip)
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(5.dp))
        Text(label, color = Color.White, fontSize = 11.5.sp)
    }
}

@Composable
private fun MiniPill(label: String, tint: Color = Color.White, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(StudioChip)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Text(label, color = tint, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
    }
}

private var draftSeq = 0

private fun toolToKind(tool: AnnTool): AnnKind = when (tool) {
    AnnTool.PEN -> AnnKind.PEN
    AnnTool.HIGHLIGHT -> AnnKind.HIGHLIGHT
    AnnTool.UNDERLINE -> AnnKind.UNDERLINE
    AnnTool.STRIKEOUT -> AnnKind.STRIKEOUT
    AnnTool.RECT -> AnnKind.RECT
    AnnTool.CIRCLE -> AnnKind.CIRCLE
    AnnTool.LINE -> AnnKind.LINE
    AnnTool.ARROW -> AnnKind.ARROW
    AnnTool.WHITEOUT -> AnnKind.WHITEOUT
    else -> AnnKind.TEXT
}

private fun noteHeightFor(text: String, widthNorm: Float, fontSize: Float, aspect: Float): Float {
    if (text.isBlank()) return DEFAULT_NOTE_H
    val charsPerLine = ((widthNorm * aspect.coerceAtLeast(0.1f)) / (fontSize.coerceAtLeast(0.001f) * 0.54f)).coerceAtLeast(4f)
    val lines = ceil(text.length / charsPerLine).coerceAtLeast(1f)
    return (lines * fontSize * 1.4f).coerceIn(MIN_NOTE_H, 0.9f)
}

private fun resizeOverlay(o: Overlay, nx: Float, ny: Float): Overlay {
    val w = (nx - o.left).coerceIn(MIN_NOTE_W, (1f - o.left).coerceAtLeast(MIN_NOTE_W))
    val h = (ny - o.top).coerceIn(MIN_NOTE_H, (1f - o.top).coerceAtLeast(MIN_NOTE_H))
    return if (o.kind == AnnKind.TEXT) {
        val oldH = (o.bottom - o.top).coerceAtLeast(MIN_NOTE_H)
        val font = (o.fontSize * (h / oldH)).coerceIn(MIN_TEXT_SIZE, MAX_TEXT_SIZE)
        o.copy(right = o.left + w, bottom = o.top + h, fontSize = font)
    } else {
        o.copy(right = o.left + w, bottom = o.top + h)
    }
}

private fun translateOverlay(o: Overlay, dx: Float, dy: Float): Overlay {
    val tight = o.withTightBounds()
    val ddx = dx.coerceIn(-tight.left, 1f - tight.right)
    val ddy = dy.coerceIn(-tight.top, 1f - tight.bottom)
    return when (tight.kind) {
        AnnKind.PEN, AnnKind.LINE, AnnKind.ARROW -> tight.copy(
            left = tight.left + ddx,
            right = tight.right + ddx,
            top = tight.top + ddy,
            bottom = tight.bottom + ddy,
            points = tight.points.mapIndexed { idx, v -> v + if (idx % 2 == 0) ddx else ddy },
        )
        else -> tight.copy(
            left = tight.left + ddx,
            right = tight.right + ddx,
            top = tight.top + ddy,
            bottom = tight.bottom + ddy,
        )
    }
}

private fun hitNote(overlays: List<Overlay>, nx: Float, ny: Float): Overlay? =
    overlays.asReversed().firstOrNull { o ->
        o.kind == AnnKind.TEXT && nx >= o.left - 0.01f && nx <= o.right + 0.01f && ny >= o.top - 0.01f && ny <= o.bottom + 0.01f
    }

private fun hitAnyShape(overlays: List<Overlay>, nx: Float, ny: Float): Overlay? =
    overlays.asReversed().firstOrNull { o ->
        when (o.kind) {
            AnnKind.TEXT -> false
            AnnKind.PEN -> hitPenStroke(o, nx, ny, 0.03f)
            AnnKind.LINE, AnnKind.ARROW -> hitLineSegment(o, nx, ny, 0.03f)
            else -> nx >= o.left - 0.02f && nx <= o.right + 0.02f && ny >= o.top - 0.02f && ny <= o.bottom + 0.02f
        }
    }

private fun hitPenStroke(o: Overlay, px: Float, py: Float, tol: Float): Boolean {
    var i = 0
    while (i + 3 < o.points.size) {
        if (distToSegment(px, py, o.points[i], o.points[i + 1], o.points[i + 2], o.points[i + 3]) <= tol) return true
        i += 2
    }
    return false
}

private fun hitLineSegment(o: Overlay, px: Float, py: Float, tol: Float): Boolean {
    val sx = if (o.points.size >= 4) o.points[0] else o.left
    val sy = if (o.points.size >= 4) o.points[1] else o.top
    val ex = if (o.points.size >= 4) o.points[2] else o.right
    val ey = if (o.points.size >= 4) o.points[3] else o.bottom
    return distToSegment(px, py, sx, sy, ex, ey) <= tol
}

private fun distToSegment(px: Float, py: Float, x1: Float, y1: Float, x2: Float, y2: Float): Float {
    val dx = x2 - x1
    val dy = y2 - y1
    val lenSq = dx * dx + dy * dy
    if (lenSq <= 0.000001f) return hypot(px - x1, py - y1)
    val t = (((px - x1) * dx + (py - y1) * dy) / lenSq).coerceIn(0f, 1f)
    return hypot(px - (x1 + t * dx), py - (y1 + t * dy))
}

private fun isValidOverlay(o: Overlay): Boolean = when (o.kind) {
    AnnKind.PEN -> o.points.size >= 4
    AnnKind.LINE, AnnKind.ARROW -> {
        val sx = if (o.points.size >= 4) o.points[0] else o.left
        val sy = if (o.points.size >= 4) o.points[1] else o.top
        val ex = if (o.points.size >= 4) o.points[2] else o.right
        val ey = if (o.points.size >= 4) o.points[3] else o.bottom
        hypot(ex - sx, ey - sy) > 0.01f
    }
    else -> (o.right - o.left) > 0.01f || (o.bottom - o.top) > 0.006f
}
