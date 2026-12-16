package app.tallybowl.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.tallybowl.model.*
import java.io.Serializable

internal data class FoodDraft(
    val diet: Diet? = null, val exclusions: String = "", val extra: String = "", val minutes: Int = 30
) : Serializable {
    constructor(profile: Profile) : this(profile.diet, profile.blocked, profile.avoid, profile.minutes)

    fun applyTo(profile: Profile) = profile.copy(
        diet = diet ?: profile.diet, blocked = exclusions,
        avoid = extra.split(',').map(String::trim).filter(String::isNotEmpty).distinct().joinToString(", "),
        minutes = minutes
    )
}

internal data class BodyDraft(
    val age: String = "", val height: String = "", val weight: String = "",
    val equation: Equation? = null, val activity: ActivityLevel? = null
) : Serializable {
    val years get() = age.toIntOrNull()?.takeIf { it in 19..120 }
    val cm get() = height.toDoubleOrNull()?.takeIf { it in 80.0..250.0 }
    fun kg(pounds: Boolean) = weight.toDoubleOrNull()?.let { if (pounds) it / LB_PER_KG else it }
        ?.takeIf { it in 25.0..400.0 }

    fun complete(pounds: Boolean) = years != null && cm != null && kg(pounds) != null && equation != null

    fun energyInputs(pounds: Boolean): EnergyInputs? {
        val years = years ?: return null
        val cm = cm ?: return null
        val kg = kg(pounds) ?: return null
        val sex = equation ?: return null
        val activity = activity ?: return null
        return EnergyInputs(years, cm, kg, sex, activity)
    }

    fun applyTo(profile: Profile) = profile.copy(
        age = years, heightCm = cm, referenceKg = kg(profile.pounds), equation = equation, activity = activity
    )

    companion object {
        fun from(profile: Profile, kg: Double? = profile.referenceKg) = BodyDraft(
            profile.age?.toString().orEmpty(), profile.heightCm?.let(::portion).orEmpty(),
            kg?.let { portion(profile.displayWeight(it)) }.orEmpty(), profile.equation, profile.activity
        )
    }
}

internal enum class TargetMode { NONE, MANUAL, ESTIMATE, EXISTING }

internal data class GoalDraft(
    val goal: Goal? = null, val mode: TargetMode = TargetMode.NONE,
    val kcal: String = "", val goalWeight: String = ""
) : Serializable {
    constructor(profile: Profile) : this(
        profile.goal,
        if (profile.goal != Goal.TRACK && profile.target != null) TargetMode.EXISTING else TargetMode.NONE,
        "", profile.goalWeightKg?.let { portion(profile.displayWeight(it)) }.orEmpty()
    )

    fun select(next: Goal) = if (next == goal) this else GoalDraft(
        next, if (next != Goal.TRACK) TargetMode.ESTIMATE else TargetMode.NONE
    )

    val manualTarget get() = kcal.toIntOrNull()?.takeIf { it in 1..20_000 }
    val changesWeight get() = goal == Goal.LOSE || goal == Goal.GAIN
    val estimates get() = goal != null && goal != Goal.TRACK && mode == TargetMode.ESTIMATE

    private fun desiredKg(pounds: Boolean) = goalWeight.toDoubleOrNull()?.let { if (pounds) it / LB_PER_KG else it }
        ?.takeIf { it in 1.0..700.0 }

    fun goalWeightError(profile: Profile, currentKg: Double?): String? {
        if (!changesWeight || goalWeight.isBlank()) return null
        val desired = desiredKg(profile.pounds) ?: return "Enter a valid goal weight or leave it blank."
        if (currentKg != null) {
            if (goal == Goal.LOSE && desired >= currentKg) return "For a loss goal, use a weight below your current weight."
            if (goal == Goal.GAIN && desired <= currentKg) return "For a gain goal, use a weight above your current weight."
        }
        return null
    }

    fun valid(profile: Profile, currentKg: Double? = null) =
        goal != null && goalWeightError(profile, currentKg) == null &&
            (mode != TargetMode.MANUAL || manualTarget != null)

    fun estimate(profile: Profile, body: BodyDraft): TargetEstimate? {
        val selectedGoal = goal?.takeIf { estimates } ?: return null
        val inputs = body.energyInputs(profile.pounds) ?: return null
        return estimateTarget(selectedGoal, inputs, desiredKg(profile.pounds))
    }

    fun applyTo(profile: Profile, body: BodyDraft): Profile {
        val target = when (mode) {
            TargetMode.NONE -> null
            TargetMode.MANUAL -> manualTarget
            TargetMode.ESTIMATE -> (estimate(profile, body) as? TargetEstimate.Available)?.value?.dailyKcal
            TargetMode.EXISTING -> profile.target
        }.takeUnless { goal == Goal.TRACK }
        val source = if (target == null) null else when (mode) {
            TargetMode.MANUAL -> TargetSource.MANUAL
            TargetMode.ESTIMATE -> TargetSource.ESTIMATED
            TargetMode.EXISTING -> profile.targetSource
            TargetMode.NONE -> null
        }
        val updated = profile.copy(
            goal = goal ?: profile.goal, target = target, targetSource = source,
            goalWeightKg = if (changesWeight) desiredKg(profile.pounds) else null
        )
        return if (estimates && target != null) body.applyTo(updated) else updated
    }
}

@Composable
internal fun PlanChoice(title: String, detail: String, checked: Boolean, onSelect: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp), color = if (checked) colors.secondaryContainer else colors.surface,
        border = BorderStroke(1.dp, if (checked) colors.primary else colors.outlineVariant)
    ) {
        Row(
            Modifier.fillMaxWidth().selectable(checked, role = Role.RadioButton, onClick = onSelect)
                .heightIn(min = 60.dp).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, fontWeight = FontWeight.SemiBold)
                if (detail.isNotEmpty()) Detail(detail)
            }
            Surface(Modifier.size(22.dp), shape = CircleShape, color = if (checked) colors.primary else colors.surface,
                border = BorderStroke(1.dp, if (checked) colors.primary else colors.outline)) {
                Box(contentAlignment = Alignment.Center) {
                    androidx.compose.animation.AnimatedVisibility(checked, enter = fadeIn(), exit = fadeOut()) {
                        Symbol(Glyph.CHECK, 14, colors.onPrimary)
                    }
                }
            }
        }
    }
}

@Composable
internal fun DietOptions(draft: FoodDraft, change: (FoodDraft) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Diet.entries.forEach { diet ->
            val detail = when (diet) {
                Diet.ANY -> "Includes meat, eggs and vegetarian dishes."
                Diet.VEG -> "Includes dairy. Excludes meat and eggs."
                Diet.PLANT -> "Uses plant ingredients."
            }
            PlanChoice(diet.label, detail, draft.diet == diet) { change(draft.copy(diet = diet)) }
        }
    }
}

@Composable
internal fun ExclusionOptions(draft: FoodDraft, change: (FoodDraft) -> Unit) {
    val excluded = draft.exclusions.split(',').filter(String::isNotBlank).toSet()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        allergenOptions.forEach { option ->
            val checked = option in excluded
            FilterChip(checked, {
                val next = if (checked) excluded - option else excluded + option
                change(draft.copy(exclusions = next.joinToString(",")))
            }, label = { Text(option) }, shape = CircleShape,
                leadingIcon = if (checked) ({ Symbol(Glyph.CHECK, 15) }) else null,
                modifier = Modifier.heightIn(min = 48.dp))
        }
    }
    Field("Other ingredients to avoid", draft.extra) { change(draft.copy(extra = it)) }
    Detail("Separate ingredient names with commas. Check labels, ingredients and cross-contact for allergies.")
    val tokens = draft.extra.split(',').map(String::trim)
    val query = tokens.last()
    val suggestions = if (query.length < 2) emptyList() else Foods.all.asSequence()
        .map { it.name }.filter { name -> name.startsWith(query, true) && !name.equals(query, true) }
        .filterNot { name -> tokens.any { it.equals(name, true) } }.take(4).toList()
    val custom = tokens.filter(String::isNotEmpty).distinct()
    if (suggestions.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        suggestions.forEach { name ->
            SuggestionChip(
                onClick = { change(draft.copy(extra = (tokens.dropLast(1).filter(String::isNotEmpty) + name).joinToString(", "))) },
                label = { Text(name) }, modifier = Modifier.heightIn(min = 48.dp)
            )
        }
    }
    if (custom.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        custom.forEach { name ->
            InputChip(selected = true, onClick = {
                change(draft.copy(extra = custom.filterNot { it == name }.joinToString(", ")))
            }, label = { Text(name) }, trailingIcon = { Symbol(Glyph.CLOSE, 14) },
                modifier = Modifier.heightIn(min = 48.dp)
                    .semantics { contentDescription = "Remove $name" })
        }
    }
    val unknown = custom.filter { word -> catalog.none { it.matchesIngredient(word) } }
    if (unknown.isNotEmpty()) Detail("No catalogue matches for ${unknown.joinToString()}.")
    val profile = draft.applyTo(Profile())
    val unavailable = Slot.entries.filter { slot -> catalog.none { it.slot == slot && it.matches(profile) } }
    if (unavailable.isNotEmpty()) {
        Note("No matching ideas for ${unavailable.joinToString { it.title.lowercase() }}. You can still log your own meals.")
    }
}

@Composable
internal fun GoalOptions(
    draft: GoalDraft, profile: Profile, currentKg: Double?, change: (GoalDraft) -> Unit
) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Goal.entries.forEach { goal ->
            val detail = when (goal) {
                Goal.TRACK -> "Keep a diary and get meal ideas without a calorie target."
                Goal.MAINTAIN -> "Stay around your current weight."
                Goal.LOSE -> "Work toward a lower weight."
                Goal.GAIN -> "Work toward a higher weight."
            }
            PlanChoice(goal.label, detail, draft.goal == goal) { change(draft.select(goal)) }
        }
    }
    AnimatedVisibility(draft.goal != null && draft.goal != Goal.TRACK,
        enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (draft.changesWeight) {
                Field("Goal weight (${profile.weightUnit()}, optional)", draft.goalWeight, numeric = true) {
                    change(draft.copy(goalWeight = it))
                }
                draft.goalWeightError(profile, currentKg)?.let { Detail(it, color = colors.error) }
                Detail("Use your goal weight as a progress marker. You can also leave it blank.")
            }
            Eyebrow("Daily target")
            Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (draft.goal == profile.goal && profile.target != null) {
                    PlanChoice("Keep current target", "", draft.mode == TargetMode.EXISTING) {
                        change(draft.copy(mode = TargetMode.EXISTING))
                    }
                }
                PlanChoice("Estimate for me", "", draft.mode == TargetMode.ESTIMATE) {
                    change(draft.copy(mode = TargetMode.ESTIMATE))
                }
                PlanChoice("I have a daily target", "", draft.mode == TargetMode.MANUAL) {
                    change(draft.copy(mode = TargetMode.MANUAL))
                }
                PlanChoice("Continue without a target", "", draft.mode == TargetMode.NONE) {
                    change(draft.copy(mode = TargetMode.NONE))
                }
            }
            if (draft.mode == TargetMode.MANUAL) {
                Field("Daily target (kcal)", draft.kcal, numeric = true) { change(draft.copy(kcal = it)) }
                if (draft.kcal.isNotEmpty() && draft.manualTarget == null) {
                    Detail("Enter a positive whole number up to 20,000.", color = colors.error)
                }
            }
        }
    }
}

@Composable
internal fun EstimateEligibility(eligible: Boolean, goal: Goal? = null, change: (Boolean) -> Unit) {
    val age = if (goal == Goal.LOSE || goal == Goal.GAIN) "20" else "19"
    Detail("For adults $age and older. Skip the estimate during pregnancy, breastfeeding, eating-disorder recovery or while following a prescribed diet.")
    Row(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(eligible, role = Role.Checkbox, onValueChange = change),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Checkbox(eligible, onCheckedChange = null)
        Text("This estimate applies to me", Modifier.weight(1f))
    }
}

internal fun EstimateLimit.message() = when (this) {
    EstimateLimit.INPUTS -> "Check your age, height, weight and activity."
    EstimateLimit.WEIGHT_CHANGE_AGE -> "Automatic loss and gain estimates are available from age 20."
    EstimateLimit.CURRENT_WEIGHT -> "The calculator can’t give a weight-change target for the current height and weight. You can still track meals and weight."
    EstimateLimit.GOAL_DIRECTION -> "Choose a goal weight in the direction of your goal, or leave it blank."
    EstimateLimit.GOAL_WEIGHT -> "That goal weight is outside the calculator’s supported range. Change it or leave it blank."
    EstimateLimit.ENERGY_RANGE -> "The result is outside the calculator’s supported range. You can keep tracking without an estimate."
}

@Composable
internal fun EstimateBreakdown(estimate: EnergyEstimate) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Detail("Estimated maintenance · ${number(estimate.maintenanceKcal.toDouble())} kcal/day")
        when {
            estimate.adjustmentKcal < 0 -> Detail("Loss adjustment · ${-estimate.adjustmentKcal} kcal less per day")
            estimate.adjustmentKcal > 0 -> Detail("Gain adjustment · ${estimate.adjustmentKcal} kcal more per day")
        }
        Detail("Based on Health Canada’s adult energy equations. Daily needs vary. Weigh-ins never change the target automatically.")
    }
}

@Composable
internal fun BodyFields(draft: BodyDraft, profile: Profile, change: (BodyDraft) -> Unit) {
    Field("Age (years)", draft.age, numeric = true) { change(draft.copy(age = it)) }
    if (draft.age.isNotBlank() && draft.years == null) Detail("Enter a whole number from 19 to 120.", color = colors.error)
    Field("Height (cm)", draft.height, numeric = true) { change(draft.copy(height = it)) }
    if (draft.height.isNotBlank() && draft.cm == null) Detail("Enter a height from 80 to 250 cm.", color = colors.error)
    Field("Weight (${profile.weightUnit()})", draft.weight, numeric = true) { change(draft.copy(weight = it)) }
    if (draft.weight.isNotBlank() && draft.kg(profile.pounds) == null) {
        val range = if (profile.pounds) "55.12 to 881.84 lb" else "25 to 400 kg"
        Detail("Enter a weight from $range.", color = colors.error)
    }
    Eyebrow("Sex used for the equation")
    Detail("This selects the formula used for the estimate.")
    Choices(Equation.entries.map { it.label }, Equation.entries.indexOf(draft.equation)) { index ->
        change(draft.copy(equation = Equation.entries[index]))
    }
}

@Composable
internal fun ActivityOptions(draft: BodyDraft, change: (BodyDraft) -> Unit) {
    Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        ActivityLevel.entries.forEach { activity ->
            PlanChoice(activity.label, activity.hint, draft.activity == activity) {
                change(draft.copy(activity = activity))
            }
        }
    }
}
