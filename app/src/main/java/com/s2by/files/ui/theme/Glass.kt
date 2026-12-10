package com.s2by.files.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.DropdownMenu
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetState
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import com.s2by.files.ui.rememberSheetState
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DrawerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.isSpecified
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.s2by.files.core.model.AppearancePrefs
import com.s2by.files.core.model.BackgroundMode
import com.s2by.files.core.util.PerfLog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/*
 * Glass has two separate parts:
 *
 *  - Transparency (Appearance > Glass): cards, sheets, dialogs, menus, the drawer and bars lose opacity. See [glassContainers].
 *  - Blur (Appearance > Blur): one slider per kind of component, see [GlassKind].
 *
 * How each kind is blurred:
 *  - Dialogs, sheets and menus ([glassPane]): a copy of the app window is taken with PixelCopy when the pane opens, blurred on the
 *    CPU, and drawn behind the pane. That works for panes in their own window (menus, sheets) and on every Android version.
 *  - Top bars, the bottom bar and the drawer ([glassBlur]): they blur the custom background image behind them. The file list does
 *    not scroll under them, so there is nothing else to blur.
 */

/** What a blur slider controls. */
enum class GlassKind { BARS, BOTTOM_BAR, DRAWER, DIALOGS, SHEETS, MENUS }

/** Blur strength 0..1 for [kind]. */
fun AppearancePrefs.blurOf(kind: GlassKind): Float = when (kind) {
    GlassKind.BARS -> blurBars
    GlassKind.BOTTOM_BAR -> blurBottomBar
    GlassKind.DRAWER -> blurDrawer
    GlassKind.DIALOGS -> blurDialogs
    GlassKind.SHEETS -> blurSheets
    GlassKind.MENUS -> blurMenus
}.coerceIn(0f, 1f)

/** Lowest container opacity, reached at 100% transparency. */
private const val MIN_GLASS_ALPHA = 0.55f

/** Where the window background was last painted. Glass parts paint the matching patch of it. */
class GlassBackdrop {
    var origin by mutableStateOf(Offset.Zero)
    var size by mutableStateOf(IntSize.Zero)
}

val LocalGlassBackdrop = staticCompositionLocalOf { GlassBackdrop() }

/** Opacity of translucent containers: 1 with transparency off, down to [MIN_GLASS_ALPHA] at full strength. */
fun AppearancePrefs.glassAlpha(): Float = 1f - (1f - MIN_GLASS_ALPHA) * componentBlur.coerceIn(0f, 1f)

/** Opacity of bars: the user's bar opacity, but never more opaque than the transparency setting. */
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

private fun Context.findActivity(): Activity? {
    var c: Context? = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

/** Position on the screen rather than in the window, so it can be compared between the main window and a popup or dialog window. */
private fun LayoutCoordinates.screenPosition(@Suppress("UNUSED_PARAMETER") view: View): Offset =
    // Ask the node's own window where it is. The view given by the caller can belong to another window: a dialog's modifier is
    // built in the activity, so that view reports the activity's position, not the dialog's.
    positionOnScreen()

// ---------------------------------------------------------------------------------------------------------------------
// Bars and drawer: blurred patch of the custom background
// ---------------------------------------------------------------------------------------------------------------------

/**
 * Paints a blurred patch of the custom background behind this bar or drawer, clipped to [shape], using the blur slider of [kind].
 * Put it first in the modifier chain of a component that has a translucent container color so the glass shows through.
 * Does nothing when that slider is off.
 */
@Composable
fun Modifier.glassBlur(shape: Shape = RectangleShape, kind: GlassKind = GlassKind.BARS): Modifier {
    val a = LocalAppearance.current
    val strength = a.blurOf(kind)
    if (strength <= 0f) return this
    return backgroundPatchGlass(shape, a, strength, anchored = kind == GlassKind.DRAWER)
}

/** Paints a patch of the (pre-blurred) custom background behind the component. */
@Composable
private fun Modifier.backgroundPatchGlass(shape: Shape, a: AppearancePrefs, strength: Float, anchored: Boolean = false): Modifier {
    val base = LocalBaseBackground.current
    val view = LocalView.current
    val isImage = a.bgMode == BackgroundMode.IMAGE
    val blurKey = if (isImage) (max(a.bgBlur, strength).coerceIn(0f, 1f) * 100f).roundToInt() else 0
    val image = rememberBackgroundImage(if (isImage) a.bgImage else "", blurKey)
    val c1 = Color(a.bgColor)
    val c2 = Color(a.bgColor2)
    val mode = a.bgMode
    val dim = a.bgDim
    var position by remember { mutableStateOf(Offset.Zero) }
    var coords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var tick by remember { mutableStateOf(0) }
    // Bars slide in with a layer translation that never reports a new position, so after every layout follow the real
    // window position for a few frames until it stops moving.
    LaunchedEffect(tick) {
        var stable = 0
        while (stable < 20) {
            withFrameNanos { }
            val c = coords
            if (c == null || !c.isAttached) break
            val p = c.positionInWindow()
            if (p != position) { position = p; stable = 0 } else stable++
        }
    }
    return this
        // An anchored component (the drawer) slides in with a layer translation that does not report a new position,
        // so it is drawn as if it already sat at the window origin, which is where it rests when open.
        .onGloballyPositioned { if (!anchored) { coords = it; position = it.positionInWindow(); tick++ } }
        .drawBehind {
            val path = shape.createOutline(size, layoutDirection, this).toPath()
            clipPath(path) {
                // The background is painted once over the whole app window, so the patch is cut from the window, not from a shared
                // record that other screens also write to (that record went stale after visiting another screen).
                val area = Size(view.width.toFloat(), view.height.toFloat())
                if (mode == BackgroundMode.NONE || area.width <= 0f || area.height <= 0f) {
                    drawRect(base)
                } else {
                    translate(-position.x, -position.y) {
                        drawRect(base, size = area)
                        paintBackground(area, mode, c1, c2, dim, base, image, blurKey)
                    }
                }
            }
        }
}

// ---------------------------------------------------------------------------------------------------------------------
// Dialogs, sheets and menus: blurred snapshot of the app window
// ---------------------------------------------------------------------------------------------------------------------

/** A blurred, shrunken copy of the app window and where that window sits on the screen. */
private class WindowSnapshot(val image: ImageBitmap, val windowSize: IntSize, val windowOnScreen: Offset)

/** Window shrink factor: the copy is 1/8 of the window size, which is plenty for a heavy blur and keeps the blur cheap. */
private const val SHRINK = 8

/**
 * Copies the pixels of the app window (what is on screen right now), shrinks and blurs them.
 * Returns null when the copy fails (secure window, window not shown yet), in which case the pane simply stays translucent.
 */
private suspend fun captureBlurred(view: View, radiusPx: Float): WindowSnapshot? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return null
    val activity = view.context.findActivity() ?: return null
    val window = activity.window
    val decor = window.decorView
    val w = decor.width
    val h = decor.height
    if (w <= 0 || h <= 0) return null
    val full = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
    val copied = suspendCancellableCoroutine<Boolean> { cont ->
        try {
            PixelCopy.request(window, Rect(0, 0, w, h), full, { result -> if (cont.isActive) cont.resume(result == PixelCopy.SUCCESS) }, Handler(Looper.getMainLooper()))
        } catch (e: Exception) {
            if (cont.isActive) cont.resume(false)
        }
    }
    if (!copied) {
        full.recycle()
        PerfLog.i("glass", "window snapshot failed")
        return null
    }
    val at = IntArray(2)
    decor.getLocationOnScreen(at)
    val small = withContext(Dispatchers.Default) {
        // Halve three times with filtering, so the shrink averages pixels instead of skipping them.
        var cur = full
        var cw = w
        var ch = h
        while (cw > w / SHRINK && cw > 8) {
            val nw = max(cw / 2, 1)
            val nh = max(ch / 2, 1)
            val next = Bitmap.createScaledBitmap(cur, nw, nh, true)
            if (cur !== next) cur.recycle()
            cur = next
            cw = nw
            ch = nh
        }
        val r = max((radiusPx / (w.toFloat() / cw)).roundToInt(), 1)
        boxBlur(cur, r)
        cur
    }
    PerfLog.i("glass", "window snapshot ${w}x${h} -> ${small.width}x${small.height} radius=${radiusPx.roundToInt()}px")
    return WindowSnapshot(small.asImageBitmap(), IntSize(w, h), Offset(at[0].toFloat(), at[1].toFloat()))
}

/** Three box-blur passes, which is close to a gaussian. Works in place on [bmp]. */
private fun boxBlur(bmp: Bitmap, radius: Int) {
    val w = bmp.width
    val h = bmp.height
    val a = IntArray(w * h)
    val b = IntArray(w * h)
    bmp.getPixels(a, 0, w, 0, 0, w, h)
    val rx = min(radius, max(w / 2 - 1, 0))
    val ry = min(radius, max(h / 2 - 1, 0))
    repeat(3) {
        for (y in 0 until h) blurLine(a, b, y * w, 1, w, rx)
        for (x in 0 until w) blurLine(b, a, x, w, h, ry)
    }
    bmp.setPixels(a, 0, w, 0, 0, w, h)
}

/** Running average over [-r, r] along one row or column, with the edges repeated. */
private fun blurLine(src: IntArray, dst: IntArray, start: Int, stride: Int, n: Int, r: Int) {
    if (r <= 0) {
        for (i in 0 until n) dst[start + i * stride] = src[start + i * stride]
        return
    }
    var sa = 0
    var sr = 0
    var sg = 0
    var sb = 0
    for (k in -r..r) {
        val p = src[start + k.coerceIn(0, n - 1) * stride]
        sa += p ushr 24
        sr += (p shr 16) and 255
        sg += (p shr 8) and 255
        sb += p and 255
    }
    val d = 2 * r + 1
    for (i in 0 until n) {
        dst[start + i * stride] = ((sa / d) shl 24) or ((sr / d) shl 16) or ((sg / d) shl 8) or (sb / d)
        val add = src[start + min(i + r + 1, n - 1) * stride]
        val rem = src[start + max(i - r, 0) * stride]
        sa += (add ushr 24) - (rem ushr 24)
        sr += ((add shr 16) and 255) - ((rem shr 16) and 255)
        sg += ((add shr 8) and 255) - ((rem shr 8) and 255)
        sb += (add and 255) - (rem and 255)
    }
}

/**
 * Blurs the app behind a dialog, sheet or menu with the slider of [kind]. Put it on the pane's surface.
 * The window copy is taken when the pane opens; it is not live. Does nothing when that slider is off.
 */
@Composable
fun Modifier.glassPane(shape: Shape, kind: GlassKind = GlassKind.DIALOGS, grow: Dp = 0.dp, tint: Color = Color.Unspecified): Modifier {
    val a = LocalAppearance.current
    val strength = a.blurOf(kind)
    if (strength <= 0f) return this
    val view = LocalView.current
    val density = LocalDensity.current
    val radiusPx = with(density) { (4f + 36f * strength).dp.toPx() }
    var snapshot by remember { mutableStateOf<WindowSnapshot?>(null) }
    LaunchedEffect(view, radiusPx) {
        snapshot = runCatching { captureBlurred(view, radiusPx) }.getOrNull()
    }
    var screenPos by remember { mutableStateOf(Offset.Zero) }
    var paneCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    // The system dims what is behind dialogs and sheets, but the pane sits in front of that dim, so repeat it over the copy.
    val dim = if (kind == GlassKind.MENUS) 0f else 0.32f
    val growPx = with(density) { grow.toPx() }
    return this
        .onGloballyPositioned { paneCoords = it; screenPos = it.screenPosition(view) }
        .drawWithContent {
            val s = snapshot
            // Ask for the position again while drawing, so the copy lines up with the app behind even if the pane moved after layout.
            val here = paneCoords?.takeIf { it.isAttached }?.screenPosition(view) ?: screenPos
            val draw: DrawScope.() -> Unit = {
                if (s != null) {
                    drawImage(
                        s.image,
                        dstOffset = IntOffset(
                            (s.windowOnScreen.x - here.x).roundToInt(),
                            (s.windowOnScreen.y - here.y).roundToInt(),
                        ),
                        dstSize = s.windowSize,
                        filterQuality = FilterQuality.Low,
                    )
                    if (dim > 0f) drawRect(Color.Black.copy(alpha = dim))
                }
                if (tint.isSpecified) drawRect(tint)
            }
            if (s != null || tint.isSpecified) {
                if (growPx > 0f) {
                    // Sheets sit inside a clipped surface that is a little bigger than this node, so cover that margin too.
                    clipRect(left = 0f, top = -growPx, right = size.width, bottom = size.height + growPx) { draw() }
                } else {
                    val path = shape.createOutline(size, layoutDirection, this).toPath()
                    clipPath(path) { draw() }
                }
            }
            drawContent()
        }
}

/**
 * Frosted glass for the navigation drawer: a blurred copy of the app (taken as the drawer starts to open, while it is still
 * almost off screen) that stays fixed in the window while the drawer slides over it, like real glass would.
 * The copy is dropped when the drawer is closed again, so the next opening blurs what is on screen then.
 */
@Composable
fun Modifier.glassDrawer(shape: Shape, drawerState: DrawerState): Modifier {
    val a = LocalAppearance.current
    val strength = a.blurOf(GlassKind.DRAWER)
    if (strength <= 0f) return this
    val view = LocalView.current
    val density = LocalDensity.current
    val radiusPx = with(density) { (4f + 36f * strength).dp.toPx() }
    var snapshot by remember { mutableStateOf<WindowSnapshot?>(null) }
    var width by remember { mutableStateOf(0f) }
    var coords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    fun offsetOrNull(): Float? = runCatching { drawerState.currentOffset }.getOrNull()?.takeIf { it.isFinite() }
    LaunchedEffect(drawerState, radiusPx) {
        snapshotFlow { val o = offsetOrNull(); o != null && width > 0f && o > -width + 2f }
            .distinctUntilChanged()
            .collect { moving ->
                snapshot = if (moving) runCatching { captureBlurred(view, radiusPx) }.getOrNull() else null
            }
    }
    return this
        .onGloballyPositioned { coords = it; width = it.size.width.toFloat() }
        .drawWithContent {
            offsetOrNull() // read so the glass is redrawn every frame while the drawer moves
            val s = snapshot
            val c = coords
            if (s != null && c != null && c.isAttached) {
                val here = c.screenPosition(view)
                val path = shape.createOutline(size, layoutDirection, this).toPath()
                clipPath(path) {
                    drawImage(
                        s.image,
                        dstOffset = IntOffset(
                            (s.windowOnScreen.x - here.x).roundToInt(),
                            (s.windowOnScreen.y - here.y).roundToInt(),
                        ),
                        dstSize = s.windowSize,
                        filterQuality = FilterQuality.Low,
                    )
                    drawRect(Color.Black.copy(alpha = 0.32f))
                }
            }
            drawContent()
        }
}

/** [glassPane] for an alert dialog's surface. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Modifier.glassDialog(): Modifier = glassPane(AlertDialogDefaults.shape, GlassKind.DIALOGS)

/** [glassPane] for a modal bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun Modifier.glassSheet(): Modifier = glassPane(BottomSheetDefaults.ExpandedShape, GlassKind.SHEETS)

/**
 * A modal bottom sheet whose surface blurs the app behind it. Use instead of ModalBottomSheet.
 * The blur is drawn inside the sheet, because the sheet slides after its modifier is applied and a modifier on the sheet itself
 * would end up in the wrong place. With the sheet blur off this is the plain Material sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassModalBottomSheet(
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    sheetState: SheetState = rememberSheetState(),
    content: @Composable ColumnScope.() -> Unit,
) {
    val a = LocalAppearance.current
    if (a.blurOf(GlassKind.SHEETS) <= 0f) {
        ModalBottomSheet(onDismissRequest = onDismissRequest, modifier = modifier, sheetState = sheetState, content = content)
        return
    }
    ModalBottomSheet(onDismissRequest = onDismissRequest, modifier = modifier, sheetState = sheetState, dragHandle = null) {
        Column(Modifier.fillMaxWidth().glassPane(BottomSheetDefaults.ExpandedShape, GlassKind.SHEETS, grow = 96.dp)) {
            Box(Modifier.align(Alignment.CenterHorizontally)) { BottomSheetDefaults.DragHandle() }
            content()
        }
    }
}

/** [glassPane] for a dropdown menu: covers the whole menu, rounded like it, with its own tint. */
@Composable
fun Modifier.glassMenu(tint: Color = Color.Unspecified): Modifier = glassPane(MenuDefaults.shape, GlassKind.MENUS, tint = tint)

/**
 * A DropdownMenu whose surface blurs the app behind it. With the menu blur on, Material's own surface is made transparent and the
 * blur pane (copy of the app, blurred, plus a tint) takes its place, so nothing opaque is left in front of the blur.
 */
@Composable
fun GlassDropdownMenu(expanded: Boolean, onDismissRequest: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val glass = LocalAppearance.current.blurOf(GlassKind.MENUS) > 0f
    val tint = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.5f)
    DropdownMenu(
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        modifier = Modifier.glassMenu(tint),
        containerColor = if (glass) Color.Transparent else MenuDefaults.containerColor,
        content = content,
    )
}

/** Top bar colors that follow the transparency setting. Unchanged Material defaults when transparency is off. */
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
