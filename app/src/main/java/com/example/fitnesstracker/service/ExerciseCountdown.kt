package com.example.fitnesstracker.service

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import com.example.fitnesstracker.data.local.WorkoutPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Laufender Countdown eines Satzes auf Zeit. Die Restzeit ergibt sich aus [endsAtMillis]. */
data class ExerciseTimer(
    val exerciseId: Long,
    val endsAtMillis: Long,
    val totalMillis: Long
) {
    fun remainingMillis(now: Long): Long = (endsAtMillis - now).coerceIn(0L, totalMillis)

    /** Bisher gehaltene ganze Sekunden, mindestens 1. */
    fun heldSeconds(now: Long): Int = ((totalMillis - remainingMillis(now)) / 1000L).toInt().coerceAtLeast(1)
}

/**
 * Countdown für Übungen auf Zeit (z. B. 2 Minuten Plank). Gilt für den ganzen Prozess: er läuft beim
 * Wechsel der Übung oder des Tabs und bei gesperrtem Bildschirm weiter und gibt am Ende dasselbe
 * Signal wie eine Pause. Den Prozess hält während eines Trainings der [WorkoutService] am Leben.
 */
object ExerciseCountdown {

    private val handler by lazy { Handler(Looper.getMainLooper()) }
    private var wakeLock: PowerManager.WakeLock? = null

    private val _timer = MutableStateFlow<ExerciseTimer?>(null)

    /** null = gerade kein Countdown. */
    val timer: StateFlow<ExerciseTimer?> = _timer.asStateFlow()

    /** Startet den Countdown (nur vom Hauptthread). Ein bereits laufender wird ersetzt. */
    fun start(context: Context, exerciseId: Long, seconds: Int) {
        stop()
        if (seconds <= 0) return
        val app = context.applicationContext
        val total = seconds * 1000L
        _timer.value = ExerciseTimer(exerciseId, System.currentTimeMillis() + total, total)

        // Hält die CPU bis zum Ende wach, damit das Signal auch bei gesperrtem Handy pünktlich kommt
        wakeLock = app.getSystemService(PowerManager::class.java)
            ?.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "forge:exercise")
            ?.apply {
                setReferenceCounted(false)
                acquire(total + 5_000L)
            }
        handler.postDelayed({
            val prefs = WorkoutPreferences(app)
            RestSignal.play(app, prefs.isSoundEnabled(), prefs.isVibrationEnabled())
            stop()
        }, total)
    }

    /** Beendet den Countdown ohne Signal. */
    fun stop() {
        if (_timer.value == null) return
        handler.removeCallbacksAndMessages(null)
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        _timer.value = null
    }
}
