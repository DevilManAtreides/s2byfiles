package com.s2by.files.feature.settings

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
        "Custom colours",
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
        AlertDialog(
            modifier = Modifier.glassDialog(),
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset all colours?") },
            text = { Text("Every custom colour, light and dark, is removed and the Material generator colours come back.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmReset = false
                    act.appearance { it.copy(colorOverrides = "") }
                }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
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
