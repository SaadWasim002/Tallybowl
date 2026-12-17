package app.tallybowl.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.tallybowl.model.*
import java.io.Serializable

private data class IngredientInput(val foodSource: String, val grams: Double) : Serializable
private data class IngredientsDraft(val items: List<IngredientInput>) : Serializable

@Composable
internal fun RecipeBuilder(s: Session, id: String, close: () -> Unit) {
    val existing = s.journal.savedRecipes.firstOrNull { it.recipe.id == id }
    var name by rememberSaveable(id) { mutableStateOf(existing?.recipe?.name.orEmpty()) }
    var servings by rememberSaveable(id) { mutableStateOf(existing?.recipe?.servings?.toString() ?: "1") }
    var directions by rememberSaveable(id) { mutableStateOf(existing?.recipe?.directions.orEmpty()) }
    var ingredients by rememberSaveable(id) {
        mutableStateOf(IngredientsDraft(existing?.ingredients.orEmpty().map { IngredientInput(it.foodSource, it.grams) }))
    }
    val parts = ingredients.items
    var search by rememberSaveable(id) { mutableStateOf("") }
    var foodSource by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var quantity by rememberSaveable(id) { mutableStateOf("100") }
    var unit by rememberSaveable(id) { mutableStateOf(PortionUnit.GRAMS) }
    val selected = foodSource?.let(Foods.bySource::get)
    val count = servings.toIntOrNull()?.takeIf { it in 1..100 }
    val recipe = RecipeWithIngredients(SavedRecipe(id, name.trim(), count ?: 1, directions.trim()),
        parts.map { SavedIngredient(id, it.foodSource, it.grams) })

    BackHandler(onBack = close)
    SheetTitle(if (existing == null) "Create recipe" else "Edit recipe", s)
    Field("Recipe name", name) { name = it }
    Field("Servings in the whole recipe", servings, numeric = true) { servings = it }
    Field("Preparation notes (optional)", directions) { directions = it }
    Heading("Ingredients", 22)
    parts.forEach { part ->
        val food = Foods.bySource[part.foodSource] ?: return@forEach
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(food.name)
                Detail("${portion(part.grams)} g")
            }
            RoundAction("Edit ${food.name}", Glyph.NEXT, plain = true) {
                foodSource = food.source
                quantity = portion(part.grams)
                unit = PortionUnit.GRAMS
            }
            RoundAction("Remove ${food.name}", Glyph.CLOSE, plain = true) {
                ingredients = IngredientsDraft(parts.filterNot { it.foodSource == part.foodSource })
                if (foodSource == part.foodSource) foodSource = null
            }
        }
    }
    if (selected == null) {
        Field("Find an ingredient", search) { search = it }
        val matches = if (search.isBlank()) emptyList() else Foods.all
            .filter { it.matchesIngredient(search.trim()) && parts.none { part -> part.foodSource == it.source } }.take(8)
        if (search.isNotBlank() && matches.isEmpty()) Detail("No more matching ingredients.")
        matches.forEach { food ->
            SummaryRow(food.name) {
                foodSource = food.source
                quantity = "100"
                unit = PortionUnit.GRAMS
            }
        }
    } else {
        Text(selected.name)
        PortionField(selected, unit, quantity, onUnit = {
            unit = it
            quantity = ""
        }, onQuantity = { quantity = it })
        val grams = quantity.toDoubleOrNull()?.let { value -> selected.gramsPer(unit)?.times(value) }
        Primary("Add ingredient", Modifier.fillMaxWidth(), enabled = grams != null && grams in .01..10_000.0) {
            if (grams != null) {
                ingredients = IngredientsDraft(parts.filterNot { it.foodSource == selected.source } +
                    IngredientInput(selected.source, grams))
                foodSource = null
                search = ""
            }
        }
        TextButton({ foodSource = null }) { Text("Choose another ingredient") }
    }
    if (recipe.usable && count != null) {
        val summary = listOfNotNull(
            if (s.profile.hideCalories) null else "${number(recipe.kcal)} kcal",
            "${portion(recipe.protein)} g protein"
        ).joinToString(" · ")
        Note("$summary per serving")
    }
    Primary("Save recipe", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && count != null && recipe.usable && selected == null) {
        s.vm.saveRecipe(recipe.recipe, recipe.ingredients, close)
    }
    TextButton(close, Modifier.fillMaxWidth()) { Text("Back to foods") }
    if (existing != null) {
        ConfirmRemove("Delete recipe") { s.vm.deleteRecipe(id, close) }
    }
}

@Composable
internal fun PortionField(
    food: Food, unit: PortionUnit, quantity: String,
    onUnit: (PortionUnit) -> Unit, onQuantity: (String) -> Unit
) {
    val units = food.portionUnits()
    if (units.size > 1) {
        Choices(units.map { it.label }, units.indexOf(unit)) { index ->
            if (units[index] != unit) onUnit(units[index])
        }
    }
    val label = when (unit) {
        PortionUnit.GRAMS -> "Amount (g)"
        PortionUnit.CUP -> "Amount (cups)"
        PortionUnit.TABLESPOON -> "Amount (tbsp)"
        PortionUnit.TEASPOON -> "Amount (tsp)"
    }
    Field(label, quantity, numeric = true, set = onQuantity)
    if (unit != PortionUnit.GRAMS) {
        val grams = quantity.toDoubleOrNull()?.let { food.gramsPer(unit)?.times(it) }
        if (grams != null) Detail("About ${portion(grams)} g")
    }
}
