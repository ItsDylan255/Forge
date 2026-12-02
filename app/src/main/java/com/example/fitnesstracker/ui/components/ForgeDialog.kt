package com.example.fitnesstracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.fitnesstracker.ui.theme.ForgeColors

/**
 * Dialog im Forge-Look: dunkle Karte mit feinem Rand und runden Ecken, fette Überschrift,
 * Knöpfe unten rechts (brechen bei Platzmangel in die nächste Zeile statt mitten im Wort).
 * Gleiche Parameter wie Material3 AlertDialog, damit er überall direkt eingesetzt werden kann.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ForgeAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    containerColor: Color = ForgeColors.Card
) {
    Dialog(
        onDismissRequest = onDismissRequest,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                modifier = modifier.fillMaxWidth(),
                shape = RoundedCornerShape(28.dp),
                color = containerColor,
                border = BorderStroke(1.dp, ForgeColors.Outline)
            ) {
                Column(
                    modifier = Modifier
                        .verticalScroll(rememberScrollState())
                        .padding(start = 24.dp, end = 16.dp, top = 24.dp, bottom = 12.dp)
                ) {
                    icon?.let { Box(Modifier.padding(bottom = 12.dp)) { it() } }
                    title?.let {
                        CompositionLocalProvider(
                            LocalContentColor provides ForgeColors.Accent,
                            LocalTextStyle provides TextStyle(fontSize = 20.sp, fontWeight = FontWeight.Bold, lineHeight = 26.sp)
                        ) {
                            Box(Modifier.padding(end = 8.dp, bottom = 12.dp)) { it() }
                        }
                    }
                    text?.let {
                        CompositionLocalProvider(
                            LocalContentColor provides ForgeColors.SecondaryText,
                            LocalTextStyle provides MaterialTheme.typography.bodyMedium
                        ) {
                            Box(Modifier.padding(end = 8.dp)) { it() }
                        }
                    }
                    FlowRow(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.End)
                    ) {
                        CompositionLocalProvider(LocalTextStyle provides TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold)) {
                            dismissButton?.invoke()
                            confirmButton()
                        }
                    }
                }
            }
        }
    }
}

/**
 * Große, gut lesbare Zahleneingabe (z. B. Gewicht): fette Zahl in der Mitte, Einheit rechts,
 * beim Öffnen fokussiert und markiert, damit man direkt tippen kann.
 */
@Composable
fun BigNumberField(
    value: String,
    onValueChange: (String) -> Unit,
    unit: String,
    modifier: Modifier = Modifier,
    isError: Boolean = false,
    placeholder: String = "0,0"
) {
    var field by remember { mutableStateOf(TextFieldValue(value, TextRange(0, value.length))) }
    if (field.text != value) field = TextFieldValue(value, TextRange(value.length))
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    Surface(
        modifier = modifier.fillMaxWidth().height(72.dp),
        shape = RoundedCornerShape(20.dp),
        color = ForgeColors.CardElevated,
        border = BorderStroke(1.dp, if (isError) ForgeColors.Danger else ForgeColors.Outline)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                if (field.text.isEmpty()) {
                    Text(placeholder, fontSize = 32.sp, fontWeight = FontWeight.Bold, color = ForgeColors.OutlineStrong)
                }
                BasicTextField(
                    value = field,
                    onValueChange = {
                        field = it
                        onValueChange(it.text)
                    },
                    singleLine = true,
                    textStyle = TextStyle(
                        color = ForgeColors.Accent,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    ),
                    cursorBrush = SolidColor(ForgeColors.Blue),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().focusRequester(focus)
                )
            }
            Text(unit, fontSize = 18.sp, color = ForgeColors.SecondaryText)
        }
    }
}
