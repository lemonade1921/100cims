package io.github.lemonade1921.centcims.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import io.github.lemonade1921.centcims.R
import io.github.lemonade1921.centcims.data.Ascent
import io.github.lemonade1921.centcims.data.CHALLENGE_START
import io.github.lemonade1921.centcims.data.ESSENTIAL_RULE_START
import io.github.lemonade1921.centcims.data.Restriction
import io.github.lemonade1921.centcims.data.Summit
import io.github.lemonade1921.centcims.data.restrictions
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

@Composable
fun dateFormatter(): DateTimeFormatter {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG).withLocale(locale) }
}

@Composable
fun SummitSheet(
    summit: Summit,
    ascents: List<Ascent>,
    onAdd: (Ascent) -> Unit,
    onDelete: (String) -> Unit,
    onShowOnMap: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var adding by rememberSaveable(summit.id) { mutableStateOf(false) }
    var deleting by remember(summit.id) { mutableStateOf<Ascent?>(null) }
    val dates = dateFormatter()

    ModalBottomSheet(onDismiss, sheetState = rememberBottomSheetState(SheetValue.Hidden, setOf(SheetValue.Hidden, SheetValue.Expanded))) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp).padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                SummitBadge(summit, ascents.isNotEmpty(), 64.dp)
                Column(Modifier.weight(1f)) {
                    Text(summit.name, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        stringResource(R.string.altitude_and_comarca, summit.altitude, summit.comarques.joinToString(", ")),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                stringResource(if (summit.essential) R.string.essential_explained else R.string.non_essential_explained),
                style = MaterialTheme.typography.bodyMedium,
            )
            restrictions[summit.id]?.let { Notice(restrictionText(it)) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (ascents.isEmpty()) {
                    Button({ adding = true }, Modifier.weight(1f).bouncy()) { Text(stringResource(R.string.add_ascent)) }
                } else {
                    FilledTonalButton({ adding = true }, Modifier.weight(1f).bouncy()) { Text(stringResource(R.string.add_another_ascent)) }
                }
                if (onShowOnMap != null) {
                    OutlinedButton(onShowOnMap, Modifier.bouncy()) { Text(stringResource(R.string.show_on_map)) }
                }
            }

            if (ascents.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap)) {
                    ascents.forEachIndexed { i, ascent ->
                        SegmentedListItem(
                            shapes = ListItemDefaults.segmentedShapes(i, ascents.size),
                            colors = ListItemDefaults.segmentedColors(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                            ),
                            supportingContent = if (ascent.note.isBlank()) null else {
                                { Text(ascent.note) }
                            },
                            trailingContent = {
                                IconButton({ deleting = ascent }, Modifier.bouncy(0.8f)) {
                                    Icon(painterResource(R.drawable.ic_delete), stringResource(R.string.delete_ascent))
                                }
                            },
                        ) { Text(dates.format(ascent.date)) }
                    }
                }
            }
            SelectionContainer {
                Text(
                    stringResource(R.string.coordinates, "%.5f, %.5f".format(Locale.ROOT, summit.lat, summit.lon)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    if (adding) {
        AddAscentDialog(summit, onDismiss = { adding = false }, onAdd = { onAdd(it); adding = false })
    }
    deleting?.let { ascent ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            modifier = Modifier.popIn(),
            title = { Text(stringResource(R.string.delete_ascent_question)) },
            text = { Text(stringResource(R.string.delete_ascent_detail, summit.name, dates.format(ascent.date))) },
            confirmButton = {
                TextButton({ onDelete(ascent.id); deleting = null }) { Text(stringResource(R.string.delete_ascent)) }
            },
            dismissButton = { TextButton({ deleting = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

@Composable
private fun AddAscentDialog(summit: Summit, onDismiss: () -> Unit, onAdd: (Ascent) -> Unit) {
    var day by rememberSaveable { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    var note by rememberSaveable { mutableStateOf("") }
    var picking by rememberSaveable { mutableStateOf(false) }
    val date = LocalDate.ofEpochDay(day)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.popIn(),
        title = { Text(summit.name) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                FilledTonalButton({ picking = true }, Modifier.fillMaxWidth().bouncy()) {
                    Icon(painterResource(R.drawable.ic_event), null, Modifier.size(ButtonDefaults.IconSize))
                    Text(dateFormatter().format(date), Modifier.padding(start = 8.dp))
                }
                OutlinedTextField(
                    note, { note = it.take(500) }, Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.note_optional)) },
                    maxLines = 4,
                )
                val restriction = restrictions[summit.id]
                if (restriction?.appliesOn(date) == true || restriction is Restriction.BuildingWorks) {
                    Notice(restrictionText(restriction))
                }
                if (date < CHALLENGE_START) Notice(stringResource(R.string.too_early))
                else if (!summit.essential && date >= ESSENTIAL_RULE_START) {
                    Text(stringResource(R.string.non_essential_explained), style = MaterialTheme.typography.bodySmall)
                }
            }
        },
        confirmButton = {
            Button({ onAdd(Ascent(summit.id, date, note.trim())) }, Modifier.bouncy()) { Text(stringResource(R.string.save)) }
        },
        dismissButton = { TextButton(onDismiss) { Text(stringResource(R.string.cancel)) } },
    )

    if (picking) {
        val today = LocalDate.now()
        val picker = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli(),
            yearRange = 1950..today.year,
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long) = utcTimeMillis.toUtcDate() <= today
                override fun isSelectableYear(year: Int) = year <= today.year
            },
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    { picker.selectedDateMillis?.let { day = it.toUtcDate().toEpochDay() }; picking = false },
                    enabled = picker.selectedDateMillis != null,
                ) { Text(stringResource(R.string.ok)) }
            },
            dismissButton = { TextButton({ picking = false }) { Text(stringResource(R.string.cancel)) } },
        ) { DatePicker(picker, Modifier.verticalScroll(rememberScrollState())) }
    }
}

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

@Composable
fun restrictionText(restriction: Restriction): String = when (restriction) {
    is Restriction.Seasonal -> {
        val locale = LocalConfiguration.current.locales[0]
        val days = DateTimeFormatter.ofPattern("d MMMM", locale)
        stringResource(R.string.restriction_seasonal, days.format(restriction.from), days.format(restriction.to))
    }
    Restriction.BuildingWorks -> stringResource(R.string.restriction_works)
}

@Composable
private fun Notice(text: String) {
    Surface(
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Icon(painterResource(R.drawable.ic_warning), null)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Expressive shape that says the state at a glance: cookie for climbed, gem for essential, circle for the rest. */
@Composable
fun SummitBadge(summit: Summit, done: Boolean, size: Dp) {
    val colors = MaterialTheme.colorScheme
    val (shape, container, content) = when {
        done -> Triple(MaterialShapes.Cookie9Sided.toShape(), colors.primary, colors.onPrimary)
        summit.essential -> Triple(MaterialShapes.Gem.toShape(), colors.tertiaryContainer, colors.onTertiaryContainer)
        else -> Triple(MaterialShapes.Circle.toShape(), colors.surfaceContainerHighest, colors.onSurfaceVariant)
    }
    Surface(Modifier.jumpOn(done).size(size), shape = shape, color = container, contentColor = content) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                painterResource(
                    when {
                        done -> R.drawable.ic_check
                        summit.essential -> R.drawable.ic_star_fill
                        else -> R.drawable.ic_landscape
                    },
                ),
                stringResource(if (done) R.string.state_done else if (summit.essential) R.string.state_essential else R.string.state_pending),
                Modifier.size(size / 2),
            )
        }
    }
}
