package io.github.lemonade1921.centcims.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.material3.ToggleButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.lemonade1921.centcims.CimsViewModel
import io.github.lemonade1921.centcims.R
import io.github.lemonade1921.centcims.StatusFilter

/** Connected button group (All / Pending / Done) plus an "essentials" toggle. */
@Composable
fun SummitFilters(model: CimsViewModel, modifier: Modifier = Modifier) {
    Row(
        modifier.horizontalScroll(rememberScrollState()),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
        ) {
            StatusFilter.entries.forEachIndexed { i, filter ->
                ToggleButton(
                    checked = model.status == filter,
                    onCheckedChange = { model.status = filter },
                    modifier = Modifier.bouncy(0.9f).semantics { role = Role.RadioButton },
                    shapes = when (i) {
                        0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                        StatusFilter.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                        else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                    },
                ) { Text(stringResource(filter.label)) }
            }
        }
        Spacer(Modifier.width(8.dp))
        ToggleButton(
            checked = model.essentialOnly,
            onCheckedChange = { model.essentialOnly = it },
            modifier = Modifier.bouncy(0.9f),
            colors = ToggleButtonDefaults.colors(
                checkedContainerColor = MaterialTheme.colorScheme.tertiary,
                checkedContentColor = MaterialTheme.colorScheme.onTertiary,
            ),
            icon = {
                Icon(painterResource(if (model.essentialOnly) R.drawable.ic_star_fill else R.drawable.ic_star), null, Modifier.jumpOn(model.essentialOnly))
            },
        ) { Text(stringResource(R.string.filter_essential)) }
    }
}
