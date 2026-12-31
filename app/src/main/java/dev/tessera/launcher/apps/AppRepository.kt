package dev.tessera.launcher.apps

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.content.pm.ShortcutInfo
import android.graphics.Rect
import android.graphics.drawable.Drawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.UserHandle
import android.os.UserManager
import android.provider.MediaStore
import android.provider.Telephony
import android.telecom.TelecomManager
import dev.tessera.launcher.data.AppEntry
import dev.tessera.launcher.data.Categorizer
import dev.tessera.launcher.data.LauncherJson
import dev.tessera.launcher.data.PinnedShortcut
import dev.tessera.launcher.data.appKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import java.io.File

class AppRepository(private val context: Context, private val scope: CoroutineScope) {
    private val launcherApps = context.getSystemService(LauncherApps::class.java)
    private val users = context.getSystemService(UserManager::class.java)
    private val cache = File(context.cacheDir, "apps.json")
    private val serializer = ListSerializer(AppEntry.serializer())
    private val refreshes = MutableSharedFlow<Unit>(1, 0, BufferOverflow.DROP_OLDEST)
    private val mutable = MutableStateFlow<List<AppEntry>>(emptyList())

    val installed: StateFlow<List<AppEntry>> = mutable

    @Volatile
    var fresh = false
        private set

    @Volatile
    var previous: List<AppEntry> = emptyList()
        private set

    fun start(onRemoved: (String) -> Unit, onChanged: (String) -> Unit) {
        val callback = object : LauncherApps.Callback() {
            override fun onPackageRemoved(packageName: String, user: UserHandle) {
                onRemoved("$packageName#${users.getSerialNumberForUser(user)}")
                refresh()
            }

            override fun onPackageAdded(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackageChanged(packageName: String, user: UserHandle) = changed(packageName)
            override fun onPackagesAvailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = names.forEach(::changed)
            override fun onPackagesUnavailable(names: Array<out String>, user: UserHandle, replacing: Boolean) = refresh()
            override fun onPackagesSuspended(names: Array<out String>, user: UserHandle) = refresh()
            override fun onPackagesUnsuspended(names: Array<out String>, user: UserHandle) = refresh()

            private fun changed(packageName: String) {
                onChanged(packageName)
                refresh()
            }
        }
        launcherApps.registerCallback(callback, Handler(Looper.getMainLooper()))
        scope.launch(Dispatchers.IO) {
            val cached = runCatching { LauncherJson.decodeFromString(serializer, cache.readText()) }.getOrNull()
            previous = cached.orEmpty()
            if (!cached.isNullOrEmpty()) mutable.compareAndSet(emptyList(), cached)
            load()
            refreshes.collectLatest {
                delay(300)
                load()
            }
        }
    }

    fun refresh() {
        refreshes.tryEmit(Unit)
    }

    private fun load() {
        val own = Process.myUserHandle()
        val list = users.userProfiles.flatMap { user ->
            val serial = users.getSerialNumberForUser(user)
            runCatching { launcherApps.getActivityList(null, user) }.getOrDefault(emptyList())
                .filter { it.componentName.packageName != context.packageName }
                .map { info ->
                    val label = info.label?.toString()?.trim().orEmpty().ifEmpty { info.componentName.packageName }
                    AppEntry(
                        key = appKey(info.componentName.packageName, info.componentName.className, serial),
                        packageName = info.componentName.packageName,
                        className = info.componentName.className,
                        userSerial = serial,
                        label = label,
                        category = Categorizer.categorize(info.componentName.packageName, label, info.applicationInfo.category),
                        isWork = user != own,
                    )
                }
        }.distinctBy { it.key }.sortedBy { it.label.lowercase() }
        if (list.isEmpty()) return
        val changed = list != mutable.value
        fresh = true
        mutable.value = if (changed) list else list.toList()
        scope.launch(Dispatchers.IO) {
            if (changed || !cache.exists()) runCatching { cache.writeText(LauncherJson.encodeToString(serializer, list)) }
        }
    }

    fun dockDefaults(list: List<AppEntry>): List<String> {
        val manager = context.packageManager
        fun handler(intent: Intent) = manager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo?.packageName
        val packages = listOf(
            context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage,
            Telephony.Sms.getDefaultSmsPackage(context),
            handler(Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com")).addCategory(Intent.CATEGORY_BROWSABLE)),
            handler(Intent(MediaStore.ACTION_IMAGE_CAPTURE)),
        )
        return packages.filterNotNull().distinct().mapNotNull { name -> list.firstOrNull { it.packageName == name && !it.isWork }?.key }
    }

    fun launch(entry: AppEntry, bounds: Rect?, options: Bundle?, host: Activity? = null, quiet: Boolean = false): Boolean {
        val direct = host?.takeIf { entry.user() == Process.myUserHandle() }
        if (direct != null && runCatching { direct.startActivity(openIntent(entry, bounds, quiet), options) }.isSuccess) return true
        return runCatching { launcherApps.startMainActivity(entry.component, entry.user(), bounds, options) }.isSuccess
    }

    private fun openIntent(entry: AppEntry, bounds: Rect?, quiet: Boolean) = Intent(Intent.ACTION_MAIN)
        .addCategory(Intent.CATEGORY_LAUNCHER)
        .setComponent(entry.component)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED or if (quiet) Intent.FLAG_ACTIVITY_NO_ANIMATION else 0)
        .apply { sourceBounds = bounds }

    suspend fun launchPair(host: Activity, first: AppEntry, second: AppEntry): Boolean {
        if (!launch(first, null, null, host)) return false
        delay(PAIR_GAP)
        val beside = openIntent(second, null, false).addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT)
        return runCatching { host.startActivity(beside) }.isSuccess
    }

    fun showInfo(entry: AppEntry) {
        runCatching { launcherApps.startAppDetailsActivity(entry.component, entry.user(), null, null) }
    }

    fun uninstallIntent(entry: AppEntry): Intent =
        Intent(Intent.ACTION_DELETE, Uri.fromParts("package", entry.packageName, null))
            .putExtra(Intent.EXTRA_USER, entry.user())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun shortcuts(entry: AppEntry): List<ShortcutInfo> {
        if (!launcherApps.hasShortcutHostPermission()) return emptyList()
        val query = LauncherApps.ShortcutQuery()
            .setPackage(entry.packageName)
            .setQueryFlags(
                LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
                    LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
            )
        return runCatching { launcherApps.getShortcuts(query, entry.user()) }.getOrNull().orEmpty()
            .filter { it.isEnabled }
            .sortedWith(compareBy({ !it.isDeclaredInManifest }, { it.rank }))
            .take(5)
    }

    fun shortcutIcon(shortcut: ShortcutInfo): Drawable? =
        runCatching { launcherApps.getShortcutIconDrawable(shortcut, context.resources.displayMetrics.densityDpi) }.getOrNull()

    fun launchShortcut(shortcut: ShortcutInfo) {
        runCatching { launcherApps.startShortcut(shortcut, null, null) }
    }

    fun shortcut(pin: PinnedShortcut): ShortcutInfo? {
        if (!launcherApps.hasShortcutHostPermission()) return null
        val query = LauncherApps.ShortcutQuery().setPackage(pin.packageName).setShortcutIds(listOf(pin.id)).setQueryFlags(
            LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED,
        )
        val user = users.getUserForSerialNumber(pin.userSerial) ?: return null
        return runCatching { launcherApps.getShortcuts(query, user) }.getOrNull()?.firstOrNull { it.isEnabled }
    }

    fun keepPinned(packageName: String, userSerial: Long, pins: List<PinnedShortcut>) {
        val user = users.getUserForSerialNumber(userSerial) ?: return
        runCatching { launcherApps.pinShortcuts(packageName, pins.filter { it.packageName == packageName && it.userSerial == userSerial }.map { it.id }, user) }
    }

    fun find(key: String): AppEntry? = mutable.value.firstOrNull { it.key == key }

    fun findByPackage(packageName: String): AppEntry? = mutable.value.firstOrNull { it.packageName == packageName }

    fun activityInfo(entry: AppEntry) = runCatching {
        launcherApps.resolveActivity(Intent().setComponent(entry.component), entry.user())
    }.getOrNull()

    private fun AppEntry.user(): UserHandle = users.getUserForSerialNumber(userSerial) ?: Process.myUserHandle()

    private val AppEntry.component get() = ComponentName(packageName, className)

    private companion object {
        const val PAIR_GAP = 600L
    }
}
