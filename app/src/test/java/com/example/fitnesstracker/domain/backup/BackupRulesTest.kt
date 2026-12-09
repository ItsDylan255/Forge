package com.example.fitnesstracker.domain.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class BackupRulesTest {

    private val day = BackupRules.DAY_MILLIS

    @Test fun fileNameIsSortableAndRecognized() {
        val name = BackupRules.fileName(LocalDateTime.of(2026, 12, 9, 21, 5, 3))
        assertEquals("forge-backup-2026-12-09_21-05-03.zip", name)
        assertTrue(BackupRules.isBackupName(name))
        assertFalse(BackupRules.isBackupName("forge-backup-kaputt.zip"))
        assertFalse(BackupRules.isBackupName("urlaub.zip"))
        assertFalse(BackupRules.isBackupName(null))
    }

    @Test fun dueWhenNeverBackedUpOrIntervalPassed() {
        val now = 100 * day
        assertTrue(BackupRules.isDue(null, 1, now))
        assertTrue(BackupRules.isDue(now - day, 1, now))
        assertFalse(BackupRules.isDue(now - 2 * 60 * 60 * 1000L, 1, now))
        assertFalse(BackupRules.isDue(now - 3 * day, 7, now))
        assertTrue(BackupRules.isDue(now - 7 * day, 7, now))
    }

    @Test fun dueWithSlackOfOneHour() {
        val now = 100 * day
        assertTrue(BackupRules.isDue(now - day + 30 * 60 * 1000L, 1, now))
    }

    @Test fun dueWhenClockWentBackwards() {
        assertTrue(BackupRules.isDue(200 * day, 1, 100 * day))
    }

    @Test fun deletesOnlyOldestBackupsAndKeepsForeignFiles() {
        val names = listOf(
            "forge-backup-2026-12-01_10-00-00.zip",
            "forge-backup-2026-12-03_10-00-00.zip",
            "forge-backup-2026-12-02_10-00-00.zip",
            "notizen.txt"
        )
        assertEquals(listOf("forge-backup-2026-12-01_10-00-00.zip"), BackupRules.toDelete(names, 2))
        assertEquals(emptyList<String>(), BackupRules.toDelete(names, 10))
    }
}
