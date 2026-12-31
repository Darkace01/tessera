package dev.tessera.launcher.data

import java.time.Instant
import java.time.ZoneId
import kotlinx.serialization.Serializable

private const val DELIVERY = 5 * 60_000L
private const val SOONEST = 60_000L

@Serializable
data class Digest(val on: Boolean = false, val apps: Set<String> = emptySet(), val times: List<Int> = listOf(12 * 60, 18 * 60)) {
    fun next(now: Long, zone: ZoneId = ZoneId.systemDefault()): Long? {
        val here = Instant.ofEpochMilli(now).atZone(zone)
        return (0L..1L).flatMap { ahead -> times.map { here.toLocalDate().plusDays(ahead).atTime(it / 60, it % 60).atZone(zone).toInstant().toEpochMilli() } }
            .filter { it > now }.minOrNull()
    }

    fun holdUntil(packageName: String, now: Long, promised: Long?, zone: ZoneId = ZoneId.systemDefault()): Long? {
        if (!on || packageName !in apps) return null
        if (promised != null && now >= promised - SOONEST && now < promised + DELIVERY) return null
        return next(now, zone)?.takeIf { it - now >= SOONEST }
    }
}
