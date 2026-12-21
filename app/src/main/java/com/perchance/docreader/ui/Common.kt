package com.perchance.docreader.ui

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.perchance.docreader.pdf.PdfDocumentHandle
import com.perchance.docreader.pdf.PdfPasswordException
import com.perchance.docreader.ui.theme.BrandColors
import com.perchance.docreader.ui.theme.LocalIsDarkTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Global small thumbnail cache so Home/Files lists show crisp page-1 previews instantly. */
object ThumbnailCache {
    private val mem = object : LruCache<String, Bitmap>(16 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(uri: String): Bitmap? = mem.get(uri)?.takeIf { !it.isRecycled }
    fun put(uri: String, bmp: Bitmap) {
        if (!bmp.isRecycled) mem.put(uri, bmp)
    }

    fun remove(uri: String) {
        mem.remove(uri)
    }
}

/** Displays a crisp cached page-1 thumbnail for a PDF URI, falling back to a styled PDF badge. */
@Composable
fun PdfPreviewThumb(
    uri: String,
    modifier: Modifier = Modifier,
    targetWidth: Int = 260,
) {
    val context = LocalContext.current
    val dark = LocalIsDarkTheme.current
    val bmp by produceState<Bitmap?>(initialValue = ThumbnailCache.get(uri), uri) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    PdfDocumentHandle(context, Uri.parse(uri)).use { handle ->
                        handle.render(0, targetWidth, useCache = false)?.also {
                            ThumbnailCache.put(uri, it)
                        }
                    }
                }.getOrNull()
            }
        }
    }

    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .clip(shape)
            .background(if (dark) Color(0xFF232734) else Color(0xFFF0F2F6)),
        contentAlignment = Alignment.Center,
    ) {
        val bitmap = bmp
        if (bitmap != null && !bitmap.isRecycled) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .background(BrandColors.Crimson.copy(alpha = if (dark) 0.22f else 0.12f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.PictureAsPdf,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

/** Full-screen frosted blocking spinner card used while a PDF operation runs. */
@Composable
fun BusyOverlay(text: String?) {
    if (text == null) return
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x99000000)),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp,
            shadowElevation = 16.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CircularProgressIndicator(
                    color = MaterialTheme.colorScheme.primary,
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp),
                )
                Spacer(Modifier.height(14.dp))
                Text(
                    text,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** Styled empty / status message with optional icon and action button. */
@Composable
fun InfoMessage(
    text: String,
    modifier: Modifier = Modifier,
    title: String? = null,
    icon: ImageVector? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val dark = LocalIsDarkTheme.current
    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (icon != null) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(
                            MaterialTheme.colorScheme.primary.copy(alpha = if (dark) 0.16f else 0.10f),
                            RoundedCornerShape(18.dp),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp),
                    )
                }
                Spacer(Modifier.height(16.dp))
            }
            if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(6.dp))
            }
            Text(
                text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(18.dp))
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp),
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

/** Clean editorial section title with optional right-side action text. */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            fontWeight = FontWeight.SemiBold,
        )
        if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** ACTION_CREATE_DOCUMENT launcher that calls [onCreated] with the chosen destination. */
@Composable
fun rememberCreateDocument(
    mime: String = "application/pdf",
    onCreated: (Uri) -> Unit,
) = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(mime)) { uri: Uri? ->
    if (uri != null) onCreated(uri)
}

/** ACTION_OPEN_DOCUMENT_TREE launcher that calls [onPicked] with the chosen folder. */
@Composable
fun rememberPickFolder(onPicked: (Uri) -> Unit) =
    rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri: Uri? ->
        if (uri != null) onPicked(uri)
    }

/** Writes a file directly into the public Downloads folder via MediaStore (API 29+). */
fun saveFileToDownloads(context: Context, src: File, fileName: String, mime: String): Uri? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
    return runCatching {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
            put(MediaStore.MediaColumns.MIME_TYPE, mime)
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS + "/DocReader")
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return null
        resolver.openOutputStream(uri)?.use { out ->
            src.inputStream().use { it.copyTo(out) }
        } ?: run {
            resolver.delete(uri, null, null)
            return null
        }
        values.clear()
        values.put(MediaStore.MediaColumns.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        uri
    }.getOrNull()
}

/** Password prompt dialog with show/hide toggle and wrong-password error feedback. */
@Composable
fun PasswordPromptDialog(
    errorText: String? = null,
    onSubmit: (String) -> Unit,
    onCancel: () -> Unit,
) {
    var text by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onCancel,
        shape = RoundedCornerShape(22.dp),
        icon = {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        },
        title = { Text("Password required", fontWeight = FontWeight.SemiBold) },
        text = {
            Column {
                Text(
                    "This PDF is encrypted. Enter its password to unlock and view it.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text("Password") },
                    singleLine = true,
                    isError = errorText != null,
                    supportingText = if (errorText != null) {
                        { Text(errorText) }
                    } else null,
                    visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { visible = !visible }) {
                            Icon(
                                if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (visible) "Hide password" else "Show password",
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(text) },
                enabled = text.isNotEmpty(),
                shape = RoundedCornerShape(10.dp),
            ) { Text("Unlock") }
        },
        dismissButton = {
            TextButton(onClick = onCancel) { Text("Cancel") }
        },
    )
}

/**
 * Asynchronously opens a PDF for viewing/editing off the main thread, transparently asking for
 * a password when encrypted (with wrong-password feedback).
 */
@Composable
fun DocumentGate(
    uri: String,
    onAbort: () -> Unit,
    initialPassword: String? = null,
    content: @Composable (PdfDocumentHandle, String?) -> Unit,
) {
    val context = LocalContext.current
    val documentUri = remember(uri) { Uri.parse(uri) }
    var password by remember(uri) { mutableStateOf(initialPassword) }
    var retry by remember(uri) { mutableStateOf(0) }

    var loading by remember(uri) { mutableStateOf(true) }
    var handle by remember(uri) { mutableStateOf<PdfDocumentHandle?>(null) }
    var needPassword by remember(uri) { mutableStateOf(false) }
    var passwordError by remember(uri) { mutableStateOf<String?>(null) }
    var fatalError by remember(uri) { mutableStateOf<String?>(null) }

    LaunchedEffect(uri, password, retry) {
        loading = true
        needPassword = false
        fatalError = null
        val outcome = withContext(Dispatchers.IO) {
            runCatching { PdfDocumentHandle(context, documentUri, password) }
        }
        outcome.onSuccess { h ->
            handle?.close()
            handle = h
            passwordError = null
            loading = false
        }.onFailure { err ->
            loading = false
            if (err is PdfPasswordException) {
                needPassword = true
                passwordError = if (err.wrongPassword) "Incorrect password. Please try again." else null
            } else {
                fatalError = err.message?.takeIf { it.isNotBlank() } ?: "Could not open this document."
            }
        }
    }

    DisposableEffect(uri) {
        onDispose {
            handle?.close()
            handle = null
        }
    }

    val live = handle
    when {
        loading -> BusyOverlay("Opening document…")
        needPassword -> PasswordPromptDialog(
            errorText = passwordError,
            onSubmit = { entered ->
                password = entered
                retry++
            },
            onCancel = onAbort,
        )
        fatalError != null -> InfoMessage(
            title = "Could not open PDF",
            text = fatalError!!,
            icon = Icons.Rounded.PictureAsPdf,
            actionLabel = "Go back",
            onAction = onAbort,
        )
        live != null -> content(live, password)
    }
}
