package dev.tessera.launcher.data

import java.time.LocalDate

enum class BackupPace(val title: String, val days: Long) { Off("Off", 0), Daily("Daily", 1), Weekly("Weekly", 7) }

const val KEPT_BACKUPS = 5
private val autoName = Regex("""tessera-auto-\d{4}-\d{2}-\d{2}\.json""")

fun autoBackupName(day: LocalDate) = "tessera-auto-$day.json"

fun backupDue(pace: BackupPace, last: LocalDate?, today: LocalDate): Boolean =
    pace != BackupPace.Off && (last == null || last.isAfter(today) || !last.plusDays(pace.days).isAfter(today))

fun staleBackups(names: Collection<String>): List<String> = names.filter(autoName::matches).sortedDescending().drop(KEPT_BACKUPS)

fun LauncherState.backupText(): String = LauncherJson.encodeToString(LauncherState.serializer(), withoutDeviceBindings().copy(onboarded = true))
