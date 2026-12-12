package com.s2by.files.feature.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.CompositionLocalProvider
import com.s2by.files.ui.theme.ColorPiece
import com.s2by.files.ui.theme.ExtraColors
import com.s2by.files.ui.theme.LocalExtraColors
import com.s2by.files.ui.theme.extraColors
import com.s2by.files.ui.theme.hasPiece
import com.s2by.files.ui.theme.withPiece
import com.s2by.files.ui.theme.withoutPiece
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.s2by.files.core.data.StrataSettings
import com.s2by.files.core.model.ThemeMode
import com.s2by.files.core.model.colorOverride
import com.s2by.files.core.model.colorOverrideMap
import com.s2by.files.core.model.withColorOverride
import com.s2by.files.feature.color.ColorPickerDialog
import com.s2by.files.ui.theme.ColorGroup
import com.s2by.files.ui.theme.ColorRole
import com.s2by.files.ui.theme.StrataColors
import com.s2by.files.ui.theme.colorPaletteCode
import com.s2by.files.ui.theme.parseColorPaletteCode
import com.s2by.files.ui.theme.glassDialog
import com.s2by.files.ui.theme.withOverrides

@Composable
fun ColorsPage(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit) {
    var advanced by remember { mutableStateOf(false) }
    BackHandler(enabled = advanced) { advanced = false }
    if (advanced) {
        AllColors(settings, act) { advanced = false }
    } else {
        SimpleColors(settings, act, onBack) { advanced = true }
    }
}

@Composable
private fun AllColors(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit) {
    val a = settings.appearance
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    var dark by remember {
        mutableStateOf(
            when (a.themeMode) {
                ThemeMode.SYSTEM -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            },
        )
    }
    var editing by remember { mutableStateOf<ColorRole?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    val generated = remember(a.wallpaperColors, a.seed, a.style, a.contrast, a.pureBlack, dark) {
        StrataColors.scheme(context, a.copy(customColors = false), dark)
    }
    val shown = remember(generated, a.colorOverrides) { generated.withOverrides(a.copy(customColors = true), dark) }
    val changed = a.colorOverrideMap().size

    SettingsPageScaffold(
        "All colours",
        onBack,
        subtitle = if (changed == 0) "Tap any colour to change it" else "$changed changed",
    ) {
        SettingsGroup(
            "Palette",
            footer = "Light and dark themes keep separate colours. Anything you leave alone keeps following the Material generator.",
        ) {
            choice(
                "Editing",
                listOf(false, true),
                dark,
                { if (it) "Dark theme" else "Light theme" },
                { v ->
                    dark = v
                    act.appearance { it.copy(themeMode = if (v) ThemeMode.DARK else ThemeMode.LIGHT) }
                },
                icon = Icons.Rounded.DarkMode,
                summary = "Picking a theme also switches the app to it, so you can see your changes.",
            )
            link(
                title = "Copy palette",
                summary = "Copy your custom colours as a code you can share or back up",
                icon = Icons.Rounded.ContentCopy,
                chevron = false,
                enabled = changed > 0,
            ) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("colours", colorPaletteCode(a)))
                Toast.makeText(context, "Palette copied", Toast.LENGTH_SHORT).show()
            }
            link(
                title = "Paste palette",
                summary = "Replace your custom colours with a copied palette code",
                icon = Icons.Rounded.ContentPaste,
                chevron = false,
            ) {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip
                val text = if (clip != null && clip.itemCount > 0) clip.getItemAt(0).text?.toString().orEmpty() else ""
                val body = parseColorPaletteCode(text)
                if (body == null) {
                    Toast.makeText(context, "No palette code in the clipboard", Toast.LENGTH_SHORT).show()
                } else {
                    act.appearance { it.copy(colorOverrides = body, customColors = true) }
                    Toast.makeText(context, "Palette applied", Toast.LENGTH_SHORT).show()
                }
            }
            link(
                title = "Reset all colours",
                summary = "Go back to the Material generator colours",
                icon = Icons.Rounded.RestartAlt,
                chevron = false,
                enabled = changed > 0,
            ) { confirmReset = true }
        }
        ColorGroup.entries.forEach { group ->
            SettingsGroup(
                group.title,
                footer = if (group == ColorGroup.CONTROLS) "These follow the Accent colour until you pick your own." else null,
            ) {
                ColorRole.entries.filter { it.group == group }.forEach { role ->
                    val overridden = a.colorOverride(role.key, dark) != null
                    link(
                        title = role.title,
                        summary = role.info,
                        chevron = false,
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (overridden) {
                                    IconButton(onClick = { act.appearance { it.withColorOverride(role.key, dark, null) } }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Reset ${role.title}")
                                    }
                                }
                                RoleSwatch(a.colorOverride(role.key, dark)?.let { Color(it) } ?: role.read(shown))
                            }
                        },
                    ) { editing = role }
                }
            }
        }
    }

    editing?.let { role ->
        ColorPickerDialog(
            initial = (a.colorOverride(role.key, dark)?.let { Color(it) } ?: role.read(shown)).toArgb(),
            title = role.title,
            onPick = { picked ->
                editing = null
                act.appearance { it.withColorOverride(role.key, dark, picked).copy(customColors = true) }
            },
            onDismiss = { editing = null },
        )
    }
    if (confirmReset) {
        ResetColorsDialog(
            onConfirm = {
                confirmReset = false
                act.appearance { it.copy(colorOverrides = "") }
            },
            onDismiss = { confirmReset = false },
        )
    }
}

@Composable
private fun ResetColorsDialog(onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        modifier = Modifier.glassDialog(),
        onDismissRequest = onDismiss,
        title = { Text("Reset all colours?") },
        text = { Text("Every custom colour, light and dark, is removed.") },
        confirmButton = { TextButton(onClick = onConfirm) { Text("Reset") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun SimpleColors(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit, onAdvanced: () -> Unit) {
    val a = settings.appearance
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val dark = when (a.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    var editing by remember { mutableStateOf<ColorPiece?>(null) }
    var confirmReset by remember { mutableStateOf(false) }

    val generated = remember(a.wallpaperColors, a.seed, a.style, a.contrast, a.pureBlack, dark) {
        StrataColors.scheme(context, a.copy(customColors = false), dark)
    }
    val shown = remember(generated, a.colorOverrides) { generated.withOverrides(a.copy(customColors = true), dark) }
    val extra = remember(shown, a.colorOverrides, dark) { extraColors(shown, a.copy(customColors = true), dark) }
    fun colorOf(piece: ColorPiece): Color =
        a.colorOverride(piece.main.key, dark)?.let { Color(it) } ?: piece.main.read(shown)

    SettingsPageScaffold("Custom colours", onBack, subtitle = "Tap anything to change it") {
        ColorPreview(shown, extra) { editing = it }
        SettingsGroup {
            choice(
                "Editing",
                listOf(false, true),
                dark,
                { if (it) "Dark theme" else "Light theme" },
                { v -> act.appearance { it.copy(themeMode = if (v) ThemeMode.DARK else ThemeMode.LIGHT) } },
                icon = Icons.Rounded.DarkMode,
            )
        }
        SettingsGroup("Colours") {
            ColorPiece.entries.forEach { piece ->
                val changed = a.hasPiece(piece, dark)
                link(
                    title = piece.title,
                    chevron = false,
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (changed) {
                                IconButton(onClick = { act.appearance { it.withoutPiece(piece, dark) } }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Reset ${piece.title}")
                                }
                            }
                            RoleSwatch(colorOf(piece))
                        }
                    },
                ) { editing = piece }
            }
        }
        SettingsGroup {
            link(title = "All colours", summary = "Advanced", icon = Icons.Rounded.Palette) { onAdvanced() }
            link(title = "Reset all colours", icon = Icons.Rounded.RestartAlt, chevron = false, enabled = a.colorOverrides.isNotEmpty()) { confirmReset = true }
        }
    }

    editing?.let { piece ->
        ColorPickerDialog(
            initial = colorOf(piece).toArgb(),
            title = piece.title,
            onPick = { picked ->
                editing = null
                act.appearance { it.withPiece(piece, dark, Color(picked)) }
            },
            onDismiss = { editing = null },
        )
    }
    if (confirmReset) {
        ResetColorsDialog(
            onConfirm = {
                confirmReset = false
                act.appearance { it.copy(colorOverrides = "") }
            },
            onDismiss = { confirmReset = false },
        )
    }
}

/** A small mock screen built from real controls, so it always shows the colours the app really uses. */
@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColorPreview(scheme: ColorScheme, extra: ExtraColors, onPick: (ColorPiece) -> Unit) {
    MaterialExpressiveTheme(
        colorScheme = scheme,
        motionScheme = MaterialTheme.motionScheme,
        shapes = MaterialTheme.shapes,
        typography = MaterialTheme.typography,
    ) {
        CompositionLocalProvider(LocalExtraColors provides extra) {
            val cs = MaterialTheme.colorScheme
            Column(
                Modifier
                    .padding(horizontal = 16.dp, vertical = 8.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(cs.background)
                    .clickable { onPick(ColorPiece.PAGE) }
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Tap(ColorPiece.SECTION, onPick) {
                    Text(
                        "Section title",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (extra.sectionTitle == Color.Unspecified) cs.primary else extra.sectionTitle,
                    )
                }
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cs.surfaceContainer)
                        .clickable { onPick(ColorPiece.CARD) }
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Tap(ColorPiece.BADGE, onPick) {
                            Box(Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(cs.secondaryContainer), contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Folder, contentDescription = null, tint = cs.onSecondaryContainer)
                            }
                        }
                        Column {
                            Tap(ColorPiece.TEXT, onPick) { Text("Holiday photos", color = cs.onSurface, style = MaterialTheme.typography.bodyLarge) }
                            Tap(ColorPiece.TEXT2, onPick) { Text("24 items · Today", color = cs.onSurfaceVariant, style = MaterialTheme.typography.bodySmall) }
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Tap(ColorPiece.SWITCH_ON, onPick) {
                            Switch(
                                checked = true,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(checkedTrackColor = extra.switchOn, uncheckedTrackColor = extra.switchOff),
                            )
                        }
                        Tap(ColorPiece.SWITCH_OFF, onPick) {
                            Switch(
                                checked = false,
                                onCheckedChange = null,
                                colors = SwitchDefaults.colors(checkedTrackColor = extra.switchOn, uncheckedTrackColor = extra.switchOff),
                            )
                        }
                    }
                    Tap(ColorPiece.SLIDER, onPick, Modifier.fillMaxWidth()) {
                        Slider(
                            value = 0.6f,
                            onValueChange = {},
                            modifier = Modifier.fillMaxWidth(),
                            colors = if (extra.slider == Color.Unspecified) SliderDefaults.colors() else SliderDefaults.colors(thumbColor = extra.slider, activeTrackColor = extra.slider),
                        )
                    }
                    Tap(ColorPiece.CHOICE, onPick, Modifier.fillMaxWidth()) {
                        ConnectedChoice(listOf("One", "Two"), "One", { it }, {})
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Tap(ColorPiece.ACCENT, onPick) { Button(onClick = {}) { Text("Button") } }
                        Tap(ColorPiece.DELETE, onPick) {
                            TextButton(onClick = {}, colors = ButtonDefaults.textButtonColors(contentColor = cs.error)) { Text("Delete") }
                        }
                    }
                }
                Tap(ColorPiece.DIALOG, onPick, Modifier.fillMaxWidth()) {
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .background(cs.surfaceContainerHigh)
                            .padding(16.dp),
                    ) { Text("Dialog or menu", color = cs.onSurface) }
                }
            }
        }
    }
}

/** Puts a tap target over a control that can't be touched itself. */
@Composable
private fun Tap(piece: ColorPiece, onPick: (ColorPiece) -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(modifier) {
        content()
        Box(Modifier.matchParentSize().clip(RoundedCornerShape(10.dp)).clickable { onPick(piece) })
    }
}

@Composable
private fun RoleSwatch(color: Color) {
    Box(
        Modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}
