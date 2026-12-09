package com.example.fitnesstracker.ui.settings

import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.example.fitnesstracker.data.backup.BackupManager
import com.example.fitnesstracker.data.backup.BackupPreferences
import com.example.fitnesstracker.data.backup.BackupScheduler
import com.example.fitnesstracker.i18n.L10n
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.gym.ConfirmDialog
import com.example.fitnesstracker.ui.weight.ForgeCard
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.launch

/**
 * Automatisches Backup: Datenbank, Fotos und Einstellungen als ZIP in einen selbst gewählten Ordner
 * (Handy-Speicher, SD-Karte oder z. B. Google Drive). Lässt sich vollständig wiederherstellen.
 */
@Composable
internal fun BackupCard() {
    val context = LocalContext.current
    val prefs = remember { BackupPreferences(context) }
    val scope = rememberCoroutineScope()

    var enabled by remember { mutableStateOf(prefs.isEnabled()) }
    var folder by remember { mutableStateOf(prefs.getFolder()) }
    var interval by remember { mutableStateOf(prefs.getIntervalDays()) }
    var lastAt by remember { mutableStateOf(prefs.getLastBackupAt()) }
    var status by remember { mutableStateOf(prefs.getLastError()) }
    var running by remember { mutableStateOf(false) }
    var restoreUri by remember { mutableStateOf<Uri?>(null) }

    fun runBackup(target: Uri) {
        running = true
        status = null
        scope.launch {
            when (val result = BackupManager.backupToFolder(context, target, prefs.getKeepCount())) {
                is BackupManager.Result.Success -> {
                    val now = System.currentTimeMillis()
                    prefs.recordSuccess(now)
                    lastAt = now
                    status = tr("Gesichert: ${result.fileName}", "Saved: ${result.fileName}")
                }
                is BackupManager.Result.Failure -> {
                    prefs.recordError(result.message)
                    status = result.message
                }
            }
            running = false
        }
    }

    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        // Zugriff dauerhaft behalten, damit das Backup auch im Hintergrund schreiben darf
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
        // Alten Ordner freigeben
        folder?.takeIf { it != uri }?.let { old ->
            runCatching {
                context.contentResolver.releasePersistableUriPermission(
                    old, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
        }
        prefs.setFolder(uri)
        folder = uri
        prefs.setEnabled(true)
        enabled = true
        BackupScheduler.schedule(context)
        runBackup(uri) // gleich ein erstes Backup, damit man sieht, dass es klappt
    }

    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) restoreUri = uri
    }

    ForgeCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(tr("Automatisches Backup", "Automatic backup"), style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = tr("Sichert alle Daten, Fotos und Einstellungen als ZIP in einen Ordner deiner Wahl, ", "Saves all data, photos and settings as a ZIP into a folder of your choice, ") +
                                tr("z. B. Google Drive. Die letzten 10 Backups bleiben erhalten.", "e.g. Google Drive. The last 10 backups are kept."),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = enabled && folder != null,
                    onCheckedChange = { on ->
                        if (on && folder == null) {
                            folderPicker.launch(null)
                        } else {
                            prefs.setEnabled(on)
                            enabled = on
                            BackupScheduler.schedule(context)
                        }
                    }
                )
            }

            if (folder != null) {
                Spacer(Modifier.height(12.dp))
                Text(
                    text = tr("Ordner: ", "Folder: ") + folderLabel(folder!!),
                    style = MaterialTheme.typography.bodySmall
                )
                Text(
                    text = lastAt?.let { tr("Letztes Backup: ", "Last backup: ") + formatTime(it) }
                        ?: tr("Noch kein Backup.", "No backup yet."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = interval == 1,
                        onClick = { interval = 1; prefs.setIntervalDays(1) },
                        label = { Text(tr("Täglich", "Daily")) }
                    )
                    FilterChip(
                        selected = interval == 7,
                        onClick = { interval = 7; prefs.setIntervalDays(7) },
                        label = { Text(tr("Wöchentlich", "Weekly")) }
                    )
                }
            }

            status?.let {
                Spacer(Modifier.height(8.dp))
                Text(text = it, style = MaterialTheme.typography.bodySmall)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = { restorePicker.launch(arrayOf("application/zip", "application/octet-stream")) }, enabled = !running) {
                    Text(tr("Wiederherstellen", "Restore"))
                }
                TextButton(onClick = { folderPicker.launch(folder) }, enabled = !running) {
                    Text(if (folder == null) tr("Ordner wählen", "Choose folder") else tr("Ordner ändern", "Change folder"))
                }
                if (folder != null) {
                    TextButton(onClick = { runBackup(folder!!) }, enabled = !running) {
                        Text(if (running) tr("Sichert …", "Saving …") else tr("Jetzt sichern", "Back up now"))
                    }
                }
            }
        }
    }

    restoreUri?.let { uri ->
        ConfirmDialog(
            title = tr("Backup wiederherstellen?", "Restore backup?"),
            message = tr("Alle aktuellen Daten, Fotos und Einstellungen werden durch das Backup ersetzt. ", "All current data, photos and settings will be replaced by the backup. ") +
                    tr("Das lässt sich nicht rückgängig machen. Die App startet danach neu.", "This can't be undone. The app restarts afterwards."),
            confirmLabel = tr("Ersetzen", "Replace"),
            onConfirm = {
                restoreUri = null
                running = true
                status = tr("Stelle wieder her …", "Restoring …")
                scope.launch {
                    // Bei Erfolg startet die App neu und kommt hier nicht mehr an
                    status = BackupManager.restore(context, uri)
                    running = false
                }
            },
            onDismiss = { restoreUri = null }
        )
    }
}

/** Lesbarer Ordnername aus der SAF-Adresse, z. B. "Download/Forge" statt "primary:Download/Forge". */
private fun folderLabel(uri: Uri): String {
    val id = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull() ?: return uri.toString()
    return id.substringAfter(':', id).ifEmpty { id }
}

private fun formatTime(millis: Long): String =
    Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern(tr("dd.MM.yyyy, HH:mm", "dd/MM/yyyy, HH:mm"), L10n.locale))
