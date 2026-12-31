package io.github.lemonade1921.centcims

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import io.github.lemonade1921.centcims.data.Ascent
import io.github.lemonade1921.centcims.data.BackupFolder
import io.github.lemonade1921.centcims.data.Progress
import io.github.lemonade1921.centcims.data.Settings
import io.github.lemonade1921.centcims.data.Summit
import io.github.lemonade1921.centcims.data.computeProgress
import io.github.lemonade1921.centcims.data.decodeAscents
import io.github.lemonade1921.centcims.data.encodeAscents
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

enum class StatusFilter(@StringRes val label: Int) {
    All(R.string.filter_all), Pending(R.string.filter_pending), Done(R.string.filter_done)
}

data class UiState(val summits: List<Summit>, val ascents: List<Ascent>, val progress: Progress) {
    val byId: Map<String, Summit> = summits.associateBy { it.id }
}

/** A message for the snackbar. [count] fills a plural when set. */
data class Message(@StringRes val text: Int = 0, val count: Int? = null)

class CimsViewModel(app: Application) : AndroidViewModel(app) {
    private val cims = app as CimsApplication

    val state = cims.ascents.ascents.filterNotNull()
        .map { UiState(cims.summits, it, computeProgress(cims.summits, it)) }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val settings = cims.settings.settings

    // Shared by the map and the list, so switching tabs keeps the same selection of summits.
    var status by mutableStateOf(StatusFilter.All)
    var essentialOnly by mutableStateOf(false)
    var selectedId by mutableStateOf<String?>(null)

    private val messageChannel = Channel<Message>(Channel.BUFFERED)
    val messages = messageChannel.receiveAsFlow()

    init {
        viewModelScope.launch { storage { cims.ascents.load() } }
        viewModelScope.launch {
            combine(
                cims.ascents.ascents.filterNotNull(),
                settings.map { it.backupFolder }.distinctUntilChanged(),
                ::Pair,
            ).conflate().collect { (ascents, folder) -> if (folder != null) backUp(ascents, folder) }
        }
    }

    fun matches(summit: Summit, done: Set<String>): Boolean =
        (!essentialOnly || summit.essential) && when (status) {
            StatusFilter.All -> true
            StatusFilter.Pending -> summit.id !in done
            StatusFilter.Done -> summit.id in done
        }

    fun addAscent(ascent: Ascent) {
        viewModelScope.launch { storage { cims.ascents.add(ascent) } }
    }

    fun deleteAscent(id: String) {
        viewModelScope.launch { storage { cims.ascents.delete(id) } }
    }

    fun updateSettings(change: (Settings) -> Settings) = cims.settings.update(change)

    fun noFilePicker() {
        viewModelScope.launch { messageChannel.send(Message(R.string.no_file_picker)) }
    }

    /** Starts keeping a backup in [tree]. If the folder already has one, its ascents are brought in first. */
    fun startBackups(tree: Uri) {
        viewModelScope.launch {
            storage {
                val permission = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                val old = settings.value.backupFolder
                cims.contentResolver.takePersistableUriPermission(tree, permission)
                val existing = withContext(Dispatchers.IO) { BackupFolder(cims.contentResolver, tree).read() }
                if (!existing.isNullOrBlank() && !merge(existing)) return@storage
                updateSettings { it.copy(backupFolder = tree, lastBackup = null, backupFailed = false) }
                if (old != null && old != tree) release(old)
            }
        }
    }

    /** Stops the backups and leaves the last file where it is. */
    fun stopBackups() {
        settings.value.backupFolder?.let(::release)
        updateSettings { it.copy(backupFolder = null, lastBackup = null, backupFailed = false) }
    }

    private fun release(tree: Uri) = try {
        val permission = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        cims.contentResolver.releasePersistableUriPermission(tree, permission)
    } catch (_: SecurityException) {
        // Already gone, for example because the folder was deleted.
    }

    private suspend fun backUp(ascents: List<Ascent>, folder: Uri) {
        // An empty app never replaces a backup that may still hold ascents.
        if (ascents.isEmpty()) return
        val saved = withContext(Dispatchers.IO) {
            try {
                BackupFolder(cims.contentResolver, folder).write(encodeAscents(ascents))
                true
            } catch (_: Exception) { // each storage app fails in its own way when the folder is gone
                false
            }
        }
        // The folder may have changed while writing.
        if (settings.value.backupFolder != folder) return
        updateSettings {
            if (saved) it.copy(lastBackup = System.currentTimeMillis(), backupFailed = false)
            else it.copy(backupFailed = true)
        }
        if (!saved) messageChannel.send(Message(R.string.backup_failed))
    }

    fun export(uri: Uri) {
        val ascents = state.value?.ascents ?: return
        viewModelScope.launch {
            storage {
                withContext(Dispatchers.IO) {
                    val out = cims.contentResolver.openOutputStream(uri, "wt") ?: throw IOException("No stream")
                    out.use { it.write(encodeAscents(ascents).toByteArray()) }
                }
                messageChannel.send(Message(R.string.export_done))
            }
        }
    }

    fun import(uri: Uri) {
        viewModelScope.launch {
            storage {
                merge(
                    withContext(Dispatchers.IO) {
                        val input = cims.contentResolver.openInputStream(uri) ?: throw IOException("No stream")
                        input.use { it.readBytes() }.decodeToString()
                    },
                )
            }
        }
    }

    /** Adds the ascents of an exported file. Returns false, and says so, when it is not one. */
    private suspend fun merge(text: String): Boolean {
        val imported = try {
            decodeAscents(text)
        } catch (_: IllegalArgumentException) {
            messageChannel.send(Message(R.string.import_bad_file))
            return false
        }
        val known = cims.summits.mapTo(mutableSetOf()) { it.id }
        messageChannel.send(Message(count = cims.ascents.merge(imported.filter { it.summitId in known })))
        return true
    }

    private suspend fun storage(block: suspend () -> Unit) = try {
        block()
    } catch (_: IOException) {
        messageChannel.send(Message(R.string.storage_error))
    } catch (_: SecurityException) {
        messageChannel.send(Message(R.string.storage_error))
    }
}
