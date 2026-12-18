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

private data class IngredientsDraft(val items: List<SavedIngredient>) : Serializable

@Composable
internal fun RecipeBuilder(s: Session, id: String, template: RecipeWithIngredients? = null, close: () -> Unit) {
    val saved = s.journal.savedRecipes.firstOrNull { it.recipe.id == id }
    val existing = saved ?: template
    var name by rememberSaveable(id) { mutableStateOf(existing?.recipe?.name.orEmpty()) }
    var servings by rememberSaveable(id) { mutableStateOf(existing?.recipe?.servings?.toString() ?: "1") }
    var directions by rememberSaveable(id) { mutableStateOf(existing?.recipe?.directions.orEmpty()) }
    var photo by rememberSaveable(id) { mutableStateOf(existing?.recipe?.photo) }
    var weight by rememberSaveable(id) { mutableStateOf(existing?.recipe?.finishedGrams?.let(::portion).orEmpty()) }
    var ingredients by rememberSaveable(id) { mutableStateOf(IngredientsDraft(existing?.ingredients.orEmpty())) }
    val parts = ingredients.items
    var search by rememberSaveable(id) { mutableStateOf("") }
    var source by rememberSaveable(id) { mutableStateOf<String?>(null) }
    var quantity by rememberSaveable(id) { mutableStateOf("100") }
    var unit by rememberSaveable(id) { mutableStateOf(PortionUnit.GRAMS) }
    val selected = source?.let(Foods.bySource::get)
    var portionWeight by rememberSaveable(source, unit) { mutableStateOf(selected?.gramsPer(unit)?.let(::portion).orEmpty()) }
    val personal = s.journal.personalFoods.find { "personal:${it.id}" == source }
    val count = servings.toIntOrNull()?.takeIf { it in 1..100 }
    val finished = weight.toDoubleOrNull()?.takeIf { it in .01..100_000.0 }
    val recipe = RecipeWithIngredients(SavedRecipe(id, name.trim(), count ?: 1, directions.trim(), photo, finished), parts)
    fun add(part: SavedIngredient) {
        ingredients = IngredientsDraft(parts.filterNot { it.foodSource == part.foodSource } + part)
        source = null
        search = ""
    }

    BackHandler(onBack = close)
    SheetTitle(if (saved == null) "Create recipe" else "Edit recipe", s, close)
    FoodPhotoField(photo) { photo = it }
    Field("Recipe name", name) { name = it }
    Field("Servings in the whole recipe", servings, numeric = true) { servings = it }
    Field("Finished weight (g, optional)", weight, numeric = true) { weight = it }
    Field("Preparation notes (optional)", directions) { directions = it }
    Heading("Ingredients", 22)
    parts.forEach { part ->
        val title = part.name ?: part.foodSource
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title)
                Detail(part.personalServings?.let { "${portion(it)} servings" } ?: "${portion(part.grams)} g")
            }
            if (part.foodSource in Foods.bySource || s.journal.personalFoods.any { "personal:${it.id}" == part.foodSource }) {
                RoundAction("Edit $title", Glyph.NEXT, plain = true) {
                    source = part.foodSource
                    quantity = portion(part.personalServings ?: part.grams)
                    unit = PortionUnit.GRAMS
                }
            }
            RoundAction("Remove $title", Glyph.CLOSE, plain = true) {
                ingredients = IngredientsDraft(parts.filterNot { it.foodSource == part.foodSource })
                if (source == part.foodSource) source = null
            }
        }
    }
    if (selected == null && personal == null) {
        Field("Find an ingredient", search) { search = it }
        val matches = if (search.isBlank()) emptyList() else Foods.search(search)
            .filter { parts.none { part -> part.foodSource == it.source } }.take(8)
        val mine = s.journal.personalFoods.filter { search.isNotBlank() && it.name.contains(search.trim(), true) &&
            parts.none { part -> part.foodSource == "personal:${it.id}" } }.take(8)
        if (search.isNotBlank() && matches.isEmpty() && mine.isEmpty()) Detail("No more matching ingredients.")
        matches.forEach { food ->
            SummaryRow(food.name) {
                source = food.source
                quantity = "100"
                unit = PortionUnit.GRAMS
            }
        }
        mine.forEach { food ->
            SummaryRow(food.name, "My foods") {
                source = "personal:${food.id}"
                quantity = if (food.per100g) "100" else "1"
            }
        }
    } else {
        Text(selected?.name ?: personal!!.name)
        val part = if (selected != null) {
            PortionField(selected, unit, quantity, onUnit = { unit = it; quantity = "" }, onQuantity = { quantity = it },
                weight = portionWeight, onWeight = { portionWeight = it })
            val grams = selected.convertToGrams(unit, quantity, portionWeight)
            grams?.takeIf { it in .01..10_000.0 }?.let { SavedIngredient(id, selected.source, it) }
        } else {
            val food = requireNotNull(personal)
            Field(if (food.per100g) "Amount (g)" else "Servings", quantity, numeric = true) { quantity = it }
            quantity.toDoubleOrNull()?.takeIf { it in .01..(if (food.per100g) 10_000.0 else 100.0) }?.let {
                val item = food.log(id, s.today, null, it, food.per100g)
                val grams = if (food.per100g) it else it * (food.servingGrams ?: 0.0)
                SavedIngredient(id, "personal:${food.id}", grams, food.name, item.calories(),
                    item.proteinGrams(), food.allergens, it.takeUnless { food.per100g })
            }
        }
        Primary("Add ingredient", Modifier.fillMaxWidth(), enabled = part != null) { if (part != null) add(part) }
        TextButton({ source = null }) { Text("Choose another ingredient") }
    }
    if (recipe.usable && count != null) {
        val summary = listOfNotNull(
            if (s.profile.hideCalories) null else "${number(recipe.kcal)} kcal",
            recipe.protein?.let { "${portion(it)} g protein" },
            finished?.let { "${portion(it / count)} g serving weight" }
        ).joinToString(" · ")
        if (summary.isNotBlank()) Note("$summary per serving")
    }
    Primary("Save recipe", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && count != null &&
        recipe.usable && source == null && (weight.isBlank() || finished != null)) {
        s.vm.saveRecipe(recipe.recipe, recipe.ingredients, close)
    }
    TextButton(close, Modifier.fillMaxWidth()) { Text("Back to foods") }
    if (saved != null) ConfirmRemove("Delete recipe") { s.vm.deleteRecipe(id, close) }
}

@Composable
internal fun PortionField(
    food: Food, unit: PortionUnit, quantity: String,
    onUnit: (PortionUnit) -> Unit, onQuantity: (String) -> Unit,
    weight: String, onWeight: (String) -> Unit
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
        PortionUnit.KATORI -> "Amount (katoris)"
        PortionUnit.PIECE -> "Amount (pieces)"
        PortionUnit.GLASS -> "Amount (glasses)"
    }
    Field(label, quantity, numeric = true, set = onQuantity)
    if (unit != PortionUnit.GRAMS) {
        if (food.measure?.unit == unit) {
            Field("Grams per ${unit.singular}", weight, numeric = true, set = onWeight)
            Detail("Reference weight · ${food.measure.grams} g per ${unit.singular}. Adjust to match your portion.")
        }
        val grams = food.convertToGrams(unit, quantity, weight)
        if (grams != null) Detail("About ${portion(grams)} g")
    }
}
