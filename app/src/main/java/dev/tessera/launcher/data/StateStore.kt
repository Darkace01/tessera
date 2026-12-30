package dev.tessera.launcher.data

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStoreFactory
import androidx.datastore.core.Serializer
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.InputStream
import java.io.OutputStream

val LauncherJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = false
    coerceInputValues = true
}

object LauncherStateSerializer : Serializer<LauncherState> {
    override val defaultValue = LauncherState()

    override suspend fun readFrom(input: InputStream): LauncherState = try {
        LauncherJson.decodeFromString(LauncherState.serializer(), input.readBytes().decodeToString())
    } catch (e: SerializationException) {
        throw CorruptionException("Unreadable launcher state", e)
    }

    override suspend fun writeTo(t: LauncherState, output: OutputStream) {
        output.write(LauncherJson.encodeToString(LauncherState.serializer(), t).encodeToByteArray())
    }
}

class StateStore(context: Context, private val scope: CoroutineScope) {
    private val file = File(context.filesDir, "state.json")
    private val snapshot = File(context.filesDir, "state.last-good.json")

    private val store = DataStoreFactory.create(
        serializer = LauncherStateSerializer,
        corruptionHandler = ReplaceFileCorruptionHandler { recover() },
        scope = scope,
        produceFile = { file },
    )

    val state: StateFlow<LauncherState?> = store.data.stateIn(scope, SharingStarted.Eagerly, null)

    suspend fun current(): LauncherState = state.filterNotNull().first()

    fun update(change: (LauncherState) -> LauncherState) {
        scope.launch { store.updateData { change(it) } }
    }

    fun forget(profileKey: String) = update { it.forgetPackage(profileKey) }

    suspend fun updateNow(change: (LauncherState) -> LauncherState): LauncherState = store.updateData { change(it) }

    suspend fun saveSnapshot() {
        val text = LauncherJson.encodeToString(LauncherState.serializer(), current())
        val temp = File(snapshot.path + ".tmp")
        temp.writeText(text)
        if (!temp.renameTo(snapshot)) temp.delete()
    }

    private fun recover(): LauncherState = runCatching {
        LauncherJson.decodeFromString(LauncherState.serializer(), snapshot.readText())
    }.getOrDefault(LauncherState())
}
