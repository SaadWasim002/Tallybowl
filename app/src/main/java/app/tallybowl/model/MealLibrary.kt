package app.tallybowl.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation
import java.io.Serializable
import java.util.Locale

enum class FoodKind { CATALOGUE, BUILT_IN_RECIPE, PERSONAL_FOOD, PERSONAL_RECIPE, SAVED_MEAL }

@Entity(primaryKeys = ["kind", "ref"])
data class Favourite(val kind: FoodKind, val ref: String)

@Entity
data class SavedMeal(
    @PrimaryKey val id: String,
    val name: String,
    val slot: Slot?,
    val pinned: Boolean,
    val photo: String?
)

@Entity(
    primaryKeys = ["mealId", "position"],
    foreignKeys = [ForeignKey(entity = SavedMeal::class, parentColumns = ["id"],
        childColumns = ["mealId"], onDelete = ForeignKey.CASCADE)]
)
data class MealComponent(val mealId: String, val position: Int, @Embedded(prefix = "food_") val item: Item)

data class MealWithComponents(
    @Embedded val meal: SavedMeal,
    @Relation(parentColumn = "id", entityColumn = "mealId") val components: List<MealComponent>
) {
    val foods get() = components.sortedBy { it.position }.map { it.item }
}

@Entity
data class MealOperation(@PrimaryKey val id: String, val day: Long)

data class MealChange(
    val added: List<Item>, val previous: List<Item>, val previousGroup: MealGroup?,
    val appliedGroup: MealGroup?, val unaffected: List<Item>
)

enum class MealAction { SIDE_BY_SIDE, REPLACE_PENDING, QUICK }

fun Food.item(id: String, day: Long, slot: Slot?, grams: Double = 100.0) =
    Item(id, day, name, kcal / 100, protein / 100, grams, slot = slot, source = sourceLabel(), grams = true)

fun Item.favourite(): Favourite? = when {
    recipeId != null -> Favourite(FoodKind.BUILT_IN_RECIPE, recipeId)
    personalFoodId != null -> Favourite(FoodKind.PERSONAL_FOOD, personalFoodId)
    source.startsWith("My recipe: ") -> Favourite(FoodKind.PERSONAL_RECIPE, source.removePrefix("My recipe: "))
    else -> Foods.all.firstOrNull { it.sourceLabel() == source }?.let { Favourite(FoodKind.CATALOGUE, it.source) }
}

fun Item.foodIdentity(): String = favourite()?.let { "${it.kind}:${it.ref}" }
    ?: "unlisted:${name.trim().lowercase(Locale.ROOT)}"

fun List<Item>.mealIdentity() = map(Item::foodIdentity).sorted()

enum class FoodFit(val label: String) {
    FITS(""), REVIEW("Check ingredients and dietary preferences"), CONFLICT("Outside your current food preferences")
}

private fun PersonalFood.fit(profile: Profile): FoodFit {
    val excluded = profile.exclusions().any { name.containsIngredient(it) || allergens.containsIngredient(it) }
    val avoided = profile.avoids().any { name.containsIngredient(it) || allergens.containsIngredient(it) }
    return when {
        excluded || avoided -> FoodFit.CONFLICT
        profile.diet != Diet.ANY || profile.exclusions().isNotEmpty() || profile.avoids().isNotEmpty() -> FoodFit.REVIEW
        else -> FoodFit.FITS
    }
}

fun Food.fits(profile: Profile) = diet >= profile.diet &&
    allergens.none { it in profile.exclusions() } && profile.avoids().none(::matchesIngredient)

fun Item.fit(journal: Journal): FoodFit {
    val profile = requireNotNull(journal.profile)
    val key = favourite()
    return when (key?.kind) {
        FoodKind.BUILT_IN_RECIPE -> recipesById[key.ref]?.let {
            if (it.matches(profile)) FoodFit.FITS else FoodFit.CONFLICT
        }
        FoodKind.CATALOGUE -> Foods.bySource[key.ref]?.let {
            if (it.fits(profile)) FoodFit.FITS else FoodFit.CONFLICT
        }
        FoodKind.PERSONAL_FOOD -> journal.personalFoods.find { it.id == key.ref }?.fit(profile)
        FoodKind.PERSONAL_RECIPE -> journal.savedRecipes.find { it.recipe.id == key.ref }?.let { recipe ->
            val parts = recipe.ingredients.map { ingredient ->
                if (ingredient.personalName != null) {
                    val current = journal.personalFoods.find { "personal:${it.id}" == ingredient.foodSource }
                    val snapshot = PersonalFood("snapshot", ingredient.personalName, 0.0, null, allergens = ingredient.personalAllergens.orEmpty())
                    maxOf(snapshot.fit(profile), current?.fit(profile) ?: FoodFit.REVIEW)
                } else {
                    val food = Foods.bySource[ingredient.foodSource]
                    if (food == null) FoodFit.REVIEW else if (food.fits(profile)) FoodFit.FITS else FoodFit.CONFLICT
                }
            }
            if (recipe.usable) parts.maxOrNull() else FoodFit.REVIEW
        }
        else -> null
    } ?: FoodFit.REVIEW
}

fun Item.latestSnapshot(journal: Journal): Item? {
    val key = favourite() ?: return null
    return when (key.kind) {
        FoodKind.PERSONAL_RECIPE -> journal.savedRecipes.find { it.recipe.id == key.ref && it.usable }?.let {
            copy(name = it.recipe.name, kcal = it.kcal, protein = it.protein)
        }
        FoodKind.PERSONAL_FOOD -> journal.personalFoods.find { it.id == key.ref }?.let {
            runCatching { it.log(id, day, slot, amount, grams) }.getOrNull()?.let { fresh ->
                copy(name = fresh.name, kcal = fresh.kcal, protein = fresh.protein, servingName = fresh.servingName)
            }
        }
        FoodKind.CATALOGUE -> Foods.bySource[key.ref]?.let { copy(name = it.name, kcal = it.kcal / 100, protein = it.protein / 100) }
        FoodKind.BUILT_IN_RECIPE -> recipesById[key.ref]?.let { copy(name = it.name, kcal = it.kcal, protein = it.protein) }
        FoodKind.SAVED_MEAL -> null
    }
}

fun Journal.canQuickAdd(day: Long, slot: Slot?): Boolean {
    val members = on(day).filter { it.slot == slot }
    val mode = groups.find { it.day == day && it.slot == slot }?.mode ?: PlanMode.AUTOMATIC
    return mode == PlanMode.AUTOMATIC && members.all {
        it.status == Status.PLANNED && it.isSuggestion() && !it.pinned
    }
}

data class QuickMeal(val title: String, val slot: Slot?, val items: List<Item>, val mealId: String? = null,
                     val repeat: Boolean = false) : Serializable

fun Journal.quickMeals(): List<QuickMeal> {
    val next = on(today).firstOrNull { it.status == Status.PLANNED }?.slot
    val recent = items.filter { it.day in today - 28 until today && it.status == Status.LOGGED }
    val breakfast = recent.filter { it.day == today - 1 && it.slot == Slot.BREAKFAST }
    val repeat = breakfast.takeIf { it.isNotEmpty() && canQuickAdd(today, Slot.BREAKFAST) }
        ?.let { QuickMeal("Yesterday’s breakfast", Slot.BREAKFAST, it, repeat = true) }
    val saved = savedMeals
        .sortedByDescending { it.meal.slot == next }
        .map { QuickMeal(it.meal.name, it.meal.slot ?: next, it.foods, it.meal.id) }
    val favourites = libraryItems().filter { it.favourite() in this.favourites }
        .map { QuickMeal(it.name, next, listOf(it)) }
    val frequent = recent.groupBy(Item::foodIdentity).values
        .sortedWith(compareByDescending<List<Item>> { items -> items.distinctBy { it.day }.size }
            .thenByDescending { items -> items.maxOf { it.day } })
        .map { it.maxBy { item -> item.day } }
        .map { QuickMeal(it.name, next, listOf(it)) }
    val repeats = recent.filter { it.slot != null }.groupBy { it.day to it.slot }.values.groupBy { it.mealIdentity() }
        .values.filter { it.size >= 3 && it.first().size > 1 }.map { days ->
            val last = days.maxBy { it.first().day }
            QuickMeal("Usual ${last.first().slot!!.title.lowercase()}", last.first().slot, last)
        }
    val pinned = saved.filter { choice -> savedMeals.any { it.meal.id == choice.mealId && it.meal.pinned } }
    val firstPin = pinned.firstOrNull { it.slot == next }
    return (listOfNotNull(firstPin, repeat) + pinned.filterNot { it == firstPin } +
        repeats + frequent + favourites + saved).filter { meal -> meal.items.all { it.fit(this) == FoodFit.FITS } }
        .distinctBy { it.items.mealIdentity() }
}

fun Journal.libraryItems(): List<Item> = Foods.all.map {
    it.item(it.source, today, null, it.measure?.grams?.toDouble() ?: 100.0)
} +
    personalFoods.map { it.log(it.id, today, null, if (it.per100g) 100.0 else 1.0, it.per100g) } +
    savedRecipes.filter { it.usable }.map { it.item(today, null) } +
    catalog.map { Item(it.id, today, it.name, it.kcal, it.protein, recipeId = it.id, source = RECIPE_SOURCE) }
