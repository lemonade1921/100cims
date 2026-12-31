package io.github.lemonade1921.centcims.ui

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.lemonade1921.centcims.CATALAN
import io.github.lemonade1921.centcims.CimsViewModel
import io.github.lemonade1921.centcims.R
import io.github.lemonade1921.centcims.data.Settings
import io.github.lemonade1921.centcims.data.ThemeMode
import io.github.lemonade1921.centcims.data.folderName
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun SettingsScreen(model: CimsViewModel, bottom: Dp) {
    val settings by model.settings.collectAsStateWithLifecycle()
    var about by rememberSaveable { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = bottom + 8.dp),
        verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
    ) {
        Text(
            stringResource(R.string.tab_settings),
            Modifier.padding(start = 8.dp, top = 8.dp).semantics { heading() },
            style = MaterialTheme.typography.headlineMedium,
        )
        Section(stringResource(R.string.appearance))
        Appearance(settings, model::updateSettings)
        Section(stringResource(R.string.backup))
        Backup(settings, model)
        Section(stringResource(R.string.about))
        Row(0, 1, R.drawable.ic_info, stringResource(R.string.about_detail), versionLabel()) { about = true }
    }
    if (about) AboutDialog { about = false }
}

@Composable
private fun Appearance(settings: Settings, update: ((Settings) -> Settings) -> Unit) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        ThemeMode.entries.forEachIndexed { i, mode ->
            SegmentedButton(
                selected = settings.theme == mode,
                onClick = { update { it.copy(theme = mode) } },
                shape = SegmentedButtonDefaults.itemShape(i, ThemeMode.entries.size),
                modifier = Modifier.bouncy(),
            ) { Text(stringResource(mode.label)) }
        }
    }
    val count = if (hasWallpaperColors) 3 else 2
    Toggle(0, count, R.drawable.ic_contrast, R.string.black, R.string.black_detail, settings.black) {
        update { it.copy(black = !it.black) }
    }
    Toggle(1, count, R.drawable.ic_landscape, R.string.relief, R.string.relief_detail, settings.relief) {
        update { it.copy(relief = !it.relief) }
    }
    if (hasWallpaperColors) {
        Toggle(
            2, count, R.drawable.ic_palette, R.string.wallpaper_colors, R.string.wallpaper_colors_detail,
            settings.wallpaperColors,
        ) { update { it.copy(wallpaperColors = !it.wallpaperColors) } }
    }
}

@Composable
private fun Backup(settings: Settings, model: CimsViewModel) {
    val export = rememberLauncherForActivityResult(CreateDocument("application/json")) { it?.let(model::export) }
    val import = rememberLauncherForActivityResult(OpenDocument()) { it?.let(model::import) }
    val pick = rememberLauncherForActivityResult(OpenDocumentTree()) { it?.let(model::startBackups) }
    // A few devices come without a file picker.
    fun open(launch: () -> Unit) = try { launch() } catch (_: ActivityNotFoundException) { model.noFilePicker() }

    val folder = settings.backupFolder
    val count = if (folder == null) 3 else 4
    val name = remember(folder) { folder?.let(::folderName) }
    val detail = when {
        name == null -> stringResource(R.string.auto_backup_detail)
        settings.backupFailed -> stringResource(R.string.auto_backup_error, name)
        settings.lastBackup == null -> stringResource(R.string.auto_backup_waiting, name)
        else -> stringResource(R.string.auto_backup_saved, name, dateTime(settings.lastBackup))
    }
    Toggle(0, count, R.drawable.ic_backup, stringResource(R.string.auto_backup), detail, folder != null) {
        if (folder == null) open { pick.launch(null) } else model.stopBackups()
    }
    if (folder != null) {
        Row(1, count, R.drawable.ic_folder, stringResource(R.string.change_folder), null) { open { pick.launch(folder) } }
    }
    Row(count - 2, count, R.drawable.ic_download, stringResource(R.string.export), stringResource(R.string.export_detail)) {
        open { export.launch("100cims-${LocalDate.now()}.json") }
    }
    Row(count - 1, count, R.drawable.ic_upload, stringResource(R.string.import_file), stringResource(R.string.import_detail)) {
        // Some file managers label .json files as plain text or as unknown binary data.
        open { import.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) }
    }
}

@Composable
private fun Toggle(
    index: Int, count: Int, @DrawableRes icon: Int, title: Int, detail: Int, on: Boolean, onToggle: () -> Unit,
) = Toggle(index, count, icon, stringResource(title), stringResource(detail), on, onToggle)

/** The whole row works as the switch. */
@Composable
private fun Toggle(
    index: Int, count: Int, @DrawableRes icon: Int, title: String, detail: String, on: Boolean, onToggle: () -> Unit,
) = SegmentedListItem(
    onClick = onToggle,
    shapes = ListItemDefaults.segmentedShapes(index, count),
    modifier = Modifier.bouncy(0.96f).semantics {
        role = Role.Switch
        toggleableState = ToggleableState(on)
    },
    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    leadingContent = { Icon(painterResource(icon), null) },
    supportingContent = { Text(detail) },
    trailingContent = { Switch(on, null) },
) { Text(title) }

@Composable
private fun Row(index: Int, count: Int, @DrawableRes icon: Int, title: String, detail: String?, onClick: () -> Unit) =
    SegmentedListItem(
        onClick = onClick,
        shapes = ListItemDefaults.segmentedShapes(index, count),
        modifier = Modifier.bouncy(0.96f),
        colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        leadingContent = { Icon(painterResource(icon), null) },
        supportingContent = detail?.let { { Text(it) } },
    ) { Text(title) }

@Composable
private fun versionLabel(): String {
    val context = LocalContext.current
    val name = remember { context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty() }
    return stringResource(R.string.version, name)
}

private val dateTimeFormat = DateTimeFormatter.ofPattern("d/M/yyyy, H:mm", CATALAN)

private fun dateTime(millis: Long): String =
    dateTimeFormat.format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
