package io.github.lemonade1921.centcims.data

import android.content.Context
import android.util.AtomicFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import kotlinx.serialization.json.Json
import java.io.File
import java.time.DateTimeException
import java.time.LocalDate
import java.util.UUID

object LocalDateSerializer : KSerializer<LocalDate> {
    override val descriptor = PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: LocalDate) = encoder.encodeString(value.toString())
    override fun deserialize(decoder: Decoder): LocalDate = try {
        LocalDate.parse(decoder.decodeString())
    } catch (e: DateTimeException) {
        throw SerializationException("Bad date", e)
    }
}

@Serializable
data class Ascent(
    val summitId: String,
    @Serializable(LocalDateSerializer::class) val date: LocalDate,
    val note: String = "",
    val id: String = UUID.randomUUID().toString(),
)

@Serializable
data class AscentFile(val format: String = FORMAT, val version: Int = 1, val ascents: List<Ascent>) {
    companion object {
        const val FORMAT = "100cims-ascents"
    }
}

private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

fun encodeAscents(ascents: List<Ascent>): String = json.encodeToString(AscentFile(ascents = ascents))

/** Throws [SerializationException] or [IllegalArgumentException] when the text is not a 100cims file. */
fun decodeAscents(text: String): List<Ascent> {
    val file = json.decodeFromString<AscentFile>(text)
    require(file.format == AscentFile.FORMAT && file.version == 1) { "Not a 100cims file" }
    return file.ascents
}

/** Ascents in one small JSON file in the app's private storage: the same format as an export. */
class AscentStore(context: Context) {
    private val file = AtomicFile(File(context.filesDir, "ascents.json"))
    private val lock = Mutex()
    private val state = MutableStateFlow<List<Ascent>?>(null)

    /** Null until [load] has read the file. */
    val ascents: StateFlow<List<Ascent>?> = state.asStateFlow()

    suspend fun load() = lock.withLock {
        if (state.value == null) state.value = withContext(Dispatchers.IO) { read() }
    }

    suspend fun add(ascent: Ascent) = update { it + ascent }

    suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    /** Adds the ascents that are not here yet and returns how many were new. */
    suspend fun merge(imported: List<Ascent>): Int {
        var added = 0
        update { current ->
            val ids = current.mapTo(mutableSetOf()) { it.id }
            val days = current.mapTo(mutableSetOf()) { it.summitId to it.date }
            val new = imported.filter { ids.add(it.id) && days.add(it.summitId to it.date) }
            added = new.size
            current + new
        }
        return added
    }

    private suspend fun update(change: (List<Ascent>) -> List<Ascent>) = lock.withLock {
        withContext(Dispatchers.IO) {
            val next = change(state.value ?: read())
            val out = file.startWrite()
            try {
                out.write(encodeAscents(next).toByteArray())
                file.finishWrite(out)
            } catch (e: Exception) {
                file.failWrite(out)
                throw e
            }
            state.value = next
        }
    }

    private fun read(): List<Ascent> {
        if (!file.baseFile.exists()) return emptyList()
        val text = file.readFully().decodeToString()
        return try {
            decodeAscents(text)
        } catch (e: IllegalArgumentException) { // SerializationException is one too
            // Never overwrite data we cannot read: keep a copy before starting empty.
            file.baseFile.copyTo(File(file.baseFile.parentFile, "ascents-unreadable-${System.currentTimeMillis()}.json"))
            emptyList()
        }
    }
}
