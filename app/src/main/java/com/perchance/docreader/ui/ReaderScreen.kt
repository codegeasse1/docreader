@file:OptIn(
    androidx.compose.material3.ExperimentalMaterial3Api::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
)

package com.perchance.docreader.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Comment
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.perchance.docreader.data.AnnotationStore
import com.perchance.docreader.data.AppPrefs
import com.perchance.docreader.data.BookmarkStore
import com.perchance.docreader.data.ReadingMode
import com.perchance.docreader.data.RecentStore
import com.perchance.docreader.data.ScrollMode
import com.perchance.docreader.data.stemOf
import com.perchance.docreader.pdf.AnnKind
import com.perchance.docreader.pdf.OutlineEntry
import com.perchance.docreader.pdf.Overlay
import com.perchance.docreader.pdf.PdfDocumentHandle
import com.perchance.docreader.pdf.PdfOps
import com.perchance.docreader.pdf.SearchHit
import com.perchance.docreader.pdf.label
import com.perchance.docreader.ui.theme.BrandColors
import com.perchance.docreader.ui.theme.tintSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.roundToInt

private val NIGHT_MATRIX = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            -0.90f, 0f, 0f, 0f, 232f,
            0f, -0.90f, 0f, 0f, 234f,
            0f, 0f, -0.88f, 0f, 240f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

private val SEPIA_MATRIX = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.96f, 0f, 0f, 0f, 0f,
            0f, 0.91f, 0f, 0f, 0f,
            0f, 0f, 0.78f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f,
        ),
    ),
)

/**
 * Flagship PDF reader:
 * - Async password-aware DocumentGate
 * - Paper / Sepia / Night (inverted dark) reading modes
 * - Continuous Vertical & Single-Page Horizontal Flip modes
 * - Smooth pinch + double-tap zoom with bucketed bitmap re-render
 * - Floating glass chrome with page scrubber slider
 * - Table of Contents / Outline, Thumbnails, Bookmarks, Annotations
 * - Full-text search with prev/next navigation & active highlight
 * - Remembers last-read page + Keep screen on + Copy page text + full exports
 */
@Composable
fun ReaderScreen(
    uri: String,
    name: String,
    onBack: () -> Unit,
    onOpenFileMenu: () -> Unit,
    onOpenAnnotate: (Int) -> Unit,
    onOpenOrganize: () -> Unit,
    onOpenFillForm: () -> Unit,
    onOpenSign: () -> Unit,
) {
    DocumentGate(uri = uri, onAbort = onBack) { handle, password ->
        ReaderContent(
            uri = uri,
            name = name,
            handle = handle,
            password = password,
            onBack = onBack,
            onOpenFileMenu = onOpenFileMenu,
            onOpenAnnotate = onOpenAnnotate,
            onOpenOrganize = onOpenOrganize,
            onOpenFillForm = onOpenFillForm,
            onOpenSign = onOpenSign,
        )
    }
}

@Composable
private fun ReaderContent(
    uri: String,
    name: String,
    handle: PdfDocumentHandle,
    password: String?,
    onBack: () -> Unit,
    onOpenFileMenu: () -> Unit,
    onOpenAnnotate: (Int) -> Unit,
    onOpenOrganize: () -> Unit,
    onOpenFillForm: () -> Unit,
    onOpenSign: () -> Unit,
) {
    val context = LocalContext.current
    val view = LocalView.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val documentUri = remember(uri) { Uri.parse(uri) }

    val prefs = remember { AppPrefs(context.applicationContext) }
    val recentStore = remember { RecentStore(context.applicationContext) }
    val annStore = remember { AnnotationStore(context.applicationContext) }
    val bookmarkStore = remember { BookmarkStore(context.applicationContext) }

    val savedEntry = remember(uri) { recentStore.get(uri) }
    val startPage = remember(uri, handle.pageCount) {
        (savedEntry?.lastPage ?: 0).coerceIn(0, (handle.pageCount - 1).coerceAtLeast(0))
    }

    var readingMode by remember { mutableStateOf(prefs.defaultReadingMode) }
    var scrollMode by remember { mutableStateOf(prefs.defaultScrollMode) }
    var keepScreenOn by remember { mutableStateOf(prefs.keepScreenOn) }

    DisposableEffect(keepScreenOn) {
        view.keepScreenOn = keepScreenOn
        onDispose { view.keepScreenOn = false }
    }

    var reloadKey by remember { mutableStateOf(0) }
    val overlays = remember(uri, reloadKey) { annStore.list(uri) }
    val bookmarks = remember(uri, reloadKey) { bookmarkStore.list(uri) }
    val outline by produceState<List<OutlineEntry>>(initialValue = emptyList(), uri, password) {
        value = withContext(Dispatchers.IO) { PdfOps.getOutline(context, documentUri, password) }
    }

    val listState = rememberLazyListState(initialFirstVisibleItemIndex = startPage)
    val pagerState = rememberPagerState(initialPage = startPage) { handle.pageCount }
    val hScroll = rememberScrollState()
    val zoomState = remember { mutableStateOf(1f) }
    val zoom = zoomState.value

    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val baseWidthPx = with(density) { configuration.screenWidthDp.dp.roundToPx() }
    val gapBasePx = with(density) { 10.dp.toPx() }
    val renderWidth = (baseWidthPx * zoom).toInt().coerceIn(240, 6000)
    val renderBucket = when {
        zoom <= 1.25f -> 1f
        zoom <= 2.2f -> 1.5f
        zoom <= 3.5f -> 2.1f
        else -> 2.8f
    }
    val bitmapWidth = (baseWidthPx * renderBucket).toInt().coerceIn(240, 2200)
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }

    // Async page aspects (zero UI-thread blocking on 500-page PDFs!)
    var itemBaseHeights by remember(handle, baseWidthPx) {
        mutableStateOf(List(handle.pageCount) { baseWidthPx.toFloat() * 1.4142f + gapBasePx })
    }
    LaunchedEffect(handle, baseWidthPx) {
        val computed = withContext(Dispatchers.IO) {
            (0 until handle.pageCount.coerceAtMost(200)).map { baseWidthPx.toFloat() * handle.pageAspect(it) + gapBasePx }
        }
        if (computed.size == handle.pageCount) {
            itemBaseHeights = computed
        } else {
            val rest = List(handle.pageCount - computed.size) { baseWidthPx.toFloat() * 1.4142f + gapBasePx }
            itemBaseHeights = computed + rest
        }
    }

    val currentPage = when (scrollMode) {
        ScrollMode.VERTICAL -> listState.firstVisibleItemIndex
        ScrollMode.HORIZONTAL -> pagerState.currentPage
    }.coerceIn(0, (handle.pageCount - 1).coerceAtLeast(0))

    // Persist reading progress smoothly
    LaunchedEffect(currentPage, handle.pageCount) {
        delay(350)
        recentStore.updateProgress(uri, currentPage, handle.pageCount)
    }

    fun applyZoom(target: Float, focal: Offset) {
        val old = zoomState.value
        val next = (target.coerceIn(1f, 5f) * 40f).roundToInt() / 40f
        if (abs(next - old) < 0.0001f) return
        val ratio = next / old
        val focalX = focal.x.coerceAtLeast(0f)
        val focalY = focal.y.coerceAtLeast(0f)

        val firstIndex = listState.firstVisibleItemIndex.coerceIn(0, (handle.pageCount - 1).coerceAtLeast(0))
        var contentBaseY = 0f
        for (i in 0 until firstIndex) contentBaseY += itemBaseHeights.getOrElse(i) { gapBasePx }
        contentBaseY += (listState.firstVisibleItemScrollOffset + focalY) / old

        val targetPx = contentBaseY * next - focalY
        var acc = 0f
        var idx = itemBaseHeights.lastIndex.coerceAtLeast(0)
        var offsetPx = 0f
        for (i in itemBaseHeights.indices) {
            val h = itemBaseHeights[i] * next
            if (acc + h > targetPx) {
                idx = i
                offsetPx = targetPx - acc
                break
            }
            acc += h
        }

        val newScrollX = (hScroll.value + focalX) * ratio - focalX
        zoomState.value = next
        if (scrollMode == ScrollMode.VERTICAL) {
            scope.launch {
                runCatching { hScroll.scrollTo(newScrollX.roundToInt().coerceAtLeast(0)) }
                runCatching { listState.scrollToItem(idx, offsetPx.roundToInt().coerceAtLeast(0)) }
            }
        }
    }

    fun applyPan(pan: Offset) {
        if (zoomState.value <= 1.001f || scrollMode != ScrollMode.VERTICAL) return
        runCatching { hScroll.dispatchRawDelta(-pan.x) }
        runCatching { listState.dispatchRawDelta(-pan.y) }
    }

    fun viewportCenter() = Offset(viewportSize.width / 2f, viewportSize.height / 2f)

    fun jumpTo(page: Int) {
        val target = page.coerceIn(0, (handle.pageCount - 1).coerceAtLeast(0))
        scope.launch {
            if (scrollMode == ScrollMode.VERTICAL) listState.animateScrollToItem(target)
            else pagerState.animateScrollToPage(target)
        }
    }

    // UI sheets & overlays
    var showTools by remember { mutableStateOf(false) }
    var showViewSettings by remember { mutableStateOf(false) }
    var showThumbnails by remember { mutableStateOf(false) }
    var showOutline by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(false) }
    var showBookmarks by remember { mutableStateOf(false) }
    var showAnnotations by remember { mutableStateOf(false) }
    var goToPage by remember { mutableStateOf(false) }
    var copyTextOpen by remember { mutableStateOf<String?>(null) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var chromeVisible by remember { mutableStateOf(true) }
    var chromeEpoch by remember { mutableStateOf(0) }
    var busy by remember { mutableStateOf<String?>(null) }
    var export by remember { mutableStateOf<ExportResult?>(null) }

    // Search state with active-hit navigation bar
    var searchQuery by remember(uri) { mutableStateOf("") }
    var hits by remember(uri) { mutableStateOf<List<SearchHit>>(emptyList()) }
    var activeHitIdx by remember(uri) { mutableStateOf(-1) }
    var searching by remember { mutableStateOf(false) }

    val anySheetOpen = showTools || showViewSettings || showThumbnails || showOutline ||
        showSearch || showBookmarks || showAnnotations || goToPage || copyTextOpen != null

    fun toggleChrome() {
        if (chromeVisible) chromeVisible = false else {
            chromeVisible = true
            chromeEpoch++
        }
    }

    LaunchedEffect(chromeVisible, chromeEpoch, anySheetOpen, activeHitIdx) {
        if (chromeVisible && !anySheetOpen && activeHitIdx < 0) {
            delay(3800)
            chromeVisible = false
        }
    }

    LaunchedEffect(listState.isScrollInProgress, pagerState.isScrollInProgress) {
        if (listState.isScrollInProgress || pagerState.isScrollInProgress) chromeVisible = false
    }

    val hitOverlays = remember(hits) {
        hits.mapIndexed { idx, hit ->
            Overlay(
                id = "hit_$idx",
                page = hit.page,
                kind = AnnKind.HIGHLIGHT,
                color = 0xFFFACC15,
                width = 0.02f,
                opacity = 0.42f,
                left = hit.left,
                top = hit.top,
                right = hit.right,
                bottom = hit.bottom,
            )
        }
    }
    val activeHitId = if (activeHitIdx in hits.indices) "hit_$activeHitIdx" else null

    val colorFilter = when (readingMode) {
        ReadingMode.LIGHT -> null
        ReadingMode.SEPIA -> SEPIA_MATRIX
        ReadingMode.NIGHT -> NIGHT_MATRIX
    }
    val readerBg = when (readingMode) {
        ReadingMode.LIGHT -> BrandColors.ReaderLightBg
        ReadingMode.SEPIA -> BrandColors.ReaderSepiaBg
        ReadingMode.NIGHT -> BrandColors.ReaderDarkBg
    }

    fun exportPdf() {
        scope.launch {
            busy = "Preparing PDF…"
            val out = File.createTempFile("docreader_pdf_", ".pdf", context.cacheDir)
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    if (overlays.isEmpty() && password.isNullOrEmpty()) {
                        val input = context.contentResolver.openInputStream(documentUri) ?: error("Could not read PDF")
                        input.use { s -> out.outputStream().use { s.copyTo(it) } }
                    } else if (overlays.isEmpty()) {
                        PdfOps.removePassword(context, documentUri, password, Uri.fromFile(out))
                    } else {
                        PdfOps.writeAnnotations(context, documentUri, overlays, password, Uri.fromFile(out))
                    }
                }
            }
            busy = null
            outcome.onSuccess {
                if (out.length() > 0L) {
                    export = ExportResult(
                        file = out,
                        title = "Export PDF",
                        name = if (name.endsWith(".pdf", true)) name else "$name.pdf",
                        note = if (overlays.isEmpty()) "Original PDF" else "${overlays.size} annotations included",
                    )
                }
            }.onFailure { err ->
                out.delete()
                scope.launch { snackbar.showSnackbar(err.message ?: "Export failed") }
            }
        }
    }

    fun exportPageImage(page: Int) {
        scope.launch {
            busy = "Rendering page ${page + 1}…"
            val out = File.createTempFile("docreader_png_", ".png", context.cacheDir)
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    val w = PdfOps.exportImages(context, documentUri, overlays, password, listOf(page), 1800, Uri.fromFile(out), false, stemOf(name))
                    if (w <= 0) error("Could not render page")
                }
            }
            busy = null
            outcome.onSuccess {
                export = ExportResult(
                    file = out,
                    title = "Page image",
                    name = "${stemOf(name)}_page${page + 1}.png",
                    mime = "image/png",
                    note = "Page ${page + 1} of ${handle.pageCount}",
                )
            }.onFailure { err ->
                out.delete()
                snackbar.showSnackbar(err.message ?: "Image export failed")
            }
        }
    }

    fun exportTextPreview(asHtml: Boolean) {
        scope.launch {
            busy = if (asHtml) "Exporting HTML…" else "Extracting text…"
            val ext = if (asHtml) ".html" else ".txt"
            val mime = if (asHtml) "text/html" else "text/plain"
            val out = File.createTempFile("docreader_txt_", ext, context.cacheDir)
            val outcome = withContext(Dispatchers.IO) {
                runCatching { PdfOps.exportText(context, documentUri, password, Uri.fromFile(out), asHtml) }
            }
            busy = null
            outcome.onSuccess { chars ->
                export = ExportResult(out, if (asHtml) "HTML export" else "Text export", "${stemOf(name)}$ext", mime, "$chars characters")
            }.onFailure { err ->
                out.delete()
                snackbar.showSnackbar(err.message ?: "Export failed")
            }
        }
    }

    val pickImageFolder = rememberPickFolder { tree ->
        scope.launch {
            busy = "Exporting all pages…"
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    PdfOps.exportImages(
                        ctx = context,
                        uri = documentUri,
                        overlays = overlays,
                        password = password,
                        pages = emptyList(),
                        targetWidth = 1600,
                        dest = tree,
                        folder = true,
                        baseName = stemOf(name),
                        onProgress = { done, total -> scope.launch { busy = "Exporting $done / $total…" } },
                    )
                }
            }
            busy = null
            outcome.onSuccess { n -> snackbar.showSnackbar("Exported $n image${if (n == 1) "" else "s"}") }
                .onFailure { err -> snackbar.showSnackbar(err.message ?: "Export failed") }
        }
    }

    Scaffold(
        containerColor = readerBg,
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .onSizeChanged { viewportSize = it }
                .pointerInput(scrollMode) {
                    if (scrollMode == ScrollMode.VERTICAL) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                            do {
                                val event = awaitPointerEvent(PointerEventPass.Initial)
                                if (event.changes.size >= 2) {
                                    val change = event.calculateZoom()
                                    val centroid = event.calculateCentroid(useCurrent = true)
                                    if (change != 1f) applyZoom(zoomState.value * change, centroid)
                                    else {
                                        val pan = event.calculatePan()
                                        if (pan != Offset.Zero) applyPan(pan)
                                    }
                                    event.changes.forEach { it.consume() }
                                }
                            } while (event.changes.any { it.pressed })
                        }
                    }
                },
        ) {
            if (scrollMode == ScrollMode.VERTICAL) {
                Box(modifier = Modifier.fillMaxSize().horizontalScroll(hScroll)) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.width(with(density) { renderWidth.toDp() }).fillMaxHeight(),
                        contentPadding = PaddingValues(vertical = 8.dp),
                    ) {
                        items(handle.pageCount, key = { it }) { index ->
                            ReaderPageView(
                                handle = handle,
                                index = index,
                                renderPx = bitmapWidth,
                                colorFilter = colorFilter,
                                overlays = overlays.filter { it.page == index },
                                searchHits = hitOverlays.filter { it.page == index },
                                activeSearchHitId = activeHitId,
                                onTap = { toggleChrome() },
                                onDoubleTap = { pos ->
                                    if (zoomState.value > 1.25f) applyZoom(1f, pos)
                                    else applyZoom(2.4f, pos)
                                },
                            )
                            Spacer(Modifier.height(with(density) { (gapBasePx * zoom).toDp() }))
                        }
                    }
                }
            } else {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier.fillMaxSize(),
                ) { index ->
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 12.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        ReaderPageView(
                            handle = handle,
                            index = index,
                            renderPx = baseWidthPx.coerceIn(480, 1800),
                            colorFilter = colorFilter,
                            overlays = overlays.filter { it.page == index },
                            searchHits = hitOverlays.filter { it.page == index },
                            activeSearchHitId = activeHitId,
                            fitInBox = true,
                            onTap = { toggleChrome() },
                            onDoubleTap = { /* vertical mode zoom */ toggleChrome() },
                        )
                    }
                }
            }

            // Floating Top Glass Bar
            AnimatedVisibility(
                visible = chromeVisible,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .pointerInput(Unit) { keepAlive { chromeEpoch++ } },
            ) {
                Surface(
                    color = Color(0xE814161D),
                    shadowElevation = 6.dp,
                ) {
                    TopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            titleContentColor = Color.White,
                            navigationIconContentColor = Color.White,
                            actionIconContentColor = Color.White,
                        ),
                        title = {
                            Column {
                                Text(name, maxLines = 1, style = MaterialTheme.typography.titleSmall, color = Color.White)
                                Text(
                                    "Page ${currentPage + 1} of ${handle.pageCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xAAFFFFFF),
                                )
                            }
                        },
                        navigationIcon = {
                            IconButton(onClick = onBack) {
                                Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                            }
                        },
                        actions = {
                            IconButton(onClick = { showSearch = true }) {
                                Icon(Icons.Rounded.Search, contentDescription = "Search")
                            }
                            IconButton(onClick = {
                                val added = bookmarkStore.toggle(uri, currentPage, "Page ${currentPage + 1}")
                                reloadKey++
                                scope.launch { snackbar.showSnackbar(if (added) "Bookmarked page ${currentPage + 1}" else "Bookmark removed") }
                            }) {
                                val marked = bookmarks.any { it.page == currentPage }
                                Icon(
                                    if (marked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                                    contentDescription = "Bookmark",
                                    tint = if (marked) BrandColors.GoldStar else Color.White,
                                )
                            }
                            IconButton(onClick = { showViewSettings = true }) {
                                Icon(Icons.Rounded.Tune, contentDescription = "View settings")
                            }
                            IconButton(onClick = onOpenFileMenu) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "File menu")
                            }
                        },
                    )
                }
            }

            // Floating Search Hit Stepper Pill
            AnimatedVisibility(
                visible = hits.isNotEmpty() && activeHitIdx >= 0,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 72.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xEE14161D),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF)),
                    shadowElevation = 8.dp,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                    ) {
                        Text(
                            "${activeHitIdx + 1}/${hits.size}",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(horizontal = 8.dp),
                        )
                        IconButton(
                            onClick = {
                                val prev = if (activeHitIdx > 0) activeHitIdx - 1 else hits.lastIndex
                                activeHitIdx = prev
                                jumpTo(hits[prev].page)
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Previous hit", tint = Color.White)
                        }
                        IconButton(
                            onClick = {
                                val next = (activeHitIdx + 1) % hits.size
                                activeHitIdx = next
                                jumpTo(hits[next].page)
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Next hit", tint = Color.White)
                        }
                        IconButton(
                            onClick = { hits = emptyList(); activeHitIdx = -1 },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = Color(0xAAFFFFFF), modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            // Floating Bottom Scrubber + Action Dock
            AnimatedVisibility(
                visible = chromeVisible,
                enter = slideInVertically { it } + fadeIn(),
                exit = slideOutVertically { it } + fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 12.dp, vertical = 12.dp)
                    .pointerInput(Unit) { keepAlive { chromeEpoch++ } },
            ) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xEB14161D),
                    border = BorderStroke(1.dp, Color(0x28FFFFFF)),
                    shadowElevation = 12.dp,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)) {
                        if (handle.pageCount > 1) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    "${currentPage + 1}",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.clickable { goToPage = true }.padding(end = 6.dp),
                                )
                                Slider(
                                    value = currentPage.toFloat(),
                                    onValueChange = { p ->
                                        chromeEpoch++
                                        val idx = p.roundToInt().coerceIn(0, handle.pageCount - 1)
                                        scope.launch {
                                            if (scrollMode == ScrollMode.VERTICAL) listState.scrollToItem(idx)
                                            else pagerState.scrollToPage(idx)
                                        }
                                    },
                                    valueRange = 0f..(handle.pageCount - 1).toFloat(),
                                    colors = SliderDefaults.colors(
                                        thumbColor = BrandColors.CrimsonBright,
                                        activeTrackColor = BrandColors.CrimsonBright,
                                        inactiveTrackColor = Color(0x44FFFFFF),
                                    ),
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    "${handle.pageCount}",
                                    color = Color(0xAAFFFFFF),
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.clickable { goToPage = true }.padding(start = 6.dp),
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            DockIcon(Icons.Rounded.GridView, "Pages") { showThumbnails = true }
                            if (outline.isNotEmpty()) {
                                DockIcon(Icons.Rounded.MenuBook, "Contents") { showOutline = true }
                            } else {
                                DockIcon(Icons.Rounded.Bookmark, "Marks") { showBookmarks = true }
                            }
                            DockIcon(Icons.Rounded.Draw, "Edit") { onOpenAnnotate(currentPage) }
                            DockIcon(
                                icon = when (readingMode) {
                                    ReadingMode.LIGHT -> Icons.Rounded.LightMode
                                    ReadingMode.SEPIA -> Icons.Rounded.WbSunny
                                    ReadingMode.NIGHT -> Icons.Rounded.DarkMode
                                },
                                label = readingMode.label,
                            ) {
                                val next = when (readingMode) {
                                    ReadingMode.LIGHT -> ReadingMode.SEPIA
                                    ReadingMode.SEPIA -> ReadingMode.NIGHT
                                    ReadingMode.NIGHT -> ReadingMode.LIGHT
                                }
                                readingMode = next
                                prefs.defaultReadingMode = next
                            }
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(BrandColors.Crimson)
                                    .clickable { showTools = true },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = "Tools", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                }
            }

            BusyOverlay(busy)
            if (searching) BusyOverlay("Searching PDF…")
        }
    }

    // ---- View Settings Sheet ----
    if (showViewSettings) {
        ModalBottomSheet(onDismissRequest = { showViewSettings = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("Reading view", style = MaterialTheme.typography.titleLarge)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Color theme", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ReadingMode.entries.forEach { mode ->
                            FilterChip(
                                selected = readingMode == mode,
                                onClick = { readingMode = mode; prefs.defaultReadingMode = mode },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Scroll mode", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScrollMode.entries.forEach { mode ->
                            FilterChip(
                                selected = scrollMode == mode,
                                onClick = {
                                    val p = currentPage
                                    scrollMode = mode
                                    prefs.defaultScrollMode = mode
                                    zoomState.value = 1f
                                    scope.launch {
                                        if (mode == ScrollMode.VERTICAL) listState.scrollToItem(p)
                                        else pagerState.scrollToPage(p)
                                    }
                                },
                                label = { Text(mode.label) },
                                leadingIcon = {
                                    Icon(
                                        if (mode == ScrollMode.VERTICAL) Icons.Rounded.ViewAgenda else Icons.Rounded.AutoStories,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                },
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Keep screen on", style = MaterialTheme.typography.titleSmall)
                        Text("Prevent sleep while reading", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = keepScreenOn, onCheckedChange = { keepScreenOn = it; prefs.keepScreenOn = it })
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ---- Tools Sheet ----
    if (showTools) {
        ModalBottomSheet(onDismissRequest = { showTools = false }, sheetState = sheetState) {
            Column(modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp)) {
                Text("PDF Tools", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp))
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    ReaderToolTile(Icons.Rounded.Draw, "Annotate", BrandColors.Crimson) { showTools = false; onOpenAnnotate(currentPage) }
                    ReaderToolTile(Icons.Rounded.Assignment, "Fill form", BrandColors.Indigo) { showTools = false; onOpenFillForm() }
                    ReaderToolTile(Icons.Rounded.EditNote, "Sign", BrandColors.Violet) { showTools = false; onOpenSign() }
                    ReaderToolTile(Icons.Rounded.SwapHoriz, "Organize", BrandColors.Teal) { showTools = false; onOpenOrganize() }
                    ReaderToolTile(Icons.Rounded.Comment, "Notes", BrandColors.Amber) { showTools = false; showAnnotations = true }
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                ReaderSheetRow(Icons.Rounded.ContentCopy, "Copy text from page ${currentPage + 1}") {
                    showTools = false
                    scope.launch {
                        busy = "Extracting page text…"
                        val txt = withContext(Dispatchers.IO) {
                            runCatching { PdfOps.extractPageText(context, documentUri, currentPage, password) }.getOrDefault("")
                        }
                        busy = null
                        copyTextOpen = txt
                    }
                }
                if (outline.isNotEmpty()) {
                    ReaderSheetRow(Icons.Rounded.MenuBook, "Table of contents (${outline.size})") { showTools = false; showOutline = true }
                }
                ReaderSheetRow(Icons.Rounded.Bookmark, "Bookmarks (${bookmarks.size})") { showTools = false; showBookmarks = true }
                ReaderSheetRow(Icons.Rounded.PictureAsPdf, "Export PDF (with edits)") { showTools = false; exportPdf() }
                ReaderSheetRow(Icons.Rounded.Image, "Export page ${currentPage + 1} as PNG") { showTools = false; exportPageImage(currentPage) }
                ReaderSheetRow(Icons.Rounded.GridView, "Export all pages as PNG") { showTools = false; pickImageFolder.launch(null) }
                ReaderSheetRow(Icons.Rounded.TextSnippet, "Export as Text (.txt)") { showTools = false; exportTextPreview(false) }
                ReaderSheetRow(Icons.Rounded.Share, "Share original PDF") {
                    showTools = false
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "application/pdf"
                        putExtra(Intent.EXTRA_STREAM, documentUri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(Intent.createChooser(intent, "Share PDF"))
                }
            }
        }
    }

    // ---- Thumbnails Sheet ----
    if (showThumbnails) {
        ModalBottomSheet(onDismissRequest = { showThumbnails = false }, sheetState = sheetState) {
            Text(
                "Pages (${handle.pageCount})",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            )
            Spacer(Modifier.height(8.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                modifier = Modifier.fillMaxWidth().height(460.dp).padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(handle.pageCount) { index ->
                    val selected = index == currentPage
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { showThumbnails = false; jumpTo(index) }) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(0.72f)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFECEEF3))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(8.dp),
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            ReaderThumb(handle, index)
                        }
                        Spacer(Modifier.height(3.dp))
                        Text(
                            "${index + 1}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // ---- Table of Contents Sheet ----
    if (showOutline) {
        ModalBottomSheet(onDismissRequest = { showOutline = false }, sheetState = sheetState) {
            Text("Table of contents", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            LazyColumn(modifier = Modifier.fillMaxWidth().height(420.dp)) {
                items(outline) { entry ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showOutline = false; jumpTo(entry.page) }
                            .padding(start = (20 + entry.level * 16).dp, end = 20.dp, top = 12.dp, bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            entry.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (entry.level == 0) FontWeight.SemiBold else FontWeight.Normal,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("${entry.page + 1}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // ---- Search Sheet ----
    if (showSearch) {
        ModalBottomSheet(onDismissRequest = { showSearch = false }, sheetState = sheetState) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
                Text("Search in document", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Enter word or phrase…") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = {
                            if (searchQuery.isNotBlank()) {
                                scope.launch {
                                    searching = true
                                    hits = withContext(Dispatchers.IO) {
                                        runCatching { PdfOps.search(context, documentUri, searchQuery, password) }.getOrDefault(emptyList())
                                    }
                                    activeHitIdx = if (hits.isNotEmpty()) 0 else -1
                                    searching = false
                                }
                            }
                        }),
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                searching = true
                                hits = withContext(Dispatchers.IO) {
                                    runCatching { PdfOps.search(context, documentUri, searchQuery, password) }.getOrDefault(emptyList())
                                }
                                activeHitIdx = if (hits.isNotEmpty()) 0 else -1
                                searching = false
                            }
                        },
                        enabled = searchQuery.isNotBlank() && !searching,
                        shape = RoundedCornerShape(12.dp),
                    ) { Text("Find") }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    if (hits.isEmpty()) "Type a query and tap Find" else "${hits.size} match${if (hits.size == 1) "" else "es"} found",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().height(340.dp)) {
                    itemsIndexed(hits) { idx, hit ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    activeHitIdx = idx
                                    showSearch = false
                                    jumpTo(hit.page)
                                }
                                .padding(vertical = 10.dp),
                        ) {
                            Text(hit.snippet, style = MaterialTheme.typography.bodyMedium, maxLines = 2)
                            Text("Page ${hit.page + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // ---- Bookmarks Sheet ----
    if (showBookmarks) {
        ModalBottomSheet(onDismissRequest = { showBookmarks = false }, sheetState = sheetState) {
            Text("Bookmarks", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            if (bookmarks.isEmpty()) {
                Text("No bookmarks yet. Tap the bookmark icon in the top bar to add one.", modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                    items(bookmarks, key = { it.page }) { mark ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showBookmarks = false; jumpTo(mark.page) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Rounded.Bookmark, contentDescription = null, tint = BrandColors.GoldStar)
                            Spacer(Modifier.width(14.dp))
                            Text(mark.label.ifBlank { "Page ${mark.page + 1}" }, modifier = Modifier.weight(1f))
                            IconButton(onClick = { bookmarkStore.remove(uri, mark.page); reloadKey++ }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove")
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // ---- Annotations Sheet ----
    if (showAnnotations) {
        ModalBottomSheet(onDismissRequest = { showAnnotations = false }, sheetState = sheetState) {
            Text("Annotations (${overlays.size})", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp))
            if (overlays.isEmpty()) {
                Text("No annotations yet.", modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
            } else {
                LazyColumn(modifier = Modifier.fillMaxWidth().height(360.dp)) {
                    items(overlays, key = { it.id }) { o ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showAnnotations = false; jumpTo(o.page) }
                                .padding(horizontal = 20.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(modifier = Modifier.size(16.dp).clip(CircleShape).background(Color(o.color)))
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(o.kind.label(), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Page ${o.page + 1}${if (o.text.isNotBlank()) " · ${o.text}" else ""}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            IconButton(onClick = { annStore.remove(uri, o.id); reloadKey++ }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete")
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }

    // ---- Go to Page Dialog ----
    if (goToPage) {
        var text by remember { mutableStateOf((currentPage + 1).toString()) }
        AlertDialog(
            onDismissRequest = { goToPage = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Go to page", fontWeight = FontWeight.SemiBold) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter(Char::isDigit) },
                    label = { Text("Page (1 – ${handle.pageCount})") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    val p = text.toIntOrNull() ?: return@Button
                    goToPage = false
                    jumpTo(p - 1)
                }) { Text("Go") }
            },
            dismissButton = { TextButton(onClick = { goToPage = false }) { Text("Cancel") } },
        )
    }

    // ---- Copy Page Text Dialog ----
    copyTextOpen?.let { body ->
        AlertDialog(
            onDismissRequest = { copyTextOpen = null },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Page ${currentPage + 1} text", fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    body.ifBlank { "(No selectable text found on this page — it may be a scanned image.)" },
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.height(280.dp).verticalScroll(rememberScrollState()),
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Page ${currentPage + 1}", body))
                        copyTextOpen = null
                        scope.launch { snackbar.showSnackbar("Copied to clipboard") }
                    },
                    enabled = body.isNotBlank(),
                ) { Text("Copy all") }
            },
            dismissButton = { TextButton(onClick = { copyTextOpen = null }) { Text("Close") } },
        )
    }

    export?.let { result ->
        ResultPreview(
            file = result.file,
            title = result.title,
            suggestedName = result.name,
            mime = result.mime,
            note = result.note,
            onDiscard = {
                runCatching { result.file.delete() }
                export = null
            },
        )
    }
}

private data class ExportResult(
    val file: File,
    val title: String,
    val name: String,
    val mime: String = "application/pdf",
    val note: String? = null,
)

private suspend fun PointerInputScope.keepAlive(bump: () -> Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            if (event.changes.any { it.pressed && !it.previousPressed }) bump()
        }
    }
}

@Composable
private fun DockIcon(icon: ImageVector, label: String, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 4.dp),
    ) {
        Icon(icon, contentDescription = label, tint = Color.White, modifier = Modifier.size(20.dp))
        Text(label, color = Color(0xCCFFFFFF), fontSize = 10.sp)
    }
}

@Composable
private fun ReaderPageView(
    handle: PdfDocumentHandle,
    index: Int,
    renderPx: Int,
    colorFilter: ColorFilter?,
    overlays: List<Overlay>,
    searchHits: List<Overlay>,
    activeSearchHitId: String?,
    fitInBox: Boolean = false,
    onTap: () -> Unit,
    onDoubleTap: (Offset) -> Unit,
) {
    val bitmap = remember(index) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(handle, index, renderPx) {
        val fresh = withContext(Dispatchers.IO) { handle.render(index, renderPx) }
        if (fresh != null) bitmap.value = fresh
    }
    val bmp = bitmap.value
    if (bmp == null) {
        Box(
            modifier = Modifier.fillMaxWidth().height(420.dp),
            contentAlignment = Alignment.Center,
        ) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.5.dp)
        }
    } else {
        val aspect = bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)
        Box(
            modifier = Modifier
                .then(if (fitInBox) Modifier.aspectRatio(aspect) else Modifier.fillMaxWidth().aspectRatio(aspect))
                .background(Color.White)
                .pointerInput(Unit) {
                    detectTapGestures(
                        onTap = { onTap() },
                        onDoubleTap = { pos -> onDoubleTap(pos) },
                    )
                },
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Page ${index + 1}",
                contentScale = ContentScale.FillBounds,
                colorFilter = colorFilter,
                modifier = Modifier.fillMaxSize(),
            )
            AnnotationLayer(
                overlays = overlays,
                searchHits = searchHits,
                activeSearchHitId = activeSearchHitId,
            )
        }
    }
}

@Composable
private fun ReaderThumb(handle: PdfDocumentHandle, index: Int) {
    val bmp by produceState<Bitmap?>(initialValue = null, handle, index) {
        value = withContext(Dispatchers.IO) { handle.render(index, 220) }
    }
    val b = bmp
    if (b == null) {
        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
    } else {
        Image(bitmap = b.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize())
    }
}

@Composable
private fun ReaderToolTile(icon: ImageVector, label: String, accent: Color, onClick: () -> Unit) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.width(74.dp).clip(RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier.size(48.dp).background(tintSurface(accent), RoundedCornerShape(14.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
        }
        Spacer(Modifier.height(5.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
    }
}

@Composable
private fun ReaderSheetRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
    }
}
