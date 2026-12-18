package io.github.lemonade1921.centcims.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.lemonade1921.centcims.CimsViewModel
import io.github.lemonade1921.centcims.R
import io.github.lemonade1921.centcims.UiState
import io.github.lemonade1921.centcims.data.MAX_STAGE
import io.github.lemonade1921.centcims.data.Progress
import io.github.lemonade1921.centcims.data.STAGE_SIZE
import java.time.LocalDate

@Composable
fun ProgressScreen(model: CimsViewModel, ui: UiState) {
    val p = ui.progress
    LazyColumn(
        Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        item {
            Row(Modifier.fillMaxWidth().padding(start = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.tab_progress),
                    Modifier.weight(1f).semantics { heading() },
                    style = MaterialTheme.typography.headlineMedium,
                )
                DataMenu(model)
            }
        }
        item { Hero(p) }
        item { Stages(p.stagesDone) }
        item { Section(stringResource(R.string.summary)) }
        val facts = listOfNotNull(
            Triple(R.string.fact_all, "${p.done.size} / ${p.total}", null),
            Triple(R.string.fact_essential, "${p.essentialDone} / ${p.essentialTotal}", null),
            p.highest?.let { Triple(R.string.fact_highest, "${it.altitude} m", it) },
        )
        itemsIndexed(facts) { i, (label, value, summit) ->
            val shapes = ListItemDefaults.segmentedShapes(i, facts.size)
            val colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
            val number = @Composable { Text(value, style = MaterialTheme.typography.titleLarge) }
            if (summit == null) {
                SegmentedListItem(shapes = shapes, colors = colors, trailingContent = number) { Text(stringResource(label)) }
            } else {
                SegmentedListItem(
                    onClick = { model.selectedId = summit.id },
                    shapes = shapes,
                    colors = colors,
                    supportingContent = { Text(summit.name) },
                    trailingContent = number,
                ) { Text(stringResource(label)) }
            }
        }
        if (p.byYear.isNotEmpty()) {
            item { Section(stringResource(R.string.by_year)) }
            itemsIndexed(p.byYear, key = { _, y -> y.first }) { i, (year, count) ->
                SegmentedListItem(
                    shapes = ListItemDefaults.segmentedShapes(i, p.byYear.size),
                    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    supportingContent = if (year == LocalDate.now().year) {
                        { Text(stringResource(R.string.deadline)) }
                    } else null,
                    trailingContent = { Text("$count", style = MaterialTheme.typography.titleLarge) },
                ) { Text("$year") }
            }
        }
        item { Section(stringResource(R.string.by_comarca)) }
        itemsIndexed(p.comarques, key = { _, c -> c.name }) { i, comarca ->
            SegmentedListItem(
                shapes = ListItemDefaults.segmentedShapes(i, p.comarques.size),
                colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                supportingContent = {
                    LinearProgressIndicator(
                        { comarca.done.toFloat() / comarca.total },
                        Modifier.fillMaxWidth().padding(top = 6.dp).clearAndSetSemantics { },
                        drawStopIndicator = {},
                    )
                },
                trailingContent = {
                    Text("${comarca.done} / ${comarca.total}", style = MaterialTheme.typography.labelLarge)
                },
            ) { Text(comarca.name) }
        }
    }
}

@Composable
private fun Section(title: String) = Text(
    title,
    Modifier.padding(start = 8.dp, top = 24.dp, bottom = 8.dp).semantics { heading() },
    style = MaterialTheme.typography.titleLarge,
)

@Composable
private fun Hero(p: Progress) {
    val fraction by animateFloatAsState(
        p.stageCount.toFloat() / STAGE_SIZE, MaterialTheme.motionScheme.slowSpatialSpec(), label = "stage",
    )
    val finished = p.stagesDone >= MAX_STAGE
    Surface(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        shape = MaterialTheme.shapes.extraLargeIncreased,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
    ) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                if (p.stagesDone == 0) stringResource(R.string.stage_first)
                else if (finished) stringResource(R.string.stage_all)
                else stringResource(R.string.stage_next, p.stagesDone + 1),
                style = MaterialTheme.typography.titleMedium,
            )
            Row(verticalAlignment = Alignment.Bottom) {
                Text("${p.stageCount}", Modifier.alignByBaseline(), style = MaterialTheme.typography.displayLarge)
                Text(" / $STAGE_SIZE", Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineSmall)
            }
            LinearWavyProgressIndicator(
                { fraction.coerceIn(0f, 1f) },
                Modifier.fillMaxWidth(),
                trackColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.2f),
            )
            if (!finished) {
                val left = STAGE_SIZE - p.stageCount
                Text(
                    if (p.stagesDone == 0) pluralStringResource(R.plurals.essentials_left, left, left)
                    else pluralStringResource(R.plurals.summits_left, left, left),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            if (p.onHold > 0) {
                Text(pluralStringResource(R.plurals.on_hold, p.onHold, p.onHold), style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

/** The five recognitions, from 100 to 500 summits. */
@Composable
private fun Stages(stagesDone: Int) {
    val shapes = listOf(
        MaterialShapes.Cookie4Sided, MaterialShapes.Clover4Leaf, MaterialShapes.Cookie7Sided,
        MaterialShapes.Cookie9Sided, MaterialShapes.SoftBurst,
    )
    Row(Modifier.fillMaxWidth().padding(top = 16.dp), Arrangement.SpaceBetween) {
        shapes.forEachIndexed { i, shape ->
            val reached = i < stagesDone
            val count = (i + 1) * STAGE_SIZE
            val description = stringResource(if (reached) R.string.stage_reached else R.string.stage_not_reached, count)
            Surface(
                Modifier.size(60.dp).clearAndSetSemantics { contentDescription = description },
                shape = shape.toShape(),
                color = if (reached) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.surfaceContainerHighest,
                contentColor = if (reached) MaterialTheme.colorScheme.onTertiary else MaterialTheme.colorScheme.onSurfaceVariant,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text("$count", style = MaterialTheme.typography.titleMediumEmphasized)
                }
            }
        }
    }
}

@Composable
private fun DataMenu(model: CimsViewModel) {
    var open by remember { mutableStateOf(false) }
    var about by rememberSaveable { mutableStateOf(false) }
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let(model::export) }
    val import = rememberLauncherForActivityResult(OpenDocument()) { it?.let(model::import) }
    Box {
        IconButton({ open = true }) { Icon(painterResource(R.drawable.ic_more_vert), stringResource(R.string.more)) }
        DropdownMenu(open, { open = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.export)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_download), null) },
                onClick = { open = false; export.launch("100cims-${LocalDate.now()}.json") },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.import_file)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_upload), null) },
                // Some file managers label .json files as plain text or as unknown binary data.
                onClick = { open = false; import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
            )
            DropdownMenuItem(
                text = { Text(stringResource(R.string.about)) },
                leadingIcon = { Icon(painterResource(R.drawable.ic_info), null) },
                onClick = { open = false; about = true },
            )
        }
    }
    if (about) AboutDialog { about = false }
}
