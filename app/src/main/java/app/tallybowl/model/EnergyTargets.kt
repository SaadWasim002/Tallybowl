package app.tallybowl.model

import kotlin.math.roundToInt

data class EnergyInputs(
    val age: Int, val heightCm: Double, val weightKg: Double,
    val equation: Equation, val activity: ActivityLevel
)

data class EnergyEstimate(val maintenanceKcal: Int, val adjustmentKcal: Int) {
    val dailyKcal get() = maintenanceKcal + adjustmentKcal
}

enum class EstimateLimit {
    INPUTS, WEIGHT_CHANGE_AGE, CURRENT_WEIGHT, GOAL_DIRECTION, GOAL_WEIGHT, ENERGY_RANGE
}

sealed interface TargetEstimate {
    data class Available(val value: EnergyEstimate) : TargetEstimate
    data class Unavailable(val reason: EstimateLimit) : TargetEstimate
}

fun estimateTarget(goal: Goal, inputs: EnergyInputs, goalWeightKg: Double? = null): TargetEstimate {
    fun unavailable(reason: EstimateLimit) = TargetEstimate.Unavailable(reason)
    val (age, heightCm, weightKg, equation, activity) = inputs
    if (goal == Goal.TRACK || age !in 19..120 || heightCm !in 80.0..250.0 || weightKg !in 25.0..400.0) {
        return unavailable(EstimateLimit.INPUTS)
    }
    val changeWeight = goal == Goal.LOSE || goal == Goal.GAIN
    val metres = heightCm / 100
    val squaredHeight = metres * metres
    val bmi = weightKg / squaredHeight
    if (changeWeight) {
        // The CDC adult BMI categories apply from age 20. BMI is used only to limit the calculator.
        if (age < 20) return unavailable(EstimateLimit.WEIGHT_CHANGE_AGE)
        if (goal == Goal.LOSE && bmi < 25.0 || goal == Goal.GAIN && (bmi < 18.5 || bmi >= 25.0)) {
            return unavailable(EstimateLimit.CURRENT_WEIGHT)
        }
        if (goalWeightKg != null) {
            val goalBmi = goalWeightKg / squaredHeight
            if (!goalBmi.isFinite() || goalBmi < 18.5 || goal == Goal.GAIN && goalBmi >= 25.0) {
                return unavailable(EstimateLimit.GOAL_WEIGHT)
            }
            if (goal == Goal.LOSE && goalWeightKg >= weightKg || goal == Goal.GAIN && goalWeightKg <= weightKg) {
                return unavailable(EstimateLimit.GOAL_DIRECTION)
            }
        }
    }
    val baseline = maintenance(age, heightCm, weightKg, equation, activity).roundToInt()
    val adjustment = when (goal) {
        Goal.LOSE -> -300
        Goal.GAIN -> 300
        else -> 0
    }
    val estimate = EnergyEstimate(baseline, adjustment)
    // The narrower range is an app limit for automatic weight changes, not a recommended intake range.
    val allowed = if (changeWeight) 1500..4500 else 1..20_000
    if (baseline !in allowed || estimate.dailyKcal !in allowed) return unavailable(EstimateLimit.ENERGY_RANGE)
    return TargetEstimate.Available(estimate)
}
