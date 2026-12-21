package com.perchance.docreader.ui

import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Assignment
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.perchance.docreader.data.stemOf
import com.perchance.docreader.pdf.FormFieldInfo
import com.perchance.docreader.pdf.PdfOps
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** Premium AcroForm filler with field type badges, proper Material3 dropdowns, radios, reset & flatten. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FillFormScreen(
    uri: String,
    name: String,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }

    DocumentGate(uri = uri, onAbort = onBack) { _, password ->
        var fields by remember(uri) { mutableStateOf<List<FormFieldInfo>?>(null) }
        var values by remember(uri) { mutableStateOf<Map<String, String>>(emptyMap()) }
        var busy by remember { mutableStateOf<String?>(null) }
        val pendingResult = remember { mutableStateOf<File?>(null) }
        var pendingSuggested by remember { mutableStateOf("") }
        var pendingNote by remember { mutableStateOf<String?>(null) }

        LaunchedEffect(uri, password) {
            fields = withContext(Dispatchers.IO) {
                runCatching { PdfOps.listFields(context, Uri.parse(uri), password) }.getOrDefault(emptyList())
            }
        }

        fun produceFilled(flatten: Boolean) {
            scope.launch {
                busy = if (flatten) "Flattening form…" else "Saving form…"
                val out = File.createTempFile("docreader_filled_", ".pdf", context.cacheDir)
                val outcome = withContext(Dispatchers.IO) {
                    runCatching {
                        PdfOps.fillForm(context, Uri.parse(uri), values, password, Uri.fromFile(out), flatten)
                    }
                }
                busy = null
                outcome.onSuccess {
                    if (out.length() > 0L) {
                        pendingSuggested = "${stemOf(name)}${if (flatten) "_flattened" else "_filled"}.pdf"
                        pendingNote = if (flatten) "Form fields flattened (read-only)" else "Editable form copy"
                        pendingResult.value = out
                    } else {
                        out.delete()
                        snackbar.showSnackbar("Saved file was empty")
                    }
                }.onFailure { err ->
                    out.delete()
                    snackbar.showSnackbar(err.message ?: "Could not save form")
                }
            }
        }

        val list = fields
        val editableCount = list?.count { !it.readOnly } ?: 0
        val filledCount = list?.count { f ->
            !f.readOnly && (values[f.name] ?: f.value).isNotBlank() &&
                !(f.type == "Btn" && f.options.isEmpty() && (values[f.name] ?: f.value).equals("false", true))
        } ?: 0

        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbar) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface),
                    title = {
                        Column {
                            Text("Fill form", style = MaterialTheme.typography.titleMedium)
                            Text(
                                name,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onBack) {
                            Icon(Icons.Rounded.ArrowBack, contentDescription = "Back")
                        }
                    },
                    actions = {
                        if (!list.isNullOrEmpty()) {
                            IconButton(onClick = { values = emptyMap() }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset changes")
                            }
                        }
                    },
                )
            },
            bottomBar = {
                if (!list.isNullOrEmpty()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 4.dp,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            FilledTonalButton(
                                onClick = { produceFilled(true) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Flatten")
                            }
                            Button(
                                onClick = { produceFilled(false) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Preview & save")
                            }
                        }
                    }
                }
            },
        ) { padding ->
            Box(modifier = Modifier.fillMaxSize().padding(padding)) {
                when {
                    list == null -> BusyOverlay("Reading form fields…")
                    list.isEmpty() -> InfoMessage(
                        title = "No fillable fields",
                        text = "This PDF doesn't contain interactive AcroForm fields. You can still type on it using Edit & Annotate.",
                        icon = Icons.Rounded.Assignment,
                        actionLabel = "Go back",
                        onAction = onBack,
                    )
                    else -> Column(modifier = Modifier.fillMaxSize()) {
                        // Progress banner
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        "$filledCount of $editableCount fields completed",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        if (editableCount > 0) "${(filledCount * 100 / editableCount)}%" else "100%",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Spacer(Modifier.height(6.dp))
                                LinearProgressIndicator(
                                    progress = { if (editableCount > 0) filledCount.toFloat() / editableCount else 1f },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                )
                            }
                        }

                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            contentPadding = PaddingValues(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(list, key = { it.name }) { field ->
                                FormFieldCard(
                                    field = field,
                                    value = values[field.name] ?: field.value,
                                    onChange = { v -> values = values + (field.name to v) },
                                )
                            }
                            item { Spacer(Modifier.height(12.dp)) }
                        }
                    }
                }
                BusyOverlay(busy)
            }
        }

        pendingResult.value?.let { result ->
            ResultPreview(
                file = result,
                title = "Filled form",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FormFieldCard(field: FormFieldInfo, value: String, onChange: (String) -> Unit) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    field.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                if (field.readOnly) {
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                    ) {
                        Text(
                            "Read-only",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
            Spacer(Modifier.height(8.dp))

            when {
                field.type == "Btn" && field.options.isEmpty() -> {
                    val checked = value.equals("true", true) || value == "1" || value.equals("yes", true)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.CheckBox,
                                contentDescription = null,
                                tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (checked) "Checked" else "Unchecked",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = checked,
                            onCheckedChange = { onChange(if (it) "true" else "false") },
                            enabled = !field.readOnly,
                        )
                    }
                }

                field.type == "Btn" && field.options.isNotEmpty() && field.options.size <= 5 -> {
                    Column {
                        field.options.forEach { option ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(enabled = !field.readOnly) { onChange(option) }
                                    .padding(vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                RadioButton(
                                    selected = value == option,
                                    onClick = { onChange(option) },
                                    enabled = !field.readOnly,
                                )
                                Text(option, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                field.options.isNotEmpty() -> {
                    var expanded by remember { mutableStateOf(false) }
                    ExposedDropdownMenuBox(
                        expanded = expanded,
                        onExpandedChange = { if (!field.readOnly) expanded = !expanded },
                    ) {
                        OutlinedTextField(
                            value = value.ifBlank { "Choose option…" },
                            onValueChange = {},
                            readOnly = true,
                            enabled = !field.readOnly,
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth(),
                        )
                        ExposedDropdownMenu(
                            expanded = expanded,
                            onDismissRequest = { expanded = false },
                        ) {
                            field.options.forEach { option ->
                                DropdownMenuItem(
                                    text = { Text(option) },
                                    onClick = {
                                        expanded = false
                                        onChange(option)
                                    },
                                )
                            }
                        }
                    }
                }

                else -> {
                    OutlinedTextField(
                        value = value,
                        onValueChange = onChange,
                        placeholder = { Text("Enter value…") },
                        enabled = !field.readOnly,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true,
                    )
                }
            }
        }
    }
}
