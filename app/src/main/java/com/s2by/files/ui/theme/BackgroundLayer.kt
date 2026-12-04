package com.s2by.files.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.s2by.files.core.model.BackgroundMode
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The theme's real (opaque) background color. The scheme's own background is made transparent when a custom background is on. */
val LocalBaseBackground = staticCompositionLocalOf { Color.Black }

private object BackgroundCache {
    @Volatile var path: String = ""
    @Volatile var image: ImageBitmap? = null
}

@Composable
private fun rememberBackgroundImage(path: String): ImageBitmap? {
    val state = produceState<ImageBitmap?>(
        initialValue = if (BackgroundCache.path == path) BackgroundCache.image else null,
        key1 = path,
    ) {
        if (path.isBlank()) {
            value = null
        } else if (BackgroundCache.path == path && BackgroundCache.image != null) {
            value = BackgroundCache.image
        } else {
            val loaded = withContext(Dispatchers.IO) {
                runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
            }
            BackgroundCache.path = path
            BackgroundCache.image = loaded
            value = loaded
        }
    }
    return state.value
}

/**
 * Paints the user's custom background (color, gradient or image) behind this node.
 * Does nothing when no custom background is selected.
 */
@Composable
fun Modifier.appBackground(): Modifier {
    val a = LocalAppearance.current
    val base = LocalBaseBackground.current
    val active = a.bgMode != BackgroundMode.NONE
    val image = rememberBackgroundImage(if (active && a.bgMode == BackgroundMode.IMAGE) a.bgImage else "")
    if (!active) return this
    val c1 = Color(a.bgColor)
    val c2 = Color(a.bgColor2)
    val mode = a.bgMode
    val dim = a.bgDim
    return this.drawBehind {
        drawRect(base)
        when (mode) {
            BackgroundMode.COLOR -> drawRect(c1)
            BackgroundMode.GRADIENT -> drawRect(Brush.verticalGradient(listOf(c1, c2)))
            BackgroundMode.IMAGE -> {
                if (image != null) {
                    val iw = image.width
                    val ih = image.height
                    val scale = max(size.width / iw, size.height / ih)
                    val dw = (iw * scale).roundToInt()
                    val dh = (ih * scale).roundToInt()
                    val dx = ((size.width - dw) / 2f).roundToInt()
                    val dy = ((size.height - dh) / 2f).roundToInt()
                    clipRect {
                        drawImage(
                            image,
                            srcOffset = IntOffset.Zero,
                            srcSize = IntSize(iw, ih),
                            dstOffset = IntOffset(dx, dy),
                            dstSize = IntSize(dw, dh),
                        )
                    }
                    drawRect(base.copy(alpha = dim))
                }
            }
            BackgroundMode.NONE -> Unit
        }
    }
}

/** Copies a picked image into app storage, scaled to a sensible size. Returns the saved path, or null on failure. */
object BackgroundStore {
    private const val MIN_SIDE = 1080
    private const val MAX_LONG_SIDE = 2800

    fun saveFromUri(context: Context, uri: Uri): String? {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (minOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MIN_SIDE) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val longSide = max(decoded.width, decoded.height)
            val bitmap = if (longSide > MAX_LONG_SIDE) {
                val f = MAX_LONG_SIDE.toFloat() / longSide
                Bitmap.createScaledBitmap(decoded, (decoded.width * f).roundToInt(), (decoded.height * f).roundToInt(), true)
            } else {
                decoded
            }
            val dir = File(context.filesDir, "backgrounds")
            dir.mkdirs()
            dir.listFiles()?.forEach { it.delete() }
            val out = File(dir, "bg-${System.currentTimeMillis()}.jpg")
            out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.JPEG, 88, it) }
            return out.absolutePath
        } catch (e: Exception) {
            return null
        }
    }
}
