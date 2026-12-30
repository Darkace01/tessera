package dev.tessera.launcher.guard

import dev.tessera.launcher.data.LauncherState

enum class Verdict { Allow, OutsideFocus, LimitReached, NeedsUnlock }

object GuardPolicy {
    fun decide(
        packageName: String,
        state: LauncherState,
        usedMillis: Long,
        extraMinutes: Int,
        unlocked: Boolean,
        exempt: Set<String>,
        now: Long,
    ): Verdict {
        val limit = state.limits[packageName]
        return when {
            packageName !in exempt && state.focus.isActive(now) && packageName !in state.focus.allowed -> Verdict.OutsideFocus
            packageName !in exempt && limit != null && usedMillis >= (limit + extraMinutes) * 60_000L -> Verdict.LimitReached
            packageName in state.lockedPackages && !unlocked -> Verdict.NeedsUnlock
            else -> Verdict.Allow
        }
    }
}
