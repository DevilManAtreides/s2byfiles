package com.s2by.files.feature.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeFlexibleTopAppBar
import androidx.compose.material3.ListItemColors
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.ListItemShapes
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.s2by.files.R
import com.s2by.files.ui.theme.LocalExtraColors
import com.s2by.files.ui.theme.glassDialog

enum class Tint { PRIMARY, SECONDARY, TERTIARY, ERROR, NEUTRAL }

@Composable
private fun Tint.colors(): Pair<Color, Color> {
    val c = MaterialTheme.colorScheme
    return when (this) {
        Tint.PRIMARY -> c.primaryContainer to c.onPrimaryContainer
        Tint.SECONDARY -> c.secondaryContainer to c.onSecondaryContainer
        Tint.TERTIARY -> c.tertiaryContainer to c.onTertiaryContainer
        Tint.ERROR -> c.errorContainer to c.onErrorContainer
        Tint.NEUTRAL -> c.surfaceContainerHighest to c.onSurfaceVariant
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingIcon(icon: ImageVector, tint: Tint = Tint.SECONDARY, size: Int = 40) {
    val (container, content) = tint.colors()
    Box(
        Modifier.size(size.dp).clip(MaterialShapes.Cookie9Sided.toShape()).background(container),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size((size * 0.55f).dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsPageScaffold(
    title: String,
    onBack: () -> Unit,
    subtitle: String? = null,
    snackbar: SnackbarHostState? = null,
    actions: @Composable RowScope.() -> Unit = {},
    scrollState: ScrollState = rememberScrollState(),
    pinned: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val behavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val background = MaterialTheme.colorScheme.surfaceContainer
    Scaffold(
        modifier = Modifier.nestedScroll(behavior.nestedScrollConnection).testTag("settings-page"),
        topBar = {
            LargeFlexibleTopAppBar(
                title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                subtitle = subtitle?.let { { Text(it, maxLines = 1, overflow = TextOverflow.Ellipsis) } },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.common_back)) }
                },
                actions = actions,
                scrollBehavior = behavior,
                colors = TopAppBarDefaults.topAppBarColors(containerColor = background, scrolledContainerColor = background),
            )
        },
        snackbarHost = { if (snackbar != null) SnackbarHost(snackbar) },
        containerColor = background,
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            if (pinned != null) {
                Box(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp)) { pinned() }
            }
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
                content = content,
            )
        }
    }
}

class SettingsGroupScope {
    internal val items = mutableListOf<@Composable (ListItemShapes) -> Unit>()

    fun item(content: @Composable (ListItemShapes) -> Unit) {
        items += content
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsGroup(title: String? = null, footer: String? = null, content: SettingsGroupScope.() -> Unit) {
    val scope = SettingsGroupScope().apply(content)
    if (scope.items.isEmpty()) return
    Column(Modifier.fillMaxWidth()) {
        if (title != null) {
            Text(
                title,
                // Larger than the setting names below it (bodyLarge, 16sp), so a title reads as a title.
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp, fontWeight = FontWeight.SemiBold),
                color = LocalExtraColors.current.sectionTitle.let { if (it == Color.Unspecified) MaterialTheme.colorScheme.primary else it },
                modifier = Modifier.padding(start = 16.dp, top = 28.dp, bottom = 12.dp).semantics { heading() },
            )
        } else {
            Box(Modifier.padding(top = 16.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
            scope.items.forEachIndexed { i, item -> item(ListItemDefaults.segmentedShapes(i, scope.items.size)) }
        }
        if (footer != null) {
            Text(
                footer,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun settingColors(): ListItemColors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceBright)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun SettingsGroupScope.switch(
    title: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    summary: String? = null,
    icon: ImageVector? = null,
    tint: Tint = Tint.SECONDARY,
    enabled: Boolean = true,
) = item { shapes ->
    SegmentedListItem(
        checked = checked,
        onCheckedChange = onChange,
        shapes = shapes,
        enabled = enabled,
        colors = settingColors(),
        leadingContent = icon?.let { { SettingIcon(it, tint) } },
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = {
            Switch(
                checked = checked,
                onCheckedChange = null,
                enabled = enabled,
                colors = LocalExtraColors.current.switchOn.let { c ->
                    if (c == Color.Unspecified) SwitchDefaults.colors() else SwitchDefaults.colors(checkedTrackColor = c)
                },
                thumbContent = if (checked) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(SwitchDefaults.IconSize)) }
                } else {
                    null
                },
            )
        },
    ) { Text(title) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun SettingsGroupScope.link(
    title: String,
    summary: String? = null,
    icon: ImageVector? = null,
    tint: Tint = Tint.SECONDARY,
    enabled: Boolean = true,
    chevron: Boolean = true,
    trailing: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
) = item { shapes ->
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        enabled = enabled,
        colors = settingColors(),
        leadingContent = icon?.let { { SettingIcon(it, tint) } },
        supportingContent = summary?.let { { Text(it) } },
        trailingContent = trailing ?: if (chevron) {
            { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) }
        } else {
            null
        },
    ) { Text(title) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
fun SettingsGroupScope.custom(
    title: String? = null,
    summary: String? = null,
    icon: ImageVector? = null,
    tint: Tint = Tint.SECONDARY,
    body: @Composable ColumnScope.() -> Unit,
) = item { shapes ->
    SegmentedListItem(
        shapes = shapes,
        colors = settingColors(),
        leadingContent = icon?.let { { SettingIcon(it, tint) } },
        supportingContent = {
            Column {
                if (summary != null) Text(summary)
                Column(Modifier.padding(top = if (title != null || summary != null) 10.dp else 0.dp), content = body)
            }
        },
    ) { if (title != null) Text(title) }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ConnectedChoice(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ((T) -> ImageVector)? = null,
    iconOnly: Boolean = false,
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
        options.forEachIndexed { i, option ->
            val shapes = when (i) {
                0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                options.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
            }
            val accent = LocalExtraColors.current.choiceSelected
            val button: @Composable () -> Unit = {
                ToggleButton(
                    checked = option == selected,
                    onCheckedChange = { onSelect(option) },
                    enabled = enabled,
                    shapes = shapes,
                    modifier = Modifier.weight(1f).semantics { role = Role.RadioButton },
                ) {
                    if (iconOnly && icon != null) {
                        // The name is still read out by screen readers, it is just not drawn.
                        Icon(icon(option), contentDescription = label(option), modifier = Modifier.size(24.dp))
                    } else {
                        if (icon != null && option == selected) {
                            Icon(icon(option), contentDescription = null, modifier = Modifier.size(18.dp).padding(end = 2.dp))
                        }
                        Text(label(option), maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
            if (accent == Color.Unspecified) {
                button()
            } else {
                // The selected button takes its colour from the accent, so recolour the accent for this button only.
                MaterialExpressiveTheme(
                    colorScheme = MaterialTheme.colorScheme.copy(primary = accent),
                    motionScheme = MaterialTheme.motionScheme,
                    shapes = MaterialTheme.shapes,
                    typography = MaterialTheme.typography,
                ) { button() }
            }
        }
    }
}

fun <T> SettingsGroupScope.choice(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    icon: ImageVector? = null,
    tint: Tint = Tint.SECONDARY,
    summary: String? = null,
    enabled: Boolean = true,
) = custom(title = title, summary = summary, icon = icon, tint = tint) {
    ConnectedChoice(options, selected, label, onSelect, enabled = enabled)
}

/** Like [choice], but every option is shown as its own icon instead of a word. */
fun <T> SettingsGroupScope.iconChoice(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    optionIcon: (T) -> ImageVector,
    onSelect: (T) -> Unit,
    icon: ImageVector? = null,
    tint: Tint = Tint.SECONDARY,
    summary: String? = null,
    enabled: Boolean = true,
) = custom(title = title, summary = summary, icon = icon, tint = tint) {
    ConnectedChoice(options, selected, label, onSelect, enabled = enabled, icon = optionIcon, iconOnly = true)
}

fun <T> SettingsGroupScope.pick(
    title: String,
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    icon: ImageVector? = null,
    tint: Tint = Tint.SECONDARY,
    enabled: Boolean = true,
    detail: ((T) -> String?)? = null,
) = item { shapes ->
    var open by remember { mutableStateOf(false) }
    PickItem(title, label(selected), icon, tint, enabled, shapes) { open = true }
    if (open) {
        AlertDialog(
            modifier = Modifier.glassDialog(),
            onDismissRequest = { open = false },
            title = { Text(title) },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    options.forEach { option ->
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clip(MaterialTheme.shapes.medium)
                                .selectable(option == selected, role = Role.RadioButton) { onSelect(option); open = false }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            RadioButton(selected = option == selected, onClick = null)
                            Column(Modifier.padding(start = 12.dp)) {
                                Text(label(option), style = MaterialTheme.typography.bodyLarge)
                                detail?.invoke(option)?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { open = false }) { Text(stringResource(R.string.common_close)) } },
        )
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PickItem(title: String, value: String, icon: ImageVector?, tint: Tint, enabled: Boolean, shapes: ListItemShapes, onClick: () -> Unit) {
    SegmentedListItem(
        onClick = onClick,
        shapes = shapes,
        enabled = enabled,
        colors = settingColors(),
        leadingContent = icon?.let { { SettingIcon(it, tint) } },
        supportingContent = { Text(value) },
        trailingContent = { Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null) },
    ) { Text(title) }
}

fun SettingsGroupScope.slider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueLabel: (Float) -> String,
    onChange: (Float) -> Unit,
    icon: ImageVector? = null,
    tint: Tint = Tint.SECONDARY,
    preview: (@Composable (Float) -> Unit)? = null,
) = custom(title = title, icon = icon, tint = tint) {
    var live by remember(value) { mutableFloatStateOf(value) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Slider(
            value = live,
            onValueChange = { live = it },
            onValueChangeFinished = { onChange(live) },
            valueRange = range,
            steps = steps,
            modifier = Modifier.weight(1f).testTag("setting-slider"),
            colors = LocalExtraColors.current.slider.let { c ->
                if (c == Color.Unspecified) SliderDefaults.colors() else SliderDefaults.colors(thumbColor = c, activeTrackColor = c)
            },
        )
        Text(valueLabel(live), style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(start = 12.dp))
    }
    preview?.invoke(live)
}

@Composable
fun SettingNote(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
}
