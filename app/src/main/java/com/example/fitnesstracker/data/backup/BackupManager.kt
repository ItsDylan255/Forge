package com.example.fitnesstracker.data.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import com.example.fitnesstracker.data.local.DatabaseProvider
import com.example.fitnesstracker.domain.backup.BackupRules
import com.example.fitnesstracker.i18n.tr
import java.io.File
import java.io.InputStream
import java.time.LocalDateTime
import java.util.Properties
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Vollständiges Backup als ZIP: Datenbank, Fortschrittsfotos und Einstellungen.
 * Anders als der CSV-Export lässt es sich 1:1 wiederherstellen, auch auf einem neuen Handy.
 */
object BackupManager {

    const val DB_NAME = "fitness_tracker_database"
    private const val MANIFEST = "manifest.properties"
    private const val DB_DIR = "database/"
    private const val PHOTO_DIR = "photos/"
    private const val PREFS_DIR = "prefs/"
    private const val PHOTO_FOLDER = "progress_photos"

    /** Datenbank-Version, die diese App lesen kann (ältere Backups werden beim Öffnen migriert). */
    private val currentDbVersion: Int get() = DatabaseProvider.VERSION

    sealed interface Result {
        data class Success(val fileName: String) : Result
        data class Failure(val message: String) : Result
    }

    // ---------- Sichern ----------

    /** Schreibt ein neues Backup in den gewählten Ordner und räumt alte Backups auf. */
    suspend fun backupToFolder(context: Context, folder: Uri, keep: Int): Result = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        try {
            val dir = DocumentFile.fromTreeUri(app, folder)
            if (dir == null || !dir.canWrite()) {
                return@withContext Result.Failure(tr("Kein Zugriff auf den Backup-Ordner. Bitte neu wählen.", "No access to the backup folder. Please choose it again."))
            }

            val name = BackupRules.fileName(LocalDateTime.now())
            val file = dir.createFile("application/zip", name)
                ?: return@withContext Result.Failure(tr("Backup-Datei konnte nicht angelegt werden.", "Could not create the backup file."))

            try {
                val out = app.contentResolver.openOutputStream(file.uri)
                    ?: throw IllegalStateException(tr("Datei konnte nicht geöffnet werden.", "Could not open the file."))
                out.use { writeZip(app, ZipOutputStream(it)) }
            } catch (e: Exception) {
                file.delete() // keine halben Backups liegen lassen
                throw e
            }

            // Manche Anbieter hängen ".zip" doppelt an – darum über den echten Namen aufräumen
            val existing = dir.listFiles().mapNotNull { it.name }
            BackupRules.toDelete(existing, keep).forEach { old -> dir.findFile(old)?.delete() }

            Result.Success(file.name ?: name)
        } catch (e: Exception) {
            Result.Failure(tr("Backup fehlgeschlagen: ", "Backup failed: ") + (e.message ?: e.javaClass.simpleName))
        }
    }

    private fun writeZip(context: Context, zip: ZipOutputStream) {
        zip.use {
            // Alles aus dem Schreibprotokoll (WAL) in die Hauptdatei übernehmen, damit die Kopie vollständig ist
            val db = DatabaseProvider.getDatabase(context).openHelper.writableDatabase
            db.query("PRAGMA wal_checkpoint(FULL)").use { c -> c.moveToFirst() }

            val manifest = Properties().apply {
                setProperty("app", "Forge")
                setProperty("dbVersion", currentDbVersion.toString())
                setProperty("createdAt", System.currentTimeMillis().toString())
            }
            zip.putNextEntry(ZipEntry(MANIFEST))
            manifest.store(zip, null)
            zip.closeEntry()

            val dbFile = context.getDatabasePath(DB_NAME)
            listOf(dbFile, File(dbFile.path + "-wal")).filter { it.exists() }.forEach { f ->
                addFile(zip, DB_DIR + f.name, f)
            }

            File(context.filesDir, PHOTO_FOLDER).listFiles()?.filter { it.isFile }?.forEach { f ->
                addFile(zip, PHOTO_DIR + f.name, f)
            }

            prefsDir(context).listFiles()
                ?.filter { it.isFile && it.name.endsWith(".xml") && it.name != "${BackupPreferences.NAME}.xml" }
                ?.forEach { f -> addFile(zip, PREFS_DIR + f.name, f) }
        }
    }

    private fun addFile(zip: ZipOutputStream, entryName: String, file: File) {
        zip.putNextEntry(ZipEntry(entryName))
        file.inputStream().use { it.copyTo(zip) }
        zip.closeEntry()
    }

    // ---------- Wiederherstellen ----------

    /**
     * Ersetzt alle Daten durch das Backup. Bei Erfolg wird die App neu gestartet und kehrt nicht zurück.
     * Gibt sonst eine Fehlermeldung zurück; die bisherigen Daten bleiben dann unverändert.
     */
    suspend fun restore(context: Context, source: Uri): String? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        val staging = File(app.cacheDir, "restore").apply { deleteRecursively(); mkdirs() }
        try {
            val input = app.contentResolver.openInputStream(source)
                ?: return@withContext tr("Datei konnte nicht geöffnet werden.", "Could not open the file.")
            input.use { extract(it, staging) }

            // Prüfen, bevor irgendetwas überschrieben wird
            val manifestFile = File(staging, MANIFEST)
            val dbFile = File(staging, DB_DIR + DB_NAME)
            if (!manifestFile.exists() || !dbFile.exists()) {
                return@withContext tr("Das ist kein Forge-Backup.", "This is not a Forge backup.")
            }
            val props = Properties().apply { manifestFile.inputStream().use { load(it) } }
            val version = props.getProperty("dbVersion")?.toIntOrNull()
                ?: return@withContext tr("Das ist kein Forge-Backup.", "This is not a Forge backup.")
            if (version > currentDbVersion) {
                return@withContext tr("Das Backup stammt aus einer neueren App-Version. Bitte zuerst Forge aktualisieren.", "This backup comes from a newer app version. Please update Forge first.")
            }

            // Ab hier wird ersetzt
            DatabaseProvider.close()
            val target = app.getDatabasePath(DB_NAME)
            listOf("", "-wal", "-shm", "-journal").forEach { File(target.path + it).delete() }
            target.parentFile?.mkdirs()
            dbFile.copyTo(target, overwrite = true)
            File(staging, DB_DIR + DB_NAME + "-wal").takeIf { it.exists() }
                ?.copyTo(File(target.path + "-wal"), overwrite = true)

            val photos = File(app.filesDir, PHOTO_FOLDER)
            photos.deleteRecursively()
            photos.mkdirs()
            File(staging, PHOTO_DIR).listFiles()?.forEach { it.copyTo(File(photos, it.name), overwrite = true) }

            val prefs = prefsDir(app).apply { mkdirs() }
            File(staging, PREFS_DIR).listFiles()?.forEach { it.copyTo(File(prefs, it.name), overwrite = true) }

            restartApp(app)
            null
        } catch (e: Exception) {
            tr("Wiederherstellen fehlgeschlagen: ", "Restore failed: ") + (e.message ?: e.javaClass.simpleName)
        } finally {
            staging.deleteRecursively()
        }
    }

    /** Entpackt nur bekannte Einträge mit einfachen Dateinamen (schützt vor "../"-Pfaden). */
    private fun extract(input: InputStream, target: File) {
        ZipInputStream(input).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                val name = entry.name
                val folder = listOf(DB_DIR, PHOTO_DIR, PREFS_DIR).firstOrNull { name.startsWith(it) }
                val fileName = if (folder != null) name.removePrefix(folder) else name
                val allowed = !entry.isDirectory &&
                        (name == MANIFEST || folder != null) &&
                        fileName.isNotEmpty() && !fileName.contains('/') && !fileName.contains('\\') && fileName != ".."
                if (allowed) {
                    val out = File(target, (folder ?: "") + fileName)
                    out.parentFile?.mkdirs()
                    out.outputStream().use { zip.copyTo(it) }
                }
                zip.closeEntry()
            }
        }
    }

    private fun prefsDir(context: Context): File = File(context.applicationInfo.dataDir, "shared_prefs")

    /** Startet die App frisch, damit Datenbank und Einstellungen neu geladen werden. */
    private fun restartApp(context: Context) {
        val intent = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (intent != null) context.startActivity(intent)
        Runtime.getRuntime().exit(0)
    }
}
