package com.s2by.files.ui.theme

import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.*
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.s2by.files.core.model.AppearancePrefs
import com.s2by.files.core.model.BackgroundMode
import kotlin.math.max
import kotlin.math.roundToInt
import android.view.View
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.platform.LocalView

/*
 * "Glass blur": every container turns translucent and shows a blurred version of what is behind it.
 *
 *  - Theme: the container colors lose opacity (see [glassContainers]), so cards, sheets, dialogs, menus and the drawer all go glassy.
 *  - Bars and drawer (Android 12+): the whole window is captured into a layer once per frame ([glassSource]) with the glass parts hidden.
 *    Each glass part ([glassBlur]) then draws a real RenderEffect blur of that capture behind itself, so whatever scrolls under it is blurred.
 *  - Older Android: [glassBlur] falls back to painting a blurred patch of the custom background.
 */

/** Lowest container opacity, reached at 100% glass blur. */
private const val MIN_GLASS_ALPHA = 0.55f

/** Where the window background was last painted. Glass parts paint the matching patch of it. */
class GlassBackdrop {
    var origin by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(IntSize.Zero)

    /** Capture of the window content made by [glassSource]; null when real blur is not active. */
    var layer: GraphicsLayer? = null

    /** Window position of the node that made [layer]. */
    var sourceOrigin: Offset = Offset.Zero

    /** Screen position of the node that made [layer]. Comparable across windows, which dialogs and sheets need. */
    var sourceScreenOrigin: Offset = Offset.Zero

    /** True while [layer] is being recorded. Glass parts draw nothing then, so they never blur themselves. */
    var recording: Boolean = false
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

/** Position on the screen rather than in the window, so it can be compared between the main window and a dialog window. */
private fun LayoutCoordinates.screenPosition(view: View): Offset {
    val at = IntArray(2)
    view.getLocationOnScreen(at)
    return positionInWindow() + Offset(at[0].toFloat(), at[1].toFloat())
}

private fun Outline.toPath(): Path = when (this) {
    is Outline.Rectangle -> Path().apply { addRect(rect) }
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Generic -> path
}

/**
 * Captures everything below it into a layer that [glassBlur] parts blur. Put it once, around the whole window content.
 * Does nothing when glass blur is off or below Android 12.
 */
@Composable
fun Modifier.glassSource(): Modifier {
    val a = LocalAppearance.current
    if (a.componentBlur <= 0f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val backdrop = LocalGlassBackdrop.current
    val layer = rememberGraphicsLayer()
    val view = LocalView.current
    DisposableEffect(backdrop) { onDispose { backdrop.layer = null } }
    return this
        .onGloballyPositioned {
            backdrop.sourceOrigin = it.positionInWindow()
            backdrop.sourceScreenOrigin = it.screenPosition(view)
        }
        .drawWithContent {
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()
            if (w > 0 && h > 0) {
                backdrop.recording = true
                try {
                    layer.record(this, layoutDirection, IntSize(w, h)) { this@drawWithContent.drawContent() }
                } finally {
                    backdrop.recording = false
                }
                backdrop.layer = layer
            }
            drawContent()
        }
}

/**
 * Blurs whatever is behind this component, clipped to [shape].
 * Put it first in the modifier chain of a component that has a translucent container color so the glass shows through.
 * Does nothing when glass blur is off.
 */
@Composable
fun Modifier.glassBlur(shape: Shape = RectangleShape): Modifier {
    val a = LocalAppearance.current
    if (a.componentBlur <= 0f) return this
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) return realGlass(shape, a.componentBlur)
    return backgroundPatchGlass(shape, a)
}

@Composable
private fun Modifier.realGlass(shape: Shape, strength: Float): Modifier {
    val backdrop = LocalGlassBackdrop.current
    val density = LocalDensity.current
    val radius = with(density) { (2f + 30f * strength.coerceIn(0f, 1f)).dp.toPx() }
    val effect = remember(radius) { BlurEffect(radius, radius, TileMode.Clamp) }
    val layer = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { position = it.positionInWindow() }
        .drawWithContent {
            // While the window is captured, glass parts stay invisible so the capture holds only what is behind them.
            if (backdrop.recording) return@drawWithContent
            val source = backdrop.layer
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()
            if (source != null && w > 0 && h > 0) {
                // Extra margin so the blur has real pixels to sample at the edges.
                val pad = (radius * 2f).roundToInt()
                if (layer.renderEffect !== effect) layer.renderEffect = effect
                layer.record(this, layoutDirection, IntSize(w + 2 * pad, h + 2 * pad)) {
                    translate(pad - (position.x - backdrop.sourceOrigin.x), pad - (position.y - backdrop.sourceOrigin.y)) {
                        drawLayer(source)
                    }
                }
                val path = shape.createOutline(size, layoutDirection, this).toPath()
                clipPath(path) {
                    translate(-pad.toFloat(), -pad.toFloat()) { drawLayer(layer) }
                }
            }
            drawContent()
        }
}

/**
 * Blurs the main window behind a dialog or sheet. Those live in their own window, so the capture of the main window
 * is snapshotted when the pane opens and the blurred snapshot is drawn behind just the pane, clipped to [shape].
 * Put it on the pane's surface. Does nothing when glass blur is off or below Android 12.
 */
@Composable
fun Modifier.glassPane(shape: Shape): Modifier {
    val a = LocalAppearance.current
    if (a.componentBlur <= 0f || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return this
    val backdrop = LocalGlassBackdrop.current
    val view = LocalView.current
    val density = LocalDensity.current
    val radius = with(density) { (2f + 30f * a.componentBlur.coerceIn(0f, 1f)).dp.toPx() }
    val effect = remember(radius) { BlurEffect(radius, radius, TileMode.Clamp) }
    val layer = rememberGraphicsLayer()
    var position by remember { mutableStateOf(Offset.Zero) }
    var snapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    val source = backdrop.layer
    LaunchedEffect(source) {
        snapshot = if (source != null) runCatching { source.toImageBitmap() }.getOrNull() else null
    }
    return this
        .onGloballyPositioned { position = it.screenPosition(view) }
        .drawWithContent {
            val shot = snapshot
            val w = size.width.roundToInt()
            val h = size.height.roundToInt()
            if (shot != null && w > 0 && h > 0) {
                val pad = (radius * 2f).roundToInt()
                if (layer.renderEffect !== effect) layer.renderEffect = effect
                layer.record(this, layoutDirection, IntSize(w + 2 * pad, h + 2 * pad)) {
                    drawImage(
                        shot,
                        topLeft = Offset(
                            pad - (position.x - backdrop.sourceScreenOrigin.x),
                            pad - (position.y - backdrop.sourceScreenOrigin.y),
                        ),
                    )
                }
                val path = shape.createOutline(size, layoutDirection, this).toPath()
                clipPath(path) {
                    translate(-pad.toFloat(), -pad.toFloat()) { drawLayer(layer) }
                    // The dialog's own dimming sits behind this window, so repeat it over the blurred copy.
                    drawRect(Color.Black.copy(alpha = 0.32f))
                }
            }
            drawContent()
        }
}

/** [glassPane] for an alert dialog's surface. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Modifier.glassDialog(): Modifier = glassPane(AlertDialogDefaults.shape)

/** [glassPane] for a modal bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Modifier.glassSheet(): Modifier = glassPane(BottomSheetDefaults.ExpandedShape)

/** Android 11 and older: paints a patch of the (pre-blurred) custom background behind the component. */
@Composable
private fun Modifier.backgroundPatchGlass(shape: Shape, a: AppearancePrefs): Modifier {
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
