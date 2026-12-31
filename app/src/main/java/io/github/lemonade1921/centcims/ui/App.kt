package io.github.lemonade1921.centcims.ui

import androidx.activity.compose.BackHandler
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
        bottomBar = { FloatingBar(tab) { tab = it } },
    ) { padding ->
        val ui = state
        if (ui == null) {
            Box(Modifier.fillMaxSize(), Alignment.Center) { LoadingIndicator() }
            return@Scaffold
        }
        // The bar floats: every tab fills the screen and leaves this much room at its end.
        val bottom = padding.calculateBottomPadding()
        AnimatedContent(tab, Modifier.fillMaxSize(), { tabChange(initialState, targetState) }, label = "tab") { current ->
            tabState.SaveableStateProvider(current) {
                if (current == Tab.Map) {
                    MapScreen(model, ui, focus, onFocused = { focus = null }, bottom)
                } else Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when (current) {
                        Tab.List -> ListScreen(model, ui, bottom)
                        Tab.Progress -> ProgressScreen(model, ui, bottom)
                        else -> SettingsScreen(model, bottom)
                    }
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

/**
 * The new tab springs in from the side its button is on. The map stays still underneath, because it has
 * a drawing surface of its own that cannot be moved or faded along with the rest.
 */
private fun tabChange(from: Tab, to: Tab): ContentTransform {
    val side = if (to > from) 1 else -1
    return ContentTransform(
        targetContentEnter = if (to == Tab.Map) EnterTransition.None else {
            slideInHorizontally(Springs.move) { side * it / 4 } +
                scaleIn(Springs.gentle(), initialScale = 0.94f) + fadeIn(tween(180))
        },
        initialContentExit = if (from == Tab.Map) {
            slideOutHorizontally(tween(500)) { 0 } // goes nowhere: it only keeps the map there while it is covered
        } else {
            slideOutHorizontally(Springs.move) { -side * it / 6 } + fadeOut(tween(140))
        },
        targetContentZIndex = if (to == Tab.Map) 0f else 1f,
    )
}
