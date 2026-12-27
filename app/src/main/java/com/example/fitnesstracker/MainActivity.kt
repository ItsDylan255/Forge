
package com.example.fitnesstracker

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsWalk
import androidx.compose.material.icons.filled.FitnessCenter
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonitorWeight
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material3.Icon
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.fitnesstracker.i18n.L10n
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.theme.FitnessTrackerTheme
import com.example.fitnesstracker.ui.theme.ForgeColors
import androidx.activity.SystemBarStyle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.fitnesstracker.domain.food.FoodCalculator
import com.example.fitnesstracker.domain.food.FoodFormat
import com.example.fitnesstracker.domain.food.toData
import com.example.fitnesstracker.ui.calories.CalorieViewModel
import java.time.LocalDate
import com.example.fitnesstracker.service.LiveSync
import com.example.fitnesstracker.service.PhotoReminderScheduler
import com.example.fitnesstracker.ui.photos.PhotoNavigation
import com.example.fitnesstracker.ui.photos.PhotoViewModel
import com.example.fitnesstracker.ui.photos.PhotosScreen
import com.example.fitnesstracker.service.StepTracking
import com.example.fitnesstracker.service.WeightReminderScheduler
import com.example.fitnesstracker.ui.food.FoodScreen
import com.example.fitnesstracker.ui.home.HomeScreen
import com.example.fitnesstracker.ui.settings.SettingsScreen
import com.example.fitnesstracker.ui.food.FoodViewModel
import com.example.fitnesstracker.ui.gym.GymScreen
import com.example.fitnesstracker.ui.gym.GymViewModel
import com.example.fitnesstracker.ui.steps.StepsScreen
import com.example.fitnesstracker.ui.steps.StepsViewModel
import com.example.fitnesstracker.ui.weight.WeightScreen
import com.example.fitnesstracker.ui.weight.WeightViewModel

// Farben kommen zentral aus ui/theme/Theme.kt (ForgeColors)
private val AppBackground = ForgeColors.Background
private val CardBackground = ForgeColors.Card
private val AccentColor = ForgeColors.Accent
private val SecondaryText = ForgeColors.SecondaryText

private data class AppDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

private val destinations: List<AppDestination>
    get() = listOf(
        AppDestination("home", "Home", Icons.Filled.Home),
        AppDestination("gym", "Gym", Icons.Filled.FitnessCenter),
        AppDestination("food", tr("Essen", "Food"), Icons.Filled.Restaurant),
        AppDestination("steps", tr("Schritte", "Steps"), Icons.AutoMirrored.Filled.DirectionsWalk),
        AppDestination("weight", tr("Gewicht", "Weight"), Icons.Filled.MonitorWeight),
        AppDestination("photos", tr("Fotos", "Photos"), Icons.Filled.PhotoCamera)
    )

class MainActivity : ComponentActivity() {

    // Ziel, das eine Benachrichtigung öffnen soll (zum Beispiel "weight")
    private var openRoute by mutableStateOf<String?>(null)

    // Gewählte Sprache auch für Android-Dialoge (Datum, Uhrzeit) übernehmen
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(L10n.wrap(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Nach einer Drehung nicht noch einmal zum Ziel der Benachrichtigung springen
        if (savedInstanceState == null) {
            openRoute = intent?.getStringExtra(EXTRA_OPEN_ROUTE)
        }
        // App ist immer dunkel: Statusleiste/Navigationsleiste mit hellen Icons
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )

        // Gewicht-Erinnerung (falls eingeschaltet) für den nächsten Termin planen
        WeightReminderScheduler.schedule(applicationContext)
        PhotoReminderScheduler.schedule(applicationContext)

        setContent {
            FitnessTrackerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = AppBackground
                ) {
                    FitnessTrackerApp(
                        openRoute = openRoute,
                        onRouteHandled = { openRoute = null }
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Schritt-Dienst starten (oder stoppen, falls abgeschaltet). Auch nach dem Erteilen der Berechtigung.
        StepTracking.start(applicationContext)
        // Trainings-Benachrichtigung und Uhr auf dem neuesten Stand halten
        LiveSync.start(applicationContext)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openRoute = intent.getStringExtra(EXTRA_OPEN_ROUTE)
    }

    companion object {
        const val EXTRA_OPEN_ROUTE = "open_route"

        /** Öffnet den Fotos-Tab mit der Übersicht. */
        const val ROUTE_PHOTOS = "gym_photos"
    }
}

@Composable
fun FitnessTrackerApp(
    openRoute: String? = null,
    onRouteHandled: () -> Unit = {}
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    // Gleiche Navigation wie die Leiste unten, auch für die Karten auf der Startseite
    val navigateTo: (String) -> Unit = { requested ->
        val route = if (requested == MainActivity.ROUTE_PHOTOS) {
            PhotoNavigation.request()
            "photos"
        } else {
            requested
        }
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Eine Benachrichtigung kann direkt einen Tab öffnen
    LaunchedEffect(openRoute) {
        openRoute?.let { route ->
            navigateTo(route)
            onRouteHandled()
        }
    }

    Scaffold(
        containerColor = AppBackground,
        bottomBar = {
            FloatingNavBar(
                currentRoute = currentRoute,
                onSelect = { route ->
                    navController.navigate(route) {
                        popUpTo(navController.graph.findStartDestination().id) {
                            saveState = true
                        }
                        launchSingleTop = true
                        restoreState = true
                    }
                }
            )
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = "home",
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable("home") {
                HomeScreen(
                    onNavigate = navigateTo,
                    onOpenSettings = { navController.navigate("settings") }
                )
            }

            composable("gym") {
                val gymViewModel: GymViewModel = viewModel()

                GymScreen(
                    viewModel = gymViewModel
                )
            }

            composable("food") {
                val foodViewModel: FoodViewModel = viewModel()

                FoodScreen(
                    viewModel = foodViewModel,
                    onOpenSettings = { navController.navigate("settings") }
                )
            }

            composable("settings") {
                SettingsScreen(onBack = { navController.popBackStack() })
            }

            composable("steps") {
                val stepsViewModel: StepsViewModel = viewModel()

                StepsScreen(
                    viewModel = stepsViewModel
                )
            }

            composable("weight") {
                val weightViewModel: WeightViewModel = viewModel()

                WeightScreen(
                    viewModel = weightViewModel
                )
            }

            composable("photos") {
                val photoViewModel: PhotoViewModel = viewModel()

                PhotosScreen(
                    viewModel = photoViewModel
                )
            }
        }
    }
}

/**
 * Schwebende Navigationsleiste: der aktive Tab als heller Pill mit Symbol und Namen,
 * die anderen nur als Symbol. Sie teilen sich den übrigen Platz, damit alle Tabs auf jedes Handy passen.
 */
@Composable
private fun FloatingNavBar(currentRoute: String?, onSelect: (String) -> Unit) {
    Surface(
        modifier = Modifier
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp, top = 4.dp)
            .fillMaxWidth()
            .height(64.dp),
        shape = RoundedCornerShape(32.dp),
        color = CardBackground,
        border = BorderStroke(1.dp, ForgeColors.Outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEach { destination ->
                val selected = currentRoute == destination.route
                val shape = RoundedCornerShape(24.dp)
                Row(
                    modifier = Modifier
                        .then(if (selected) Modifier else Modifier.weight(1f))
                        .height(48.dp)
                        .clip(shape)
                        .background(if (selected) AccentColor else Color.Transparent)
                        .selectable(selected = selected, role = Role.Tab, onClick = { onSelect(destination.route) })
                        .animateContentSize()
                        .padding(horizontal = if (selected) 16.dp else 0.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    Icon(
                        imageVector = destination.icon,
                        contentDescription = if (selected) null else destination.label,
                        tint = if (selected) AppBackground else SecondaryText,
                        modifier = Modifier.size(22.dp)
                    )
                    if (selected) {
                        Text(
                            text = destination.label,
                            color = AppBackground,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlaceholderScreen(
    title: String,
    description: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = title,
            color = Color.White,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = description,
            color = SecondaryText,
            style = MaterialTheme.typography.bodyLarge
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = CardBackground
        ) {
            Text(
                text = tr("Dieser Bereich wird als Nächstes eingerichtet.", "This section is coming next."),
                color = AccentColor,
                modifier = Modifier.padding(18.dp)
            )
        }
    }
}