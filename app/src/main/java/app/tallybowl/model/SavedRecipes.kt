package app.tallybowl.model

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity
data class SavedRecipe(
    @PrimaryKey val id: String,
    val name: String,
    val servings: Int,
    val directions: String,
    val photo: String? = null,
    val finishedGrams: Double? = null
)

@Entity(
    primaryKeys = ["recipeId", "foodSource"],
    foreignKeys = [ForeignKey(entity = SavedRecipe::class, parentColumns = ["id"],
        childColumns = ["recipeId"], onDelete = ForeignKey.CASCADE)]
)
data class SavedIngredient(
    val recipeId: String,
    val foodSource: String,
    val grams: Double,
    val personalName: String? = null,
    val personalKcal: Double? = null,
    val personalProtein: Double? = null,
    val personalAllergens: String? = null,
    val personalServings: Double? = null
) : java.io.Serializable {
    val name get() = personalName ?: Foods.bySource[foodSource]?.name
    val calories get() = if (personalName != null) personalKcal else Foods.bySource[foodSource]?.let { it.kcal * grams / 100 }
    val protein get() = if (personalName != null) personalProtein else Foods.bySource[foodSource]?.let { it.protein * grams / 100 }
}

data class RecipeWithIngredients(
    @Embedded val recipe: SavedRecipe,
    @Relation(parentColumn = "id", entityColumn = "recipeId") val ingredients: List<SavedIngredient>
) {
    fun foodItems() = ingredients.mapNotNull { part -> Foods.bySource[part.foodSource]?.let { it to part.grams } }
    val usable get() = ingredients.isNotEmpty() && ingredients.all { it.calories != null }
    val kcal get() = ingredients.sumOf { it.calories ?: 0.0 } / recipe.servings
    val protein get() = if (ingredients.any { it.protein == null }) null else
        ingredients.sumOf { it.protein ?: 0.0 } / recipe.servings
    val allergens get() = foodItems().flatMap { it.first.allergens }.toSet() +
        ingredients.mapNotNull { it.personalAllergens?.takeIf(String::isNotBlank) }
    fun item(day: Long, slot: Slot?) = Item(recipe.id, day, recipe.name, kcal, protein, slot = slot, source = source)
    val source get() = "My recipe: " + recipe.id
}

fun Food.personalVersion(id: String): RecipeWithIngredients {
    val batch = preparation
    val weight = batch?.finishedGrams ?: measure?.grams ?: 100
    val parts = batch?.parts ?: listOf(this to weight)
    return RecipeWithIngredients(
        SavedRecipe(id, "My $name", batch?.servings ?: 1, "", finishedGrams = weight.toDouble()),
        parts.map { (food, grams) -> SavedIngredient(id, food.source, grams.toDouble()) }
    )
}

fun Recipe.personalVersion(id: String) = RecipeWithIngredients(
    SavedRecipe(id, "My $name", 1, method),
    ingredients.map { (food, grams) -> SavedIngredient(id, food.source, grams.toDouble()) }
)
