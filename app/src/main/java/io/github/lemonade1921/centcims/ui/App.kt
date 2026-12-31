package io.github.lemonade1921.centcims.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.Scaffold
import androidx.compose.material3.ShortNavigationBar
import androidx.compose.material3.ShortNavigationBarItem
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.layout.WindowInsets
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.lemonade1921.centcims.CimsViewModel
import io.github.lemonade1921.centcims.R

enum class Tab(@StringRes val label: Int, @DrawableRes val icon: Int, @DrawableRes val selectedIcon: Int) {
    Map(R.string.tab_map, R.drawable.ic_map, R.drawable.ic_map_fill),
    List(R.string.tab_list, R.drawable.ic_landscape, R.drawable.ic_landscape_fill),
    Progress(R.string.tab_progress, R.drawable.ic_trophy, R.drawable.ic_trophy_fill),
    Settings(R.string.tab_settings, R.drawable.ic_settings, R.drawable.ic_settings_fill),
}

@Composable
fun CentCimsApp(model: CimsViewModel = viewModel()) {
    val state by model.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(Tab.Map) }
    var focus by remember { mutableStateOf<String?>(null) }
    val snackbar = remember { SnackbarHostState() }
    val resources = LocalResources.current
    val tabState = rememberSaveableStateHolder()

    LaunchedEffect(model) {
        model.messages.collect {
            snackbar.showSnackbar(
                if (it.count != null) resources.getQuantityString(R.plurals.import_done, it.count, it.count)
                else resources.getString(it.text),
            )
        }
    }
    BackHandler(enabled = tab != Tab.Map) { tab = Tab.Map }

    Scaffold(
        contentWindowInsets = WindowInsets(0, 0, 0, 0), // each tab draws behind the status bar itself
        snackbarHost = { SnackbarHost(snackbar) },
        bottomBar = {
            ShortNavigationBar {
                Tab.entries.forEach {
                    ShortNavigationBarItem(
                        selected = tab == it,
                        onClick = { tab = it },
                        icon = { Icon(painterResource(if (tab == it) it.selectedIcon else it.icon), null) },
                        label = { Text(stringResource(it.label)) },
                    )
                }
            }
        },
    ) { padding ->
        val ui = state
        if (ui == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }
        Crossfade(tab, Modifier.padding(padding).fillMaxSize(), label = "tab") { current ->
            tabState.SaveableStateProvider(current) {
                when (current) {
                    Tab.Map -> MapScreen(model, ui, focus, onFocused = { focus = null })
                    Tab.List -> ListScreen(model, ui)
                    Tab.Progress -> ProgressScreen(model, ui)
                    Tab.Settings -> SettingsScreen(model)
                }
            }
        }
        model.selectedId?.let(ui.byId::get)?.let { summit ->
            SummitSheet(
                summit = summit,
                ascents = ui.ascents.filter { it.summitId == summit.id }.sortedByDescending { it.date },
                onAdd = model::addAscent,
                onDelete = model::deleteAscent,
                onShowOnMap = if (tab == Tab.Map) null else {
                    { model.selectedId = null; focus = summit.id; tab = Tab.Map }
                },
                onDismiss = { model.selectedId = null },
            )
        }
    }
}
