package com.s2by.files.ui.home

import android.app.Activity
import android.os.StatFs
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private class QuickItem(val label: String, val icon: ImageVector, val folder: String)

private val QUICK_ACCESS = listOf(
    QuickItem("Downloads", Icons.Rounded.Download, "Download"),
    QuickItem("Images", Icons.Rounded.Image, "Pictures"),
    QuickItem("Camera", Icons.Rounded.CameraAlt, "DCIM"),
    QuickItem("Movies", Icons.Rounded.Movie, "Movies"),
    QuickItem("Music", Icons.Rounded.MusicNote, "Music"),
    QuickItem("Documents", Icons.Rounded.Description, "Documents"),
)

/**
 * First screen of the app. Storage card and quick access are real; the rest are placeholders
 * to be replaced as the design is tuned.
 */
@Composable
fun HomeScreen(
    rootPath: String,
    backEnabled: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenFolder: (String) -> Unit,
) {
    val context = LocalContext.current
    BackHandler(enabled = backEnabled) { (context as? Activity)?.finish() }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onOpenDrawer) { Icon(Icons.Rounded.Menu, contentDescription = "Menu") }
                    Text(
                        "s2byFiles",
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.weight(1f).padding(start = 4.dp),
                    )
                    IconButton(onClick = onOpenSearch) { Icon(Icons.Rounded.Search, contentDescription = "Search") }
                }
            }
            item { StorageCard(rootPath) { onOpenFolder(rootPath) } }
            item { SectionTitle("Quick access") }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (q in QUICK_ACCESS.take(3)) {
                        Tile(q.label, q.icon, Modifier.weight(1f)) { onOpenFolder("$rootPath/${q.folder}") }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    for (q in QUICK_ACCESS.drop(3)) {
                        Tile(q.label, q.icon, Modifier.weight(1f)) { onOpenFolder("$rootPath/${q.folder}") }
                    }
                }
            }
            item { SectionTitle("Recent files") }
            item { PlaceholderCard(Icons.Rounded.History, "Recent files", "Placeholder: your latest files will show up here") }
            item { SectionTitle("Favorites") }
            item { PlaceholderCard(Icons.Rounded.Bookmarks, "Favorites", "Placeholder: bookmarked folders will show up here") }
            item { SectionTitle("Tools") }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Tile("Vault", Icons.Rounded.Lock, Modifier.weight(1f)) { }
                    Tile("Network", Icons.Rounded.Cloud, Modifier.weight(1f)) { }
                    Tile("Wi-Fi", Icons.Rounded.Wifi, Modifier.weight(1f)) { }
                    Tile("Trash", Icons.Rounded.Delete, Modifier.weight(1f)) { }
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
    )
}

@Composable
private fun StorageCard(rootPath: String, onClick: () -> Unit) {
    val context = LocalContext.current
    val usage = remember(rootPath) {
        runCatching { StatFs(rootPath).let { it.totalBytes to it.availableBytes } }.getOrDefault(0L to 0L)
    }
    val total = usage.first
    val free = usage.second
    val used = (total - free).coerceAtLeast(0L)
    val fraction = if (total > 0L) used.toFloat() / total.toFloat() else 0f
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Internal storage", style = MaterialTheme.typography.titleMedium)
            LinearProgressIndicator(progress = { fraction }, modifier = Modifier.fillMaxWidth().height(10.dp))
            Text(
                "${Formatter.formatFileSize(context, free)} free of ${Formatter.formatFileSize(context, total)}",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Tile(label: String, icon: ImageVector, modifier: Modifier, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = modifier,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(vertical = 16.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}

@Composable
private fun PlaceholderCard(icon: ImageVector, title: String, hint: String) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(28.dp))
            Column {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}
