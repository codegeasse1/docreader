package com.perchance.docreader.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Article
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.FormatListNumbered
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NoteAdd
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.RotateRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sort
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextSnippet
import androidx.compose.material.icons.rounded.ViewList
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.perchance.docreader.data.AppPrefs
import com.perchance.docreader.data.ReadingMode
import com.perchance.docreader.data.RecentFile
import com.perchance.docreader.data.RecentStore
import com.perchance.docreader.data.ScrollMode
import com.perchance.docreader.data.ThemeMode
import com.perchance.docreader.data.cacheSizeBytes
import com.perchance.docreader.data.clearAppCache
import com.perchance.docreader.data.formatDate
import com.perchance.docreader.data.formatSize
import com.perchance.docreader.data.queryFileMeta
import com.perchance.docreader.data.stemOf
import com.perchance.docreader.pdf.PdfOps
import com.perchance.docreader.pdf.PdfPageSize
import com.perchance.docreader.pdf.ScanFilter
import com.perchance.docreader.ui.theme.BrandColors
import com.perchance.docreader.ui.theme.LocalIsDarkTheme
import com.perchance.docreader.ui.theme.tintSurface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class MainTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    FILES("Files", Icons.Rounded.Folder),
    TOOLS("Tools", Icons.Rounded.Build),
    SETTINGS("Settings", Icons.Rounded.Settings),
}

private enum class SortMode(val label: String) {
    DATE("Recent"),
    NAME("Name"),
    SIZE("Size"),
}

private enum class PickAction {
    OPEN,
    ANNOTATE,
    ORGANIZE,
    FILL_FORM,
    SIGN,
    TOOLS,
    CONVERT_TXT,
    CONVERT_HTML,
    EXPORT_IMAGES,
    COMPRESS,
    WATERMARK,
    PAGE_NUMBERS,
    PROTECT,
    UNLOCK,
    PRINT,
}

private data class BuilderPage(val uri: Uri?, val rotation: Int = 0)

private data class MergeSource(val uri: Uri, val name: String, val size: Long)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    store: RecentStore,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onOpen: (uri: String, name: String) -> Unit,
    onFileMenu: (uri: String, name: String) -> Unit,
    onAnnotate: (uri: String, name: String) -> Unit,
    onOrganize: (uri: String, name: String) -> Unit,
    onFillForm: (uri: String, name: String) -> Unit,
    onSign: (uri: String, name: String) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val appPrefs = remember { AppPrefs(context.applicationContext) }
    val dark = LocalIsDarkTheme.current

    var mainTab by remember { mutableStateOf(MainTab.HOME) }
    var starredOnly by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(SortMode.DATE) }
    var gridView by remember { mutableStateOf(appPrefs.gridView) }
    var query by remember { mutableStateOf("") }
    var searchOpen by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }

    var showCreateSheet by remember { mutableStateOf(false) }
    var showScanSheet by remember { mutableStateOf(false) }
    var showBuilderSheet by remember { mutableStateOf(false) }
    var showMergeSheet by remember { mutableStateOf(false) }
    var showTextToPdf by remember { mutableStateOf(false) }
    var builderIsScan by remember { mutableStateOf(false) }

    var builderPages by remember { mutableStateOf<List<BuilderPage>>(emptyList()) }
    var builderPageSize by remember { mutableStateOf(PdfPageSize.A4) }
    var builderFilter by remember { mutableStateOf(ScanFilter.ORIGINAL) }
    var builderMargins by remember { mutableStateOf(false) }
    var mergeSources by remember { mutableStateOf<List<MergeSource>>(emptyList()) }
    var captureUri by remember { mutableStateOf<Uri?>(null) }

    var busy by remember { mutableStateOf<String?>(null) }
    var infoFile by remember { mutableStateOf<RecentFile?>(null) }
    var confirmClearHistory by remember { mutableStateOf(false) }

    var pendingAction by remember { mutableStateOf(PickAction.OPEN) }
    var pickedToolTarget by remember { mutableStateOf<Pair<Uri, String>?>(null) }
    var activeDialog by remember { mutableStateOf<String?>(null) }

    val pendingResult = remember { mutableStateOf<File?>(null) }
    var pendingTitle by remember { mutableStateOf("") }
    var pendingSuggested by remember { mutableStateOf("") }
    var pendingMime by remember { mutableStateOf("application/pdf") }
    var pendingNote by remember { mutableStateOf<String?>(null) }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    fun notify(msg: String) {
        scope.launch { snackbar.showSnackbar(msg) }
    }

    fun registerAndOpen(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION,
            )
        }
        val (name, size) = queryFileMeta(context, uri)
        store.add(RecentFile(uri.toString(), name, size, System.currentTimeMillis()))
        refreshKey++
        onOpen(uri.toString(), name)
    }

    fun produce(
        title: String,
        suggested: String,
        mime: String = "application/pdf",
        op: (Uri) -> String?,
    ) {
        scope.launch {
            busy = "Working…"
            val ext = when (mime) {
                "text/plain" -> ".txt"
                "text/html" -> ".html"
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
                    notify("Operation produced an empty file")
                }
            }.onFailure { err ->
                out.delete()
                notify(err.message?.takeIf { it.isNotBlank() } ?: "Operation failed")
            }
        }
    }

    val exportImagesFolderPicker = rememberPickFolder { tree ->
        val target = pickedToolTarget ?: return@rememberPickFolder
        scope.launch {
            busy = "Exporting PDF pages as PNG…"
            val outcome = withContext(Dispatchers.IO) {
                runCatching {
                    PdfOps.exportImages(
                        ctx = context,
                        uri = target.first,
                        overlays = emptyList(),
                        password = null,
                        pages = emptyList(),
                        targetWidth = 1600,
                        dest = tree,
                        folder = true,
                        baseName = stemOf(target.second),
                    )
                }
            }
            busy = null
            outcome.onSuccess { n -> notify("Exported $n PNG image${if (n == 1) "" else "s"}") }
                .onFailure { err -> notify(err.message ?: "Export failed (is PDF encrypted?)") }
        }
    }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        runCatching {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val (name, size) = queryFileMeta(context, uri)
        store.add(RecentFile(uri.toString(), name, size, System.currentTimeMillis()))
        refreshKey++
        when (pendingAction) {
            PickAction.OPEN -> onOpen(uri.toString(), name)
            PickAction.ANNOTATE -> onAnnotate(uri.toString(), name)
            PickAction.ORGANIZE -> onOrganize(uri.toString(), name)
            PickAction.FILL_FORM -> onFillForm(uri.toString(), name)
            PickAction.SIGN -> onSign(uri.toString(), name)
            PickAction.TOOLS -> onFileMenu(uri.toString(), name)
            PickAction.CONVERT_TXT -> produce("Text export", "${stemOf(name)}.txt", "text/plain") { dest ->
                val chars = PdfOps.exportText(context, uri, null, dest, false)
                "$chars characters"
            }
            PickAction.CONVERT_HTML -> produce("HTML export", "${stemOf(name)}.html", "text/html") { dest ->
                val chars = PdfOps.exportText(context, uri, null, dest, true)
                "$chars characters"
            }
            PickAction.EXPORT_IMAGES -> {
                pickedToolTarget = uri to name
                exportImagesFolderPicker.launch(null)
            }
            PickAction.COMPRESS -> {
                pickedToolTarget = uri to name
                activeDialog = "compress"
            }
            PickAction.WATERMARK -> {
                pickedToolTarget = uri to name
                activeDialog = "watermark"
            }
            PickAction.PAGE_NUMBERS -> {
                pickedToolTarget = uri to name
                activeDialog = "pagenums"
            }
            PickAction.PROTECT -> {
                pickedToolTarget = uri to name
                activeDialog = "password"
            }
            PickAction.UNLOCK -> produce("Unlocked PDF", "${stemOf(name)}_unlocked.pdf") { dest ->
                PdfOps.removePassword(context, uri, null, dest)
                "Password removed"
            }
            PickAction.PRINT -> {
                scope.launch {
                    runCatching { printPdf(context, uri, name, null) }
                        .onFailure { notify(it.message ?: "Print failed") }
                }
            }
        }
    }

    val builderImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.GetMultipleContents()) { uris ->
        if (uris.isNotEmpty()) {
            builderPages = builderPages + uris.map { BuilderPage(it) }
            if (!showScanSheet) showBuilderSheet = true
        }
    }

    val mergeAddPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            val added = uris.map { u ->
                val (n, s) = queryFileMeta(context, u)
                MergeSource(u, n, s)
            }
            mergeSources = mergeSources + added
            showMergeSheet = true
        }
    }

    val captureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = captureUri
        if (ok && uri != null) {
            builderPages = builderPages + BuilderPage(uri)
        }
    }

    fun launchPick(action: PickAction) {
        pendingAction = action
        filePicker.launch(arrayOf("application/pdf"))
    }

    fun startCameraCapture() {
        val dir = File(context.cacheDir, "scans").apply { mkdirs() }
        val file = File(dir, "scan_${System.currentTimeMillis()}.jpg")
        val uri = runCatching {
            FileProvider.getUriForFile(context, context.packageName + ".fileprovider", file)
        }.getOrNull()
        if (uri == null) notify("Could not open camera")
        else {
            captureUri = uri
            captureLauncher.launch(uri)
        }
    }

    val allFiles = remember(refreshKey) { store.list() }
    val filteredFiles = remember(allFiles, starredOnly, sort, query) {
        val base = if (starredOnly) allFiles.filter { it.starred } else allFiles
        val searched = if (query.isBlank()) base else base.filter { it.name.contains(query, ignoreCase = true) }
        when (sort) {
            SortMode.DATE -> searched.sortedByDescending { it.lastOpened }
            SortMode.NAME -> searched.sortedBy { it.name.lowercase(Locale.ROOT) }
            SortMode.SIZE -> searched.sortedByDescending { it.size }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            if (mainTab == MainTab.HOME || mainTab == MainTab.FILES) {
                FloatingActionButton(
                    onClick = { showCreateSheet = true },
                    containerColor = BrandColors.Crimson,
                    contentColor = Color.White,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Create or open PDF")
                }
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                tonalElevation = 2.dp,
            ) {
                NavigationBar(containerColor = Color.Transparent, tonalElevation = 0.dp) {
                    MainTab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = mainTab == tab,
                            onClick = { mainTab = tab },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label, fontSize = 11.sp, fontWeight = if (mainTab == tab) FontWeight.SemiBold else FontWeight.Normal) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (mainTab) {
                MainTab.HOME -> HomeTabContent(
                    recentFiles = allFiles,
                    dark = dark,
                    onToggleTheme = {
                        val next = if (dark) ThemeMode.LIGHT else ThemeMode.DARK
                        onThemeModeChange(next)
                    },
                    onSearchClick = {
                        mainTab = MainTab.FILES
                        searchOpen = true
                    },
                    onOpen = { f ->
                        store.add(f.copy(lastOpened = System.currentTimeMillis()))
                        refreshKey++
                        onOpen(f.uri, f.name)
                    },
                    onOpenTools = { f -> onFileMenu(f.uri, f.name) },
                    onAnnotate = { f -> onAnnotate(f.uri, f.name) },
                    onOrganize = { f -> onOrganize(f.uri, f.name) },
                    onStar = { f -> store.toggleStar(f.uri); refreshKey++ },
                    onInfo = { infoFile = it },
                    onRemove = { f -> store.remove(f.uri); ThumbnailCache.remove(f.uri); refreshKey++ },
                    onViewAll = { mainTab = MainTab.FILES },
                    onQuickScan = {
                        builderIsScan = true
                        builderFilter = ScanFilter.ENHANCED
                        builderPageSize = PdfPageSize.A4
                        builderMargins = false
                        showScanSheet = true
                    },
                    onQuickImgToPdf = {
                        builderIsScan = false
                        builderFilter = ScanFilter.ORIGINAL
                        builderPageSize = PdfPageSize.A4
                        builderPages = emptyList()
                        showScanSheet = false
                        builderImagePicker.launch("image/*")
                    },
                    onQuickMerge = {
                        mergeSources = emptyList()
                        mergeAddPicker.launch(arrayOf("application/pdf"))
                    },
                    onQuickTextToPdf = { showTextToPdf = true },
                    onQuickAnnotate = { launchPick(PickAction.ANNOTATE) },
                    onQuickSign = { launchPick(PickAction.SIGN) },
                    onQuickForm = { launchPick(PickAction.FILL_FORM) },
                    onQuickOpen = { launchPick(PickAction.OPEN) },
                )

                MainTab.FILES -> FilesTabContent(
                    files = filteredFiles,
                    searchOpen = searchOpen,
                    query = query,
                    starredOnly = starredOnly,
                    sort = sort,
                    gridView = gridView,
                    onToggleSearch = {
                        searchOpen = !searchOpen
                        if (!searchOpen) query = ""
                    },
                    onQueryChange = { query = it },
                    onStarredOnlyChange = { starredOnly = it },
                    onSortChange = { sort = it },
                    onToggleGrid = {
                        gridView = !gridView
                        appPrefs.gridView = gridView
                    },
                    onOpenPicker = { launchPick(PickAction.OPEN) },
                    onOpen = { f ->
                        store.add(f.copy(lastOpened = System.currentTimeMillis()))
                        refreshKey++
                        onOpen(f.uri, f.name)
                    },
                    onTools = { f -> onFileMenu(f.uri, f.name) },
                    onAnnotate = { f -> onAnnotate(f.uri, f.name) },
                    onOrganize = { f -> onOrganize(f.uri, f.name) },
                    onStar = { f -> store.toggleStar(f.uri); refreshKey++ },
                    onInfo = { infoFile = it },
                    onRemove = { f -> store.remove(f.uri); ThumbnailCache.remove(f.uri); refreshKey++ },
                )

                MainTab.TOOLS -> ToolsTabContent(
                    onBlankPdf = {
                        produce("Blank PDF", timestampName("Blank")) { dest ->
                            PdfOps.createBlank(context, dest, PdfPageSize.A4)
                            "Single blank A4 page"
                        }
                    },
                    onScan = {
                        builderIsScan = true
                        builderFilter = ScanFilter.ENHANCED
                        builderPageSize = PdfPageSize.A4
                        builderMargins = false
                        showScanSheet = true
                    },
                    onImagesToPdf = {
                        builderIsScan = false
                        builderFilter = ScanFilter.ORIGINAL
                        builderPageSize = PdfPageSize.A4
                        builderPages = emptyList()
                        showScanSheet = false
                        builderImagePicker.launch("image/*")
                    },
                    onTextToPdf = { showTextToPdf = true },
                    onPdfToImages = { launchPick(PickAction.EXPORT_IMAGES) },
                    onPdfToText = { launchPick(PickAction.CONVERT_TXT) },
                    onPdfToHtml = { launchPick(PickAction.CONVERT_HTML) },
                    onAnnotate = { launchPick(PickAction.ANNOTATE) },
                    onFillForm = { launchPick(PickAction.FILL_FORM) },
                    onSign = { launchPick(PickAction.SIGN) },
                    onWatermark = { launchPick(PickAction.WATERMARK) },
                    onPageNumbers = { launchPick(PickAction.PAGE_NUMBERS) },
                    onMerge = {
                        mergeSources = emptyList()
                        mergeAddPicker.launch(arrayOf("application/pdf"))
                    },
                    onOrganize = { launchPick(PickAction.ORGANIZE) },
                    onCompress = { launchPick(PickAction.COMPRESS) },
                    onProtect = { launchPick(PickAction.PROTECT) },
                    onUnlock = { launchPick(PickAction.UNLOCK) },
                    onPrint = { launchPick(PickAction.PRINT) },
                )

                MainTab.SETTINGS -> SettingsTabContent(
                    appPrefs = appPrefs,
                    themeMode = themeMode,
                    onThemeModeChange = onThemeModeChange,
                    onClearCache = {
                        val freed = clearAppCache(context)
                        notify("Cleared ${formatSize(freed)} of temp files")
                    },
                    onClearHistory = { confirmClearHistory = true },
                    onNotify = { notify(it) },
                )
            }
            BusyOverlay(busy)
        }
    }

    // ---- Create / Import Quick Sheet ----
    if (showCreateSheet) {
        ModalBottomSheet(onDismissRequest = { showCreateSheet = false }, sheetState = sheetState) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp)) {
                Text("Create or open", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(14.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CreateTile(Icons.Rounded.FolderOpen, "Open PDF", BrandColors.Blue, Modifier.weight(1f)) {
                        showCreateSheet = false; launchPick(PickAction.OPEN)
                    }
                    CreateTile(Icons.Rounded.CameraAlt, "Scan", BrandColors.Crimson, Modifier.weight(1f)) {
                        showCreateSheet = false
                        builderIsScan = true
                        builderFilter = ScanFilter.ENHANCED
                        showScanSheet = true
                    }
                    CreateTile(Icons.Rounded.Image, "Img → PDF", BrandColors.Emerald, Modifier.weight(1f)) {
                        showCreateSheet = false
                        builderIsScan = false
                        builderFilter = ScanFilter.ORIGINAL
                        builderPages = emptyList()
                        showScanSheet = false
                        builderImagePicker.launch("image/*")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CreateTile(Icons.Rounded.Article, "Text → PDF", BrandColors.Indigo, Modifier.weight(1f)) {
                        showCreateSheet = false; showTextToPdf = true
                    }
                    CreateTile(Icons.Rounded.MergeType, "Merge", BrandColors.Violet, Modifier.weight(1f)) {
                        showCreateSheet = false
                        mergeSources = emptyList()
                        mergeAddPicker.launch(arrayOf("application/pdf"))
                    }
                    CreateTile(Icons.Rounded.NoteAdd, "Blank PDF", BrandColors.Teal, Modifier.weight(1f)) {
                        showCreateSheet = false
                        produce("Blank PDF", timestampName("Blank")) { dest ->
                            PdfOps.createBlank(context, dest, PdfPageSize.A4)
                            "Blank A4 page"
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }

    // ---- Scan & Images-to-PDF Builder Sheet ----
    if (showScanSheet || showBuilderSheet) {
        val isScan = showScanSheet
        ModalBottomSheet(
            onDismissRequest = { showScanSheet = false; showBuilderSheet = false },
            sheetState = sheetState,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    if (isScan) "Scan to PDF" else "Images → PDF Builder",
                    style = MaterialTheme.typography.titleLarge,
                )
                if (builderPages.isNotEmpty()) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(builderPages.size) { idx ->
                            val item = builderPages[idx]
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Box(modifier = Modifier.width(96.dp).aspectRatio(0.74f)) {
                                    if (item.uri != null) {
                                        LocalImageThumb(item.uri, item.rotation, Modifier.fillMaxSize())
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.White)
                                                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text("Blank", color = Color(0xFF667085), fontSize = 12.sp)
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xCC14161D))
                                            .clickable { builderPages = builderPages.filterIndexed { i, _ -> i != idx } },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Remove", tint = Color.White, modifier = Modifier.size(13.dp))
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = Color(0xCC14161D),
                                        modifier = Modifier.align(Alignment.BottomStart).padding(4.dp),
                                    ) {
                                        Text("${idx + 1}", color = Color.White, fontSize = 10.sp, modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp))
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (idx > 0) {
                                                val l = builderPages.toMutableList()
                                                val it = l.removeAt(idx); l.add(idx - 1, it)
                                                builderPages = l
                                            }
                                        },
                                        enabled = idx > 0,
                                        modifier = Modifier.size(28.dp),
                                    ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    IconButton(
                                        onClick = {
                                            val l = builderPages.toMutableList()
                                            l[idx] = item.copy(rotation = item.rotation + 90)
                                            builderPages = l
                                        },
                                        modifier = Modifier.size(28.dp),
                                    ) { Icon(Icons.Rounded.RotateRight, contentDescription = "Rotate", modifier = Modifier.size(16.dp)) }
                                    IconButton(
                                        onClick = {
                                            if (idx < builderPages.lastIndex) {
                                                val l = builderPages.toMutableList()
                                                val it = l.removeAt(idx); l.add(idx + 1, it)
                                                builderPages = l
                                            }
                                        },
                                        enabled = idx < builderPages.lastIndex,
                                        modifier = Modifier.size(28.dp),
                                    ) { Icon(Icons.Rounded.ChevronRight, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        if (isScan) "Capture pages with your camera or pick photos from the gallery."
                        else "Add one or more images to turn into a crisp PDF.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                // Filter & page size chips
                Text("Enhancement filter", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScanFilter.entries.forEach { f ->
                        FilterChip(selected = builderFilter == f, onClick = { builderFilter = f }, label = { Text(f.label) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    PdfPageSize.entries.forEach { ps ->
                        FilterChip(selected = builderPageSize == ps, onClick = { builderPageSize = ps }, label = { Text(ps.label) })
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text("Add white margins", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = builderMargins, onCheckedChange = { builderMargins = it })
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(onClick = { startCameraCapture() }) {
                        Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp)); Text("Camera")
                    }
                    TextButton(onClick = { builderImagePicker.launch("image/*") }) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp)); Text("Gallery")
                    }
                    if (!isScan) {
                        TextButton(onClick = { builderPages = builderPages + BuilderPage(null) }) {
                            Icon(Icons.Rounded.NoteAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp)); Text("Blank")
                        }
                    }
                }

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = { builderPages = emptyList() }, enabled = builderPages.isNotEmpty()) { Text("Clear") }
                    Spacer(Modifier.weight(1f))
                    Button(
                        enabled = builderPages.isNotEmpty(),
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            val items = builderPages
                            val sz = builderPageSize
                            val flt = builderFilter
                            val mrg = if (builderMargins) 24f else 0f
                            showScanSheet = false
                            showBuilderSheet = false
                            produce(
                                title = if (isScan) "Scanned PDF" else "Images PDF",
                                suggested = timestampName(if (isScan) "Scan" else "Images"),
                            ) { dest ->
                                val count = PdfOps.createFromItems(
                                    ctx = context,
                                    items = items.map { it.uri },
                                    dest = dest,
                                    pageSize = sz,
                                    marginPt = mrg,
                                    filter = flt,
                                    rotations = items.map { it.rotation },
                                )
                                "$count page${if (count == 1) "" else "s"} · ${flt.label}"
                            }
                            builderPages = emptyList()
                        },
                    ) { Text("Create PDF (${builderPages.size})") }
                }
            }
        }
    }

    // ---- Merge Reorder Sheet ----
    if (showMergeSheet) {
        ModalBottomSheet(onDismissRequest = { showMergeSheet = false }, sheetState = sheetState) {
            Column(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Merge PDFs", style = MaterialTheme.typography.titleLarge)
                if (mergeSources.isEmpty()) {
                    Text("Pick 2 or more PDFs to combine in order.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                } else {
                    LazyColumn(modifier = Modifier.fillMaxWidth().height((mergeSources.size * 64).coerceAtMost(280).dp)) {
                        items(mergeSources.size) { idx ->
                            val src = mergeSources[idx]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("${idx + 1}.", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(24.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(src.name, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleSmall)
                                    Text(formatSize(src.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                IconButton(
                                    onClick = {
                                        if (idx > 0) {
                                            val l = mergeSources.toMutableList()
                                            val it = l.removeAt(idx); l.add(idx - 1, it)
                                            mergeSources = l
                                        }
                                    },
                                    enabled = idx > 0,
                                    modifier = Modifier.size(30.dp),
                                ) { Icon(Icons.Rounded.ChevronLeft, contentDescription = null, modifier = Modifier.rotate(90f).size(18.dp)) }
                                IconButton(
                                    onClick = { mergeSources = mergeSources.filterIndexed { i, _ -> i != idx } },
                                    modifier = Modifier.size(30.dp),
                                ) { Icon(Icons.Rounded.Close, contentDescription = "Remove", modifier = Modifier.size(16.dp)) }
                            }
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    TextButton(onClick = { mergeAddPicker.launch(arrayOf("application/pdf")) }) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp)); Text("Add PDFs")
                    }
                    Spacer(Modifier.weight(1f))
                    Button(
                        enabled = mergeSources.size >= 2,
                        shape = RoundedCornerShape(12.dp),
                        onClick = {
                            val list = mergeSources.map { it.uri }
                            showMergeSheet = false
                            produce("Merged PDF", timestampName("Merged")) { dest ->
                                PdfOps.merge(context, list, null, dest)
                                "Merged ${list.size} PDFs"
                            }
                        },
                    ) { Text("Merge (${mergeSources.size})") }
                }
            }
        }
    }

    // ---- Text / Markdown -> PDF Sheet ----
    if (showTextToPdf) {
        var title by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTextToPdf = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Text / Markdown → PDF", fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Supports # Headings, - bullet lists, and --- dividers.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Document title (optional)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Content") },
                        minLines = 5,
                        maxLines = 10,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(
                    enabled = body.isNotBlank() || title.isNotBlank(),
                    onClick = {
                        val t = title.trim()
                        val b = body
                        showTextToPdf = false
                        val suggested = (t.ifBlank { "Document" }.replace(Regex("[^A-Za-z0-9_-]"), "_").take(40)) + ".pdf"
                        produce("Text → PDF", suggested) { dest ->
                            val pages = PdfOps.createFromText(context, t, b, dest)
                            "$pages page${if (pages == 1) "" else "s"}"
                        }
                    },
                ) { Text("Create PDF") }
            },
            dismissButton = { TextButton(onClick = { showTextToPdf = false }) { Text("Cancel") } },
        )
    }

    // ---- Shared dialogs triggered from Tools tab ----
    when (activeDialog) {
        "compress" -> {
            val target = pickedToolTarget
            CompressPdfDialog(
                onConfirm = { w, q, label ->
                    activeDialog = null
                    if (target != null) {
                        produce("Compressed PDF", "${stemOf(target.second)}_compressed.pdf") { dest ->
                            val (b, a) = PdfOps.compress(context, target.first, null, w, q, dest)
                            val pct = if (b > 0L) ((b - a) * 100L / b).coerceAtLeast(0L) else 0L
                            "$label: ${formatSize(b)} → ${formatSize(a)} (−$pct%)"
                        }
                    }
                },
                onDismiss = { activeDialog = null },
            )
        }
        "watermark" -> {
            val target = pickedToolTarget
            WatermarkDialog(
                onApply = { cfg ->
                    activeDialog = null
                    if (target != null) {
                        produce("Watermarked PDF", "${stemOf(target.second)}_watermarked.pdf") { dest ->
                            PdfOps.addWatermark(context, target.first, null, cfg, dest)
                            "Watermark added"
                        }
                    }
                },
                onDismiss = { activeDialog = null },
            )
        }
        "pagenums" -> {
            val target = pickedToolTarget
            PageNumbersDialog(
                onApply = { cfg ->
                    activeDialog = null
                    if (target != null) {
                        produce("Numbered PDF", "${stemOf(target.second)}_numbered.pdf") { dest ->
                            PdfOps.addPageNumbers(context, target.first, null, cfg, dest)
                            "Page numbers added"
                        }
                    }
                },
                onDismiss = { activeDialog = null },
            )
        }
        "password" -> {
            val target = pickedToolTarget
            ProtectPdfDialog(
                onSet = { pwd, allowPrint, allowCopy ->
                    activeDialog = null
                    if (target != null) {
                        produce("Protected PDF", "${stemOf(target.second)}_protected.pdf") { dest ->
                            PdfOps.setPassword(context, target.first, null, pwd, pwd, dest, allowPrint, allowCopy)
                            "AES-128 encrypted"
                        }
                    }
                },
                onDismiss = { activeDialog = null },
            )
        }
    }

    infoFile?.let { file ->
        AlertDialog(
            onDismissRequest = { infoFile = null },
            shape = RoundedCornerShape(22.dp),
            title = { Text(file.name, maxLines = 2, fontWeight = FontWeight.SemiBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InfoLine("Size", formatSize(file.size))
                    if (file.pageCount > 0) InfoLine("Pages", "${file.pageCount}")
                    if (file.lastPage > 0) InfoLine("Last read page", "${file.lastPage + 1}")
                    InfoLine("Opened", formatDate(file.lastOpened))
                    InfoLine("Starred", if (file.starred) "Yes" else "No")
                }
            },
            confirmButton = { TextButton(onClick = { infoFile = null }) { Text("Close") } },
        )
    }

    if (confirmClearHistory) {
        AlertDialog(
            onDismissRequest = { confirmClearHistory = false },
            shape = RoundedCornerShape(22.dp),
            title = { Text("Clear recent files?", fontWeight = FontWeight.SemiBold) },
            text = { Text("This removes your recent list inside DocReader. Your actual PDF files on storage are untouched.") },
            confirmButton = {
                Button(onClick = {
                    store.clearAll()
                    refreshKey++
                    confirmClearHistory = false
                    notify("Recent history cleared")
                }) { Text("Clear") }
            },
            dismissButton = { TextButton(onClick = { confirmClearHistory = false }) { Text("Cancel") } },
        )
    }

    pendingResult.value?.let { result ->
        ResultPreview(
            file = result,
            title = pendingTitle,
            suggestedName = pendingSuggested,
            mime = pendingMime,
            note = pendingNote,
            onOpen = { openUri, _ -> registerAndOpen(openUri) },
            onDiscard = {
                runCatching { result.delete() }
                pendingResult.value = null
            },
        )
    }
}

// ================================================================ HOME TAB

@Composable
private fun HomeTabContent(
    recentFiles: List<RecentFile>,
    dark: Boolean,
    onToggleTheme: () -> Unit,
    onSearchClick: () -> Unit,
    onOpen: (RecentFile) -> Unit,
    onOpenTools: (RecentFile) -> Unit,
    onAnnotate: (RecentFile) -> Unit,
    onOrganize: (RecentFile) -> Unit,
    onStar: (RecentFile) -> Unit,
    onInfo: (RecentFile) -> Unit,
    onRemove: (RecentFile) -> Unit,
    onViewAll: () -> Unit,
    onQuickScan: () -> Unit,
    onQuickImgToPdf: () -> Unit,
    onQuickMerge: () -> Unit,
    onQuickTextToPdf: () -> Unit,
    onQuickAnnotate: () -> Unit,
    onQuickSign: () -> Unit,
    onQuickForm: () -> Unit,
    onQuickOpen: () -> Unit,
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 96.dp),
    ) {
        // Brand Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .background(
                            Brush.linearGradient(listOf(BrandColors.Crimson, Color(0xFF991B1B))),
                            RoundedCornerShape(11.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.White, modifier = Modifier.size(21.dp))
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("DocReader", style = MaterialTheme.typography.headlineMedium, fontSize = 23.sp)
                    Text(
                        "Read, edit, convert & sign",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onSearchClick) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search")
                }
                IconButton(onClick = onToggleTheme) {
                    Icon(if (dark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode, contentDescription = "Switch theme")
                }
            }
        }

        // Continue Reading Hero Card
        recentFiles.firstOrNull()?.let { latest ->
            item {
                val progress = if (latest.pageCount > 0) {
                    ((latest.lastPage + 1).toFloat() / latest.pageCount.toFloat()).coerceIn(0f, 1f)
                } else 0f
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                        .clickable { onOpen(latest) },
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        PdfPreviewThumb(
                            uri = latest.uri,
                            modifier = Modifier.width(66.dp).height(88.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "CONTINUE READING",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                latest.name,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                buildString {
                                    if (latest.pageCount > 0) append("Page ${latest.lastPage + 1} of ${latest.pageCount}  ·  ")
                                    append(formatDate(latest.lastOpened))
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (latest.pageCount > 0) {
                                Spacer(Modifier.height(8.dp))
                                LinearProgressIndicator(
                                    progress = { progress },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                MiniActionBadge(Icons.Rounded.PlayArrow, "Resume", BrandColors.Crimson) { onOpen(latest) }
                                MiniActionBadge(Icons.Rounded.Build, "Tools", BrandColors.Indigo) { onOpenTools(latest) }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
        }

        // Quick Tools Strip
        item {
            SectionHeader("Quick tools", modifier = Modifier.padding(horizontal = 18.dp, vertical = 4.dp))
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                QuickToolCard(Icons.Rounded.CameraAlt, "Scan", BrandColors.Crimson, onQuickScan)
                QuickToolCard(Icons.Rounded.Image, "Img → PDF", BrandColors.Emerald, onQuickImgToPdf)
                QuickToolCard(Icons.Rounded.MergeType, "Merge", BrandColors.Indigo, onQuickMerge)
                QuickToolCard(Icons.Rounded.Article, "Text → PDF", BrandColors.Blue, onQuickTextToPdf)
                QuickToolCard(Icons.Rounded.Draw, "Annotate", BrandColors.Amber, onQuickAnnotate)
                QuickToolCard(Icons.Rounded.EditNote, "Sign", BrandColors.Violet, onQuickSign)
                QuickToolCard(Icons.Rounded.Assignment, "Form", BrandColors.Teal, onQuickForm)
                QuickToolCard(Icons.Rounded.FolderOpen, "Open", BrandColors.Slate, onQuickOpen)
            }
            Spacer(Modifier.height(18.dp))
        }

        // Recent files list
        item {
            SectionHeader(
                title = "Recent documents",
                modifier = Modifier.padding(horizontal = 18.dp),
                actionLabel = if (recentFiles.size > 4) "See all" else null,
                onAction = onViewAll,
            )
            Spacer(Modifier.height(6.dp))
        }

        if (recentFiles.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        }
                        Spacer(Modifier.height(12.dp))
                        Text("No documents yet", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Open a PDF from your phone, scan pages, or convert photos into a PDF.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(14.dp))
                        Button(onClick = onQuickOpen, shape = RoundedCornerShape(12.dp)) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Open PDF")
                        }
                    }
                }
            }
        } else {
            items(recentFiles.take(10), key = { it.uri }) { file ->
                DocListRow(
                    file = file,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    onClick = { onOpen(file) },
                    onTools = { onOpenTools(file) },
                    onAnnotate = { onAnnotate(file) },
                    onOrganize = { onOrganize(file) },
                    onStar = { onStar(file) },
                    onInfo = { onInfo(file) },
                    onRemove = { onRemove(file) },
                )
            }
        }
    }
}

// ================================================================ FILES TAB

@Composable
private fun FilesTabContent(
    files: List<RecentFile>,
    searchOpen: Boolean,
    query: String,
    starredOnly: Boolean,
    sort: SortMode,
    gridView: Boolean,
    onToggleSearch: () -> Unit,
    onQueryChange: (String) -> Unit,
    onStarredOnlyChange: (Boolean) -> Unit,
    onSortChange: (SortMode) -> Unit,
    onToggleGrid: () -> Unit,
    onOpenPicker: () -> Unit,
    onOpen: (RecentFile) -> Unit,
    onTools: (RecentFile) -> Unit,
    onAnnotate: (RecentFile) -> Unit,
    onOrganize: (RecentFile) -> Unit,
    onStar: (RecentFile) -> Unit,
    onInfo: (RecentFile) -> Unit,
    onRemove: (RecentFile) -> Unit,
) {
    var sortMenuOpen by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (searchOpen) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search library…") },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f),
                )
                IconButton(onClick = onToggleSearch) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close search")
                }
            } else {
                Text("Files", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onToggleSearch) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                IconButton(onClick = onToggleGrid) {
                    Icon(if (gridView) Icons.Rounded.ViewList else Icons.Rounded.GridView, contentDescription = "Toggle view")
                }
                Box {
                    IconButton(onClick = { sortMenuOpen = true }) { Icon(Icons.Rounded.Sort, contentDescription = "Sort") }
                    DropdownMenu(expanded = sortMenuOpen, onDismissRequest = { sortMenuOpen = false }) {
                        SortMode.entries.forEach { m ->
                            DropdownMenuItem(
                                text = { Text("Sort by ${m.label}") },
                                trailingIcon = if (sort == m) {
                                    { Icon(Icons.Rounded.Check, contentDescription = null) }
                                } else null,
                                onClick = { sortMenuOpen = false; onSortChange(m) },
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FilterChip(selected = !starredOnly, onClick = { onStarredOnlyChange(false) }, label = { Text("All") })
            FilterChip(
                selected = starredOnly,
                onClick = { onStarredOnlyChange(true) },
                label = { Text("Starred") },
                leadingIcon = { Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(16.dp)) },
            )
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onOpenPicker) {
                Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Browse")
            }
        }

        if (files.isEmpty()) {
            InfoMessage(
                title = if (query.isNotBlank()) "No matches" else if (starredOnly) "No starred files" else "Library is empty",
                text = if (query.isNotBlank()) "Try a different search term." else "Tap Browse to open any PDF on your device.",
                icon = Icons.Rounded.Folder,
                actionLabel = if (query.isBlank() && !starredOnly) "Open PDF" else null,
                onAction = if (query.isBlank() && !starredOnly) onOpenPicker else null,
            )
        } else if (gridView) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(files, key = { it.uri }) { file ->
                    DocGridCard(file, onClick = { onOpen(file) }, onStar = { onStar(file) }, onTools = { onTools(file) })
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(files, key = { it.uri }) { file ->
                    DocListRow(
                        file = file,
                        onClick = { onOpen(file) },
                        onTools = { onTools(file) },
                        onAnnotate = { onAnnotate(file) },
                        onOrganize = { onOrganize(file) },
                        onStar = { onStar(file) },
                        onInfo = { onInfo(file) },
                        onRemove = { onRemove(file) },
                    )
                }
            }
        }
    }
}

// ================================================================ TOOLS TAB

@Composable
private fun ToolsTabContent(
    onBlankPdf: () -> Unit,
    onScan: () -> Unit,
    onImagesToPdf: () -> Unit,
    onTextToPdf: () -> Unit,
    onPdfToImages: () -> Unit,
    onPdfToText: () -> Unit,
    onPdfToHtml: () -> Unit,
    onAnnotate: () -> Unit,
    onFillForm: () -> Unit,
    onSign: () -> Unit,
    onWatermark: () -> Unit,
    onPageNumbers: () -> Unit,
    onMerge: () -> Unit,
    onOrganize: () -> Unit,
    onCompress: () -> Unit,
    onProtect: () -> Unit,
    onUnlock: () -> Unit,
    onPrint: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Column {
            Text("PDF Tools", style = MaterialTheme.typography.headlineMedium)
            Text(
                "All tools run 100% offline on your device",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        ToolsGridSection("Create & Convert") {
            ToolGridRow(
                ToolDef(Icons.Rounded.CameraAlt, "Scan to PDF", "Camera + filters", BrandColors.Crimson, onScan),
                ToolDef(Icons.Rounded.Image, "Images → PDF", "JPG, PNG, WebP", BrandColors.Emerald, onImagesToPdf),
            )
            ToolGridRow(
                ToolDef(Icons.Rounded.Article, "Text → PDF", "Markdown supported", BrandColors.Indigo, onTextToPdf),
                ToolDef(Icons.Rounded.NoteAdd, "Blank PDF", "Fresh A4 document", BrandColors.Teal, onBlankPdf),
            )
            ToolGridRow(
                ToolDef(Icons.Rounded.AutoAwesome, "PDF → Images", "Export pages PNG", BrandColors.Amber, onPdfToImages),
                ToolDef(Icons.Rounded.TextSnippet, "PDF → Text", "Extract .txt file", BrandColors.Blue, onPdfToText),
            )
            ToolGridRow(
                ToolDef(Icons.Rounded.Article, "PDF → HTML", "Styled web page", BrandColors.Violet, onPdfToHtml),
                null,
            )
        }

        ToolsGridSection("Edit & Sign") {
            ToolGridRow(
                ToolDef(Icons.Rounded.Draw, "Edit & Annotate", "Pen, text, shapes", BrandColors.Crimson, onAnnotate),
                ToolDef(Icons.Rounded.EditNote, "Sign PDF", "Transparent + cert", BrandColors.Violet, onSign),
            )
            ToolGridRow(
                ToolDef(Icons.Rounded.Assignment, "Fill Forms", "AcroForm + flatten", BrandColors.Indigo, onFillForm),
                ToolDef(Icons.Rounded.BrandingWatermark, "Watermark", "Custom stamp", BrandColors.Blue, onWatermark),
            )
            ToolGridRow(
                ToolDef(Icons.Rounded.FormatListNumbered, "Page Numbers", "Header / Footer", BrandColors.Teal, onPageNumbers),
                null,
            )
        }

        ToolsGridSection("Organize & Optimize") {
            ToolGridRow(
                ToolDef(Icons.Rounded.MergeType, "Merge PDFs", "Combine & reorder", BrandColors.Indigo, onMerge),
                ToolDef(Icons.Rounded.GridView, "Organize Pages", "Rotate, split, delete", BrandColors.Teal, onOrganize),
            )
            ToolGridRow(
                ToolDef(Icons.Rounded.Compress, "Compress PDF", "Reduce file size", BrandColors.Crimson, onCompress),
                ToolDef(Icons.Rounded.Print, "Print PDF", "System print", BrandColors.Slate, onPrint),
            )
        }

        ToolsGridSection("Security") {
            ToolGridRow(
                ToolDef(Icons.Rounded.Lock, "Protect PDF", "AES-128 password", BrandColors.Crimson, onProtect),
                ToolDef(Icons.Rounded.LockOpen, "Unlock PDF", "Remove password", BrandColors.Emerald, onUnlock),
            )
        }
        Spacer(Modifier.height(16.dp))
    }
}

private data class ToolDef(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val accent: Color,
    val onClick: () -> Unit,
)

@Composable
private fun ToolsGridSection(title: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(start = 2.dp),
        )
        content()
    }
}

@Composable
private fun ToolGridRow(left: ToolDef, right: ToolDef?) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ToolGridCard(left, Modifier.weight(1f))
        if (right != null) ToolGridCard(right, Modifier.weight(1f))
        else Spacer(Modifier.weight(1f))
    }
}

@Composable
private fun ToolGridCard(def: ToolDef, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.clickable(onClick = def.onClick),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(tintSurface(def.accent), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(def.icon, contentDescription = null, tint = def.accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(def.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(def.subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

// ================================================================ SETTINGS TAB

@Composable
private fun SettingsTabContent(
    appPrefs: AppPrefs,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit,
    onNotify: (String) -> Unit,
) {
    val context = LocalContext.current
    var readingMode by remember { mutableStateOf(appPrefs.defaultReadingMode) }
    var scrollMode by remember { mutableStateOf(appPrefs.defaultScrollMode) }
    var keepOn by remember { mutableStateOf(appPrefs.keepScreenOn) }
    var cacheBytes by remember { mutableStateOf(cacheSizeBytes(context)) }
    var sigCount by remember { mutableStateOf(appPrefs.savedSignatures().size) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)

        // Appearance
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Appearance", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        FilterChip(
                            selected = themeMode == m,
                            onClick = { onThemeModeChange(m) },
                            label = { Text(m.label) },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Default reading filter", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ReadingMode.entries.forEach { m ->
                        FilterChip(
                            selected = readingMode == m,
                            onClick = { readingMode = m; appPrefs.defaultReadingMode = m },
                            label = { Text(m.label) },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Text("Default scroll direction", style = MaterialTheme.typography.titleSmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ScrollMode.entries.forEach { m ->
                        FilterChip(
                            selected = scrollMode == m,
                            onClick = { scrollMode = m; appPrefs.defaultScrollMode = m },
                            label = { Text(m.label) },
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text("Keep screen on", style = MaterialTheme.typography.titleSmall)
                        Text("While reading documents", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Switch(checked = keepOn, onCheckedChange = { keepOn = it; appPrefs.keepScreenOn = it })
                }
            }
        }

        // Storage & Privacy
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        onClearCache()
                        cacheBytes = cacheSizeBytes(context)
                    }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.CleaningServices, contentDescription = null, tint = BrandColors.Teal)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Clear temp cache", style = MaterialTheme.typography.titleSmall)
                        Text("Currently ${formatSize(cacheBytes)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(start = 54.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable {
                        appPrefs.savedSignatures().forEach { appPrefs.removeSignature(it.id) }
                        sigCount = 0
                        onNotify("Saved signatures cleared")
                    }.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.EditNote, contentDescription = null, tint = BrandColors.Violet)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Saved signatures", style = MaterialTheme.typography.titleSmall)
                        Text("$sigCount stored · tap to clear", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(start = 54.dp), color = MaterialTheme.colorScheme.outlineVariant)
                Row(
                    modifier = Modifier.fillMaxWidth().clickable(onClick = onClearHistory).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Clear recent list", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                        Text("Does not delete files on storage", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }

        // About card
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .background(BrandColors.Crimson, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, tint = Color.White)
                }
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("DocReader v2.0", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Offline PDF reader, editor, scanner & converter powered by PdfRenderer & PDFBox-Android.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        Spacer(Modifier.height(16.dp))
    }
}

// ================================================================ SHARED HOME COMPONENTS

@Composable
private fun DocListRow(
    file: RecentFile,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    onTools: () -> Unit,
    onAnnotate: () -> Unit,
    onOrganize: () -> Unit,
    onStar: () -> Unit,
    onInfo: () -> Unit,
    onRemove: () -> Unit,
) {
    var menuOpen by remember { mutableStateOf(false) }
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PdfPreviewThumb(
                uri = file.uri,
                modifier = Modifier.width(46.dp).height(62.dp),
                targetWidth = 180,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        file.name,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    if (file.starred) {
                        Icon(Icons.Rounded.Star, contentDescription = null, tint = BrandColors.GoldStar, modifier = Modifier.size(14.dp))
                    }
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    buildString {
                        if (file.pageCount > 0) append("${file.pageCount}p · ")
                        append(formatSize(file.size))
                        append(" · ")
                        append(formatDate(file.lastOpened))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            Box {
                IconButton(onClick = { menuOpen = true }) {
                    Icon(Icons.Rounded.MoreVert, contentDescription = "More")
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(text = { Text("Edit & annotate") }, leadingIcon = { Icon(Icons.Rounded.Draw, null) }, onClick = { menuOpen = false; onAnnotate() })
                    DropdownMenuItem(text = { Text("Organize pages") }, leadingIcon = { Icon(Icons.Rounded.GridView, null) }, onClick = { menuOpen = false; onOrganize() })
                    DropdownMenuItem(text = { Text("All PDF tools") }, leadingIcon = { Icon(Icons.Rounded.Build, null) }, onClick = { menuOpen = false; onTools() })
                    DropdownMenuItem(
                        text = { Text(if (file.starred) "Unstar" else "Star") },
                        leadingIcon = { Icon(if (file.starred) Icons.Rounded.Star else Icons.Rounded.StarBorder, null) },
                        onClick = { menuOpen = false; onStar() },
                    )
                    DropdownMenuItem(text = { Text("File info") }, leadingIcon = { Icon(Icons.Rounded.Info, null) }, onClick = { menuOpen = false; onInfo() })
                    DropdownMenuItem(text = { Text("Remove from list") }, leadingIcon = { Icon(Icons.Rounded.DeleteOutline, null) }, onClick = { menuOpen = false; onRemove() })
                }
            }
        }
    }
}

@Composable
private fun DocGridCard(
    file: RecentFile,
    onClick: () -> Unit,
    onStar: () -> Unit,
    onTools: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(modifier = Modifier.fillMaxWidth().aspectRatio(0.76f)) {
                PdfPreviewThumb(uri = file.uri, modifier = Modifier.fillMaxSize(), targetWidth = 300)
                IconButton(
                    onClick = onStar,
                    modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).size(28.dp).clip(CircleShape).background(Color(0x8814161D)),
                ) {
                    Icon(
                        if (file.starred) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Star",
                        tint = if (file.starred) BrandColors.GoldStar else Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(file.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(formatSize(file.size), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TextButton(onClick = onTools, contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp), modifier = Modifier.height(26.dp)) {
                    Text("Tools", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun QuickToolCard(icon: ImageVector, label: String, accent: Color, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(15.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.width(82.dp).clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(40.dp).background(tintSurface(accent), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.height(6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
        }
    }
}

@Composable
private fun CreateTile(icon: ImageVector, label: String, accent: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = modifier.clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier.padding(vertical = 16.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier.size(42.dp).background(tintSurface(accent), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(icon, contentDescription = label, tint = accent, modifier = Modifier.size(22.dp))
            }
            Spacer(Modifier.height(8.dp))
            Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}

@Composable
private fun MiniActionBadge(icon: ImageVector, label: String, accent: Color, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(tintSurface(accent))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
        Spacer(Modifier.width(4.dp))
        Text(label, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun LocalImageThumb(uri: Uri, rotation: Int, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bmp by produceState<Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val b = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, b) }
                var s = 1
                while (b.outWidth / s > 320 || b.outHeight / s > 320) s *= 2
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = s })
                }
            }.getOrNull()
        }
    }
    Box(
        modifier = modifier.clip(RoundedCornerShape(10.dp)).background(Color(0xFF232734)),
        contentAlignment = Alignment.Center,
    ) {
        val b = bmp
        if (b != null) {
            Image(
                bitmap = b.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().rotate(rotation.toFloat()),
            )
        }
    }
}

private fun timestampName(prefix: String): String =
    "${prefix}_${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())}.pdf"
