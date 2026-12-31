package dev.tessera.launcher.guard

import android.accessibilityservice.AccessibilityService
import android.os.Build
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import dev.tessera.launcher.graph
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class GuardService : AccessibilityService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var current: String? = null
    private var watch: Job? = null
    private var refreshed = 0L

    override fun onServiceConnected() {
        instance = this
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val packageName = event.packageName?.toString() ?: return
        if (packageName == "com.android.systemui" || packageName == "android") return
        if (event.className?.startsWith("android.inputmethodservice") == true) return
        current?.let(graph.guard::stillOpen)
        if (packageName == current && watch?.isActive == true) return
        current = packageName
        watch?.cancel()
        refreshUsage()
        if (packageName == this.packageName) return
        watch = scope.launch { enforce(packageName) }
    }

    private fun refreshUsage() {
        val now = SystemClock.elapsedRealtime()
        if (now - refreshed < 5 * 60_000 || (graph.store.state.value?.settings?.goalMinutes ?: 0) == 0) return
        refreshed = now
        graph.usage.refresh()
    }

    private suspend fun enforce(packageName: String) {
        val guard = graph.guard
        while (guard.interesting(packageName, graph.store.current())) {
            val verdict = guard.check(packageName)
            if (verdict != Verdict.Allow) {
                GuardActivity.show(this, packageName, verdict, null)
                return
            }
            val remaining = guard.remaining(packageName) ?: return
            delay(remaining.coerceIn(1_000, 5 * 60_000))
        }
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        if (instance === this) instance = null
        scope.cancel()
        super.onDestroy()
    }

    companion object {
        private var instance: GuardService? = null

        fun lockScreen(): Boolean =
            Build.VERSION.SDK_INT >= 28 && instance?.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN) == true

        fun openShade(): Boolean = instance?.performGlobalAction(GLOBAL_ACTION_NOTIFICATIONS) == true
    }
}
