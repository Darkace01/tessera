package dev.tessera.launcher.usage

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.ZoneId
import android.app.usage.StorageStatsManager
import android.os.storage.StorageManager

data class DayUsage(val date: LocalDate, val millis: Long)

data class AppStats(val opens: Int, val bytes: Long?)

fun countOpens(sequence: List<String>, packageName: String): Int = sequence.indices.count { sequence[it] == packageName && (it == 0 || sequence[it - 1] != packageName) }

class UsageRepository(private val context: Context, private val scope: CoroutineScope) {
    private val manager = context.getSystemService(UsageStatsManager::class.java)
    private val mutable = MutableStateFlow<Map<String, Long>>(emptyMap())

    val today: StateFlow<Map<String, Long>> = mutable

    fun allowed(): Boolean {
        val ops = context.getSystemService(AppOpsManager::class.java)
        val uid = Process.myUid()
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, context.packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, uid, context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun refresh() {
        scope.launch(Dispatchers.IO) { mutable.value = if (allowed()) measure(LocalDate.now()) else emptyMap() }
    }

    suspend fun usedToday(packageName: String): Long = withContext(Dispatchers.IO) {
        if (allowed()) measure(LocalDate.now())[packageName] ?: 0 else 0
    }

    suspend fun week(packageName: String?): List<DayUsage> = withContext(Dispatchers.IO) {
        if (!allowed()) return@withContext emptyList()
        val today = LocalDate.now()
        (6L downTo 0L).map { back ->
            val date = today.minusDays(back)
            val usage = measure(date)
            DayUsage(date, if (packageName == null) usage.values.sum() else usage[packageName] ?: 0)
        }
    }

    suspend fun stats(packageName: String): AppStats? = withContext(Dispatchers.IO) {
        if (!allowed()) return@withContext null
        val now = System.currentTimeMillis()
        val names = ArrayList<String>()
        runCatching {
            val source = manager.queryEvents(now - 7 * 86_400_000L, now)
            val event = UsageEvents.Event()
            while (source.hasNextEvent()) {
                source.getNextEvent(event)
                when (event.eventType) {
                    RESUMED -> names += event.packageName
                    SCREEN_NON_INTERACTIVE, SHUTDOWN -> names += SCREEN_OFF
                }
            }
        }
        val bytes = runCatching {
            context.getSystemService(StorageStatsManager::class.java).queryStatsForPackage(StorageManager.UUID_DEFAULT, packageName, Process.myUserHandle()).run { appBytes + dataBytes }
        }.getOrNull()
        AppStats(countOpens(names, packageName), bytes)
    }

    private fun measure(date: LocalDate): Map<String, Long> {
        val zone = ZoneId.systemDefault()
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = minOf(date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), System.currentTimeMillis())
        val source = runCatching { manager.queryEvents(start, end) }.getOrNull() ?: return emptyMap()
        val events = ArrayList<ForegroundEvent>()
        val event = UsageEvents.Event()
        while (source.hasNextEvent()) {
            source.getNextEvent(event)
            when (event.eventType) {
                RESUMED -> events += ForegroundEvent(event.packageName, event.className.orEmpty(), true, event.timeStamp)
                PAUSED -> events += ForegroundEvent(event.packageName, event.className.orEmpty(), false, event.timeStamp)
                SCREEN_NON_INTERACTIVE, SHUTDOWN -> events += ForegroundEvent(SCREEN_OFF, "", false, event.timeStamp)
            }
        }
        return foregroundTime(events, start, end) - context.packageName
    }

    private companion object {
        const val RESUMED = 1
        const val PAUSED = 2
        const val SCREEN_NON_INTERACTIVE = 16
        const val SHUTDOWN = 26
    }
}
