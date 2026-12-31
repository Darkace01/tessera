package dev.tessera.launcher.guard

import android.app.KeyguardManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.provider.Settings
import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.StateStore
import dev.tessera.launcher.usage.UsageRepository
import java.time.LocalDate
import java.util.concurrent.ConcurrentHashMap

class Guard(private val context: Context, private val store: StateStore, private val usage: UsageRepository) {
    private val unlocked: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val extras = ConcurrentHashMap<String, Int>()

    @Volatile
    private var extrasDay = LocalDate.now()

    private val exempt: Set<String> by lazy {
        val dialer = context.packageManager.resolveActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:")), 0)?.activityInfo?.packageName
        setOfNotNull(dialer, context.packageName) + SYSTEM_PARTS + systemLaunchers()
    }

    private fun systemLaunchers(): List<String> =
        context.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            .filter { it.priority >= 0 && it.activityInfo.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM != 0 }
            .map { it.activityInfo.packageName }

    fun canAuthenticate() = context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    fun isUnlocked(packageName: String) = packageName in unlocked

    fun unlock(packageName: String) {
        unlocked += packageName
    }

    fun lockAll() = unlocked.clear()

    fun interesting(packageName: String, state: LauncherState): Boolean =
        packageName in state.lockedPackages || packageName in state.limits || state.focus.isActive(System.currentTimeMillis())

    suspend fun check(packageName: String): Verdict {
        val state = store.current()
        if (!interesting(packageName, state)) return Verdict.Allow
        rollOver()
        val limit = state.limits[packageName]
        val used = if (limit != null) usage.usedToday(packageName) else 0
        return GuardPolicy.decide(
            packageName = packageName,
            state = state,
            usedMillis = used,
            extraMinutes = extras[packageName] ?: 0,
            unlocked = isUnlocked(packageName),
            exempt = exempt,
            now = System.currentTimeMillis(),
        )
    }

    suspend fun remaining(packageName: String): Long? {
        val limit = store.current().limits[packageName] ?: return null
        rollOver()
        return (limit + (extras[packageName] ?: 0)) * 60_000L - usage.usedToday(packageName)
    }

    suspend fun allowMore(packageName: String, minutes: Int) {
        val over = -(remaining(packageName) ?: return)
        extras.merge(packageName, minutes + (over / 60_000).toInt().coerceAtLeast(0), Int::plus)
    }

    private fun rollOver() {
        val today = LocalDate.now()
        if (today != extrasDay) {
            extras.clear()
            extrasDay = today
        }
    }

    fun serviceEnabled(): Boolean {
        val enabled = Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES).orEmpty()
        val component = ComponentName(context, GuardService::class.java)
        return enabled.split(':').any { ComponentName.unflattenFromString(it) == component }
    }

    private companion object {
        val SYSTEM_PARTS = setOf(
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.emergency",
            "com.android.systemui",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.intentresolver",
        )
    }
}
