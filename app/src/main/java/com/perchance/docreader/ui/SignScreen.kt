package com.perchance.docreader.ui

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.Path as AndroidPath
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.perchance.docreader.data.AppPrefs
import com.perchance.docreader.data.SavedSignature
import com.perchance.docreader.data.stemOf
import com.perchance.docreader.pdf.PdfDocumentHandle
import com.perchance.docreader.pdf.PdfOps
import com.perchance.docreader.pdf.SIGNATURE_COLORS
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.roundToInt

/**
 * Full-featured Signature studio:
 * - Transparent PNG drawn signature (no white box!)
 * - Ink color picker & stroke weight
 * - Fixed pointer handling so vertical strokes never get stolen by parent scroll
 * - Saved Signatures library (save & reuse across documents)
 * - Live page preview with tap-to-place & size slider
 * - Optional RSA-2048 / SHA-256 digital certificate
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SignScreen(
    uri: String,
    name: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val appPrefs = remember { AppPrefs(context.applicationContext) }

    DocumentGate(uri = uri, onAbort = onBack) { handle, password ->
        var strokes by remember { mutableStateOf<List<List<Offset>>>(emptyList()) }
        var current by remember { mutableStateOf<List<Offset>>(emptyList()) }
        var inkColor by remember { mutableStateOf(SIGNATURE_COLORS.first()) }
        var strokeWidth by remember { mutableStateOf(6f) }

        var signer by remember { mutableStateOf(appPrefs.defaultSignerName) }
        var reason by remember { mutableStateOf("Approved") }
        var location by remember { mutableStateOf("") }
        var targetPage by remember { mutableStateOf((handle.pageCount - 1).coerceAtLeast(0)) }
        var stampVisible by remember { mutableStateOf(true) }
        var digitalCert by remember { mutableStateOf(true) }

        // Placement on page (normalized center X/Y and width fraction)
        var centerX by remember { mutableStateOf(0.73f) }
        var centerY by remember { mutableStateOf(0.84f) }
        var sigScale by remember { mutableStateOf(0.32f) }

        var savedSigs by remember { mutableStateOf(appPrefs.savedSignatures()) }
        var busy by remember { mutableStateOf<String?>(null) }
        var errorText by remember { mutableStateOf<String?>(null) }
        var certNote by remember { mutableStateOf<String?>(null) }
        val pendingResult = remember { mutableStateOf<File?>(null) }
        var padActive by remember { mutableStateOf(false) }

        val previewBmp by produceState<Bitmap?>(initialValue = null, handle, targetPage) {
            value = withContext(Dispatchers.IO) { handle.render(targetPage, 700) }
        }

        fun signNow() {
            if (stampVisible && strokes.isEmpty()) {
                scope.launch { snackbar.showSnackbar("Draw or pick a signature first") }
                return
            }
            if (signer.isNotBlank()) appPrefs.defaultSignerName = signer.trim()
            scope.launch {
                busy = if (digitalCert) "Applying cryptographic signature…" else "Placing signature…"
                val out = File.createTempFile("docreader_signed_", ".pdf", context.cacheDir)
                val stamp: Bitmap? = if (stampVisible && strokes.isNotEmpty()) {
                    renderTransparentSignature(strokes, inkColor, strokeWidth)
                } else null

                val halfW = (sigScale / 2f).coerceIn(0.06f, 0.45f)
                val halfH = (halfW * 0.42f).coerceIn(0.03f, 0.25f)
                val left = (centerX - halfW).coerceIn(0f, 1f - 2 * halfW)
                val top = (centerY - halfH).coerceIn(0f, 1f - 2 * halfH)
                val rect = if (stamp != null) floatArrayOf(left, top, left + 2 * halfW, top + 2 * halfH) else null

                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        PdfOps.signDocument(
                            ctx = context,
                            uri = Uri.parse(uri),
                            password = password,
                            dest = Uri.fromFile(out),
                            signerName = signer.ifBlank { "DocReader User" },
                            reason = reason,
                            location = location,
                            stampPage = if (stamp != null) targetPage else -1,
                            stamp = stamp,
                            stampRect = rect,
                            digitalCert = digitalCert,
                        )
                    }
                }
                stamp?.recycle()
                busy = null
                outcome.onSuccess { description ->
                    certNote = description
                    pendingResult.value = out
                }.onFailure { err ->
                    runCatching { out.delete() }
                    errorText = err.message?.takeIf { it.isNotBlank() } ?: "Could not sign this PDF."
                }
            }
        }

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    title = { Text("Sign document", style = MaterialTheme.typography.titleMedium) },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        Button(
                            onClick = { signNow() },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                            modifier = Modifier.padding(end = 8.dp),
                        ) {
                            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Sign")
                        }
                    },
                )
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState(), enabled = !padActive)
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    // Saved signatures strip
                    if (savedSigs.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Saved signatures", style = MaterialTheme.typography.titleSmall)
                            Row(
                                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                savedSigs.forEach { sig ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                        modifier = Modifier
                                            .width(128.dp)
                                            .height(58.dp)
                                            .clickable {
                                                strokes = sig.strokes.map { s -> s.map { Offset(it.first, it.second) } }
                                                inkColor = sig.color
                                                strokeWidth = sig.strokeWidth
                                            },
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            Canvas(modifier = Modifier.fillMaxSize().padding(6.dp)) {
                                                drawSigStrokes(
                                                    sig.strokes.map { s -> s.map { Offset(it.first, it.second) } },
                                                    Color(sig.color),
                                                    (sig.strokeWidth * 0.45f).coerceIn(1.5f, 4f),
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    appPrefs.removeSignature(sig.id)
                                                    savedSigs = appPrefs.savedSignatures()
                                                },
                                                modifier = Modifier.align(Alignment.TopEnd).size(22.dp),
                                            ) {
                                                Icon(
                                                    Icons.Rounded.DeleteOutline,
                                                    contentDescription = "Delete",
                                                    tint = Color(0xFF991B1B),
                                                    modifier = Modifier.size(14.dp),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Draw pad card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Draw your signature", style = MaterialTheme.typography.titleSmall)
                                Row {
                                    IconButton(
                                        onClick = { if (strokes.isNotEmpty()) strokes = strokes.dropLast(1) },
                                        enabled = strokes.isNotEmpty(),
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.Undo, contentDescription = "Undo stroke", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = { strokes = emptyList(); current = emptyList() },
                                        enabled = strokes.isNotEmpty(),
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.Clear, contentDescription = "Clear", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (strokes.isNotEmpty()) {
                                                appPrefs.addSignature(
                                                    SavedSignature(
                                                        id = UUID.randomUUID().toString(),
                                                        label = signer.ifBlank { "Signature" },
                                                        color = inkColor,
                                                        strokeWidth = strokeWidth,
                                                        strokes = strokes.map { s -> s.map { it.x to it.y } },
                                                    ),
                                                )
                                                savedSigs = appPrefs.savedSignatures()
                                                scope.launch { snackbar.showSnackbar("Signature saved for reuse") }
                                            }
                                        },
                                        enabled = strokes.isNotEmpty(),
                                        modifier = Modifier.size(32.dp),
                                    ) {
                                        Icon(Icons.Rounded.BookmarkAdd, contentDescription = "Save signature", modifier = Modifier.size(18.dp))
                                    }
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(175.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .border(1.dp, Color(0xFFD6DAE4), RoundedCornerShape(12.dp)),
                            ) {
                                // Subtle signature baseline guide
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val y = size.height * 0.74f
                                    drawLine(
                                        color = Color(0x22000000),
                                        start = Offset(size.width * 0.08f, y),
                                        end = Offset(size.width * 0.92f, y),
                                        strokeWidth = 2f,
                                    )
                                }
                                SignaturePad(
                                    strokes = strokes + listOfNotNull(current.takeIf { it.isNotEmpty() }),
                                    color = Color(inkColor),
                                    strokeWidth = strokeWidth,
                                    onActive = { padActive = it },
                                    onStart = { current = listOf(it) },
                                    onMove = { current = current + it },
                                    onEnd = {
                                        if (current.size >= 2) strokes = strokes + listOf(current)
                                        current = emptyList()
                                    },
                                )
                                if (strokes.isEmpty() && current.isEmpty()) {
                                    Row(
                                        modifier = Modifier.align(Alignment.Center),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Draw,
                                            contentDescription = null,
                                            tint = Color(0x55000000),
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(6.dp))
                                        Text("Sign here with your finger", color = Color(0x66000000), fontSize = 13.sp)
                                    }
                                }
                            }

                            Spacer(Modifier.height(12.dp))
                            // Ink colors + stroke weight
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                SIGNATURE_COLORS.forEach { c ->
                                    Box(
                                        modifier = Modifier
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .background(Color(c))
                                            .border(
                                                width = if (c == inkColor) 3.dp else 1.dp,
                                                color = if (c == inkColor) MaterialTheme.colorScheme.primary else Color(0x33000000),
                                                shape = CircleShape,
                                            )
                                            .clickable { inkColor = c },
                                    )
                                }
                                Spacer(Modifier.weight(1f))
                                Text("Thickness", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Slider(
                                    value = strokeWidth,
                                    onValueChange = { strokeWidth = it },
                                    valueRange = 3f..12f,
                                    modifier = Modifier.width(96.dp),
                                )
                            }
                        }
                    }

                    // Live placement card
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text("Stamp on page", style = MaterialTheme.typography.titleSmall)
                                Switch(checked = stampVisible, onCheckedChange = { stampVisible = it })
                            }
                            if (stampVisible) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text("Page", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    TextButton(onClick = { targetPage = (targetPage - 1).coerceAtLeast(0) }, enabled = targetPage > 0) {
                                        Text("Prev")
                                    }
                                    Text("${targetPage + 1} / ${handle.pageCount}", style = MaterialTheme.typography.labelLarge)
                                    TextButton(onClick = { targetPage = (targetPage + 1).coerceAtMost(handle.pageCount - 1) }, enabled = targetPage < handle.pageCount - 1) {
                                        Text("Next")
                                    }
                                }
                                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    FilterChip(selected = false, onClick = { centerX = 0.25f; centerY = 0.86f }, label = { Text("Bottom left") })
                                    FilterChip(selected = false, onClick = { centerX = 0.50f; centerY = 0.86f }, label = { Text("Bottom center") })
                                    FilterChip(selected = false, onClick = { centerX = 0.74f; centerY = 0.86f }, label = { Text("Bottom right") })
                                }
                                Text(
                                    "Tap on the page preview to place your signature:",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                val bmp = previewBmp
                                val aspect = if (bmp != null && bmp.height > 0) bmp.width.toFloat() / bmp.height.toFloat() else 0.72f
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(0.72f)
                                        .align(Alignment.CenterHorizontally)
                                        .aspectRatio(aspect)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White)
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(8.dp))
                                        .pointerInput(targetPage) {
                                            awaitEachGesture {
                                                val down = awaitFirstDown()
                                                centerX = (down.position.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0.1f, 0.9f)
                                                centerY = (down.position.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0.08f, 0.92f)
                                                down.consume()
                                            }
                                        },
                                ) {
                                    if (bmp != null) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Placement preview",
                                            contentScale = ContentScale.FillBounds,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    }
                                    // Live transparent overlay indicator
                                    Canvas(modifier = Modifier.fillMaxSize()) {
                                        val w = sigScale * size.width
                                        val h = w * 0.42f
                                        val left = (centerX * size.width - w / 2f).coerceIn(0f, (size.width - w).coerceAtLeast(0f))
                                        val top = (centerY * size.height - h / 2f).coerceIn(0f, (size.height - h).coerceAtLeast(0f))
                                        drawRect(
                                            color = Color(0x222563EB),
                                            topLeft = Offset(left, top),
                                            size = androidx.compose.ui.geometry.Size(w, h),
                                        )
                                        drawRect(
                                            color = Color(0xFF2563EB),
                                            topLeft = Offset(left, top),
                                            size = androidx.compose.ui.geometry.Size(w, h),
                                            style = Stroke(width = 2f),
                                        )
                                        strokes.forEach { stroke ->
                                            if (stroke.size < 2) return@forEach
                                            val p = Path()
                                            p.moveTo(left + stroke[0].x * w, top + stroke[0].y * h)
                                            for (i in 1 until stroke.size) {
                                                p.lineTo(left + stroke[i].x * w, top + stroke[i].y * h)
                                            }
                                            drawPath(p, color = Color(inkColor), style = Stroke(width = 2.2f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                                        }
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text("Size ${(sigScale * 100).roundToInt()}%", style = MaterialTheme.typography.labelMedium)
                                    Spacer(Modifier.width(10.dp))
                                    Slider(
                                        value = sigScale,
                                        onValueChange = { sigScale = it },
                                        valueRange = 0.14f..0.60f,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }

                    // Digital certificate options
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Digital certificate (PKCS#7)", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Embeds a verifiable RSA-2048 / SHA-256 signature",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Switch(checked = digitalCert, onCheckedChange = { digitalCert = it })
                            }
                            OutlinedTextField(
                                value = signer,
                                onValueChange = { signer = it },
                                label = { Text("Signer name") },
                                singleLine = true,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth(),
                            )
                            if (digitalCert) {
                                OutlinedTextField(
                                    value = reason,
                                    onValueChange = { reason = it },
                                    label = { Text("Reason") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                                OutlinedTextField(
                                    value = location,
                                    onValueChange = { location = it },
                                    label = { Text("Location (optional)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                )
                            }
                        }
                    }

                    Button(
                        onClick = { signNow() },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Icon(Icons.Rounded.Check, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign & preview PDF", fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(16.dp))
                }
                BusyOverlay(busy)
            }
        }

        errorText?.let { text ->
            AlertDialog(
                onDismissRequest = { errorText = null },
                shape = RoundedCornerShape(22.dp),
                icon = { Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                title = { Text("Signing failed", fontWeight = FontWeight.SemiBold) },
                text = { Text(text) },
                confirmButton = { TextButton(onClick = { errorText = null }) { Text("OK") } },
            )
        }

        pendingResult.value?.let { result ->
            ResultPreview(
                file = result,
                title = "Signed PDF",
                suggestedName = "${stemOf(name)}_signed.pdf",
                note = certNote,
                onDiscard = {
                    runCatching { result.delete() }
                    pendingResult.value = null
                },
            )
        }
    }
}

@Composable
private fun SignaturePad(
    strokes: List<List<Offset>>,
    color: Color,
    strokeWidth: Float,
    onActive: (Boolean) -> Unit,
    onStart: (Offset) -> Unit,
    onMove: (Offset) -> Unit,
    onEnd: () -> Unit,
) {
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .padding(6.dp)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    down.consume()
                    onActive(true)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)
                    onStart(Offset((down.position.x / w).coerceIn(0f, 1f), (down.position.y / h).coerceIn(0f, 1f)))
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                            if (change == null || !change.pressed) {
                                event.changes.forEach { it.consume() }
                                break
                            }
                            change.consume()
                            onMove(Offset((change.position.x / w).coerceIn(0f, 1f), (change.position.y / h).coerceIn(0f, 1f)))
                        }
                    } finally {
                        onEnd()
                        onActive(false)
                    }
                }
            },
    ) {
        drawSigStrokes(strokes, color, strokeWidth)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSigStrokes(
    strokes: List<List<Offset>>,
    color: Color,
    strokeWidth: Float,
) {
    strokes.forEach { stroke ->
        if (stroke.size < 2) return@forEach
        val path = Path()
        path.moveTo(stroke[0].x * size.width, stroke[0].y * size.height)
        for (i in 1 until stroke.size) {
            path.lineTo(stroke[i].x * size.width, stroke[i].y * size.height)
        }
        drawPath(
            path = path,
            color = color,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
    }
}

/** Renders the signature onto a TRANSPARENT ARGB_8888 bitmap so it blends cleanly onto any PDF page. */
private fun renderTransparentSignature(
    strokes: List<List<Offset>>,
    argb: Long,
    strokeWidth: Float,
    width: Int = 900,
    height: Int = 360,
): Bitmap {
    val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(bmp)
    val paint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        style = AndroidPaint.Style.STROKE
        color = argb.toInt()
        this.strokeWidth = strokeWidth * 1.45f
        strokeCap = AndroidPaint.Cap.ROUND
        strokeJoin = AndroidPaint.Join.ROUND
    }
    strokes.forEach { stroke ->
        if (stroke.size < 2) return@forEach
        val path = AndroidPath()
        path.moveTo(stroke[0].x * width, stroke[0].y * height)
        for (i in 1 until stroke.size) {
            path.lineTo(stroke[i].x * width, stroke[i].y * height)
        }
        canvas.drawPath(path, paint)
    }
    return bmp
}
