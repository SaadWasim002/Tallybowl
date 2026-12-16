package app.tallybowl.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tallybowl.model.*
import java.time.LocalDate
import kotlin.math.roundToInt

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign

@Composable
fun Trend(history: List<Measurement>, end: Long, days: Int, modifier: Modifier, mini: Boolean = false) {
    val begin = end - days + 1
    val entries = history.filter { it.day in begin..end }
    val raw = entries.associate { it.day to it.kg }
    val smooth = if (mini) emptyMap() else (begin..end).mapNotNull { day ->
        history.meanAt(day)?.let { day to it }
    }.toMap()
    val values = raw.values + smooth.values
    val high = (values.maxOrNull() ?: 1.0) + .2
    val low = (values.minOrNull() ?: 0.0) - .2
    val ink = colors.secondary
    val accent = if (isSystemInDarkTheme()) Apricot else Color(0xFFAA582E)
    val rule = colors.outlineVariant
    Canvas(modifier.semantics { contentDescription = "Weight over $days days, ${entries.size} entries" }) {
        val margin = 6.dp.toPx()
        fun point(day: Long, value: Double) = Offset(
            margin + (day - begin) * (size.width - margin * 2) / (days - 1),
            margin + ((high - value) / (high - low)).toFloat() * (size.height - margin * 2)
        )
        if (!mini) repeat(4) {
            val y = margin + it * (size.height - margin * 2) / 3
            drawLine(rule, Offset(margin, y), Offset(size.width - margin, y), 1.dp.toPx())
        }
        fun series(points: Map<Long, Double>, shade: Color, average: Boolean) {
            val dashed = if (average) PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())) else null
            points.forEach { (date, value) ->
                val current = point(date, value)
                points[date - 1]?.let {
                    drawLine(shade, point(date - 1, it), current, 2.2.dp.toPx(), StrokeCap.Round, dashed)
                }
                if (!average || (date - 1 !in points && date + 1 !in points)) {
                    drawCircle(shade, if (days > 30) 2.dp.toPx() else 3.4.dp.toPx(), current)
                }
            }
        }
        series(raw, ink, false)
        series(smooth, accent, true)
    }
}

@Composable
fun Progress(s: Session) {
    val p = s.profile
    if (p.hideWeight) {
        Heading("Weight is hidden", 23)
        Spacer(Modifier.height(8.dp))
        Detail("You can show your weight history again in plan settings.")
        TextButton(s.settings) { Text("Plan settings") }
        return
    }
    var period by rememberSaveable { mutableIntStateOf(0) }
    val range = listOf(7, 30, 90)[period]
    val history = s.journal.weights
    val last = s.journal.latest()
    val mean = history.meanAt(s.today)
    val start = s.today - range + 1
    val visible = history.filter { it.day in start..s.today }
    if (last == null) {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.tertiaryContainer)
            .padding(24.dp), verticalArrangement = Arrangement.spacedBy(13.dp)) {
            Symbol(Glyph.TREND, 32)
            Heading("Your first weigh-in", 26)
            Detail("Record a weight for today or an earlier date. A seven-day average appears after three measured days.")
            Primary("Log weight", Modifier.fillMaxWidth(), Glyph.PLUS) { s.weigh(s.today) }
        }
        return
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Detail("Latest weight")
            Text(weight(p.displayWeight(last.kg)) + " " + p.weightUnit(), fontSize = 30.sp, lineHeight = 38.sp, letterSpacing = (-1.6).sp)
            Detail(date(last.day, "d MMM"))
        }
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.End) {
            Detail("7-day average")
            Text(mean?.let { weight(p.displayWeight(it)) + " " + p.weightUnit() } ?: "—", fontWeight = FontWeight.SemiBold)
        }
    }
    Spacer(Modifier.height(16.dp))
    Choices(listOf("7 days", "30 days", "90 days"), period) { period = it }
    Spacer(Modifier.height(14.dp))
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.surfaceContainer).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Detail("● Weight (${p.weightUnit()})", color = colors.secondary)
            Detail("– – 7-day mean", color = colors.tertiary)
        }
        if (visible.isEmpty()) Detail("No measurements in this period.")
        else {
            val min = visible.minOf { it.kg }
            val max = visible.maxOf { it.kg }
            Trend(history, s.today, range, Modifier.fillMaxWidth().height(122.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Detail(date(start, "d MMM"))
                Detail(date(s.today, "d MMM"))
            }
            val span = if (min == max) weight(p.displayWeight(min))
                else "${weight(p.displayWeight(min))}–${weight(p.displayWeight(max))}"
            Detail("${visible.size} recorded  ·  $span ${p.weightUnit()}")
        }
    }
    Spacer(Modifier.height(12.dp))
    if (mean == null) Detail("The average needs at least three weigh-ins on different days in the past week.")
    history.compareWeeks(s.today)?.let { week ->
        val delta = p.displayWeight(week.changeKg)
        val amount = weight(kotlin.math.abs(delta))
        val direction = when {
            amount == "0.0" -> "is unchanged from the previous week"
            delta > 0 -> "is $amount ${p.weightUnit()} higher than the previous week"
            else -> "is $amount ${p.weightUnit()} lower than the previous week"
        }
        Note("Your average for the last 7 days $direction. " +
            "Based on ${week.currentCount} weigh-ins this week and ${week.previousCount} last week.")
    }
    Spacer(Modifier.height(12.dp))
    Primary(if (last.day == s.today) "Edit today’s weight" else "Log weight", Modifier.fillMaxWidth(), Glyph.PLUS) { s.weigh(s.today) }
    Spacer(Modifier.height(18.dp))
    Heading("History", 23)
    var limit by rememberSaveable { mutableIntStateOf(10) }
    history.asReversed().take(limit).forEach { entry ->
        Row(Modifier.fillMaxWidth().clickable { s.weigh(entry.day) }.padding(vertical = 15.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Detail(if (entry.day == s.today) "Today" else date(entry.day), Modifier.weight(1f))
            Text(weight(p.displayWeight(entry.kg)) + " " + p.weightUnit(), fontWeight = FontWeight.SemiBold)
            Symbol(Glyph.ARROW, 16)
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
    if (history.size > limit) TextButton({ limit += 10 }) { Text("Show more") }
}

@Composable
fun WeightEditor(s: Session, initial: Long) {
    var day by rememberSaveable { mutableLongStateOf(initial) }
    val previous = s.journal.weights.find { it.day == day }
    val p = s.profile
    var input by rememberSaveable(day) { mutableStateOf(previous?.let { weight(p.displayWeight(it.kg)) }.orEmpty()) }
    val kg = input.toDoubleOrNull()?.let { p.toKg(it) }
    val valid = kg != null && kg in 1.0..700.0
    SheetTitle(if (previous == null) "Log weight" else "Edit weight", s)
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundAction("Earlier date", Glyph.BACK, true) { day-- }
        Text(if (day == s.today) "Today · ${date(day, "d MMM")}" else date(day), Modifier.weight(1f), textAlign = TextAlign.Center)
        if (day < s.today) RoundAction("Later date", Glyph.ARROW, true) { day++ }
        else Spacer(Modifier.size(48.dp))
    }
    Field("Weight (${p.weightUnit()})", input, numeric = true) { input = it }
    if (input.isNotBlank() && !valid) Detail("Check the weight and units.", color = colors.error)
    Detail("One measurement per date. Changes here leave your calorie target alone.")
    Primary("Save weight", Modifier.fillMaxWidth(), enabled = valid) {
        if (kg != null) {
            val keepOriginal = previous?.takeIf { input == weight(p.displayWeight(it.kg)) }
            s.vm.weigh(day, keepOriginal?.kg ?: kg)
            s.show(null)
        }
    }
    if (previous != null) ConfirmRemove("Delete weigh-in") { s.vm.weigh(day, null); s.show(null) }
}
