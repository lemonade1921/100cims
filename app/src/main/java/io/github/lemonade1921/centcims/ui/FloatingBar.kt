package io.github.lemonade1921.centcims.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Navigation in a capsule that floats over the content. The chosen tab springs open to show its name. */
@Composable
fun FloatingBar(selected: Tab, onSelect: (Tab) -> Unit) = Box(
    Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.navigationBars)
        .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 12.dp),
    contentAlignment = Alignment.Center,
) {
    Surface(shape = CircleShape, color = MaterialTheme.colorScheme.surfaceContainerHigh, shadowElevation = 8.dp) {
        Row(
            Modifier.padding(6.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tab.entries.forEach { BarItem(it, it == selected) { onSelect(it) } }
        }
    }
}

@Composable
private fun BarItem(tab: Tab, selected: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container by animateColorAsState(
        if (selected) colors.primaryContainer else colors.primaryContainer.copy(alpha = 0f), Springs.gentle(), label = "container",
    )
    val content by animateColorAsState(
        if (selected) colors.onPrimaryContainer else colors.onSurfaceVariant, Springs.gentle(), label = "content",
    )
    val name = stringResource(tab.label)
    Row(
        Modifier.bouncy(0.86f).clip(CircleShape).background(container)
            .selectable(selected, role = Role.Tab, onClick = onClick)
            .height(52.dp).padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painterResource(if (selected) tab.selectedIcon else tab.icon),
            if (selected) null else name, // when selected, the name itself is there to be read
            Modifier.jumpOn(selected, worthIt = selected),
            tint = content,
        )
        AnimatedVisibility(
            selected,
            enter = expandHorizontally(Springs.bouncy()) + fadeIn(),
            exit = shrinkHorizontally(Springs.gentle()) + fadeOut(),
        ) {
            Text(
                name, Modifier.padding(start = 8.dp),
                color = content, style = MaterialTheme.typography.labelLargeEmphasized, maxLines = 1, softWrap = false,
            )
        }
    }
}
