package app.tallybowl.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.util.UUID
import kotlin.math.abs
import kotlin.math.round

enum class Goal(val label: String) { TRACK("Track only"), MAINTAIN("Maintain"), LOSE("Lose"), GAIN("Gain") }
enum class TargetSource { MANUAL, ESTIMATED }
enum class Diet(val label: String) { ANY("All foods"), VEG("Vegetarian"), PLANT("Plant-based") }
enum class Equation(val label: String) { FEMALE("Female"), MALE("Male") }
enum class ActivityLevel(val label: String, val hint: String) {
    INACTIVE("Inactive", "Mostly sitting, little walking"),
    LOW("Low active", "Some walking or light daily activities"),
    ACTIVE("Active", "Regular brisk exercise or physical work"),
    VERY("Very active", "Strenuous exercise or heavy physical work")
}
enum class Status { PLANNED, LOGGED, SKIPPED }
internal const val RECIPE_SOURCE = "Recipe v2"
internal const val CATALOGUE_RECIPE_SOURCE = "Catalogue recipe"

@Entity
data class Profile(
    @PrimaryKey val id: Int = 1,
    val goal: Goal = Goal.TRACK,
    val target: Int? = null,
    val diet: Diet = Diet.VEG,
    val minutes: Int = 30,
    val blocked: String = "",
    val avoid: String = "",
    val likes: String = "",
    val pounds: Boolean = false,
    val hideCalories: Boolean = false,
    val hideWeight: Boolean = false,
    val age: Int? = null,
    val heightCm: Double? = null,
    val referenceKg: Double? = null,
    val equation: Equation? = null,
    val activity: ActivityLevel? = null,
    val goalWeightKg: Double? = null,
    val targetSource: TargetSource? = null
) {
    fun exclusions() = blocked.split(',').filter { it.isNotBlank() }
    fun avoids() = avoid.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    fun favorites() = likes.split(',').filter { it.isNotBlank() }.toSet()
    fun weightUnit() = if (pounds) "lb" else "kg"
    fun displayWeight(kg: Double) = if (pounds) kg * LB_PER_KG else kg
    fun toKg(value: Double) = if (pounds) value / LB_PER_KG else value
}

const val LB_PER_KG = 2.20462262185

@Entity
data class Measurement(@PrimaryKey val day: Long, val kg: Double)

@Entity
data class DayPlan(@PrimaryKey val day: Long, val target: Int?)

enum class PlanMode { AUTOMATIC, CUSTOM, EMPTY }

@Entity(primaryKeys = ["day", "slot"])
data class MealGroup(val day: Long, val slot: Slot, val mode: PlanMode = PlanMode.AUTOMATIC)

// IDs are opaque, including IDs from older diaries. A null slot denotes Other.
@Entity
data class Item(
    @PrimaryKey val id: String,
    val day: Long,
    val name: String,
    val kcal: Double,
    val protein: Double?,
    val amount: Double = 1.0,
    val recipeId: String? = null,
    val slot: Slot? = null,
    val status: Status = Status.LOGGED,
    val pinned: Boolean = false,
    val source: String = "Manual entry",
    val grams: Boolean = false,
    val portionLabel: String? = null,
    val personalFoodId: String? = null,
    val servingName: String? = null
) : java.io.Serializable {
    fun calories() = kcal * amount
    fun proteinGrams() = protein?.times(amount)
    fun recipe() = recipesById[recipeId]
    fun isSuggestion() = recipeId != null && source != CATALOGUE_RECIPE_SOURCE
}

data class Journal(
    val today: Long,
    val profile: Profile?,
    val days: List<DayPlan>,
    val items: List<Item>,
    val weights: List<Measurement>,
    val savedRecipes: List<RecipeWithIngredients> = emptyList(),
    val groups: List<MealGroup> = emptyList(),
    val personalFoods: List<PersonalFood> = emptyList(),
    val favourites: Set<Favourite> = emptySet(),
    val savedMeals: List<MealWithComponents> = emptyList()
) {
    fun on(day: Long) = items.filter { it.day == day }.sortedBy { it.slot?.ordinal ?: 4 }
    fun missing(day: Long) = Slot.entries.filter { slot ->
        items.none { it.day == day && it.slot == slot } &&
            groups.none { it.day == day && it.slot == slot && it.mode != PlanMode.AUTOMATIC }
    }
    fun latest() = weights.lastOrNull { it.day <= today }
}

fun List<Item>.eaten() = filter { it.status == Status.LOGGED }.sumOf { it.calories() }
fun List<Item>.projected() = filter { it.status != Status.SKIPPED }.sumOf { it.calories() }

// Health Canada, Dietary Reference Intakes, adult EER equations.
// Units are years, cm and kg. These estimates are for maintenance only.
fun maintenance(age: Int, cm: Double, kg: Double, equation: Equation, activity: ActivityLevel): Double {
    require(age in 19..120 && cm in 80.0..250.0 && kg in 25.0..400.0)
    return when (equation) {
        Equation.FEMALE -> when (activity) {
            ActivityLevel.INACTIVE -> 584.90 - 7.01 * age + 5.72 * cm + 11.71 * kg
            ActivityLevel.LOW -> 575.77 - 7.01 * age + 6.60 * cm + 12.14 * kg
            ActivityLevel.ACTIVE -> 710.25 - 7.01 * age + 6.54 * cm + 12.34 * kg
            ActivityLevel.VERY -> 511.83 - 7.01 * age + 9.07 * cm + 12.56 * kg
        }
        Equation.MALE -> when (activity) {
            ActivityLevel.INACTIVE -> 753.07 - 10.83 * age + 6.50 * cm + 14.10 * kg
            ActivityLevel.LOW -> 581.47 - 10.83 * age + 8.30 * cm + 14.94 * kg
            ActivityLevel.ACTIVE -> 1004.82 - 10.83 * age + 6.52 * cm + 15.91 * kg
            ActivityLevel.VERY -> -517.88 - 10.83 * age + 15.61 * cm + 19.11 * kg
        }
    }
}

fun List<Measurement>.meanAt(day: Long): Double? {
    val values = filter { it.day in day - 6..day }
    return if (values.size < 3) null else values.map { it.kg }.average()
}

data class WeekReview(val currentCount: Int, val previousCount: Int, val changeKg: Double)

fun List<Measurement>.compareWeeks(day: Long): WeekReview? {
    val current = meanAt(day) ?: return null
    val previous = meanAt(day - 7) ?: return null
    return WeekReview(
        count { it.day in day - 6..day },
        count { it.day in day - 13..day - 7 },
        current - previous
    )
}

object Planner {
    fun suggest(day: Long, slot: Slot, profile: Profile, previous: String? = null, swap: Item? = null): List<Item> {
        val eligible = catalog.filter { it.slot == slot && it.matches(profile) && it.id != swap?.recipeId }
        val rotation = Math.floorMod(day + slot.ordinal, eligible.size.coerceAtLeast(1).toLong()).toInt()
        val favorites = profile.favorites()
        val target = swap?.calories() ?: profile.target?.let { it * slot.share }
        return (eligible.drop(rotation) + eligible.take(rotation)).map { recipe ->
            val portion = target?.let { (round(it / recipe.kcal * 4) / 4).coerceIn(.5, 2.0) } ?: 1.0
            Item(swap?.id ?: UUID.randomUUID().toString(), day, recipe.name, recipe.kcal, recipe.protein, portion, recipe.id,
                slot, Status.PLANNED, source = RECIPE_SOURCE)
        }.sortedBy { item ->
            val deviation = if (target == null) 0.0 else abs(item.calories() - target) / target
            val repeated = if (item.recipeId == previous) 2.0 else 0.0
            val preference = if (item.recipeId in favorites) -.08 else 0.0
            repeated + preference + if (deviation <= .10) 0.0 else deviation
        }
    }
}
