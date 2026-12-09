package com.example.fitnesstracker.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.Duration
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.delay

/**
 * Heutiger Tag (Epoch-Day), der sich um Mitternacht und beim Zurückkehren in die App selbst
 * aktualisiert. Ohne das zeigt eine über Nacht offene App morgens noch den alten Tag als „Heute“.
 */
@Composable
fun rememberTodayEpochDay(): Long {
    var today by remember { mutableLongStateOf(LocalDate.now().toEpochDay()) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                today = LocalDate.now().toEpochDay()
                val now = LocalDateTime.now()
                val nextMidnight = now.toLocalDate().plusDays(1).atStartOfDay()
                // Eine Sekunde Puffer, damit wir sicher nach Mitternacht aufwachen
                delay(Duration.between(now, nextMidnight).toMillis() + 1_000L)
            }
        }
    }
    return today
}
