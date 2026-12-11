package com.s2by.files.feature.settings

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Gradient
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.sp
import com.s2by.files.R
import com.s2by.files.core.i18n.tr
import com.s2by.files.core.data.StrataSettings
import com.s2by.files.core.model.AppearancePrefs
import com.s2by.files.core.model.BackgroundMode
import com.s2by.files.core.model.typeColor
import com.s2by.files.core.model.typeImage
import com.s2by.files.core.model.withTypeColor
import com.s2by.files.core.model.withTypeImage
import com.s2by.files.core.model.FolderStyle
import com.s2by.files.core.model.ContrastLevel
import com.s2by.files.core.model.CornerStyle
import com.s2by.files.core.model.IconShape
import com.s2by.files.core.model.MotionStyle
import com.s2by.files.core.model.ThemeMode
import com.s2by.files.core.model.ThemeSeeds
import com.s2by.files.core.model.ThemeStyle
import com.s2by.files.core.util.FileKind
import com.s2by.files.core.util.Formatters
import com.s2by.files.feature.color.ColorPickerDialog
import com.s2by.files.ui.theme.KindPalette
import com.s2by.files.ui.theme.BackgroundStore
import com.s2by.files.ui.theme.CustomIconImage
import com.s2by.files.ui.theme.FolderGlyph
import com.s2by.files.ui.theme.FolderIcon
import com.s2by.files.ui.theme.FolderIconStore
import com.s2by.files.ui.theme.StrataColors
import com.s2by.files.ui.theme.toShape
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun AppearancePage(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit) {
    var showColors by remember { mutableStateOf(false) }
    BackHandler(enabled = showColors) { showColors = false }
    if (showColors) {
        ColorsPage(settings, act) { showColors = false }
    } else {
        AppearanceMain(settings, act, onBack) { showColors = true }
    }
}

@Composable
private fun AppearanceMain(settings: StrataSettings, act: SettingsActions, onBack: () -> Unit, onOpenColors: () -> Unit) {
    val a = settings.appearance
    var bgPicker by remember { mutableStateOf(0) }
    var folderPicker by remember { mutableStateOf(false) }
    var typeColorFor by remember { mutableStateOf<FileKind?>(null) }
    var typeImageFor by remember { mutableStateOf<FileKind?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { BackgroundStore.saveFromUri(context, uri) }
                if (saved != null) act.appearance { it.copy(bgMode = BackgroundMode.IMAGE, bgImage = saved) }
            }
        }
    }
    val folderImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) { FolderIconStore.saveFromUri(context, uri) }
                if (saved != null) act.appearance { it.copy(folderStyle = FolderStyle.CUSTOM, folderImage = saved) }
            }
        }
    }
    val typeImagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val kind = typeImageFor
        if (uri != null && kind != null) {
            scope.launch {
                val saved = withContext(Dispatchers.IO) {
                    FolderIconStore.saveTo(context, uri, File(context.filesDir, "type-icons"), kind.name)
                }
                if (saved != null) act.appearance { it.withTypeImage(kind.name, saved) }
            }
        }
    }
    val pinnedPreview: (@Composable () -> Unit)? = if (a.showPreview) ({ ThemePreview(settings, compact = true) }) else null
    SettingsPageScaffold(
        stringResource(R.string.settings_page_appearance),
        onBack,
        subtitle = stringResource(R.string.settings_appearance_subtitle),
        pinned = pinnedPreview,
    ) {
        SettingsGroup(stringResource(R.string.settings_group_theme)) {
            choice(tr(R.string.settings_mode), ThemeMode.entries, a.themeMode, { tr(it.label) }, { m -> act.appearance { it.copy(themeMode = m) } }, icon = Icons.Rounded.DarkMode)
            switch(
                tr(R.string.settings_pure_black),
                a.pureBlack,
                { v -> act.appearance { it.copy(pureBlack = v) } },
                summary = tr(R.string.settings_pure_black_summary),
                icon = Icons.Rounded.Contrast,
                enabled = a.themeMode != ThemeMode.LIGHT,
            )
            switch(
                "Live preview",
                a.showPreview,
                { v -> act.appearance { it.copy(showPreview = v) } },
                summary = "Keep a preview pinned at the top of this page",
                icon = Icons.Rounded.Palette,
            )
        }
        SettingsGroup("Background") {
            iconChoice(
                "Background",
                BackgroundMode.entries,
                a.bgMode,
                { it.title },
                { m ->
                    when (m) {
                        BackgroundMode.NONE -> Icons.Rounded.Block
                        BackgroundMode.COLOR -> Icons.Rounded.Palette
                        BackgroundMode.GRADIENT -> Icons.Rounded.Gradient
                        BackgroundMode.IMAGE -> Icons.Rounded.Image
                    }
                },
                { m -> act.appearance { it.copy(bgMode = m) } },
                icon = Icons.Rounded.Wallpaper,
                summary = "Behind the home screen, file list and every other screen",
            )
            if (a.bgMode == BackgroundMode.COLOR || a.bgMode == BackgroundMode.GRADIENT) {
                link(
                    title = if (a.bgMode == BackgroundMode.GRADIENT) "Top color" else "Color",
                    icon = Icons.Rounded.Palette,
                    chevron = false,
                    trailing = { ColorDot(a.bgColor) },
                ) { bgPicker = 1 }
            }
            if (a.bgMode == BackgroundMode.GRADIENT) {
                link(
                    title = "Bottom color",
                    icon = Icons.Rounded.Palette,
                    chevron = false,
                    trailing = { ColorDot(a.bgColor2) },
                ) { bgPicker = 2 }
            }
            if (a.bgMode == BackgroundMode.IMAGE) {
                link(
                    title = "Choose image",
                    summary = if (a.bgImage.isBlank()) "No image selected" else "Tap to change",
                    icon = Icons.Rounded.Image,
                ) { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                slider(
                    "Dim",
                    a.bgDim,
                    0f..0.9f,
                    steps = 8,
                    valueLabel = { "${(it * 100).roundToInt()}%" },
                    onChange = { v -> act.appearance { it.copy(bgDim = v) } },
                )
                slider(
                    "Blur",
                    a.bgBlur,
                    0f..1f,
                    steps = 9,
                    valueLabel = { "${(it * 100).roundToInt()}%" },
                    onChange = { v -> act.appearance { it.copy(bgBlur = v) } },
                )
            }
        }
        SettingsGroup(stringResource(R.string.settings_group_text_shapes)) {
            slider(
                tr(R.string.settings_text_size),
                a.textScale,
                AppearancePrefs.MIN_TEXT_SCALE..AppearancePrefs.MAX_TEXT_SCALE,
                steps = 8,
                valueLabel = { tr(R.string.ui_percent, (it * 100).roundToInt()) },
                onChange = { v -> act.appearance { it.copy(textScale = AppearancePrefs.textScale(v)) } },
                icon = Icons.Rounded.FormatSize,
                preview = { live ->
                    Text(
                        stringResource(R.string.settings_text_size_sample),
                        fontSize = (16f * live / a.textScale).sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                },
            )
            custom(title = tr(R.string.settings_corners), summary = tr(R.string.settings_corners_summary), icon = Icons.Rounded.RoundedCorner) {
                ConnectedChoice(CornerStyle.entries, a.corners, { tr(it.short) }, { c -> act.appearance { it.copy(corners = c) } })
            }
        }
        SettingsGroup(
            "Colours",
            footer = "The generator builds every colour from the theme colour. Custom lets you change each colour yourself.",
        ) {
            choice(
                "Colour source",
                listOf(false, true),
                a.customColors,
                { if (it) "Custom" else "Material generator" },
                { v ->
                    act.appearance { it.copy(customColors = v) }
                    if (v) onOpenColors()
                },
                icon = Icons.Rounded.Palette,
            )
            if (a.customColors) {
                link(
                    title = "Edit colours",
                    summary = "Change any colour in the app",
                    icon = Icons.Rounded.Palette,
                ) { onOpenColors() }
            }
        }
        SettingsGroup("Bars") {
            slider(
                "Bar opacity",
                a.barOpacity,
                0.2f..1f,
                steps = 7,
                valueLabel = { "${(it * 100).roundToInt()}%" },
                onChange = { v -> act.appearance { it.copy(barOpacity = v) } },
            )
        }
        SettingsGroup(
            "Glass",
            footer = "Makes bars, cards, sheets, dialogs, menus and the drawer see-through. This only changes opacity. The blur is set separately below.",
        ) {
            slider(
                "Transparency",
                a.componentBlur,
                0f..1f,
                steps = 9,
                valueLabel = { if (it <= 0f) "Off" else "${(it * 100).roundToInt()}%" },
                onChange = { v -> act.appearance { it.copy(componentBlur = v) } },
                icon = Icons.Rounded.BlurOn,
            )
        }
        SettingsGroup(
            "Blur",
            footer = "Blur shows through transparent surfaces, so raising a slider also turns Transparency on. Dialogs, sheets and menus blur a copy of the screen taken when they open. Top bars, the bottom bar and the drawer blur the background image behind them; they have nothing else to blur because the file list does not scroll under them.",
        ) {
            val blurLabel: (Float) -> String = { if (it <= 0f) "Off" else "${(it * 100).roundToInt()}%" }
            fun setBlur(v: Float, apply: (AppearancePrefs) -> AppearancePrefs) {
                act.appearance { cur ->
                    val next = apply(cur)
                    if (v > 0f && next.componentBlur <= 0f) next.copy(componentBlur = 0.6f) else next
                }
            }
            slider("Top bars", a.blurBars, 0f..1f, steps = 9, valueLabel = blurLabel, onChange = { v -> setBlur(v) { it.copy(blurBars = v) } })
            slider("Bottom bar", a.blurBottomBar, 0f..1f, steps = 9, valueLabel = blurLabel, onChange = { v -> setBlur(v) { it.copy(blurBottomBar = v) } })
            slider("Drawer", a.blurDrawer, 0f..1f, steps = 9, valueLabel = blurLabel, onChange = { v -> setBlur(v) { it.copy(blurDrawer = v) } })
            slider("Dialogs", a.blurDialogs, 0f..1f, steps = 9, valueLabel = blurLabel, onChange = { v -> setBlur(v) { it.copy(blurDialogs = v) } })
            slider("Bottom sheets", a.blurSheets, 0f..1f, steps = 9, valueLabel = blurLabel, onChange = { v -> setBlur(v) { it.copy(blurSheets = v) } })
            slider("Menus", a.blurMenus, 0f..1f, steps = 9, valueLabel = blurLabel, onChange = { v -> setBlur(v) { it.copy(blurMenus = v) } })
        }
        SettingsGroup("File type icons") {
            custom(title = "Colors and icons", summary = "Tap an icon to upload your own, tap the dot to pick a color") {
                FileKind.entries.filter { it != FileKind.FOLDER }.forEach { kind ->
                    TypeIconRow(
                        a,
                        kind,
                        onImage = {
                            typeImageFor = kind
                            typeImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        onColor = { typeColorFor = kind },
                        onReset = { act.appearance { it.withTypeColor(kind.name, null).withTypeImage(kind.name, null) } },
                    )
                }
            }
        }
        SettingsGroup("Folder icons") {
            custom(title = "Style", summary = a.folderStyle.title, icon = Icons.Rounded.Folder) {
                FolderStyleGrid(a) { st -> act.appearance { it.copy(folderStyle = st) } }
            }
            link(
                title = "Folder color",
                summary = if (a.folderColor == 0) "Automatic" else "Custom",
                icon = Icons.Rounded.Palette,
                chevron = false,
                trailing = { if (a.folderColor != 0) ColorDot(a.folderColor) },
            ) { folderPicker = true }
            if (a.folderColor != 0) {
                link(title = "Use the automatic color") { act.appearance { it.copy(folderColor = 0) } }
            }
            link(
                title = "Custom image",
                summary = if (a.folderImage.isBlank()) "Upload a PNG, ideally with a transparent background" else "Tap to replace",
                icon = Icons.Rounded.Image,
            ) { folderImagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
            if (a.folderImage.isNotBlank()) {
                switch(
                    "Tint image with the folder color",
                    a.folderTint,
                    { v -> act.appearance { it.copy(folderTint = v) } },
                    summary = "Best for single-color images",
                )
                link(title = "Remove custom image") {
                    act.appearance {
                        it.copy(folderImage = "", folderStyle = if (it.folderStyle == FolderStyle.CUSTOM) FolderStyle.TILE else it.folderStyle)
                    }
                }
            }
        }
        SettingsGroup(stringResource(R.string.settings_group_motion)) {
            choice(tr(R.string.settings_animations), MotionStyle.entries, a.motion, { tr(it.label) }, { m -> act.appearance { it.copy(motion = m) } }, icon = Icons.Rounded.Animation)
            switch(tr(R.string.settings_haptics), a.haptics, { v -> act.appearance { it.copy(haptics = v) } }, summary = tr(R.string.settings_haptics_summary), icon = Icons.Rounded.Vibration)
            switch(tr(R.string.settings_sounds), a.sounds, { v -> act.appearance { it.copy(sounds = v) } }, summary = tr(R.string.settings_sounds_summary), icon = Icons.Rounded.GraphicEq)
            if (a.sounds) {
                switch(
                    tr(R.string.settings_sounds_silent),
                    a.soundsInSilent,
                    { v -> act.appearance { it.copy(soundsInSilent = v) } },
                    summary = tr(R.string.settings_sounds_silent_summary),
                    icon = Icons.AutoMirrored.Rounded.VolumeUp,
                )
            }
        }
    }
    if (bgPicker != 0) {
        ColorPickerDialog(
            initial = if (bgPicker == 1) a.bgColor else a.bgColor2,
            title = if (bgPicker == 2) "Bottom color" else if (a.bgMode == BackgroundMode.GRADIENT) "Top color" else "Background color",
            onPick = { picked ->
                val which = bgPicker
                bgPicker = 0
                val argb = picked or (0xFF shl 24)
                act.appearance { if (which == 1) it.copy(bgColor = argb) else it.copy(bgColor2 = argb) }
            },
            onDismiss = { bgPicker = 0 },
        )
    }
    if (folderPicker) {
        ColorPickerDialog(
            initial = if (a.folderColor != 0) a.folderColor else 0xFF4CAF50.toInt(),
            title = "Folder color",
            onPick = { picked ->
                folderPicker = false
                act.appearance { it.copy(folderColor = picked or (0xFF shl 24)) }
            },
            onDismiss = { folderPicker = false },
        )
    }
    typeColorFor?.let { kind ->
        ColorPickerDialog(
            initial = a.typeColor(kind.name) ?: 0xFF4CAF50.toInt(),
            title = stringResource(kind.label),
            onPick = { picked ->
                typeColorFor = null
                act.appearance { it.withTypeColor(kind.name, picked or (0xFF shl 24)) }
            },
            onDismiss = { typeColorFor = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FolderStyleGrid(a: AppearancePrefs, onSelect: (FolderStyle) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tile = KindPalette.colors(FileKind.FOLDER, a.colorfulIcons, colors, darkNow(a))
    val custom = if (a.folderColor != 0) Color(a.folderColor) else null
    FlowRow(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        FolderStyle.entries.forEach { st ->
            val selected = a.folderStyle == st
            Column(
                Modifier.width(72.dp).selectable(selected = selected, role = Role.RadioButton, onClick = { onSelect(st) }),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    Modifier
                        .size(64.dp)
                        .clip(MaterialTheme.shapes.large)
                        .background(if (selected) colors.secondaryContainer else colors.surfaceContainerHighest)
                        .then(if (selected) Modifier.border(2.dp, colors.primary, MaterialTheme.shapes.large) else Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    FolderGlyph(st, 40.dp, a.iconShape.toShape(), tile.container, tile.content, custom, a.folderImage, a.folderTint)
                }
                Text(st.title, style = MaterialTheme.typography.labelSmall, maxLines = 1)
            }
        }
    }
}

@Composable
private fun TypeIconRow(a: AppearancePrefs, kind: FileKind, onImage: () -> Unit, onColor: () -> Unit, onReset: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val tile = KindPalette.colors(kind, a.colorfulIcons, colors, darkNow(a))
    val tint = a.typeColor(kind.name)?.let { Color(it) }
    val image = a.typeImage(kind.name)
    Row(
        Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Box(Modifier.size(44.dp).clip(a.iconShape.toShape()).clickable(onClick = onImage), contentAlignment = Alignment.Center) {
            val plain: @Composable () -> Unit = {
                Box(
                    Modifier.size(44.dp).background(if (tint != null) lerp(tile.container, tint, 0.22f) else tile.container),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(kind.icon, contentDescription = null, tint = tint ?: tile.content, modifier = Modifier.size(24.dp))
                }
            }
            if (image != null) CustomIconImage(image, 44.dp, null, null, plain) else plain()
        }
        Text(stringResource(kind.label), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Box(Modifier.clip(CircleShape).clickable(onClick = onColor).padding(4.dp)) {
            ColorDot((tint ?: tile.content).toArgb())
        }
        IconButton(onClick = onReset, enabled = tint != null || image != null) {
            Icon(Icons.Rounded.Close, contentDescription = "Reset")
        }
    }
}

@Composable
private fun ColorDot(argb: Int) {
    Box(
        Modifier
            .size(28.dp)
            .clip(CircleShape)
            .background(Color(argb))
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

@Composable
private fun darkNow(a: AppearancePrefs): Boolean = when (a.themeMode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SeedSwatches(a: AppearancePrefs, wallpaper: Boolean, onSeed: (Int) -> Unit, onCustom: () -> Unit) {
    val dark = darkNow(a)
    val custom = ThemeSeeds.named(a.seed) == null
    val customLabel = stringResource(R.string.settings_custom_color)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ThemeSeeds.presets.forEach { seed ->
            val scheme = remember(seed.argb, a.style, a.contrast, dark) { StrataColors.generate(seed.argb, a.style, a.contrast, dark) }
            Swatch(
                name = stringResource(R.string.settings_swatch, stringResource(seed.name)),
                selected = !wallpaper && a.seed == seed.argb,
                colors = listOf(scheme.primary, scheme.secondaryContainer, scheme.tertiary),
                onClick = { onSeed(seed.argb) },
            )
        }
        val scheme = remember(a.seed, a.style, a.contrast, dark) { StrataColors.generate(a.seed, a.style, a.contrast, dark) }
        Box(
            Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    if (custom && !wallpaper) Brush.linearGradient(listOf(scheme.primary, scheme.tertiary))
                    else Brush.sweepGradient(listOf(Color(0xFFE53935), Color(0xFFFDD835), Color(0xFF43A047), Color(0xFF1E88E5), Color(0xFF8E24AA), Color(0xFFE53935))),
                )
                .selectable(custom && !wallpaper, role = Role.RadioButton, onClick = onCustom)
                .semantics { contentDescription = customLabel },
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(26.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                Icon(if (custom && !wallpaper) Icons.Rounded.Check else Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@Composable
private fun Swatch(name: String, selected: Boolean, colors: List<Color>, onClick: () -> Unit) {
    val outline = MaterialTheme.colorScheme.primary
    Box(
        Modifier
            .size(48.dp)
            .clip(CircleShape)
            .then(if (selected) Modifier.border(3.dp, outline, CircleShape) else Modifier)
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = name },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(if (selected) 38.dp else 48.dp)) {
            val r = size.minDimension
            drawArc(colors[0], 180f, 180f, useCenter = true, size = Size(r, r))
            drawArc(colors[1], 90f, 90f, useCenter = true, size = Size(r, r))
            drawArc(colors[2], 0f, 90f, useCenter = true, size = Size(r, r))
        }
        if (selected) {
            Box(Modifier.size(22.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = outline, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleChips(a: AppearancePrefs, wallpaper: Boolean, onStyle: (ThemeStyle) -> Unit) {
    val dark = darkNow(a)
    val seed = if (wallpaper) MaterialTheme.colorScheme.primary.toArgb() else a.seed
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemeStyle.entries.forEach { style ->
            val scheme = remember(seed, style, a.contrast, dark) { StrataColors.generate(seed, style, a.contrast, dark) }
            FilterChip(
                selected = a.style == style,
                onClick = { onStyle(style) },
                label = { Text(stringResource(style.label)) },
                leadingIcon = {
                    Row(horizontalArrangement = Arrangement.spacedBy((-4).dp)) {
                        listOf(scheme.primary, scheme.secondary, scheme.tertiary).forEach { c ->
                            Box(Modifier.size(12.dp).clip(CircleShape).background(c).border(1.dp, MaterialTheme.colorScheme.surface, CircleShape))
                        }
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun IconShapes(a: AppearancePrefs, onShape: (IconShape) -> Unit) {
    val colors = MaterialTheme.colorScheme
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        IconShape.entries.forEach { shape ->
            val selected = a.iconShape == shape
            val description = stringResource(R.string.settings_icon_shape_option, stringResource(shape.label))
            Box(
                Modifier
                    .size(52.dp)
                    .clip(MaterialTheme.shapes.medium)
                    .background(if (selected) colors.secondaryContainer else Color.Transparent)
                    .selectable(selected, role = Role.RadioButton) { onShape(shape) }
                    .semantics { contentDescription = description },
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    Modifier.size(36.dp).clip(shape.toShape()).background(colors.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(FileKind.FOLDER.icon, contentDescription = null, tint = colors.onPrimaryContainer, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

private const val PREVIEW_ROOT = "/storage/emulated/0"
private const val PREVIEW_FOLDER = "Download"
private const val PREVIEW_APK = "Strata.apk"

@Composable
fun ThemePreview(settings: StrataSettings, compact: Boolean = false) {
    val colors = MaterialTheme.colorScheme
    val a = settings.appearance
    val dark = darkNow(a)
    val now = remember { System.currentTimeMillis() }
    Card(
        modifier = Modifier.fillMaxWidth().padding(top = if (compact) 0.dp else 8.dp).testTag("theme-preview"),
        shape = MaterialTheme.shapes.extraLarge,
        colors = CardDefaults.cardColors(containerColor = colors.surface),
    ) {
        Column(Modifier.padding(if (compact) 12.dp else 16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.clip(MaterialTheme.shapes.small).background(colors.secondaryContainer).padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(PREVIEW_ROOT, style = MaterialTheme.typography.labelMedium, color = colors.onSecondaryContainer, maxLines = 1)
                }
                Spacer(Modifier.weight(1f))
                Box(Modifier.size(28.dp).clip(CircleShape).background(colors.primary).testTag("preview-primary"))
            }
            Spacer(Modifier.size(12.dp))
            val rows = listOf(
                Triple(PREVIEW_FOLDER, FileKind.FOLDER, -1L),
                Triple(stringResource(R.string.settings_preview_photo), FileKind.IMAGE, 2_400_000L),
                Triple(PREVIEW_APK, FileKind.APK, 21_000_000L),
                Triple(stringResource(R.string.settings_preview_notes), FileKind.TEXT, 3_200L),
            ).let { if (compact) it.take(2) else it }
            rows.forEachIndexed { i, (name, kind, size) ->
                val tile = KindPalette.colors(kind, a.colorfulIcons, colors, dark)
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (kind == FileKind.FOLDER) {
                        FolderIcon(36.dp, a.iconShape.toShape(), tile.container, tile.content)
                    } else {
                        Box(
                            Modifier.size(36.dp).clip(a.iconShape.toShape()).background(tile.container),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(kind.icon, contentDescription = null, tint = tile.content, modifier = Modifier.size(20.dp))
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            Formatters.displayName(name, kind == FileKind.FOLDER, settings.list.showExtensions),
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        val meta = listOfNotNull(
                            if (settings.list.showDate) Formatters.listDate(now - i * 3_600_000L * 7, settings.list.dateStyle, settings.list.use24Hour, now) else null,
                            if (settings.list.showSize && size >= 0) Formatters.size(size, settings.list.sizeUnits) else null,
                        ).joinToString("  ·  ")
                        if (meta.isNotEmpty()) Text(meta, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
                    }
                }
            }
            Spacer(Modifier.size(12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Button(onClick = {}) { Text(stringResource(R.string.settings_preview_paste)) }
                Spacer(Modifier.weight(1f))
                Switch(checked = true, onCheckedChange = null)
            }
        }
    }
}
