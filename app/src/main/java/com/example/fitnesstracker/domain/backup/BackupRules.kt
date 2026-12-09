package com.example.fitnesstracker.domain.backup

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/** Reine Regeln fürs automatische Backup: Dateinamen, wann fällig, welche alten Backups weg dürfen. */
object BackupRules {

    const val PREFIX = "forge-backup-"
    const val SUFFIX = ".zip"
    const val DEFAULT_KEEP = 10
    const val DAY_MILLIS = 24L * 60 * 60 * 1000

    /** Erlaubte Abstände in Tagen (täglich, wöchentlich). */
    val INTERVALS = listOf(1, 7)

    private val NAME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss")
    private val NAME = Regex("""^forge-backup-\d{4}-\d{2}-\d{2}_\d{2}-\d{2}-\d{2}\.zip$""")

    /** "forge-backup-2026-12-09_21-30-00.zip" – sortiert alphabetisch = zeitlich. */
    fun fileName(time: LocalDateTime): String = PREFIX + time.format(NAME_FORMAT) + SUFFIX

    fun isBackupName(name: String?): Boolean = name != null && NAME.matches(name)

    /**
     * Fällig, wenn noch nie gesichert wurde oder der letzte Lauf mindestens [intervalDays] her ist.
     * Eine Stunde Spielraum, weil WorkManager nicht auf die Minute genau startet.
     */
    fun isDue(lastBackupAt: Long?, intervalDays: Int, now: Long): Boolean {
        if (lastBackupAt == null || lastBackupAt <= 0L) return true
        if (now < lastBackupAt) return true // Uhr wurde zurückgestellt
        return now - lastBackupAt >= intervalDays * DAY_MILLIS - 60 * 60 * 1000L
    }

    /** Backups, die gelöscht werden: alle außer den [keep] neuesten. Fremde Dateien bleiben unberührt. */
    fun toDelete(names: List<String>, keep: Int): List<String> =
        names.filter { isBackupName(it) }.sortedDescending().drop(keep.coerceAtLeast(1))
}
