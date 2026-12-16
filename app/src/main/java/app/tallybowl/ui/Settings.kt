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

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import android.widget.Toast

@Composable
private fun SelectionChips(options: List<String>, selected: Set<String>, choose: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val checked = option in selected
            FilterChip(checked, { choose(option) }, label = { Text(option) }, shape = CircleShape,
                leadingIcon = if (checked) { { Symbol(Glyph.CHECK, 15) } } else null,
                colors = FilterChipDefaults.filterChipColors(selectedContainerColor = colors.secondaryContainer,
                    selectedLabelColor = colors.primary, selectedLeadingIconColor = colors.primary))
        }
    }
}

@Composable
private fun Preference(label: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!value) }.heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 15.sp)
        Switch(value, onChange)
    }
}

@Composable
fun Settings(s: Session, close: () -> Unit) {
    val first = s.journal.profile == null
    val initial = s.journal.profile ?: Profile()
    var customize by rememberSaveable { mutableStateOf(!first) }
    var goal by rememberSaveable { mutableStateOf(initial.goal) }
    var diet by rememberSaveable { mutableStateOf(initial.diet) }
    var minutes by rememberSaveable { mutableIntStateOf(initial.minutes) }
    var blocked by rememberSaveable { mutableStateOf(initial.blocked) }
    var avoid by rememberSaveable { mutableStateOf(initial.avoid) }
    var pounds by rememberSaveable { mutableStateOf(initial.pounds) }
    var hideWeight by rememberSaveable { mutableStateOf(initial.hideWeight) }
    var hideCalories by rememberSaveable { mutableStateOf(initial.hideCalories) }
    var target by rememberSaveable { mutableStateOf(initial.target?.toString().orEmpty()) }
    var age by rememberSaveable { mutableStateOf(initial.age?.toString().orEmpty()) }
    var height by rememberSaveable { mutableStateOf(initial.heightCm?.let { portion(it) }.orEmpty()) }
    var bodyWeight by rememberSaveable {
        mutableStateOf((s.journal.latest()?.kg ?: initial.referenceKg)?.let { weight(initial.displayWeight(it)) }.orEmpty())
    }
    var equation by rememberSaveable { mutableStateOf(initial.equation) }
    var level by rememberSaveable { mutableStateOf(initial.activity) }
    var estimate by rememberSaveable { mutableStateOf(false) }
    var eligible by rememberSaveable { mutableStateOf(false) }
    val kg = bodyWeight.toDoubleOrNull()?.let { if (pounds) it / LB_PER_KG else it }
    val cm = height.toDoubleOrNull()
    val years = age.toIntOrNull()
    val daily = if (goal == Goal.TRACK) null else target.toIntOrNull()
    val validTarget = goal == Goal.TRACK || target.isEmpty() || daily != null && daily in 1..20000
    val excluded = blocked.split(',').filter { it.isNotEmpty() }.toSet()
    val edited = initial.copy(goal = goal, target = daily, diet = diet, minutes = minutes,
        blocked = blocked, avoid = avoid, pounds = pounds, hideWeight = hideWeight, hideCalories = hideCalories)
    val count = catalog.count { it.matches(edited) }
    val context = LocalContext.current
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) s.vm.export(uri) { ok ->
            Toast.makeText(context, if (ok) "Diary exported" else "Could not write this file", Toast.LENGTH_LONG).show()
        }
    }
    var exportAlert by rememberSaveable { mutableStateOf(false) }
    if (exportAlert) AlertDialog(onDismissRequest = { exportAlert = false },
        title = { Heading("Export diary?", 24) },
        text = { Text("This CSV will contain your food and weight history. Choose a private location. Copies outside Tallybowl will remain there if you erase the app.") },
        confirmButton = { TextButton({ exportAlert = false; picker.launch("Tallybowl-${LocalDate.now()}.csv") }) { Text("Choose location") } },
        dismissButton = { TextButton({ exportAlert = false }) { Text("Cancel") } })
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 570.dp).fillMaxWidth().verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (first) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                    BowlMark()
                    Heading("Tallybowl", 27)
                }
                if (!customize) {
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(colors.tertiaryContainer).height(155.dp)) {
                        Dish(0, Modifier.align(Alignment.CenterStart).offset((-25).dp, 30.dp).size(140.dp))
                        Dish(4, Modifier.align(Alignment.CenterEnd).offset(24.dp, 18.dp).size(145.dp))
                        Dish(3, Modifier.align(Alignment.TopCenter).offset(y = (-22).dp).size(150.dp))
                    }
                    Heading("What’s on your plate?", 31)
                    Detail("Get a daily menu, swap dishes and log what you eat. Your diary stays on this phone.")
                } else Heading("Make it yours", 28)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Heading("Plan settings", 28, Modifier.weight(1f))
                    RoundAction("Close settings", Glyph.CLOSE, true, onClick = close)
                }
            }
            Eyebrow("Food preferences")
            SelectionChips(Diet.entries.map { it.label }, setOf(diet.label)) { label ->
                diet = Diet.entries.first { it.label == label }
            }
            Detail(when (diet) {
                Diet.ANY -> "Includes chicken, eggs and vegetarian dishes."
                Diet.VEG -> "Includes dairy. Excludes meat and eggs."
                Diet.PLANT -> "Uses plant ingredients. Check packaged foods for animal ingredients."
            })
            if (!customize) {
                Primary("Start tracking", Modifier.fillMaxWidth(), Glyph.ARROW) {
                    s.vm.save(edited.copy(goal = Goal.TRACK, target = null))
                }
                Secondary("Goals, allergies & preferences", Modifier.fillMaxWidth()) { customize = true }
                Detail("Tracking starts without a calorie target. Review any allergies before choosing meals. Nutrition values are estimates.")
                return@Column
            }
            Text("Exclude ingredients", fontWeight = FontWeight.SemiBold)
            SelectionChips(allergenOptions, excluded) { key ->
                blocked = (if (key in excluded) excluded - key else excluded + key).joinToString(",")
            }
            Field("Other ingredients to avoid", avoid) { avoid = it }
            Detail("Separate ingredient names with commas. Names match the words listed in each recipe. Check labels, ingredients and cross-contact yourself, especially for allergies.")
            Text("Maximum prep time", fontWeight = FontWeight.SemiBold)
            val durations = listOf(10, 15, 20, 30)
            Choices(durations.map { "$it min" }, durations.indexOf(minutes)) { minutes = durations[it] }
            Note("$count matching recipes. " + if (first) "A slot can be empty when no recipe fits." else "Changing food filters or your target updates pending meals today and tomorrow. Incompatible pins will be removed. Your log stays intact.")
            HorizontalDivider()
            Eyebrow("Your goal")
            SelectionChips(Goal.entries.map { it.label }, setOf(goal.label)) { label ->
                val next = Goal.entries.first { it.label == label }
                if (next != goal) {
                    target = if (initial.goal == next) initial.target?.toString().orEmpty() else ""
                    estimate = false
                    goal = next
                }
            }
            Text("Weight units", fontWeight = FontWeight.SemiBold)
            Choices(listOf("Kilograms", "Pounds"), if (pounds) 1 else 0) {
                val toLb = it == 1
                if (pounds != toLb) bodyWeight = kg?.let { v -> weight(if (toLb) v * LB_PER_KG else v) }.orEmpty()
                pounds = toLb
            }
            if (goal != Goal.TRACK) {
                Field("Daily target in kcal (optional)", target, numeric = true) { target = it }
                if (!validTarget) Detail("Enter a positive whole number up to 20,000 or leave blank.", color = colors.error)
                if (goal == Goal.MAINTAIN) {
                    Secondary(if (estimate) "Close calculator" else "Estimate maintenance", Modifier.fillMaxWidth()) { estimate = !estimate }
                } else {
                    Detail("If you have a target agreed with a health professional, enter it above. Otherwise leave it blank to keep tracking without a target.")
                }
            } else Detail("Use the diary and meal suggestions without a calorie goal.")
            if (estimate && goal == Goal.MAINTAIN) {
                Note("This optional estimate uses Health Canada’s adult energy equations. Skip it during pregnancy, breastfeeding, eating-disorder recovery or care involving a prescribed diet. Ask a qualified professional for individual advice.")
                Preference("I’m 19 or older and this estimate applies to me", eligible) { eligible = it }
                if (eligible) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Field("Age (years)", age, Modifier.weight(1f), true) { age = it }
                        Field("Height (cm)", height, Modifier.weight(1f), true) { height = it }
                    }
                    Field("Weight (${edited.weightUnit()})", bodyWeight, numeric = true) { bodyWeight = it }
                    Detail("Choose the sex input for the equation. It changes the formula coefficients.")
                    SelectionChips(Equation.entries.map { it.label }, setOfNotNull(equation?.label)) { label ->
                        equation = Equation.entries.first { it.label == label }
                    }
                    Text("Daily activity", fontWeight = FontWeight.SemiBold)
                    SelectionChips(ActivityLevel.entries.map { it.label }, setOfNotNull(level?.label)) { label ->
                        level = ActivityLevel.entries.first { it.label == label }
                    }
                    level?.let { Detail(it.hint) }
                    if (years != null && years in 19..120 && cm != null && cm in 80.0..250.0 &&
                        kg != null && kg in 25.0..400.0 && level != null && equation != null) {
                        val result = maintenance(years, cm, kg, equation!!, level!!).roundToInt()
                        if (result > 0) {
                            Note("Estimated maintenance · ${number(result.toDouble())} kcal per day. Individual needs vary. Weigh-ins never change this automatically.")
                            Secondary(if (target == result.toString()) "Estimate selected" else "Use $result kcal", Modifier.fillMaxWidth()) { target = result.toString() }
                            if (first) Detail("Saving with the calculator open also records this weight as today’s first measurement.")
                        }
                    } else Detail("Enter age (19–120), height (80–250 cm), weight (25–400 kg or equivalent) and choose both inputs for an estimate.")
                }
            }
            HorizontalDivider()
            Preference("Hide calories", hideCalories) { hideCalories = it }
            Preference("Hide weight", hideWeight) { hideWeight = it }
            Primary(if (first) "Create my plan" else "Save settings", Modifier.fillMaxWidth(), enabled = validTarget) {
                val includeInputs = estimate && eligible && goal == Goal.MAINTAIN &&
                    years != null && years in 19..120 && cm != null && cm in 80.0..250.0 &&
                    kg != null && kg in 25.0..400.0 && equation != null && level != null
                val profile = if (includeInputs) edited.copy(age = years, heightCm = cm, referenceKg = kg,
                    activity = level, equation = equation) else edited
                s.vm.save(profile, kg.takeIf { first && includeInputs })
                close()
            }
            if (first) {
                TextButton({ customize = false }) { Text("Back to quick start") }
            } else {
                HorizontalDivider()
                Heading("Your data", 21)
                Detail("Your diary is stored locally with Android backup disabled. Uninstalling the app removes its data. Export a copy to keep it.")
                Secondary("Export diary as CSV", Modifier.fillMaxWidth()) { exportAlert = true }
                TextButton({ s.show(Panel(DialogType.DELETE, s.today)) }, Modifier.fillMaxWidth()) {
                    Text("Delete all data", color = colors.error)
                }
            }
            Detail("Food estimates use USDA FoodData Central SR Legacy and the Amul High Protein Paneer label. Prep times assume cooked grains and beans where specified. Tallybowl is a wellness diary. It does not diagnose or treat medical conditions.")
        }
    }
}
