package com.example.fitnesstracker.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.fitnesstracker.ui.theme.ForgeColors

/** Kreis-Fortschritt (0..1) mit runden Enden, Inhalt in der Mitte. */
@Composable
fun ProgressRing(
    fraction: Float,
    modifier: Modifier = Modifier,
    size: Dp = 84.dp,
    stroke: Dp = 8.dp,
    color: Color = ForgeColors.Blue,
    track: Color = ForgeColors.Outline,
    content: @Composable () -> Unit = {}
) {
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(modifier = Modifier.size(size)) {
            val w = stroke.toPx()
            val inset = w / 2f
            val arcSize = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = Stroke(w))
            val sweep = 360f * fraction.coerceIn(0f, 1f)
            if (sweep > 0f) {
                drawArc(color, -90f, sweep, false, Offset(inset, inset), arcSize, style = Stroke(w, cap = StrokeCap.Round))
            }
        }
        content()
    }
}

/** Schmaler Fortschrittsbalken (0..1). */
@Composable
fun ProgressBar(fraction: Float, modifier: Modifier = Modifier, color: Color = ForgeColors.Blue, height: Dp = 6.dp) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(height / 2))
            .background(ForgeColors.Outline)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(height)
                .clip(RoundedCornerShape(height / 2))
                .background(color)
        )
    }
}

/** Kleine weiche Verlaufslinie ohne Achsen (z. B. Gewicht der letzten Tage). */
@Composable
fun Sparkline(values: List<Double>, modifier: Modifier = Modifier, color: Color = ForgeColors.Blue) {
    Canvas(modifier = modifier) {
        if (values.size < 2) return@Canvas
        val min = values.min()
        val max = values.max()
        val range = (max - min).takeIf { it > 1e-9 } ?: 1.0
        val pad = 4.dp.toPx()
        val stepX = (size.width - 2 * pad) / (values.size - 1)
        val points = values.mapIndexed { i, v ->
            Offset(pad + i * stepX, pad + ((max - v) / range).toFloat() * (size.height - 2 * pad))
        }
        val path = smoothPath(points)
        drawPath(path, color, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        drawCircle(color, 3.5.dp.toPx(), points.last())
    }
}

/** Weiche Linie durch alle Punkte (horizontale Kontrollpunkte, kein Überschwingen in x). */
fun smoothPath(points: List<Offset>): Path = Path().apply {
    if (points.isEmpty()) return@apply
    moveTo(points[0].x, points[0].y)
    for (i in 1 until points.size) {
        val p0 = points[i - 1]
        val p1 = points[i]
        val mid = (p1.x - p0.x) / 2f
        cubicTo(p0.x + mid, p0.y, p1.x - mid, p1.y, p1.x, p1.y)
    }
}

/** Runder, umrandeter Symbol-Knopf (44 dp). */
@Composable
fun RoundIconButton(icon: ImageVector, contentDescription: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = ForgeColors.Card,
        border = BorderStroke(1.dp, ForgeColors.Outline)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = ForgeColors.Accent, modifier = Modifier.size(20.dp))
        }
    }
}

/** Kleine Kennzeichnung, z. B. „Aktiv“. */
@Composable
fun Badge(text: String, modifier: Modifier = Modifier, color: Color = ForgeColors.Blue) {
    Text(
        text = text,
        color = ForgeColors.Background,
        fontSize = 11.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(color)
            .padding(horizontal = 8.dp, vertical = 3.dp)
    )
}

/** Abschnittsüberschrift in Versalien. */
@Composable
fun Eyebrow(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 1.sp,
        color = ForgeColors.SecondaryText,
        modifier = modifier
    )
}

/** Kleine Zahlenkachel: Beschriftung oben, Wert darunter. */
@Composable
fun StatTile(label: String, value: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    Surface(
        onClick = onClick ?: {},
        enabled = onClick != null,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = ForgeColors.Card,
        border = BorderStroke(1.dp, ForgeColors.Outline)
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, fontSize = 11.sp, color = ForgeColors.SecondaryText)
            Text(value, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = ForgeColors.Accent, maxLines = 1, softWrap = false)
        }
    }
}

/** Auswahlleiste in einem Pill (z. B. „Verlauf | Phase“ oder Zeiträume). */
@Composable
fun SegmentedPills(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier, fill: Boolean = false) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(18.dp),
        color = ForgeColors.Card,
        border = BorderStroke(1.dp, ForgeColors.Outline)
    ) {
        Row(modifier = Modifier.padding(3.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            labels.forEachIndexed { index, label ->
                val isSelected = index == selected
                Surface(
                    onClick = { onSelect(index) },
                    shape = RoundedCornerShape(15.dp),
                    color = if (isSelected) Color(0xFF2A2D33) else Color.Transparent,
                    modifier = (if (fill) Modifier.weight(1f) else Modifier).height(32.dp)
                ) {
                    Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = if (fill) 4.dp else 12.dp)) {
                        Text(
                            text = label,
                            fontSize = 13.sp,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (isSelected) ForgeColors.Accent else ForgeColors.SecondaryText,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
