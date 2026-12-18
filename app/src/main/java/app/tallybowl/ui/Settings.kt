package app.tallybowl.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.tallybowl.model.*
import java.time.LocalDate

private enum class SettingsPage(val title: String) {
    INDEX("Settings"), GOAL("Goal & target"), BODY("Personal details"),
    FOOD("Food preferences"), REMINDERS("Reminders"), DATA("Your data"), ABOUT("About Tallybowl")
}

@Composable
internal fun Settings(s: Session, busy: Boolean, active: Boolean, close: () -> Unit) {
    val profile = s.profile
    val currentKg = s.journal.latest()?.kg ?: profile.referenceKg
    val savedFood = remember(profile) { FoodDraft(profile) }
    val savedGoal = remember(profile) { GoalDraft(profile) }
    val savedBody = remember(profile) { BodyDraft.from(profile) }
    var page by rememberSaveable { mutableStateOf(SettingsPage.INDEX) }
    var food by rememberSaveable { mutableStateOf(savedFood) }
    var goal by rememberSaveable { mutableStateOf(savedGoal) }
    var body by rememberSaveable { mutableStateOf(savedBody) }
    var eligible by rememberSaveable { mutableStateOf(false) }
    var unitSheet by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    var reviewFood by rememberSaveable { mutableStateOf(false) }
    var export by rememberSaveable { mutableStateOf(false) }
    var reviewChanges by rememberSaveable { mutableStateOf(false) }
    var revealTargets by rememberSaveable { mutableStateOf(false) }
    var applyUpdatedEstimate by rememberSaveable { mutableStateOf(false) }
    val indexScroll = rememberScrollState()
    val focus = LocalFocusManager.current
    val context = LocalContext.current
    val distance = with(LocalDensity.current) { 24.dp.roundToPx() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { uri ->
        if (uri != null) s.vm.export(uri) { ok ->
            Toast.makeText(context, if (ok) "Diary exported" else "Could not write this file", Toast.LENGTH_LONG).show()
        }
    }

    fun open(next: SettingsPage) {
        if (page != SettingsPage.INDEX || busy) return
        food = savedFood
        goal = savedGoal
        body = savedBody
        eligible = profile.targetSource == TargetSource.ESTIMATED && savedBody.complete(profile.pounds)
        revealTargets = false
        applyUpdatedEstimate = false
        page = next
    }

    val dirty = when (page) {
        SettingsPage.GOAL -> goal != savedGoal || (goal.estimates && body != savedBody)
        SettingsPage.BODY -> body != savedBody
        SettingsPage.FOOD -> food != savedFood
        else -> false
    }
    fun leaveEditor() {
        focus.clearFocus()
        reviewChanges = false
        page = SettingsPage.INDEX
    }
    fun back() {
        if (busy) return
        if (page == SettingsPage.INDEX) close()
        else if (dirty) discard = true
        else leaveEditor()
    }

    BackHandler(enabled = active, onBack = ::back)

    val goalEstimate = goal.estimate(profile, body)
    val bodyGoal = savedGoal.copy(mode = TargetMode.ESTIMATE)
    val recalculated = if (profile.targetSource == TargetSource.ESTIMATED && eligible) {
        (bodyGoal.estimate(profile, body) as? TargetEstimate.Available)?.value
    } else null
    val targetComparison = when (page) {
        SettingsPage.GOAL -> goal.applyTo(profile, body).target
        SettingsPage.BODY -> if (applyUpdatedEstimate && recalculated != null) recalculated.dailyKcal else profile.target
        else -> profile.target
    }
    val affected = s.journal.newPlanConflicts(food.applyTo(profile))
    fun saveEdits(removeFromPlan: Set<String> = emptySet()) {
        val savingPage = page
        val goalDraft = goal
        val bodyDraft = body
        val foodDraft = food
        val recalculate = applyUpdatedEstimate && recalculated != null
        s.vm.updateProfile(onSaved = { reviewFood = false; leaveEditor() }, removeFromPlan = removeFromPlan) { latest ->
            when (savingPage) {
                SettingsPage.FOOD -> foodDraft.applyTo(latest)
                SettingsPage.GOAL -> goalDraft.applyTo(latest, bodyDraft)
                SettingsPage.BODY -> if (recalculate) bodyGoal.applyTo(latest, bodyDraft) else bodyDraft.applyTo(latest)
                else -> latest
            }
        }
    }

    if (reviewFood) AlertDialog(onDismissRequest = { if (!busy) reviewFood = false },
        title = { Text("Review your meal plan") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Detail("These planned items need review with your updated food preferences.")
                affected.forEach { Detail("${date(it.day, "EEE")} · ${it.slot?.title} · ${it.name}") }
                TextButton({
                    val first = affected.firstOrNull()
                    reviewFood = false
                    if (first != null) s.show(Panel(DialogType.EDIT_PLAN, first.day, slot = first.slot))
                }, enabled = !busy) { Text("Edit plan") }
            }
        },
        confirmButton = {
            TextButton({ saveEdits(affected.map { it.id }.toSet()) }, enabled = !busy) { Text("Remove items and save") }
        },
        dismissButton = { TextButton({ reviewFood = false }, enabled = !busy) { Text("Keep editing") } }
    )

    if (reviewChanges) AlertDialog(
        onDismissRequest = { if (!busy) reviewChanges = false },
        title = { Text(if (page == SettingsPage.BODY) "Review personal details" else "Review goal change") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (page == SettingsPage.GOAL) {
                    Detail("${profile.goal.label} → ${goal.goal?.label.orEmpty()}")
                } else {
                    Detail(if (body == BodyDraft()) "Remove the saved inputs used for estimates." else
                        "Save your updated inputs for future estimates.")
                    if (recalculated != null && recalculated.dailyKcal != profile.target) {
                        PlanChoice("Keep my current target", "", !applyUpdatedEstimate) { applyUpdatedEstimate = false }
                        PlanChoice("Use the updated estimate", "", applyUpdatedEstimate) { applyUpdatedEstimate = true }
                    }
                }
                if (!profile.hideCalories || revealTargets) {
                    Detail("Current daily target · " + targetText(profile.target))
                    Detail("Proposed daily target · " + targetText(targetComparison))
                    val breakdown = if (page == SettingsPage.GOAL) (goalEstimate as? TargetEstimate.Available)?.value
                        else if (applyUpdatedEstimate) recalculated else null
                    breakdown?.let { EstimateBreakdown(it) }
                } else {
                    TextButton({ revealTargets = true }) { Text("Show calorie targets") }
                }
                if (targetComparison != profile.target) Detail("This updates pending meal suggestions. Your food log stays intact.")
                else if (page == SettingsPage.BODY) Detail("Your saved daily target stays the same.")
            }
        },
        confirmButton = {
            TextButton({ saveEdits() }, enabled = !busy) { Text(if (busy) "Saving…" else "Confirm changes") }
        },
        dismissButton = { TextButton({ reviewChanges = false }, enabled = !busy) { Text("Keep editing") } }
    )

    if (discard) AlertDialog(
        onDismissRequest = { discard = false },
        title = { Text("Discard changes?") },
        confirmButton = { TextButton({ discard = false; leaveEditor() }) { Text("Discard") } },
        dismissButton = { TextButton({ discard = false }) { Text("Keep editing") } }
    )

    if (export) AlertDialog(
        onDismissRequest = { export = false }, title = { Text("Export diary?") },
        text = { Text("This CSV contains your food and weight history. Choose a private location.") },
        confirmButton = {
            TextButton({ export = false; picker.launch("Tallybowl-${LocalDate.now()}.csv") }) { Text("Choose location") }
        },
        dismissButton = { TextButton({ export = false }) { Text("Cancel") } }
    )

    if (unitSheet) WeightUnitSheet(profile.pounds, { unitSheet = false }) { pounds ->
        unitSheet = false
        if (pounds != profile.pounds) s.vm.updateProfile { it.copy(pounds = pounds) }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 570.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)) {
            RoundAction("Back", Glyph.BACK, plain = true, onClick = ::back)
            AnimatedContent(
                page, Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val direction = if (targetState == SettingsPage.INDEX) -1 else 1
                    (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { direction * distance })
                        .togetherWith(fadeOut(tween(160)) + slideOutHorizontally(tween(220)) { -direction * distance })
                }, label = "Settings page"
            ) { visible ->
                val scroll = if (visible == SettingsPage.INDEX) indexScroll else rememberScrollState()
                Column(
                    Modifier.fillMaxSize().verticalScroll(scroll).padding(top = 4.dp, bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PageHeading(visible.title, active && visible == page)
                    when (visible) {
                        SettingsPage.INDEX -> {
                            SectionLabel("My plan")
                            Column {
                                SummaryRow("Goal & target", profile.goal.label) { open(SettingsPage.GOAL) }
                                SummaryRow("Personal details") { open(SettingsPage.BODY) }
                                SummaryRow("Food preferences", profile.diet.label) { open(SettingsPage.FOOD) }
                                SummaryRow("Reminders") { open(SettingsPage.REMINDERS) }
                            }
                            SectionLabel("Display")
                            Column {
                                SummaryRow("Weight unit", profile.weightUnit()) {
                                    if (page == visible && !busy) unitSheet = true
                                }
                                DisplaySwitch("Hide calories", profile.hideCalories, !busy && page == visible) { checked ->
                                    s.vm.updateProfile { it.copy(hideCalories = checked) }
                                }
                                DisplaySwitch("Hide weight", profile.hideWeight, !busy && page == visible) { checked ->
                                    s.vm.updateProfile { it.copy(hideWeight = checked) }
                                }
                            }
                            SectionLabel("About & data")
                            Column {
                                SummaryRow("Your data") { open(SettingsPage.DATA) }
                                SummaryRow("About Tallybowl") { open(SettingsPage.ABOUT) }
                            }
                        }
                        SettingsPage.GOAL -> {
                            GoalOptions(goal, profile, currentKg) { if (page == visible && !busy) goal = it }
                            if (goal.estimates) {
                                HorizontalDivider()
                                Eyebrow("Daily calorie estimate")
                                EstimateEligibility(eligible, goal.goal) { eligible = it }
                                if (eligible) {
                                    if (currentKg != null && currentKg != body.kg(profile.pounds)) {
                                        TextButton({
                                            body = body.copy(weight = portion(profile.displayWeight(currentKg)))
                                        }) { Text("Use latest weigh-in") }
                                    }
                                    BodyFields(body, profile) { if (!busy) body = it }
                                    ActivityOptions(body) { if (!busy) body = it }
                                    if (goalEstimate is TargetEstimate.Unavailable) {
                                        Note(goalEstimate.reason.message())
                                    }
                                }
                            }
                        }
                        SettingsPage.BODY -> {
                            Detail("Review your updated details and choose whether to apply a new estimate when available.")
                            EstimateEligibility(eligible, profile.goal) { eligible = it }
                            if (eligible) {
                                BodyFields(body, profile) { if (!busy) body = it }
                                Text("Daily activity")
                                ActivityOptions(body) { if (!busy) body = it }
                            }
                            if (savedBody != BodyDraft()) {
                                TextButton({ if (!busy) body = BodyDraft() }) { Text("Clear saved details") }
                            }
                        }
                        SettingsPage.FOOD -> {
                            DietOptions(food) { if (!busy) food = it }
                            HorizontalDivider()
                            Text("Exclude ingredients")
                            ExclusionOptions(food) { if (!busy) food = it }
                            Text("Maximum prep time")
                            val durations = listOf(10, 15, 20, 30)
                            Choices(durations.map { "$it min" }, durations.indexOf(food.minutes)) {
                                if (!busy) food = food.copy(minutes = durations[it])
                            }
                            val nextProfile = food.applyTo(profile)
                            val removesPins = s.journal.items.any { item ->
                                item.day in s.today..s.today + 1 && item.status != Status.LOGGED &&
                                    item.pinned && item.recipe()?.matches(nextProfile) == false
                            }
                            if (removesPins) Note("Saving will replace pinned suggestions that no longer match your preferences.")
                        }
                        SettingsPage.REMINDERS -> ReminderSettings()
                        SettingsPage.DATA -> {
                            Detail("Your diary stays on this phone. Android backup is disabled. Export a copy before uninstalling if you want to keep your history.")
                            Secondary("Export diary as CSV", Modifier.fillMaxWidth()) { if (page == visible) export = true }
                            TextButton({
                                if (page == visible && !busy) s.show(Panel(DialogType.DELETE, s.today))
                            }, Modifier.fillMaxWidth()) { Text("Delete all data", color = colors.error) }
                        }
                        SettingsPage.ABOUT -> {
                            val version = remember(context) {
                                context.packageManager.getPackageInfo(context.packageName, 0).versionName.orEmpty()
                            }
                            Detail("Version $version")
                            Detail("Food estimates use USDA FoodData Central and the Amul High Protein Paneer label.")
                            Detail("Maintenance estimates use Health Canada’s adult energy equations. Individual needs vary.")
                        }
                    }
                }
            }
            val canSave = when (page) {
                SettingsPage.FOOD -> dirty
                SettingsPage.GOAL -> dirty && goal.valid(profile, currentKg) &&
                    (!goal.estimates || eligible && goalEstimate is TargetEstimate.Available)
                SettingsPage.BODY -> dirty && (body == BodyDraft() ||
                    eligible && body.complete(profile.pounds) && body.activity != null)
                else -> false
            }
            if (page in listOf(SettingsPage.FOOD, SettingsPage.GOAL, SettingsPage.BODY)) {
                Spacer(Modifier.height(8.dp))
                val label = if (busy) "Saving…" else if (page == SettingsPage.FOOD) "Save changes" else "Review changes"
                Primary(label, Modifier.fillMaxWidth(), enabled = canSave && !busy) {
                    if (page == SettingsPage.FOOD) {
                        if (affected.isEmpty()) saveEdits() else reviewFood = true
                    } else {
                        focus.clearFocus()
                        applyUpdatedEstimate = false
                        reviewChanges = true
                    }
                }
            }
        }
    }
}

private fun targetText(kcal: Int?) = kcal?.let { "${number(it.toDouble())} kcal" } ?: "None"

@Composable
private fun SectionLabel(title: String) {
    Column(Modifier.padding(top = 9.dp)) { Eyebrow(title, colors.onSurfaceVariant) }
}

@Composable
private fun DisplaySwitch(title: String, checked: Boolean, enabled: Boolean, toggle: (Boolean) -> Unit) {
    Column {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp)
                .toggleable(checked, enabled = enabled, role = Role.Switch, onValueChange = toggle),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(title, Modifier.weight(1f))
            Switch(checked, onCheckedChange = null, enabled = enabled, colors = SwitchDefaults.colors(
                uncheckedTrackColor = colors.secondaryContainer, uncheckedBorderColor = colors.outline
            ))
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WeightUnitSheet(pounds: Boolean, close: () -> Unit, select: (Boolean) -> Unit) {
    ModalBottomSheet(onDismissRequest = close) {
        Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)) {
            PageHeading("Weight unit")
            PlanChoice("Kilograms", "kg", !pounds) { select(false) }
            PlanChoice("Pounds", "lb", pounds) { select(true) }
        }
    }
}
