package com.s2by.files.ui.expressive

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuGroup
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenuPopup
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalView
import com.s2by.files.ui.theme.LocalGlassHost
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.s2by.files.ui.theme.GlassKind
import com.s2by.files.ui.theme.LocalAppearance
import com.s2by.files.ui.theme.blurOf
import com.s2by.files.ui.theme.glassPane

class MenuEntry(
    val text: String,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val supporting: String? = null,
    val onClick: () -> Unit,
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveMenu(expanded: Boolean, onDismiss: () -> Unit, groups: List<List<MenuEntry>>, modifier: Modifier = Modifier) {
    val host = LocalView.current
    CompositionLocalProvider(LocalGlassHost provides host) {
    DropdownMenuPopup(expanded = expanded, onDismissRequest = onDismiss, modifier = modifier) {
        val shown = groups.filter { it.isNotEmpty() }
        // With the menu blur on, the groups turn translucent so the blurred copy of the app shows through them.
        val glass = LocalAppearance.current.blurOf(GlassKind.MENUS) > 0f
        val tint = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
        val groupColor = if (glass) Color.Transparent else MaterialTheme.colorScheme.surfaceContainerHigh
        Column(Modifier.verticalScroll(rememberScrollState())) {
            shown.forEachIndexed { gi, group ->
                if (gi > 0) Spacer(Modifier.height(2.dp))
                // One blur pane per group, shaped like the group, so the slab never spills outside the rounded corners.
                val outer = 20.dp
                val inner = 4.dp
                val groupPane = RoundedCornerShape(
                    topStart = if (gi == 0) outer else inner, topEnd = if (gi == 0) outer else inner,
                    bottomStart = if (gi == shown.lastIndex) outer else inner, bottomEnd = if (gi == shown.lastIndex) outer else inner,
                )
                Box(if (glass) Modifier.glassPane(groupPane, GlassKind.MENUS, tint = tint) else Modifier) {
                DropdownMenuGroup(
                    shapes = MenuDefaults.groupShape(gi, shown.size),
                    containerColor = groupColor,
                ) {
                    group.forEachIndexed { i, entry ->
                        DropdownMenuItem(
                            onClick = entry.onClick,
                            text = { Text(entry.text) },
                            shape = when {
                                group.size == 1 -> MenuDefaults.standaloneItemShape
                                i == 0 -> MenuDefaults.leadingItemShape
                                i == group.lastIndex -> MenuDefaults.trailingItemShape
                                else -> MenuDefaults.middleItemShape
                            },
                            leadingIcon = entry.icon?.let { icon ->
                                { Icon(icon, contentDescription = null, modifier = Modifier.size(MenuDefaults.LeadingIconSize)) }
                            },
                            supportingText = entry.supporting?.let { s -> { Text(s) } },
                            enabled = entry.enabled,
                        )
                    }
                }
                }
            }
        }
    }
    }
}
