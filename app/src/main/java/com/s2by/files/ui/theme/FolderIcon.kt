package com.s2by.files.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder as OutlinedFolder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import com.s2by.files.R
import com.s2by.files.core.model.FolderStyle
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** The folder icon used in file lists and grids. Follows the user's folder style, color and custom image. */
@Composable
fun FolderIcon(size: Dp, shape: Shape, container: Color, content: Color, colorOverride: Color? = null) {
    val a = LocalAppearance.current
    FolderGlyph(
        style = a.folderStyle,
        extent = size,
        shape = shape,
        container = container,
        content = content,
        custom = colorOverride ?: if (a.folderColor != 0) Color(a.folderColor) else null,
        imagePath = a.folderImage,
        tintImage = a.folderTint,
    )
}

/** Draws one folder style at the given size. Also used by the style picker so every option previews itself. */
@Composable
fun FolderGlyph(
    style: FolderStyle,
    extent: Dp,
    shape: Shape,
    container: Color,
    content: Color,
    custom: Color?,
    imagePath: String,
    tintImage: Boolean,
) {
    val base = custom ?: content
    val label = stringResource(R.string.common_folder)
    when (style) {
        FolderStyle.TILE -> Box(
            Modifier
                .size(extent)
                .clip(shape)
                .background(if (custom != null) lerp(container, custom, 0.22f) else container),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.Folder, contentDescription = label, tint = base, modifier = Modifier.padding(extent * 0.22f))
        }
        FolderStyle.FLAT -> Icon(Icons.Rounded.Folder, contentDescription = label, tint = base, modifier = Modifier.size(extent))
        FolderStyle.OUTLINE -> Icon(Icons.Outlined.OutlinedFolder, contentDescription = label, tint = base, modifier = Modifier.size(extent))
        FolderStyle.TWO_TONE -> FolderCanvas(extent, base, container, withPaper = false)
        FolderStyle.PAPER -> FolderCanvas(extent, base, container, withPaper = true)
        FolderStyle.CUSTOM -> {
            val bitmap = rememberFolderBitmap(imagePath)
            if (bitmap == null) {
                Icon(Icons.Rounded.Folder, contentDescription = label, tint = base, modifier = Modifier.size(extent))
            } else {
                Image(
                    bitmap = bitmap,
                    contentDescription = label,
                    modifier = Modifier.size(extent),
                    contentScale = ContentScale.Fit,
                    colorFilter = if (tintImage) ColorFilter.tint(base) else null,
                )
            }
        }
    }
}

@Composable
private fun FolderCanvas(extent: Dp, base: Color, container: Color, withPaper: Boolean) {
    val back = lerp(base, container, 0.5f)
    val sheet = lerp(Color.White, base, 0.12f)
    Canvas(Modifier.size(extent)) {
        val w = this.size.width
        val h = this.size.height
        val r = w * 0.10f
        drawRoundRect(back, topLeft = Offset(w * 0.06f, h * 0.12f), size = Size(w * 0.40f, h * 0.26f), cornerRadius = CornerRadius(r, r))
        drawRoundRect(back, topLeft = Offset(w * 0.06f, h * 0.22f), size = Size(w * 0.88f, h * 0.62f), cornerRadius = CornerRadius(r, r))
        if (withPaper) {
            drawRoundRect(sheet, topLeft = Offset(w * 0.14f, h * 0.26f), size = Size(w * 0.72f, h * 0.40f), cornerRadius = CornerRadius(r * 0.6f, r * 0.6f))
        }
        drawRoundRect(base, topLeft = Offset(w * 0.06f, h * 0.38f), size = Size(w * 0.88f, h * 0.48f), cornerRadius = CornerRadius(r, r))
    }
}

private object FolderBitmapCache {
    private val map = object : LinkedHashMap<String, ImageBitmap>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ImageBitmap>?): Boolean = size > 32
    }

    @Synchronized
    fun get(path: String): ImageBitmap? = map[path]

    @Synchronized
    fun put(path: String, image: ImageBitmap?) {
        if (image != null) map[path] = image
    }
}

@Composable
fun rememberFolderBitmap(path: String): ImageBitmap? {
    val state = produceState<ImageBitmap?>(initialValue = FolderBitmapCache.get(path), key1 = path) {
        if (path.isBlank()) {
            value = null
        } else {
            val cached = FolderBitmapCache.get(path)
            if (cached != null) {
                value = cached
            } else {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching { BitmapFactory.decodeFile(path)?.asImageBitmap() }.getOrNull()
                }
                FolderBitmapCache.put(path, loaded)
                value = loaded
            }
        }
    }
    return state.value
}

/** A user-supplied icon image. Shows [fallback] while it loads or if it can't be read. */
@Composable
fun CustomIconImage(path: String, extent: Dp, tint: Color?, contentDescription: String?, fallback: @Composable () -> Unit) {
    val bitmap = rememberFolderBitmap(path)
    if (bitmap == null) {
        fallback()
    } else {
        Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = Modifier.size(extent),
            contentScale = ContentScale.Fit,
            colorFilter = if (tint != null) ColorFilter.tint(tint) else null,
        )
    }
}

/** Copies a picked image into app storage as a small PNG (keeps transparency). Returns the saved path, or null on failure. */
object FolderIconStore {
    private const val MAX_SIDE = 256

    fun saveFromUri(context: Context, uri: Uri): String? = saveTo(context, uri, File(context.filesDir, "folder-icons"), "folder")

    /** Saves into [dir] as <baseName>-<time>.png, replacing older files with the same base name. */
    fun saveTo(context: Context, uri: Uri, dir: File, baseName: String): String? {
        try {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= MAX_SIDE) sample *= 2
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            val decoded = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
            val longSide = max(decoded.width, decoded.height)
            val bitmap = if (longSide > MAX_SIDE) {
                val f = MAX_SIDE.toFloat() / longSide
                Bitmap.createScaledBitmap(decoded, max(1, (decoded.width * f).roundToInt()), max(1, (decoded.height * f).roundToInt()), true)
            } else {
                decoded
            }
            dir.mkdirs()
            dir.listFiles()?.filter { it.name.startsWith("$baseName-") }?.forEach { it.delete() }
            val out = File(dir, "$baseName-${System.currentTimeMillis()}.png")
            out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            return out.absolutePath
        } catch (e: Exception) {
            return null
        }
    }
}
