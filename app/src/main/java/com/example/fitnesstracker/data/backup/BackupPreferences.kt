package com.example.fitnesstracker.data.backup

import android.content.Context
import android.net.Uri
import com.example.fitnesstracker.domain.backup.BackupRules

/** Einstellungen fürs automatische Backup. */
class BackupPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun isEnabled(): Boolean = prefs.getBoolean(KEY_ENABLED, false)
    fun setEnabled(enabled: Boolean) = prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()

    /** Vom Nutzer gewählter Ordner (Storage Access Framework), z. B. auf dem Handy oder in Google Drive. */
    fun getFolder(): Uri? = prefs.getString(KEY_FOLDER, null)?.let(Uri::parse)
    fun setFolder(uri: Uri?) = prefs.edit().putString(KEY_FOLDER, uri?.toString()).apply()

    fun getIntervalDays(): Int = prefs.getInt(KEY_INTERVAL, 1).takeIf { it in BackupRules.INTERVALS } ?: 1
    fun setIntervalDays(days: Int) = prefs.edit().putInt(KEY_INTERVAL, days).apply()

    fun getKeepCount(): Int = prefs.getInt(KEY_KEEP, BackupRules.DEFAULT_KEEP)

    fun getLastBackupAt(): Long? = prefs.getLong(KEY_LAST, 0L).takeIf { it > 0L }
    fun getLastError(): String? = prefs.getString(KEY_ERROR, null)

    fun recordSuccess(at: Long) = prefs.edit().putLong(KEY_LAST, at).remove(KEY_ERROR).apply()
    fun recordError(message: String) = prefs.edit().putString(KEY_ERROR, message).apply()

    companion object {
        /** Wird beim Sichern und Wiederherstellen ausgelassen (gehört zum Gerät, nicht zu den Daten). */
        const val NAME = "backup_prefs"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_FOLDER = "folder"
        private const val KEY_INTERVAL = "interval_days"
        private const val KEY_KEEP = "keep"
        private const val KEY_LAST = "last_backup_at"
        private const val KEY_ERROR = "last_error"
    }
}
