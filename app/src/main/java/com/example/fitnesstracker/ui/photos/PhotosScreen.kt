package com.example.fitnesstracker.ui.photos

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.gym.GymHeader
import com.example.fitnesstracker.ui.gym.GymPage

/** Fotos-Tab. Unterseiten: home, photo:<id>, measure:<key>:<photoId>. */
@Composable
fun PhotosScreen(viewModel: PhotoViewModel) {
    var route by rememberSaveable { mutableStateOf("home") }

    BackHandler(enabled = route != "home") {
        // Aus dem Verlauf eines Maßes zurück zum Foto, sonst zur Übersicht
        route = if (route.startsWith("measure:")) "photo:${route.substringAfterLast(":")}" else "home"
    }

    // Startseite oder Erinnerung wollen zur Übersicht, auch wenn noch ein Foto offen ist
    val requested by PhotoNavigation.requested.collectAsStateWithLifecycle()
    LaunchedEffect(requested) {
        if (requested) {
            route = "home"
            PhotoNavigation.consume()
        }
    }

    when {
        route.startsWith("photo:") ->
            PhotoDetailScreen(
                viewModel = viewModel,
                photoId = route.removePrefix("photo:").toLongOrNull() ?: 0L,
                onBack = { route = "home" },
                onSelect = { id -> route = "photo:$id" },
                onOpenHistory = { key -> route = "measure:$key:${route.removePrefix("photo:")}" }
            )

        // Verlauf eines Körpermaßes oder des Gewichts
        route.startsWith("measure:") -> {
            val parts = route.removePrefix("measure:").split(":")
            MeasurementHistoryScreen(
                viewModel = viewModel,
                metricKey = parts.getOrNull(0).orEmpty(),
                onBack = { route = "photo:${parts.getOrNull(1).orEmpty()}" }
            )
        }

        else -> GymPage {
            GymHeader(title = tr("Fotos", "Photos"))
            Spacer(modifier = Modifier.height(16.dp))
            PhotosTab(viewModel = viewModel, onOpen = { route = "photo:$it" })
        }
    }
}
