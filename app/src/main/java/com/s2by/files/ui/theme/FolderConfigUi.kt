package com.s2by.files.ui.theme

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.s2by.files.core.data.FolderConfig
import com.s2by.files.core.data.FolderConfigStore
import com.s2by.files.core.model.BackgroundMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.s2by.files.core.util.PerfLog

/** The settings stored inside a folder, or null if it has none. Loads off the main thread and refreshes when they change. */
@Composable
fun rememberFolderConfig(path: String): FolderConfig? {
    val version = FolderConfigStore.version.intValue
    val state = produceState<FolderConfig?>(initialValue = FolderConfigStore.cached(path), key1 = path, key2 = version) {
        if (!path.startsWith("/")) {
            value = null
        } else if (FolderConfigStore.isCached(path)) {
            value = FolderConfigStore.cached(path)
        } else {
            value = withContext(Dispatchers.IO) { PerfLog.time("folderConfig", path, minMs = 3) { FolderConfigStore.load(path) } }
        }
    }
    return state.value
}

/** Draws a folder's own background behind its content. Folders without one are unaffected. */
@Composable
fun FolderBackdrop(config: FolderConfig?, modifier: Modifier, content: @Composable BoxScope.() -> Unit) {
    if (config == null || config.bgMode == BackgroundMode.NONE) {
        Box(modifier, content = content)
    } else {
        val a = LocalAppearance.current
        val own = a.copy(
            bgMode = config.bgMode,
            bgColor = config.bgColor,
            bgColor2 = config.bgColor2,
            bgImage = config.bgImage,
            bgDim = config.bgDim,
            bgBlur = config.bgBlur,
        )
        CompositionLocalProvider(LocalAppearance provides own, LocalGlassBackdrop provides remember { GlassBackdrop() }) {
            Box(modifier.appBackground(), content = content)
        }
    }
}
