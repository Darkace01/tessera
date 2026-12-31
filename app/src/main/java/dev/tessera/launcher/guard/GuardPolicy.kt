package dev.tessera.launcher.guard

import dev.tessera.launcher.data.LauncherState
import dev.tessera.launcher.data.allowedIn

enum class Verdict { Allow, OutsideFocus, LimitReached, NeedsUnlock, Pause }

object GuardPolicy {
    fun decide(
        packageName: String,
        state: LauncherState,
        usedMillis: Long,
        extraMinutes: Int,
        unlocked: Boolean,
        exempt: Set<String>,
        now: Long,
        waited: Boolean = false,
    ): Verdict {
        val limit = state.limits[packageName]
        return when {
            packageName !in exempt && state.focus.isActive(now) && packageName !in state.allowedIn(state.focus.modeAt(now)) -> Verdict.OutsideFocus
            packageName !in exempt && limit != null && usedMillis >= (limit + extraMinutes) * 60_000L -> Verdict.LimitReached
            packageName in state.lockedPackages && !unlocked -> Verdict.NeedsUnlock
            packageName !in exempt && packageName in state.pauses && !waited -> Verdict.Pause
            else -> Verdict.Allow
        }
    }
}
