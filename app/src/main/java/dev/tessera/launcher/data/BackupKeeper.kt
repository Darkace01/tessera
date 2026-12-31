package dev.tessera.launcher.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.content.edit
import androidx.core.net.toUri
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

data class BackupPlan(val pace: BackupPace = BackupPace.Off, val folder: String? = null, val last: LocalDate? = null, val failed: Boolean = false)

class BackupKeeper(private val context: Context, private val store: StateStore) {
    private val prefs = context.getSharedPreferences("auto_backup", Context.MODE_PRIVATE)
    private val resolver get() = context.contentResolver
    private val lock = Mutex()
    private val mutable = MutableStateFlow(read())

    val plan: StateFlow<BackupPlan> = mutable

    private fun read() = BackupPlan(
        pace = BackupPace.entries.firstOrNull { it.name == prefs.getString(PACE, null) } ?: BackupPace.Off,
        folder = prefs.getString(FOLDER, null),
        last = prefs.getLong(LAST, 0).takeIf { it > 0 }?.let(LocalDate::ofEpochDay),
        failed = prefs.getBoolean(FAILED, false),
    )

    fun setPace(pace: BackupPace) {
        prefs.edit { putString(PACE, pace.name) }
        mutable.value = read()
    }

    fun useFolder(folder: Uri, pace: BackupPace) {
        val access = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
        val old = plan.value.folder?.toUri()?.takeIf { it != folder }
        old?.let { runCatching { resolver.releasePersistableUriPermission(it, access) } }
        runCatching { resolver.takePersistableUriPermission(folder, access) }
        prefs.edit { putString(FOLDER, folder.toString()).putString(PACE, pace.name).remove(LAST).putBoolean(FAILED, false) }
        mutable.value = read()
    }

    suspend fun saveIfDue() = lock.withLock {
        val today = LocalDate.now()
        val plan = plan.value
        val folder = plan.folder?.toUri() ?: return@withLock
        if (!backupDue(plan.pace, plan.last, today)) return@withLock
        val saved = withContext(Dispatchers.IO) { runCatching { save(folder, autoBackupName(today)) }.isSuccess }
        prefs.edit {
            putBoolean(FAILED, !saved)
            if (saved) putLong(LAST, today.toEpochDay())
        }
        mutable.value = read()
    }

    private suspend fun save(folder: Uri, name: String) {
        val text = store.current().backupText()
        val parent = DocumentsContract.buildDocumentUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val files = files(folder)
        val target = files[name] ?: checkNotNull(DocumentsContract.createDocument(resolver, parent, "application/json", name))
        checkNotNull(resolver.openOutputStream(target, "wt")).use { it.write(text.encodeToByteArray()) }
        staleBackups(files.keys + name).forEach { old -> files[old]?.let { runCatching { DocumentsContract.deleteDocument(resolver, it) } } }
    }

    private fun files(folder: Uri): Map<String, Uri> {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(folder, DocumentsContract.getTreeDocumentId(folder))
        val found = HashMap<String, Uri>()
        checkNotNull(resolver.query(children, arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME), null, null, null)).use { rows ->
            while (rows.moveToNext()) found[rows.getString(1) ?: continue] = DocumentsContract.buildDocumentUriUsingTree(folder, rows.getString(0))
        }
        return found
    }

    private companion object {
        const val PACE = "pace"
        const val FOLDER = "folder"
        const val LAST = "last"
        const val FAILED = "failed"
    }
}
