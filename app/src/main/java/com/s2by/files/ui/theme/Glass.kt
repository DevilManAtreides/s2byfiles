package com.s2by.files.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.IntSize
import com.s2by.files.core.model.AppearancePrefs
import com.s2by.files.core.model.BackgroundMode
import kotlin.math.max
import kotlin.math.roundToInt

/*
 * "Glass blur": every container turns translucent and shows a blurred version of what is behind it.
 *
 *  - Theme: the container colors lose opacity (see [glassContainers]), so cards, sheets, dialogs, menus and the drawer all go glassy.
 *  - Bars and drawer: [glassBlur] paints a blurred patch of the window background behind the component. It works on every Android version.
 */

/** Lowest container opacity, reached at 100% glass blur. */
private const val MIN_GLASS_ALPHA = 0.55f

/** Where the window background was last painted. Glass parts paint the matching patch of it. */
class GlassBackdrop {
    var origin by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(IntSize.Zero)
}

val LocalGlassBackdrop = staticCompositionLocalOf { GlassBackdrop() }

/** Opacity of translucent containers: 1 with glass off, down to [MIN_GLASS_ALPHA] at full strength. */
fun AppearancePrefs.glassAlpha(): Float = 1f - (1f - MIN_GLASS_ALPHA) * componentBlur.coerceIn(0f, 1f)

/** Opacity of bars: the user's bar opacity, but never more opaque than the glass setting. */
fun AppearancePrefs.barAlpha(): Float = minOf(barOpacity, glassAlpha())

/**
 * Makes the container roles translucent. `surface` and `background` stay opaque on purpose:
 * the lock screen covers the app with `surface`, and `background` is handled by the custom background.
 */
fun ColorScheme.glassContainers(alpha: Float): ColorScheme = if (alpha >= 1f) this else copy(
    surfaceContainerLowest = surfaceContainerLowest.copy(alpha = alpha),
    surfaceContainerLow = surfaceContainerLow.copy(alpha = alpha),
    surfaceContainer = surfaceContainer.copy(alpha = alpha),
    surfaceContainerHigh = surfaceContainerHigh.copy(alpha = alpha),
    surfaceContainerHighest = surfaceContainerHighest.copy(alpha = alpha),
)

private fun Outline.toPath(): Path = when (this) {
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Generic -> path
}

/**
 * Paints a blurred patch of the window background behind this component, clipped to [shape].
 * Put it on a component that has a translucent container color so the glass shows through.
 * Does nothing when glass blur is off.
 */
@Composable
fun Modifier.glassBlur(shape: Shape = RectangleShape): Modifier {
    val a = LocalAppearance.current
    if (a.componentBlur <= 0f) return this
    val base = LocalBaseBackground.current
    val backdrop = LocalGlassBackdrop.current
    val isImage = a.bgMode == BackgroundMode.IMAGE
    val blurKey = if (isImage) (max(a.bgBlur, a.componentBlur).coerceIn(0f, 1f) * 100f).roundToInt() else 0
    val image = rememberBackgroundImage(if (isImage) a.bgImage else "", blurKey)
    val c1 = Color(a.bgColor)
    val c2 = Color(a.bgColor2)
    val mode = a.bgMode
    val dim = a.bgDim
    var position by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { position = it.positionInWindow() }
        .drawBehind {
            val path = shape.createOutline(size, layoutDirection, this).toPath()
            clipPath(path) {
                val area = Size(backdrop.size.width.toFloat(), backdrop.size.height.toFloat())
                if (mode == BackgroundMode.NONE || area.width <= 0f || area.height <= 0f) {
                    drawRect(base)
                } else {
                    translate(backdrop.origin.x - position.x, backdrop.origin.y - position.y) {
                        drawRect(base, size = area)
                        paintBackground(area, mode, c1, c2, dim, base, image, blurKey)
                    }
                }
            }
        }
}

/** Top bar colors that follow the glass setting. Unchanged Material defaults when glass is off. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun glassTopBarColors(): TopAppBarColors {
    val a = LocalAppearance.current
    if (a.componentBlur <= 0f) return TopAppBarDefaults.topAppBarColors()
    return TopAppBarDefaults.topAppBarColors(
        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = a.barAlpha()),
        scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}
