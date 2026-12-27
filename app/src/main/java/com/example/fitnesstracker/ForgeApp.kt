package com.example.fitnesstracker

import android.app.Application
import com.example.fitnesstracker.data.backup.BackupScheduler
import com.example.fitnesstracker.data.local.ExerciseCatalogSeeder
import com.example.fitnesstracker.i18n.L10n
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Lädt die gewählte Sprache, bevor Activity, Dienste oder Worker Texte erzeugen. */
class ForgeApp : Application() {

    override fun onCreate() {
        super.onCreate()
        L10n.init(this)
        // Automatisches Backup (falls eingeschaltet) eingeplant halten
        BackupScheduler.schedule(this)
        // Übungen mit 3D-Ansicht eintragen (nur beim ersten Mal)
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch { ExerciseCatalogSeeder.seed(this@ForgeApp) }
    }
}
