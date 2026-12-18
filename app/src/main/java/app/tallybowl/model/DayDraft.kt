package app.tallybowl.model

import java.io.Serializable

data class PlannedMeal(val slot: Slot, val mode: PlanMode, val items: List<Item>) : Serializable {
    fun custom(items: List<Item>) = copy(mode = if (items.isEmpty()) PlanMode.EMPTY else PlanMode.CUSTOM, items = items)
}

data class DayDraft(val day: Long, val original: List<PlannedMeal>, val meals: List<PlannedMeal>) : Serializable {
    val changed get() = meals.filter { meal -> meal != original.first { it.slot == meal.slot } }
    val items get() = meals.flatMap { it.items }
    fun update(meal: PlannedMeal) = copy(meals = meals.map { if (it.slot == meal.slot) meal else it })
}

fun Journal.plannedMeal(day: Long, slot: Slot): PlannedMeal {
    val mode = groups.find { it.day == day && it.slot == slot }?.mode ?: PlanMode.AUTOMATIC
    return PlannedMeal(slot, mode, on(day).filter { it.slot == slot && it.status == Status.PLANNED })
}

fun Journal.draft(day: Long): DayDraft {
    val meals = Slot.entries.map { plannedMeal(day, it) }
    return DayDraft(day, meals, meals)
}

fun Journal.newPlanConflicts(proposed: Profile): List<Item> {
    val after = copy(profile = proposed)
    val custom = groups.filter { it.mode == PlanMode.CUSTOM && it.day in today..today + 1 }
        .map { it.day to it.slot }.toSet()
    return items.filter {
        it.status == Status.PLANNED && it.day to it.slot in custom && it.fit(after) > it.fit(this)
    }
}
