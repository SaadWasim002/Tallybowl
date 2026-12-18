package app.tallybowl.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tallybowl.model.*

private fun Double.input() = java.math.BigDecimal.valueOf(this).stripTrailingZeros().toPlainString()

@Composable
internal fun PersonalFoodForm(s: Session, foodId: String, initialName: String, day: Long, slot: Slot?,
                              replaces: Item?, entryId: String, addToPlan: ((Item) -> Unit)? = null, close: () -> Unit) {
    val original = s.journal.personalFoods.find { it.id == foodId }
    var photo by rememberSaveable { mutableStateOf(original?.photo) }
    var name by rememberSaveable { mutableStateOf(original?.name ?: initialName) }
    var per100 by rememberSaveable { mutableStateOf(original?.per100g ?: false) }
    var calories by rememberSaveable { mutableStateOf(original?.kcal?.input().orEmpty()) }
    var protein by rememberSaveable { mutableStateOf(original?.protein?.input().orEmpty()) }
    var serving by rememberSaveable { mutableStateOf(original?.serving.orEmpty()) }
    var weight by rememberSaveable { mutableStateOf(original?.servingGrams?.input().orEmpty()) }
    var brand by rememberSaveable { mutableStateOf(original?.brand.orEmpty()) }
    var allergens by rememberSaveable { mutableStateOf(original?.allergens.orEmpty()) }
    var details by rememberSaveable { mutableStateOf(brand.isNotBlank() || allergens.isNotBlank()) }
    val state by s.vm.state.collectAsStateWithLifecycle()
    val food = PersonalFood(foodId, name.trim(), calories.toDoubleOrNull() ?: -1.0, protein.toDoubleOrNull(),
        per100, serving.trim(), weight.toDoubleOrNull(), brand.trim(), allergens.trim(), photo)
    val valid = food.valid && (protein.isBlank() || food.protein != null) && (weight.isBlank() || food.servingGrams != null)
    BackHandler(onBack = close)
    SheetTitle(if (original == null) "Create food" else "Edit my food", s, close)
    FoodPhotoField(photo) { photo = it }
    Field("Food name", name) { name = it }
    Choices(listOf("Per serving", "Per 100 g"), if (per100) 1 else 0) { per100 = it == 1 }
    val basis = if (per100) "100 g" else "serving"
    Field("Calories per $basis (kcal)", calories, numeric = true) { calories = it }
    Field("Protein per $basis (g, optional)", protein, numeric = true) { protein = it }
    Field("Serving name (optional)", serving) { serving = it }
    Field("Grams per serving (optional)", weight, numeric = true) { weight = it }
    if (weight.isBlank()) Detail("Add a serving weight to switch between servings and grams.")
    else if (food.servingGrams == null || food.servingGrams !in .01..10000.0)
        Detail("Use a serving weight between 0.01 and 10,000 g.", color = colors.error)
    TextButton({ details = !details }) { Text(if (details) "Hide details" else "Add brand or allergens") }
    if (details) {
        Field("Brand (optional)", brand) { brand = it }
        Field("Allergens (optional)", allergens) { allergens = it }
    }
    if (!valid && name.isNotBlank() && calories.isNotBlank()) {
        Detail("Check the calorie, protein and serving values before saving.", color = colors.error)
    }
    Primary("Save food", Modifier.fillMaxWidth(), enabled = valid && !state.busy) {
        s.vm.saveFood(food, null, null, close)
    }
    Detail("Saves to My foods. Your diary stays unchanged.")
    if (original == null) {
        HorizontalDivider(color = colors.outlineVariant)
        Eyebrow("${slot?.title ?: "Other"} · ${date(day)}")
        key(per100) { PersonalPortion(s, food, day, slot, entryId, valid, true, replaces, addToPlan) }
    } else {
        ConfirmRemove("Delete from My foods") { s.vm.deleteFood(original, close) }
    }
    TextButton(close) { Text("Back to foods") }
}

@Composable
internal fun PersonalPortion(s: Session, food: PersonalFood, day: Long, slot: Slot?, id: String,
                             valid: Boolean, creating: Boolean, replaces: Item?,
                             addToPlan: ((Item) -> Unit)? = null) {
    val state by s.vm.state.collectAsStateWithLifecycle()
    var useGrams by rememberSaveable { mutableStateOf(food.per100g) }
    val grams = if (food.servingGrams == null) food.per100g else useGrams
    var quantity by rememberSaveable(grams) { mutableStateOf(if (grams) "100" else "1") }
    if (food.servingGrams != null) {
        Choices(listOf("Servings", "Grams"), if (grams) 1 else 0) { useGrams = it == 1 }
    }
    if (food.serving.isNotEmpty() || food.servingGrams != null) {
        Detail(listOfNotNull(food.serving.ifEmpty { "1 serving" }, food.servingGrams?.let { "${it.input()} g" }).joinToString(" · "))
    }
    Field(if (grams) "Amount (g)" else "Servings", quantity, numeric = true) { quantity = it }
    val qty = quantity.toDoubleOrNull()
    val log = if (valid && qty != null && qty > 0 && qty <= (if (grams) 10000.0 else 100.0))
        food.log(id, day, slot, qty, grams) else null
    if (log != null) nutrition(log, s.profile).takeIf { it.isNotBlank() }?.let { Note(it) }
    val label = when {
        creating && addToPlan != null -> "Save & add to plan"
        creating -> "Save & log"
        addToPlan != null -> "Add to plan"
        else -> "Log food"
    }
    Primary(label, Modifier.fillMaxWidth(), enabled = log != null && !state.busy) {
        if (log != null) {
            when {
                creating && addToPlan != null -> s.vm.saveFood(food, null, null) { addToPlan(log) }
                creating -> s.vm.saveFood(food, log, replaces) { s.show(null) }
                addToPlan != null -> addToPlan(log)
                else -> s.vm.save(log, replaces) { s.show(null) }
            }
        }
    }
}
