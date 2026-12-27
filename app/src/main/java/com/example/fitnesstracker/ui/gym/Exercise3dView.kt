package com.example.fitnesstracker.ui.gym

import android.content.Context
import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.max
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.talktofit.exerciseplayer.Exercise
import app.talktofit.exerciseplayer.ExerciseLibrary
import app.talktofit.exerciseplayer.ExercisePlayer
import app.talktofit.exerciseplayer.ExerciseTheme
import com.example.fitnesstracker.data.local.ExerciseCatalogSeeder
import com.example.fitnesstracker.domain.gym.Exercise3dTexts
import com.example.fitnesstracker.i18n.tr
import com.example.fitnesstracker.ui.theme.ForgeColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Zugriff auf die mitgelieferten 3D-Übungen. Der Katalog wird erst beim ersten Öffnen gelesen. */
private object Exercise3dSource {
    private var library: ExerciseLibrary? = null
    private var byId: Map<String, Exercise>? = null

    fun library(context: Context): ExerciseLibrary =
        library ?: ExerciseLibrary(context.applicationContext.assets, ExerciseCatalogSeeder.FOLDER).also { library = it }

    suspend fun find(context: Context, id: String): Exercise? {
        val all = byId ?: withContext(Dispatchers.IO) { library(context).exercises().associateBy { it.id } }
            .also { byId = it }
        return all[id]
    }
}

/** Knopf „Ausführung“. Erscheint nur, wenn es eine 3D-Ansicht gibt und das Handy sie zeigen kann (ab Android 12). */
@Composable
internal fun ExecutionButton(name: String, catalogId: String?, modifier: Modifier = Modifier) {
    if (catalogId == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    var open by remember(catalogId) { mutableStateOf(false) }

    Surface(
        onClick = { open = true },
        modifier = modifier,
        shape = CircleShape,
        color = ForgeColors.CardElevated,
        contentColor = ForgeColors.Accent,
        border = BorderStroke(1.dp, ForgeColors.Outline)
    ) {
        Row(
            modifier = Modifier.padding(start = 10.dp, end = 14.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = tr("Ausführung", "How to"),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }

    if (open) Exercise3dDialog(name, catalogId, onDismiss = { open = false })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Exercise3dDialog(name: String, catalogId: String, onDismiss: () -> Unit) {
    val context = LocalContext.current
    var failed by remember { mutableStateOf(false) }
    val exercise by produceState<Exercise?>(null, catalogId) {
        try {
            value = Exercise3dSource.find(context, catalogId)
            if (value == null) failed = true
        } catch (_: java.io.IOException) {
            failed = true
        }
    }

    var playing by remember { mutableStateOf(true) }
    var speed by remember { mutableFloatStateOf(1f) }
    var frame by remember { mutableIntStateOf(0) }
    var seek by remember { mutableStateOf<Int?>(null) }
    var muscle by remember { mutableIntStateOf(0) }
    var mistake by remember { mutableStateOf<Exercise.Mistake?>(null) }
    var wrong by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Surface(modifier = Modifier.fillMaxSize(), color = ForgeColors.Background, contentColor = ForgeColors.Accent) {
            BoxWithConstraints(modifier = Modifier.systemBarsPadding()) {
                val playerHeight = max(280.dp, maxHeight * 0.48f)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = name, style = MaterialTheme.typography.headlineSmall)
                            Text(
                                text = tr("Ziehen zum Drehen", "Drag to turn"),
                                style = MaterialTheme.typography.bodySmall,
                                color = ForgeColors.SecondaryText
                            )
                        }
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.background(ForgeColors.CardElevated, CircleShape)
                        ) { Icon(Icons.Filled.Close, contentDescription = tr("Schließen", "Close")) }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    val shape = RoundedCornerShape(20.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(playerHeight)
                            .clip(shape)
                            .background(ForgeColors.Card)
                            .border(1.dp, ForgeColors.Outline, shape),
                        contentAlignment = Alignment.Center
                    ) {
                        val shown = exercise
                        if (failed) {
                            Text(
                                tr("Die 3D-Ansicht konnte nicht geladen werden.", "The 3D view could not be loaded."),
                                color = ForgeColors.SecondaryText
                            )
                        } else if (shown != null) {
                            ExercisePlayer(
                                exercise = shown,
                                library = Exercise3dSource.library(context),
                                modifier = Modifier.fillMaxSize(),
                                playing = playing,
                                speed = speed,
                                frame = seek,
                                mistake = mistake,
                                wrong = wrong,
                                muscle = muscle,
                                theme = ExerciseTheme.FORGE,
                                onMuscle = { muscle = it },
                                onFrame = { frame = it },
                                onError = { failed = true }
                            )
                        }
                    }

                    val shown = exercise ?: return@Column

                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        shown.muscles.forEachIndexed { index, item ->
                            Chip(
                                label = Exercise3dTexts.muscle(item.name),
                                selected = muscle == index + 1,
                                onClick = {
                                    muscle = if (muscle == index + 1) 0 else index + 1
                                    // Bei einem gewählten Fehler ist die Stelle markiert, nicht der Muskel
                                    mistake = null
                                    wrong = false
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))
                    PlaybackBar(
                        playing = playing,
                        onPlaying = { playing = it; seek = null },
                        frame = frame,
                        lastFrame = shown.frames - 1,
                        onSeek = { playing = false; seek = it },
                        speed = speed,
                        onSpeed = { speed = it }
                    )

                    if (shown.mistakes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(14.dp))
                        FormSwitch(
                            wrong = wrong,
                            onChange = {
                                wrong = it
                                if (it && mistake == null) mistake = shown.mistakes.first()
                            }
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = tr("Häufige Fehler", "Common mistakes"),
                            style = MaterialTheme.typography.bodySmall,
                            color = ForgeColors.SecondaryText
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            shown.mistakes.forEach { item ->
                                Chip(
                                    label = Exercise3dTexts.mistake(item.label),
                                    selected = mistake == item,
                                    onClick = {
                                        // Nochmal antippen = zurück zur ganzen Übung
                                        if (mistake == item) {
                                            mistake = null
                                            wrong = false
                                        } else {
                                            mistake = item
                                            wrong = true
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Umschalter „Richtig / Falsch“. */
@Composable
private fun FormSwitch(wrong: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(ForgeColors.CardElevated)
            .padding(4.dp)
    ) {
        listOf(false, true).forEach { value ->
            val selected = wrong == value
            val color = if (value) ForgeColors.Danger else ForgeColors.Success
            Text(
                text = if (value) tr("Falsch", "Wrong") else tr("Richtig", "Correct"),
                modifier = Modifier
                    .weight(1f)
                    .clip(CircleShape)
                    .background(if (selected) color else Color.Transparent)
                    .clickable(role = Role.Tab) { onChange(value) }
                    .padding(vertical = 10.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ForgeColors.Background else ForgeColors.SecondaryText
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaybackBar(
    playing: Boolean,
    onPlaying: (Boolean) -> Unit,
    frame: Int,
    lastFrame: Int,
    onSeek: (Int) -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(ForgeColors.Card)
            .border(1.dp, ForgeColors.Outline, CircleShape)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = { onPlaying(!playing) },
            modifier = Modifier
                .size(40.dp)
                .background(ForgeColors.Accent, CircleShape)
        ) {
            Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) tr("Pause", "Pause") else tr("Abspielen", "Play"),
                tint = ForgeColors.Background
            )
        }
        Slider(
            value = frame.coerceIn(0, lastFrame).toFloat(),
            onValueChange = { onSeek(it.toInt()) },
            valueRange = 0f..lastFrame.toFloat(),
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
            thumb = {
                Box(
                    modifier = Modifier
                        .size(16.dp)
                        .background(ForgeColors.Blue, CircleShape)
                )
            },
            track = { state ->
                SliderDefaults.Track(
                    sliderState = state,
                    modifier = Modifier.height(4.dp),
                    colors = SliderDefaults.colors(
                        activeTrackColor = ForgeColors.Blue,
                        inactiveTrackColor = ForgeColors.OutlineStrong
                    ),
                    drawStopIndicator = null,
                    thumbTrackGapSize = 0.dp
                )
            }
        )
        // Antippen wechselt: normal, halb, viertel
        Text(
            text = when (speed) {
                1f -> "1×"
                0.5f -> tr("0,5×", "0.5×")
                else -> tr("0,25×", "0.25×")
            },
            modifier = Modifier
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = tr("Tempo ändern", "Change speed")) {
                    onSpeed(when (speed) { 1f -> 0.5f; 0.5f -> 0.25f; else -> 1f })
                }
                .width(56.dp)
                .padding(vertical = 10.dp),
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
private fun Chip(label: String, selected: Boolean, onClick: () -> Unit) {
    val color = if (selected) ForgeColors.Danger else ForgeColors.OutlineStrong
    Text(
        text = label,
        modifier = Modifier
            .clip(CircleShape)
            .border(1.dp, color, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        style = MaterialTheme.typography.labelMedium,
        color = if (selected) ForgeColors.Danger else ForgeColors.Accent
    )
}
