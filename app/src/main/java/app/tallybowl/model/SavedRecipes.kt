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
    val directions: String
)

@Entity(
    primaryKeys = ["recipeId", "foodSource"],
    foreignKeys = [ForeignKey(entity = SavedRecipe::class, parentColumns = ["id"],
        childColumns = ["recipeId"], onDelete = ForeignKey.CASCADE)]
)
data class SavedIngredient(val recipeId: String, val foodSource: String, val grams: Double)

data class RecipeWithIngredients(
    @Embedded val recipe: SavedRecipe,
    @Relation(parentColumn = "id", entityColumn = "recipeId") val ingredients: List<SavedIngredient>
) {
    fun foodItems() = ingredients.mapNotNull { part -> Foods.bySource[part.foodSource]?.let { it to part.grams } }
    val usable get() = ingredients.isNotEmpty() && foodItems().size == ingredients.size
    val kcal get() = foodItems().sumOf { (food, grams) -> food.kcal * grams / 100 } / recipe.servings
    val protein get() = foodItems().sumOf { (food, grams) -> food.protein * grams / 100 } / recipe.servings
    val source get() = "My recipe: " + recipe.id
}
