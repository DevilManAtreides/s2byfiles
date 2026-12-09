package com.s2by.files.feature.explorer.components

import com.s2by.files.ui.asPath
import com.s2by.files.ui.theme.LocalContentInset
import com.s2by.files.ui.isolated
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.zIndex
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.s2by.files.R
import com.s2by.files.core.model.FileItem
import com.s2by.files.core.model.ViewMode
import com.s2by.files.feature.explorer.Pane
import com.s2by.files.ui.LocalSettings
import com.s2by.files.core.remote.RemoteUri
import com.s2by.files.feature.explorer.NavDirection
import com.s2by.files.feature.explorer.PaneState
import java.io.File
import com.s2by.files.ui.expressive.Art
import com.s2by.files.ui.expressive.ArtTone
import com.s2by.files.ui.expressive.ExpressiveEmptyState
import com.s2by.files.ui.expressive.HeroShapes
import kotlinx.coroutines.delay
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.runtime.snapshotFlow
import com.s2by.files.core.util.PerfLog

private data class FolderPage(
    val path: String,
    val items: List<FileItem>,
    val direction: NavDirection,
    val cameFrom: String?,
    val error: String?,
    val viaRoot: Boolean,
    val reveal: Set<String>,
    val revealSeq: Int,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun PaneColumn(
    state: PaneState,
    visible: List<FileItem>,
    isActive: Boolean,
    showActive: Boolean,
    rootPath: String,
    onActivate: () -> Unit,
    onUp: () -> Unit,
    onOpen: (FileItem) -> Unit,
    onToggleSelect: (FileItem) -> Unit,
    onItemMenu: (FileItem) -> Unit,
    onJumpTo: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
    displayPath: String? = null,
    pane: Pane = Pane.LEFT,
) {
    val motion = MaterialTheme.motionScheme
    val activate by rememberUpdatedState(onActivate)
    val scrollMemory = remember { HashMap<String, Pair<Int, Int>>() }
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl

    Box(modifier) {
    Column(
        Modifier.fillMaxSize().pointerInput(Unit) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                activate()
            }
        },
    ) {
        // Under glass the bars cover the screen edges: the header floats just below the top bar and the list runs under both.
        val inset = LocalContentInset.current
        val under = inset.calculateTopPadding() > 0.dp || inset.calculateBottomPadding() > 0.dp
        var headerPx by remember { mutableIntStateOf(0) }
        val headerBlock: @Composable () -> Unit = {
            PathHeader(
                path = state.path,
                display = displayPath,
                rootPath = rootPath,
                highlighted = isActive && showActive,
                loading = state.loading,
                viaRoot = state.viaRoot,
                readOnly = state.readOnly,
                onLongPress = onJumpTo,
            )
        }
        if (under) {
            Box(
                Modifier
                    .zIndex(1f)
                    .layout { m, c ->
                        val p = m.measure(c)
                        layout(p.width, 0) { p.place(0, 0) }
                    },
            ) {
                Box(Modifier.padding(top = inset.calculateTopPadding()).onSizeChanged { headerPx = it.height }) { headerBlock() }
            }
        } else {
            headerBlock()
        }
        val listInset = if (under) {
            PaddingValues(top = with(LocalDensity.current) { headerPx.toDp() }, bottom = inset.calculateBottomPadding())
        } else {
            inset
        }

        val page = FolderPage(
            path = state.path,
            items = visible,
            direction = state.direction,
            cameFrom = state.cameFrom,
            error = state.error,
            viaRoot = state.viaRoot,
            reveal = state.reveal,
            revealSeq = state.revealSeq,
        )
        AnimatedContent(
            targetState = page,
            contentKey = { it.path },
            transitionSpec = {
                val dir = targetState.direction
                if (dir == NavDirection.FORWARD || dir == NavDirection.BACK) {
                    val sign = (if (dir == NavDirection.FORWARD) 1 else -1) * (if (rtl) -1 else 1)
                    (slideInHorizontally(motion.defaultSpatialSpec()) { w -> sign * w / 3 } + fadeIn(motion.defaultEffectsSpec()))
                        .togetherWith(slideOutHorizontally(motion.defaultSpatialSpec()) { w -> -sign * w / 3 } + fadeOut(motion.fastEffectsSpec()))
                } else {
                    fadeIn(motion.defaultEffectsSpec()).togetherWith(fadeOut(motion.fastEffectsSpec()))
                }.using(SizeTransform(clip = true))
            },
            label = "folderPage",
            modifier = Modifier.fillMaxSize().clipToBounds(),
        ) { folder ->
            val selected = if (folder.path == state.path) state.selected else emptySet()
            CompositionLocalProvider(LocalContentInset provides listInset) {
            FolderList(
                folder = folder,
                selected = selected,
                scrollMemory = scrollMemory,
                refreshing = state.loading && folder.path == state.path,
                onRefresh = onRefresh,
                onUp = onUp,
                onOpen = onOpen,
                onToggleSelect = onToggleSelect,
                onItemMenu = onItemMenu,
            )
            }
        }
    }
    }
}

private const val PARENT_KEY = ".."

private data class Flash(val paths: Set<String>, val seq: Int, val pulses: Int) {
    companion object {
        val NONE = Flash(emptySet(), 0, 0)
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FolderList(
    folder: FolderPage,
    selected: Set<String>,
    scrollMemory: MutableMap<String, Pair<Int, Int>>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onUp: () -> Unit,
    onOpen: (FileItem) -> Unit,
    onToggleSelect: (FileItem) -> Unit,
    onItemMenu: (FileItem) -> Unit,
) {
    if (LocalSettings.current.list.viewMode == ViewMode.GRID) {
        FolderGrid(folder, selected, scrollMemory, refreshing, onRefresh, onUp, onOpen, onToggleSelect, onItemMenu)
        return
    }
    val motion = MaterialTheme.motionScheme
    val hasParent = folder.path != "/"
    val offset = if (hasParent) 1 else 0
    val saved = scrollMemory[folder.path]
    val cameFromIndex = folder.cameFrom?.let { from -> folder.items.indexOfFirst { it.path == from } } ?: -1
    val listState = rememberLazyListState(
        initialFirstVisibleItemIndex = saved?.first ?: (cameFromIndex + offset - 2).coerceAtLeast(0),
        initialFirstVisibleItemScrollOffset = saved?.second ?: 0,
    )
    DisposableEffect(folder.path) {
        onDispose { scrollMemory[folder.path] = listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
    }
    LogScrolling("list ${folder.path} (${folder.items.size} items)", listState)

    var flash by remember(folder.path) {
        mutableStateOf(if (folder.cameFrom != null) Flash(setOf(folder.cameFrom), seq = 1, pulses = 1) else Flash.NONE)
    }
    val items by rememberUpdatedState(folder.items)

    LaunchedEffect(folder.path, folder.revealSeq) {
        val targets = folder.reveal
        if (targets.isEmpty()) return@LaunchedEffect
        withFrameNanos { }
        val index = items.indexOfFirst { it.path in targets }
        if (index >= 0) {
            val row = index + offset
            val layout = listState.layoutInfo
            val fullyVisible = layout.visibleItemsInfo.any {
                it.index == row && it.offset >= layout.viewportStartOffset && it.offset + it.size <= layout.viewportEndOffset
            }
            if (!fullyVisible) {
                val shown = layout.visibleItemsInfo.size.coerceAtLeast(1)
                listState.animateScrollToItem((row - shown / 2).coerceAtLeast(0))
            }
        }
        flash = Flash(targets, seq = flash.seq + 1, pulses = FLASH_PULSES)
        delay(flashDurationMs(FLASH_PULSES))
        flash = Flash(emptySet(), flash.seq, FLASH_PULSES)
    }
    LaunchedEffect(folder.path) {
        if (folder.cameFrom != null && folder.reveal.isEmpty()) {
            delay(flashDurationMs(1))
            flash = Flash(emptySet(), flash.seq, 1)
        }
    }

    val selecting = selected.isNotEmpty()

    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize(),
    ) {
    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 4.dp).plus(LocalContentInset.current),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        if (hasParent) {
            item(key = PARENT_KEY, contentType = PARENT_KEY) {
                ParentRow(onClick = onUp)
            }
        }
        if (folder.items.isEmpty()) {
            item(key = "empty", contentType = "empty") { EmptyFolder(folder.error) }
        }
        items(folder.items, key = { it.path }, contentType = { "file" }) { item ->
            FileRow(
                item = item,
                selected = item.path in selected,
                flashKey = if (item.path in flash.paths) flash.seq else 0,
                flashPulses = flash.pulses,
                showThumbnail = !folder.viaRoot && !RemoteUri.isRemote(folder.path),
                onClick = { if (selecting) onToggleSelect(item) else onOpen(item) },
                onLongClick = { onItemMenu(item) },
                onIconClick = { onToggleSelect(item) },
                modifier = Modifier.animateItem(
                    fadeInSpec = null,
                    placementSpec = null,
                    fadeOutSpec = motion.fastEffectsSpec(),
                ),
            )
        }
    }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun FolderGrid(
    folder: FolderPage,
    selected: Set<String>,
    scrollMemory: MutableMap<String, Pair<Int, Int>>,
    refreshing: Boolean,
    onRefresh: () -> Unit,
    onUp: () -> Unit,
    onOpen: (FileItem) -> Unit,
    onToggleSelect: (FileItem) -> Unit,
    onItemMenu: (FileItem) -> Unit,
) {
    val motion = MaterialTheme.motionScheme
    val hasParent = folder.path != "/"
    val offset = if (hasParent) 1 else 0
    val saved = scrollMemory[folder.path]
    val cameFromIndex = folder.cameFrom?.let { from -> folder.items.indexOfFirst { it.path == from } } ?: -1
    val gridState = rememberLazyGridState(
        initialFirstVisibleItemIndex = saved?.first ?: (cameFromIndex + offset - 2).coerceAtLeast(0),
        initialFirstVisibleItemScrollOffset = saved?.second ?: 0,
    )
    DisposableEffect(folder.path) {
        onDispose { scrollMemory[folder.path] = gridState.firstVisibleItemIndex to gridState.firstVisibleItemScrollOffset }
    }
    LogScrolling("grid ${folder.path} (${folder.items.size} items)", gridState)
    var flash by remember(folder.path) {
        mutableStateOf(if (folder.cameFrom != null) Flash(setOf(folder.cameFrom), seq = 1, pulses = 1) else Flash.NONE)
    }
    val items by rememberUpdatedState(folder.items)
    LaunchedEffect(folder.path, folder.revealSeq) {
        val targets = folder.reveal
        if (targets.isEmpty()) return@LaunchedEffect
        withFrameNanos { }
        val index = items.indexOfFirst { it.path in targets }
        if (index >= 0) {
            val cell = index + offset
            val layout = gridState.layoutInfo
            val fullyVisible = layout.visibleItemsInfo.any {
                it.index == cell && it.offset.y >= layout.viewportStartOffset && it.offset.y + it.size.height <= layout.viewportEndOffset
            }
            if (!fullyVisible) gridState.animateScrollToItem(cell)
        }
        flash = Flash(targets, seq = flash.seq + 1, pulses = FLASH_PULSES)
        delay(flashDurationMs(FLASH_PULSES))
        flash = Flash(emptySet(), flash.seq, FLASH_PULSES)
    }
    LaunchedEffect(folder.path) {
        if (folder.cameFrom != null && folder.reveal.isEmpty()) {
            delay(flashDurationMs(1))
            flash = Flash(emptySet(), flash.seq, 1)
        }
    }
    val selecting = selected.isNotEmpty()
    PullToRefreshBox(isRefreshing = refreshing, onRefresh = onRefresh, modifier = Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 92.dp),
            state = gridState,
            modifier = Modifier
                .fillMaxSize()
                .testTag("file-grid"),
            contentPadding = PaddingValues(4.dp).plus(LocalContentInset.current),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (hasParent) {
                item(key = PARENT_KEY, contentType = PARENT_KEY) { ParentTile(onClick = onUp) }
            }
            if (folder.items.isEmpty()) {
                item(key = "empty", contentType = "empty", span = { GridItemSpan(maxLineSpan) }) { EmptyFolder(folder.error) }
            }
            items(folder.items, key = { it.path }, contentType = { "file" }) { item ->
                FileTile(
                    item = item,
                    selected = item.path in selected,
                    selecting = selecting,
                    flashKey = if (item.path in flash.paths) flash.seq else 0,
                    flashPulses = flash.pulses,
                    showThumbnail = !folder.viaRoot && !RemoteUri.isRemote(folder.path),
                    onClick = { if (selecting) onToggleSelect(item) else onOpen(item) },
                    onLongClick = { onItemMenu(item) },
                    onIconClick = { onToggleSelect(item) },
                    modifier = Modifier.animateItem(
                        fadeInSpec = null,
                        placementSpec = null,
                        fadeOutSpec = motion.fastEffectsSpec(),
                    ),
                )
            }
        }
    }
}

@Composable
private fun ParentTile(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(colors.surfaceContainerLow)
            .clickable(onClickLabel = stringResource(R.string.explorer_parent_folder), onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f), contentAlignment = Alignment.Center) {
            Box(Modifier.size(56.dp).clip(MaterialTheme.shapes.large).background(colors.surfaceVariant), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = colors.onSurfaceVariant)
            }
        }
        Text("..", style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun ParentRow(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClickLabel = stringResource(R.string.explorer_parent_folder), onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(colors.surfaceVariant),
            contentAlignment = Alignment.Center,
        ) {
            Icon(Icons.Rounded.ArrowUpward, contentDescription = null, tint = colors.onSurfaceVariant)
        }
        Text(
            "..",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun PathHeader(
    path: String,
    display: String?,
    rootPath: String,
    highlighted: Boolean,
    loading: Boolean,
    viaRoot: Boolean,
    onLongPress: () -> Unit,
    readOnly: Boolean = false,
) {
    val motion = MaterialTheme.motionScheme
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (highlighted) colors.primaryContainer else colors.surfaceContainerHigh,
        motion.defaultEffectsSpec(),
        label = "headerColor",
    )
    val content by animateColorAsState(
        if (highlighted) colors.onPrimaryContainer else colors.onSurfaceVariant,
        motion.defaultEffectsSpec(),
        label = "headerContent",
    )
    val title = when {
        display != null -> RemoteUri.name(path).ifEmpty { display.substringBefore(':') }
        path == rootPath -> stringResource(R.string.explorer_internal_storage)
        path == "/" -> stringResource(R.string.explorer_root)
        else -> File(path).name
    }
    val shownPath = display ?: if (path.startsWith(rootPath)) "/sdcard" + path.removePrefix(rootPath) else path

    Surface(
        color = container,
        contentColor = content,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 4.dp)
            .combinedClickable(onClick = {}, onLongClick = onLongPress, onLongClickLabel = stringResource(R.string.explorer_jump_to_path)),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Column(Modifier.weight(1f)) {
                Text(isolated(title), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(shownPath, style = MaterialTheme.typography.labelSmall.asPath(), maxLines = 1, overflow = TextOverflow.StartEllipsis)
            }
            AnimatedVisibility(visible = viaRoot, enter = fadeIn(motion.fastEffectsSpec()), exit = fadeOut(motion.fastEffectsSpec())) {
                Text(
                    stringResource(R.string.explorer_badge_root),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onTertiary,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.tertiary)
                        .padding(horizontal = 5.dp, vertical = 1.dp),
                )
            }
            AnimatedVisibility(visible = readOnly, enter = fadeIn(motion.fastEffectsSpec()), exit = fadeOut(motion.fastEffectsSpec())) {
                Text(
                    stringResource(R.string.explorer_badge_read_only),
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.onSecondaryContainer,
                    modifier = Modifier
                        .padding(start = 6.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(colors.secondaryContainer)
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                        .testTag("read-only-badge"),
                )
            }
            AnimatedVisibility(visible = loading, enter = fadeIn(motion.fastEffectsSpec()), exit = fadeOut(motion.fastEffectsSpec())) {
                CircularProgressIndicator(Modifier.padding(start = 6.dp).size(16.dp), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun EmptyFolder(error: String?) {
    val modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 32.dp)
    if (error != null) {
        ExpressiveEmptyState(error, modifier, icon = Icons.Rounded.FolderOff, tone = ArtTone.ERROR, maxHero = 120.dp, shapes = HeroShapes.alert)
    } else {
        ExpressiveEmptyState(stringResource(R.string.explorer_empty_folder), modifier, art = Art.EMPTY_FOLDER, maxHero = 148.dp)
    }
}

/** Tells the performance log when this list starts and stops scrolling. */
@Composable
private fun LogScrolling(name: String, state: ScrollableState) {
    LaunchedEffect(state) {
        snapshotFlow { state.isScrollInProgress }.collect { PerfLog.scrolling(name, it) }
    }
}

/** Adds two paddings together, side by side. */
private fun PaddingValues.plus(other: PaddingValues): PaddingValues = object : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection) = this@plus.calculateLeftPadding(layoutDirection) + other.calculateLeftPadding(layoutDirection)
    override fun calculateTopPadding() = this@plus.calculateTopPadding() + other.calculateTopPadding()
    override fun calculateRightPadding(layoutDirection: LayoutDirection) = this@plus.calculateRightPadding(layoutDirection) + other.calculateRightPadding(layoutDirection)
    override fun calculateBottomPadding() = this@plus.calculateBottomPadding() + other.calculateBottomPadding()
}
