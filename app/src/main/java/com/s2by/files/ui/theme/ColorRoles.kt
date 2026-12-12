package com.s2by.files.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.s2by.files.core.model.AppearancePrefs
import com.s2by.files.core.model.colorOverride
import com.s2by.files.core.model.colorOverrideMap
import com.s2by.files.core.model.withColorOverride

enum class ColorGroup(val title: String) {
    ACCENT("Accent"),
    CONTROLS("Individual controls"),
    SECONDARY("Secondary accent"),
    TERTIARY("Tertiary accent"),
    SURFACES("Backgrounds and text"),
    LAYERS("Surface layers"),
    LINES("Outlines"),
    INVERSE("Snackbars and tooltips"),
    ERROR("Errors and warnings"),
    OVERLAY("Overlay"),
}

/** Every colour of the Material scheme, with a plain description of where the app uses it. */
enum class ColorRole(
    val key: String,
    val title: String,
    val info: String,
    val group: ColorGroup,
    val read: (ColorScheme) -> Color,
    val write: (ColorScheme, Color) -> ColorScheme,
) {
    PRIMARY("primary", "Accent", "Switches, sliders, buttons, links and selected tabs", ColorGroup.ACCENT, { it.primary }, { s, c -> s.copy(primary = c) }),
    ON_PRIMARY("onPrimary", "Text on accent", "Icons and text drawn on top of the accent colour", ColorGroup.ACCENT, { it.onPrimary }, { s, c -> s.copy(onPrimary = c) }),
    PRIMARY_CONTAINER("primaryContainer", "Accent container", "Selected items, the main action button and accent cards", ColorGroup.ACCENT, { it.primaryContainer }, { s, c -> s.copy(primaryContainer = c) }),
    ON_PRIMARY_CONTAINER("onPrimaryContainer", "Text on accent container", "Icons and text inside accent containers", ColorGroup.ACCENT, { it.onPrimaryContainer }, { s, c -> s.copy(onPrimaryContainer = c) }),
    INVERSE_PRIMARY("inversePrimary", "Accent on dark panels", "Action buttons on snackbars", ColorGroup.ACCENT, { it.inversePrimary }, { s, c -> s.copy(inversePrimary = c) }),

    SECTION_TITLE("xSectionTitle", "Section titles", "Headings like Background and Text and shapes in settings", ColorGroup.CONTROLS, { it.primary }, { s, _ -> s }),
    SWITCH_OFF("xSwitchOff", "Switches (off)", "The track of a switch that is turned off", ColorGroup.CONTROLS, { it.surfaceContainerHighest }, { s, _ -> s }),
    SLIDER("xSlider", "Sliders", "The thumb and filled part of every settings slider", ColorGroup.CONTROLS, { it.primary }, { s, _ -> s }),
    SWITCH_ON("xSwitchOn", "Switches (on)", "The track of a switch that is turned on", ColorGroup.CONTROLS, { it.primary }, { s, _ -> s }),
    CHOICE_SELECTED("xChoice", "Selected option button", "The chosen button in rows like Light and Dark or Background", ColorGroup.CONTROLS, { it.primary }, { s, _ -> s }),

    SECONDARY("secondary", "Secondary", "Less prominent controls and filter chips", ColorGroup.SECONDARY, { it.secondary }, { s, c -> s.copy(secondary = c) }),
    ON_SECONDARY("onSecondary", "Text on secondary", "Icons and text on the secondary colour", ColorGroup.SECONDARY, { it.onSecondary }, { s, c -> s.copy(onSecondary = c) }),
    SECONDARY_CONTAINER("secondaryContainer", "Secondary container", "Icon badges, tonal buttons and the selected pill in bars", ColorGroup.SECONDARY, { it.secondaryContainer }, { s, c -> s.copy(secondaryContainer = c) }),
    ON_SECONDARY_CONTAINER("onSecondaryContainer", "Text on secondary container", "Icons and text inside secondary containers", ColorGroup.SECONDARY, { it.onSecondaryContainer }, { s, c -> s.copy(onSecondaryContainer = c) }),

    TERTIARY("tertiary", "Tertiary", "Contrasting highlights and extra accents", ColorGroup.TERTIARY, { it.tertiary }, { s, c -> s.copy(tertiary = c) }),
    ON_TERTIARY("onTertiary", "Text on tertiary", "Icons and text on the tertiary colour", ColorGroup.TERTIARY, { it.onTertiary }, { s, c -> s.copy(onTertiary = c) }),
    TERTIARY_CONTAINER("tertiaryContainer", "Tertiary container", "Highlight cards and badges", ColorGroup.TERTIARY, { it.tertiaryContainer }, { s, c -> s.copy(tertiaryContainer = c) }),
    ON_TERTIARY_CONTAINER("onTertiaryContainer", "Text on tertiary container", "Icons and text inside tertiary containers", ColorGroup.TERTIARY, { it.onTertiaryContainer }, { s, c -> s.copy(onTertiaryContainer = c) }),

    BACKGROUND("background", "Background", "The page behind everything", ColorGroup.SURFACES, { it.background }, { s, c -> s.copy(background = c) }),
    ON_BACKGROUND("onBackground", "Text on background", "Text and icons placed directly on the page", ColorGroup.SURFACES, { it.onBackground }, { s, c -> s.copy(onBackground = c) }),
    SURFACE("surface", "Surface", "Top bars, sheets and the base of most panels", ColorGroup.SURFACES, { it.surface }, { s, c -> s.copy(surface = c) }),
    ON_SURFACE("onSurface", "Main text", "File names, titles and primary icons", ColorGroup.SURFACES, { it.onSurface }, { s, c -> s.copy(onSurface = c) }),
    SURFACE_VARIANT("surfaceVariant", "Surface variant", "Input fields, chips and tinted panels", ColorGroup.SURFACES, { it.surfaceVariant }, { s, c -> s.copy(surfaceVariant = c) }),
    ON_SURFACE_VARIANT("onSurfaceVariant", "Secondary text", "File sizes, dates, captions and inactive icons", ColorGroup.SURFACES, { it.onSurfaceVariant }, { s, c -> s.copy(onSurfaceVariant = c) }),
    SURFACE_TINT("surfaceTint", "Surface tint", "The tint that lifts raised surfaces", ColorGroup.SURFACES, { it.surfaceTint }, { s, c -> s.copy(surfaceTint = c) }),

    SURFACE_DIM("surfaceDim", "Dim surface", "The darkest surface level", ColorGroup.LAYERS, { it.surfaceDim }, { s, c -> s.copy(surfaceDim = c) }),
    SURFACE_BRIGHT("surfaceBright", "Bright surface", "The brightest surface level", ColorGroup.LAYERS, { it.surfaceBright }, { s, c -> s.copy(surfaceBright = c) }),
    SURFACE_LOWEST("surfaceContainerLowest", "Layer 1 (lowest)", "The flattest panels, behind cards", ColorGroup.LAYERS, { it.surfaceContainerLowest }, { s, c -> s.copy(surfaceContainerLowest = c) }),
    SURFACE_LOW("surfaceContainerLow", "Layer 2 (low)", "Low cards and list panels", ColorGroup.LAYERS, { it.surfaceContainerLow }, { s, c -> s.copy(surfaceContainerLow = c) }),
    SURFACE_CONTAINER("surfaceContainer", "Layer 3 (default)", "Settings page backgrounds, menus and default panels", ColorGroup.LAYERS, { it.surfaceContainer }, { s, c -> s.copy(surfaceContainer = c) }),
    SURFACE_HIGH("surfaceContainerHigh", "Layer 4 (high)", "Dialogs and raised cards", ColorGroup.LAYERS, { it.surfaceContainerHigh }, { s, c -> s.copy(surfaceContainerHigh = c) }),
    SURFACE_HIGHEST("surfaceContainerHighest", "Layer 5 (highest)", "Text fields and the most raised panels", ColorGroup.LAYERS, { it.surfaceContainerHighest }, { s, c -> s.copy(surfaceContainerHighest = c) }),

    OUTLINE("outline", "Outline", "Borders of outlined buttons, fields and switches", ColorGroup.LINES, { it.outline }, { s, c -> s.copy(outline = c) }),
    OUTLINE_VARIANT("outlineVariant", "Divider", "Dividers and faint borders", ColorGroup.LINES, { it.outlineVariant }, { s, c -> s.copy(outlineVariant = c) }),

    INVERSE_SURFACE("inverseSurface", "Snackbar background", "Snackbars and tooltips", ColorGroup.INVERSE, { it.inverseSurface }, { s, c -> s.copy(inverseSurface = c) }),
    INVERSE_ON_SURFACE("inverseOnSurface", "Snackbar text", "Text and icons on snackbars and tooltips", ColorGroup.INVERSE, { it.inverseOnSurface }, { s, c -> s.copy(inverseOnSurface = c) }),

    ERROR("error", "Error", "Delete actions, warnings and error text", ColorGroup.ERROR, { it.error }, { s, c -> s.copy(error = c) }),
    ON_ERROR("onError", "Text on error", "Icons and text on the error colour", ColorGroup.ERROR, { it.onError }, { s, c -> s.copy(onError = c) }),
    ERROR_CONTAINER("errorContainer", "Error container", "Warning banners and error cards", ColorGroup.ERROR, { it.errorContainer }, { s, c -> s.copy(errorContainer = c) }),
    ON_ERROR_CONTAINER("onErrorContainer", "Text on error container", "Icons and text inside error containers", ColorGroup.ERROR, { it.onErrorContainer }, { s, c -> s.copy(onErrorContainer = c) }),

    SCRIM("scrim", "Scrim", "The dim layer behind dialogs, sheets and the drawer", ColorGroup.OVERLAY, { it.scrim }, { s, c -> s.copy(scrim = c) })
    ;

    companion object {
        fun byKey(key: String): ColorRole? = entries.firstOrNull { it.key == key }
    }
}

/** Colours of single controls. Each follows the accent until the user picks its own. */
@Immutable
data class ExtraColors(
    val sectionTitle: Color = Color.Unspecified,
    val slider: Color = Color.Unspecified,
    val switchOn: Color = Color.Unspecified,
    val switchOff: Color = Color.Unspecified,
    val choiceSelected: Color = Color.Unspecified,
)

val LocalExtraColors = staticCompositionLocalOf { ExtraColors() }

/** [scheme] must already include the user's overrides, so the controls follow a custom accent. */
fun extraColors(scheme: ColorScheme, a: AppearancePrefs, dark: Boolean): ExtraColors {
    val map = if (a.customColors) a.colorOverrideMap() else emptyMap()
    val suffix = if (dark) "D" else "L"
    fun pick(role: ColorRole): Color = map["${role.key}.$suffix"]?.toIntOrNull()?.let { Color(it) } ?: role.read(scheme)
    return ExtraColors(
        sectionTitle = pick(ColorRole.SECTION_TITLE),
        slider = pick(ColorRole.SLIDER),
        switchOn = pick(ColorRole.SWITCH_ON),
        switchOff = pick(ColorRole.SWITCH_OFF),
        choiceSelected = pick(ColorRole.CHOICE_SELECTED),
    )
}

/** One thing you can see on screen. Picking a colour for it sets every Material colour behind it. */
enum class ColorPiece(
    val title: String,
    val main: ColorRole,
    val roles: List<ColorRole>,
    val spread: (Color) -> List<Color>,
) {
    ACCENT("Accent", ColorRole.PRIMARY, listOf(ColorRole.PRIMARY, ColorRole.ON_PRIMARY), { listOf(it, onColor(it)) }),
    PAGE("Page and bars", ColorRole.BACKGROUND, listOf(ColorRole.BACKGROUND, ColorRole.SURFACE), { listOf(it, it) }),
    CARD(
        "Cards and panels",
        ColorRole.SURFACE_CONTAINER,
        listOf(ColorRole.SURFACE_LOWEST, ColorRole.SURFACE_LOW, ColorRole.SURFACE_CONTAINER, ColorRole.SURFACE_HIGHEST),
        { listOf(shade(it, -0.12f), shade(it, -0.06f), it, shade(it, 0.12f)) },
    ),
    DIALOG("Dialogs and menus", ColorRole.SURFACE_HIGH, listOf(ColorRole.SURFACE_HIGH), { listOf(it) }),
    TEXT("Main text", ColorRole.ON_SURFACE, listOf(ColorRole.ON_SURFACE, ColorRole.ON_BACKGROUND), { listOf(it, it) }),
    TEXT2("Secondary text", ColorRole.ON_SURFACE_VARIANT, listOf(ColorRole.ON_SURFACE_VARIANT), { listOf(it) }),
    BADGE("Icon badges", ColorRole.SECONDARY_CONTAINER, listOf(ColorRole.SECONDARY_CONTAINER, ColorRole.ON_SECONDARY_CONTAINER), { listOf(it, onColor(it)) }),
    SECTION("Section titles", ColorRole.SECTION_TITLE, listOf(ColorRole.SECTION_TITLE), { listOf(it) }),
    SWITCH_ON("Switch on", ColorRole.SWITCH_ON, listOf(ColorRole.SWITCH_ON), { listOf(it) }),
    SWITCH_OFF("Switch off", ColorRole.SWITCH_OFF, listOf(ColorRole.SWITCH_OFF), { listOf(it) }),
    SLIDER("Slider", ColorRole.SLIDER, listOf(ColorRole.SLIDER), { listOf(it) }),
    CHOICE("Selected option button", ColorRole.CHOICE_SELECTED, listOf(ColorRole.CHOICE_SELECTED), { listOf(it) }),
    DELETE("Delete and errors", ColorRole.ERROR, listOf(ColorRole.ERROR, ColorRole.ON_ERROR), { listOf(it, onColor(it)) }),
}

private fun onColor(c: Color): Color = if (c.luminance() > 0.5f) Color.Black else Color.White

private fun shade(c: Color, amount: Float): Color = if (amount < 0f) lerp(c, Color.Black, -amount) else lerp(c, Color.White, amount)

fun AppearancePrefs.withPiece(piece: ColorPiece, dark: Boolean, color: Color): AppearancePrefs {
    val colors = piece.spread(color)
    var p = this
    piece.roles.forEachIndexed { i, role -> p = p.withColorOverride(role.key, dark, colors[i].toArgb()) }
    return p.copy(customColors = true)
}

fun AppearancePrefs.withoutPiece(piece: ColorPiece, dark: Boolean): AppearancePrefs {
    var p = this
    piece.roles.forEach { p = p.withColorOverride(it.key, dark, null) }
    return p
}

fun AppearancePrefs.hasPiece(piece: ColorPiece, dark: Boolean): Boolean = piece.roles.any { colorOverride(it.key, dark) != null }

private const val CODE_PREFIX = "strata-colours:"

/** Applies the user's custom colours on top of a generated scheme (only when custom colours are on). */
fun ColorScheme.withOverrides(a: AppearancePrefs, dark: Boolean): ColorScheme {
    if (!a.customColors || a.colorOverrides.isEmpty()) return this
    val map = a.colorOverrideMap()
    val suffix = if (dark) "D" else "L"
    var s = this
    for (role in ColorRole.entries) {
        val argb = map["${role.key}.$suffix"]?.toIntOrNull() ?: continue
        s = role.write(s, Color(argb))
    }
    return s
}

fun colorPaletteCode(a: AppearancePrefs): String = CODE_PREFIX + a.colorOverrides

/** Returns the overrides string held by a shared palette code, or null when the text is not a valid code. */
fun parseColorPaletteCode(text: String): String? {
    val body = text.trim().removePrefix(CODE_PREFIX).takeIf { text.trim().startsWith(CODE_PREFIX) } ?: return null
    if (body.isEmpty()) return null
    for (entry in body.split(';')) {
        val i = entry.indexOf('=')
        if (i <= 0) return null
        val name = entry.substring(0, i)
        val dot = name.lastIndexOf('.')
        if (dot <= 0 || name.substring(dot + 1).let { it != "L" && it != "D" }) return null
        if (ColorRole.byKey(name.substring(0, dot)) == null) return null
        if (entry.substring(i + 1).toIntOrNull() == null) return null
    }
    return body
}
