package dev.tessera.launcher.search

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class ContactHit(val id: Long, val name: String, val lookup: Uri, val number: String?)

class ContactsSource(private val context: Context) {
    fun allowed() = context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    suspend fun search(query: String, limit: Int = 4): List<ContactHit> = withContext(Dispatchers.IO) {
        if (query.length < 2 || !allowed()) return@withContext emptyList()
        runCatching {
            val hits = ArrayList<ContactHit>()
            val uri = Uri.withAppendedPath(ContactsContract.Contacts.CONTENT_FILTER_URI, Uri.encode(query))
            val columns = arrayOf(
                ContactsContract.Contacts._ID,
                ContactsContract.Contacts.LOOKUP_KEY,
                ContactsContract.Contacts.DISPLAY_NAME_PRIMARY,
                ContactsContract.Contacts.HAS_PHONE_NUMBER,
            )
            context.contentResolver.query(uri, columns, null, null, "${ContactsContract.Contacts.STARRED} DESC")?.use { c ->
                while (c.moveToNext() && hits.size < limit) {
                    val id = c.getLong(0)
                    val name = c.getString(2) ?: continue
                    val number = if (c.getInt(3) > 0) primaryNumber(id) else null
                    hits += ContactHit(id, name, ContactsContract.Contacts.getLookupUri(id, c.getString(1)), number)
                }
            }
            hits
        }.getOrDefault(emptyList())
    }

    private fun primaryNumber(id: Long): String? = context.contentResolver.query(
        ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
        arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
        "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
        arrayOf(id.toString()),
        "${ContactsContract.Data.IS_SUPER_PRIMARY} DESC",
    )?.use { if (it.moveToFirst()) it.getString(0) else null }
}
