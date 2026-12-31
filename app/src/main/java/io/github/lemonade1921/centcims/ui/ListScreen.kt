package io.github.lemonade1921.centcims.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lemonade1921.centcims.CimsViewModel
import io.github.lemonade1921.centcims.R
import io.github.lemonade1921.centcims.UiState
import io.github.lemonade1921.centcims.data.Summit
import io.github.lemonade1921.centcims.data.foldForSearch
import java.text.Collator
import java.util.Locale

private enum class Sort(@StringRes val label: Int) {
    Name(R.string.sort_name), Altitude(R.string.sort_altitude), Comarca(R.string.sort_comarca)
}

@Composable
fun ListScreen(model: CimsViewModel, ui: UiState, bottom: Dp) {
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(Sort.Name) }
    val done = ui.progress.done
    val sorted = remember(ui.summits, sort) {
        val catalan = Collator.getInstance(Locale.forLanguageTag("ca"))
        val byName = compareBy<Summit, String>(catalan) { it.name }
        ui.summits.sortedWith(
            when (sort) {
                Sort.Name -> byName
                Sort.Altitude -> compareByDescending<Summit> { it.altitude }.then(byName)
                Sort.Comarca -> compareBy<Summit, String>(catalan) { it.comarques.first() }.then(byName)
            },
        )
    }
    val shown = remember(sorted, done, query, model.status, model.essentialOnly) {
        val words = query.foldForSearch().split(' ').filter { it.isNotBlank() }
        sorted.filter { s -> model.matches(s, done) && words.all { it in s.searchKey } }
    }
    val listState = rememberLazyListState()
    var lastView by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query, sort, model.status, model.essentialOnly) {
        val view = "$query|$sort|${model.status}|${model.essentialOnly}"
        if (lastView.isNotEmpty() && lastView != view) listState.scrollToItem(0)
        lastView = view
    }

    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        TextField(
            query, { query = it },
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(painterResource(R.drawable.ic_search), null) },
            trailingIcon = {
                if (query.isEmpty()) SortMenu(sort) { sort = it }
                else IconButton({ query = "" }) {
                    Icon(painterResource(R.drawable.ic_close), stringResource(R.string.search_clear))
                }
            },
            singleLine = true,
            shape = CircleShape,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            ),
        )
        SummitFilters(model, Modifier.padding(horizontal = 16.dp))
        Text(
            pluralStringResource(R.plurals.summit_count, shown.size, shown.size),
            Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (shown.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(32.dp), Alignment.TopCenter) {
                Text(stringResource(R.string.list_empty), style = MaterialTheme.typography.bodyLarge)
            }
        }
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = bottom + 8.dp),
            verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
        ) {
            itemsIndexed(shown, key = { _, s -> s.id }) { i, summit ->
                SegmentedListItem(
                    onClick = { model.selectedId = summit.id },
                    shapes = ListItemDefaults.segmentedShapes(i, shown.size),
                    modifier = Modifier.animateItem(placementSpec = Springs.move).bouncy(0.96f),
                    colors = ListItemDefaults.segmentedColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                    ),
                    leadingContent = { SummitBadge(summit, summit.id in done, 40.dp) },
                    supportingContent = { Text(summit.comarques.joinToString(", ")) },
                    trailingContent = {
                        Text(stringResource(R.string.altitude, summit.altitude), style = MaterialTheme.typography.labelLarge)
                    },
                ) { Text(summit.name) }
            }
        }
    }
}

@Composable
private fun SortMenu(current: Sort, onSort: (Sort) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box {
        IconButton({ open = true }) { Icon(painterResource(R.drawable.ic_swap_vert), stringResource(R.string.sort)) }
        DropdownMenu(open, { open = false }) {
            Sort.entries.forEach {
                DropdownMenuItem(
                    text = { Text(stringResource(it.label)) },
                    onClick = { onSort(it); open = false },
                    trailingIcon = if (it == current) {
                        { Icon(painterResource(R.drawable.ic_check), stringResource(R.string.sort_selected)) }
                    } else null,
                )
            }
        }
    }
}
