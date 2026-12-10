package com.s2by.files.feature.explorer.components

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.s2by.files.core.data.FolderConfig
import com.s2by.files.core.data.FolderConfigStore
import com.s2by.files.core.model.BackgroundMode
import com.s2by.files.core.model.SortBy
import com.s2by.files.core.model.SortOrder
import com.s2by.files.feature.color.ColorPickerDialog
import com.s2by.files.ui.theme.BackgroundStore
import com.s2by.files.ui.theme.FolderIconStore
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.s2by.files.ui.theme.glassDialog

/** Per-folder settings: sorting, background and icon. Saved inside the folder itself. */
@Composable
fun FolderSettingsDialog(
    path: String,
    onDismiss: () -> Unit,
    globalSort: SortOrder = SortOrder(),
    onGlobalSortChange: (SortOrder) -> Unit = {},
) {
    val loaded by produceState<FolderConfig?>(null, path) {
        value = withContext(Dispatchers.IO) { FolderConfigStore.load(path) ?: FolderConfig() }
    }
    val initial = loaded
    if (initial == null) {
        AlertDialog(
            modifier = Modifier.glassDialog(),
            onDismissRequest = onDismiss,
            confirmButton = {},
            title = { Text("Folder settings") },
            text = { Text("Loading...") },
        )
    } else {
        FolderSettingsContent(path, initial, onDismiss, globalSort, onGlobalSortChange)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderSettingsContent(
    path: String,
    initial: FolderConfig,
    onDismiss: () -> Unit,
    globalSort: SortOrder,
    onGlobalSortChange: (SortOrder) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val dir = remember(path) { File(path) }
    val hidden = remember(path) { FolderConfigStore.hiddenDir(path) }
    val writable = path.startsWith("/") && dir.isDirectory && dir.canWrite()
    var cfg by remember { mutableStateOf(initial) }
    var global by remember { mutableStateOf(globalSort) }
    var colorTarget by remember { mutableStateOf(0) }
    var error by remember { mutableStateOf<String?>(null) }

    val bgPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { BackgroundStore.saveTo(context, uri, hidden, "bg") }
                if (saved != null) {
                    cfg = cfg.copy(bgMode = BackgroundMode.IMAGE, bgImage = saved)
                    error = null
                } else {
                    error = "Couldn't save the image in this folder"
                }
            }
        }
    }
    val iconPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { FolderIconStore.saveTo(context, uri, hidden, "icon") }
                if (saved != null) {
                    cfg = cfg.copy(iconImage = saved)
                    error = null
                } else {
                    error = "Couldn't save the image in this folder"
                }
            }
        }
    }

    AlertDialog(
        modifier = Modifier.glassDialog(),
        onDismissRequest = onDismiss,
        title = { Text("Folder settings") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(dir.name.ifEmpty { path }, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!writable) {
                    Text("Settings can only be saved for folders on this device that you are allowed to write to.")
                } else {
                    Text("Saved inside this folder in a hidden \"${FolderConfigStore.DIR_NAME}\" folder, so they travel with it.", style = MaterialTheme.typography.bodySmall)

                    SectionLabel("Sorting")
                    SwitchRow("Own sorting for this folder", cfg.sort != null) { on -> cfg = cfg.copy(sort = if (on) global else null) }
                    if (cfg.sort == null) {
                        Text(
                            "These options apply to every folder. Turn the switch on to give this folder its own order.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val s = cfg.sort ?: global
                    // With the switch off the options edit the order shared by every folder; with it on they edit this folder's own.
                    fun change(n: SortOrder) {
                        if (cfg.sort != null) {
                            cfg = cfg.copy(sort = n)
                        } else {
                            global = n
                            onGlobalSortChange(n)
                        }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SortBy.entries.forEach { by ->
                            FilterChip(
                                selected = s.by == by,
                                onClick = { change(s.copy(by = by)) },
                                label = { Text(by.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            )
                        }
                    }
                    SwitchRow("Descending", s.descending) { v -> change(s.copy(descending = v)) }
                    SwitchRow("Folders first", s.dirsFirst) { v -> change(s.copy(dirsFirst = v)) }

                    SectionLabel("Background")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        BackgroundMode.entries.forEach { m ->
                            FilterChip(
                                selected = cfg.bgMode == m,
                                onClick = { cfg = cfg.copy(bgMode = m) },
                                label = { Text(if (m == BackgroundMode.NONE) "Default" else m.title) },
                            )
                        }
                    }
                    if (cfg.bgMode == BackgroundMode.COLOR || cfg.bgMode == BackgroundMode.GRADIENT) {
                        ColorRow(if (cfg.bgMode == BackgroundMode.GRADIENT) "Top color" else "Color", cfg.bgColor) { colorTarget = 1 }
                    }
                    if (cfg.bgMode == BackgroundMode.GRADIENT) {
                        ColorRow("Bottom color", cfg.bgColor2) { colorTarget = 2 }
                    }
                    if (cfg.bgMode == BackgroundMode.IMAGE) {
                        OutlinedButton(onClick = { bgPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                            Text(if (cfg.bgImage.isBlank()) "Choose image" else "Change image")
                        }
                        LabeledSlider("Dim", cfg.bgDim, 0f..0.9f) { cfg = cfg.copy(bgDim = it) }
                        LabeledSlider("Blur", cfg.bgBlur, 0f..1f) { cfg = cfg.copy(bgBlur = it) }
                    }

                    SectionLabel("Folder icon")
                    OutlinedButton(onClick = { iconPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        Text(if (cfg.iconImage.isBlank()) "Choose icon image" else "Change icon image")
                    }
                    ColorRow("Icon color", if (cfg.iconColor != 0) cfg.iconColor else null) { colorTarget = 3 }
                    if (cfg.iconColor != 0) {
                        TextButton(onClick = { cfg = cfg.copy(iconColor = 0) }) { Text("Use the default color") }
                    }
                    if (cfg.iconImage.isNotBlank()) {
                        SwitchRow("Tint the image with the icon color", cfg.iconTint) { v -> cfg = cfg.copy(iconTint = v) }
                        TextButton(onClick = { cfg = cfg.copy(iconImage = "") }) { Text("Remove icon image") }
                    }

                    TextButton(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { FolderConfigStore.clear(path) }
                                onDismiss()
                            }
                        },
                    ) {
                        Text("Reset this folder", color = MaterialTheme.colorScheme.error)
                    }
                }
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            TextButton(
                enabled = writable,
                onClick = {
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { FolderConfigStore.save(path, cfg) }
                        if (ok) onDismiss() else error = "Couldn't write to this folder"
                    }
                },
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (colorTarget != 0) {
        ColorPickerDialog(
            initial = when (colorTarget) {
                1 -> cfg.bgColor
                2 -> cfg.bgColor2
                else -> if (cfg.iconColor != 0) cfg.iconColor else 0xFF4CAF50.toInt()
            },
            title = when (colorTarget) {
                1 -> "Background color"
                2 -> "Bottom color"
                else -> "Icon color"
            },
            onPick = { picked ->
                val which = colorTarget
                colorTarget = 0
                val argb = picked or (0xFF shl 24)
                cfg = when (which) {
                    1 -> cfg.copy(bgColor = argb)
                    2 -> cfg.copy(bgColor2 = argb)
                    else -> cfg.copy(iconColor = argb)
                }
            },
            onDismiss = { colorTarget = 0 },
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
}

@Composable
private fun SwitchRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
private fun ColorRow(label: String, argb: Int?, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = onClick) { Text(label) }
        Box(
            Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(if (argb != null) Color(argb) else Color.Transparent)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
        )
    }
}

@Composable
private fun LabeledSlider(label: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, Modifier.weight(1f))
            Text("${(value * 100).roundToInt()}%")
        }
        Slider(value = value, onValueChange = onChange, valueRange = range)
    }
}
