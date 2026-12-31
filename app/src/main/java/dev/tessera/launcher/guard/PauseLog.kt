package dev.tessera.launcher.guard

import java.util.concurrent.ConcurrentHashMap

class PauseLog(private val grace: Long = 5 * 60_000L) {
    private val passed = ConcurrentHashMap<String, Long>()

    fun pass(packageName: String, now: Long) {
        passed[packageName] = now
    }

    fun forget(packageName: String) {
        passed.remove(packageName)
    }

    fun stay(packageName: String, now: Long) {
        passed.computeIfPresent(packageName) { _, _ -> now }
    }

    fun holds(packageName: String, now: Long): Boolean = passed[packageName]?.let { now - it in 0 until grace } == true
}
