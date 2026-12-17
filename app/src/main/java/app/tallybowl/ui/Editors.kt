package app.tallybowl.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tallybowl.model.*
import java.time.LocalDate
import kotlin.math.roundToInt

import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import java.util.UUID

@Composable
fun SheetTitle(text: String, s: Session) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Heading(text, 26, Modifier.weight(1f))
        RoundAction("Close", Glyph.CLOSE, plain = true) { s.show(null) }
    }
}

@Composable
fun ConfirmRemove(label: String, remove: () -> Unit) {
    var ask by rememberSaveable { mutableStateOf(false) }
    TextButton({ ask = true }, Modifier.fillMaxWidth()) { Text(label, color = colors.error) }
    if (ask) AlertDialog(onDismissRequest = { ask = false }, title = { Heading("$label?", 23) },
        confirmButton = { TextButton(remove) { Text("Remove", color = colors.error) } },
        dismissButton = { TextButton({ ask = false }) { Text("Keep") } })
}

@Composable
fun MealEditor(s: Session, item: Item) {
    val recipe = item.recipe() ?: return
    val logged = item.status == Status.LOGGED
    val skipped = item.status == Status.SKIPPED
    val favorite = recipe.id in s.profile.favorites()
    var quantity by rememberSaveable { mutableDoubleStateOf(item.amount) }
    val serving = item.copy(amount = quantity)
    fun apply(next: Item) { s.vm.save(next); s.show(null) }
    SheetTitle(if (logged) "Edit ${recipe.slot.title.lowercase()}" else recipe.slot.title, s)
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        RecipeArt(recipe, Modifier.size(74.dp))
        Column(Modifier.weight(1f)) {
            Eyebrow("${recipe.minutes} min prep")
            Heading(recipe.name, 23)
        }
        RoundAction(if (favorite) "Remove from favorites" else "Save to favorites", Glyph.HEART, filled = favorite) {
            s.vm.favorite(recipe.id)
        }
    }
    if (logged && !recipe.matches(s.profile)) Note("This past entry is outside your current preferences.")
    if (!skipped) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Servings", fontWeight = FontWeight.SemiBold)
                Detail(nutrition(serving, s.profile))
            }
            RoundAction("Decrease servings", Glyph.MINUS) { quantity = (quantity - .25).coerceAtLeast(.25) }
            Text(portion(quantity), Modifier.padding(horizontal = 9.dp), fontSize = 18.sp)
            RoundAction("Increase servings", Glyph.PLUS) { quantity = (quantity + .25).coerceAtMost(10.0) }
        }
        if (item.day <= s.today) {
            Primary(if (logged) "Save changes" else "Confirm meal", Modifier.fillMaxWidth(), Glyph.CHECK) {
                apply(serving.copy(status = Status.LOGGED))
            }
        }
        if (!logged) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Secondary("Swap", Modifier.weight(1f), Glyph.SWAP) { s.swap(item) }
                Secondary(if (item.pinned) "Unpin" else "Pin meal", Modifier.weight(1f)) {
                    apply(serving.copy(pinned = !item.pinned))
                }
            }
            if (quantity != item.amount) Secondary("Save planned portion", Modifier.fillMaxWidth()) { apply(serving) }
            if (item.day == s.today) {
                TextButton({ s.show(Panel(DialogType.FOOD, item.day, replacesId = item.id)) }, Modifier.fillMaxWidth()) {
                    Text("I ate something else")
                }
            }
        }
    } else {
        Primary("Restore to plan", Modifier.fillMaxWidth()) { apply(item.copy(status = Status.PLANNED)) }
    }
    if (!logged && !skipped) {
        val reason = if (favorite) "One of your favorites." else "Fits your ${s.profile.minutes}-minute prep limit."
        Note(reason + if (s.profile.target != null) " Portion based on your daily target." else " Adjust the portion before logging.")
    }
    if (recipe.allergens.isNotEmpty()) Detail("Contains ${recipe.allergens.joinToString().lowercase()}.", color = colors.tertiary)
    Heading("Ingredients", 21)
    recipe.ingredients.forEach { (food, grams) ->
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(food.name, Modifier.weight(1f), fontSize = 14.sp)
            Detail("${portion(grams * quantity)} g")
        }
    }
    Heading("Preparation", 21)
    Text(recipe.method, fontSize = 15.sp, lineHeight = 22.sp)
    Detail("Estimated from USDA FoodData Central${if (recipe.ingredients.any { it.first == Foods.paneer }) " and the Amul paneer label" else ""}. Prep times assume cooked ingredients are ready as listed. Photos are illustrative. Check labels for allergens and cross-contact.")
    when {
        logged -> ConfirmRemove("Remove from log") { s.vm.remove(item); s.show(null) }
        !skipped -> TextButton({ apply(item.copy(status = Status.SKIPPED)) }, Modifier.fillMaxWidth()) { Text("Skip this meal") }
    }
}

@Composable
fun SwapEditor(s: Session, original: Item) {
    val p = s.profile
    val slot = original.slot ?: return
    val options = remember(original, p) { Planner.suggest(original.day, slot, p, swap = original) }
    val label = slot.title.lowercase()
    SheetTitle("Swap $label", s)
    Detail("Instead of ${original.name}" + if (p.hideCalories) "" else " · ${number(original.calories())} kcal")
    if (options.isEmpty()) {
        Note("No other recipes match your filters for this meal. You can keep this suggestion or add food manually.")
        Secondary("Keep meal", Modifier.fillMaxWidth()) { s.show(null) }
        return
    }
    var chosenRecipeId by rememberSaveable { mutableStateOf<String?>(null) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val chosen = options.firstOrNull { it.recipeId == chosenRecipeId } ?: options.first()
    val visible = if (expanded) options else options.take(3)
    visible.forEach { food ->
        val recipe = food.recipe()!!
        val checked = chosen.id == food.id && chosen.recipeId == food.recipeId
        val shape = RoundedCornerShape(18.dp)
        Row(Modifier.fillMaxWidth().clip(shape).background(if (checked) colors.secondaryContainer else colors.surfaceContainer)
            .border(1.dp, if (checked) colors.primary else colors.outlineVariant, shape)
            .semantics { selected = checked }.clickable { chosenRecipeId = food.recipeId }.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            RecipeArt(recipe, Modifier.size(53.dp))
            Column(Modifier.weight(1f)) {
                Text(food.name, fontWeight = FontWeight.SemiBold)
                Detail(nutrition(food, p))
                Detail("${recipe.minutes} min · ${amount(food)}")
                if (recipe.allergens.isNotEmpty()) Detail("Contains ${recipe.allergens.joinToString().lowercase()}", color = colors.tertiary)
            }
            if (checked) Symbol(Glyph.CHECK)
        }
    }
    if (!expanded && visible.size < options.size) {
        TextButton({ expanded = true }, Modifier.fillMaxWidth()) { Text("Show ${options.size - visible.size} more meals") }
    }
    val before = s.journal.on(original.day).projected()
    val after = before - original.calories() + chosen.calories()
    Note((if (p.hideCalories) "" else "Day plan   ${number(before)} → ${number(after)} kcal. ") + "Your food log stays the same.")
    Primary("Swap $label", Modifier.fillMaxWidth(), Glyph.SWAP) {
        s.vm.save(chosen.copy(pinned = original.pinned))
        s.show(null)
    }
}

@Composable
fun FoodEditor(s: Session, day: Long, entry: Item?, replaces: Item?, initialSlot: Slot?) {
    var slot by rememberSaveable { mutableStateOf(entry?.slot ?: replaces?.slot ?: initialSlot) }
    var editing by rememberSaveable { mutableStateOf(entry != null) }
    var input by rememberSaveable { mutableStateOf("") }
    var foodId by rememberSaveable { mutableStateOf(entry?.source) }
    var name by rememberSaveable { mutableStateOf(entry?.name.orEmpty()) }
    var calories by rememberSaveable { mutableStateOf(entry?.let { portion(it.kcal) }.orEmpty()) }
    var protein by rememberSaveable { mutableStateOf(entry?.protein?.let { portion(it) }.orEmpty()) }
    var amount by rememberSaveable { mutableStateOf(entry?.let { portion(it.amount) } ?: "100") }
    var unit by rememberSaveable { mutableStateOf(PortionUnit.GRAMS) }
    var builder by rememberSaveable { mutableStateOf<String?>(null) }
    var savedSource by rememberSaveable { mutableStateOf<String?>(null) }
    val id = rememberSaveable { entry?.id ?: UUID.randomUUID().toString() }
    val p = s.profile
    val builderId = builder
    if (builderId != null) {
        RecipeBuilder(s, builderId) { builder = null }
        return
    }
    val saved = s.journal.savedRecipes.firstOrNull { it.source == savedSource && it.usable }
    SheetTitle(if (entry == null) "Add other food" else "Edit food", s)
    MealDestination(day, slot, replaces == null) { slot = it }
    if (replaces != null) Note("Logging this food will mark ${replaces.name} as skipped. You can restore it in Meals.")
    val selection = Foods.all.find { it.sourceLabel() == foodId }
    if (!editing) {
        Field("Search foods", input) { input = it }
        Secondary("Enter from a label", Modifier.fillMaxWidth(), Glyph.PLUS) {
            foodId = null; savedSource = null; name = input.trim(); amount = "1"; editing = true
        }
        Eyebrow("My recipes")
        Secondary("New recipe", Modifier.fillMaxWidth(), Glyph.PLUS) { builder = UUID.randomUUID().toString() }
        s.journal.savedRecipes.filter { it.recipe.name.contains(input.trim(), true) }.forEach { recipe ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    SummaryRow(recipe.recipe.name, if (recipe.usable) "" else "Edit ingredients") {
                        if (!recipe.usable) builder = recipe.recipe.id else {
                            foodId = null
                            name = recipe.recipe.name
                            savedSource = recipe.source
                            amount = "1"
                            editing = true
                        }
                    }
                }
                RoundAction("Edit ${recipe.recipe.name}", Glyph.SETTINGS, plain = true) { builder = recipe.recipe.id }
            }
        }
        val recent = s.journal.items.asReversed().filter { it.recipeId == null && it.status == Status.LOGGED }.distinctBy { it.name }.take(4)
        if (recent.isNotEmpty() && input.isBlank()) {
            Eyebrow("Recently logged")
            recent.forEach { item ->
                TextButton({
                    name = item.name; foodId = item.source; savedSource = null
                    unit = PortionUnit.GRAMS; amount = portion(item.amount)
                    calories = portion(item.kcal); protein = item.protein?.let { portion(it) }.orEmpty()
                    editing = true
                }) { Text(item.name + " · " + amount(item)) }
            }
        }
        Eyebrow("Food catalogue")
        Detail("Choose a food for grams or available household measures. Check packaged ingredients separately.")
        val matches = Foods.all.filter { input.isBlank() || it.matchesIngredient(input.trim()) }
        if (matches.isEmpty()) Detail("No matching food. Enter the values from the package.")
        matches.forEach { food ->
            Row(Modifier.fillMaxWidth().clickable {
                foodId = food.sourceLabel(); savedSource = null; unit = PortionUnit.GRAMS
                name = food.name; amount = "100"; editing = true
            }.heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(food.name, fontSize = 15.sp)
                    if (!p.hideCalories) Detail("${number(food.kcal)} kcal per 100 g")
                }
                Symbol(Glyph.PLUS, 18, colors.primary)
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
        return
    }
    if (selection != null) {
        Heading(selection.name, 22)
        Detail(selection.sourceLabel())
        if (selection.allergens.isNotEmpty()) Note("Contains ${selection.allergens.joinToString().lowercase()}.")
    } else if (saved != null) {
        Heading(saved.recipe.name, 22)
        Detail("One serving is 1 of ${saved.recipe.servings} from the whole recipe.")
        if (saved.recipe.directions.isNotBlank()) Detail(saved.recipe.directions)
        val allergens = saved.foodItems().flatMap { it.first.allergens }.toSortedSet()
        if (allergens.isNotEmpty()) Note("Contains ${allergens.joinToString().lowercase()}.")
    } else {
        Field("Food name", name) { name = it }
        Field("Calories per serving (kcal)", calories, numeric = true) { calories = it }
        Field("Protein per serving (g, optional)", protein, numeric = true) { protein = it }
    }
    if (selection == null) Field("Servings", amount, numeric = true) { amount = it }
    else PortionField(selection, unit, amount, onUnit = { unit = it; amount = "" }, onQuantity = { amount = it })
    val qty = if (entry != null && unit == PortionUnit.GRAMS && amount == portion(entry.amount)) entry.amount
        else amount.toDoubleOrNull()?.let { it * (selection?.gramsPer(unit) ?: 1.0) }
    val kcal = saved?.kcal ?: selection?.let { if (entry?.source == it.sourceLabel()) entry.kcal else it.kcal / 100 }
        ?: if (entry != null && calories == portion(entry.kcal)) entry.kcal else calories.toDoubleOrNull()
    val grams = if (saved != null) saved.protein else if (selection != null) {
        if (entry?.source == selection.sourceLabel()) entry.protein else selection.protein / 100
    } else if (entry != null && protein == entry.protein?.let(::portion).orEmpty()) entry.protein else protein.toDoubleOrNull()
    val valid = name.isNotBlank() && qty != null && qty > 0 && qty <= (if (selection == null) 100.0 else 10000.0)
        && kcal != null && kcal in 0.0..50000.0 && (grams != null && grams in 0.0..10000.0 || protein.isEmpty())
    val result = if (valid) Item(id, day, name.trim(), kcal!!, grams, qty!!,
        slot = slot, portionLabel = if (selection != null && unit != PortionUnit.GRAMS) "$amount ${unit.label}"
            else entry?.portionLabel?.takeIf { qty == entry.amount },
        source = saved?.source ?: selection?.sourceLabel() ?: foodId ?: "Manual entry", grams = selection != null) else null
    if (result != null && nutrition(result, p).isNotBlank()) Note(nutrition(result, p))
    if (result == null) Detail("Enter a food, calorie value and positive amount.")
    Primary(if (entry == null) "Log food" else "Save changes", Modifier.fillMaxWidth(), enabled = valid) {
        result?.let { s.vm.save(it, replaces); s.show(null) }
    }
    if (entry != null) ConfirmRemove("Delete entry") { s.vm.remove(entry); s.show(null) }
    else TextButton({ editing = false; calories = ""; protein = ""; foodId = null; savedSource = null }) {
        Text("Choose another food")
    }
}

@Composable
private fun MealDestination(day: Long, slot: Slot?, editable: Boolean, select: (Slot?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Detail(date(day, "EEE, d MMM yyyy"), Modifier.weight(1f))
        Box {
            if (editable) {
                OutlinedButton({ open = true }) { Text((slot?.title ?: "Other") + "  ▾") }
                DropdownMenu(open, { open = false }) {
                    (Slot.entries + listOf(null)).forEach { option ->
                        DropdownMenuItem(text = { Text(option?.title ?: "Other") }, onClick = {
                            select(option)
                            open = false
                        })
                    }
                }
            } else Text(slot?.title ?: "Other")
        }
    }
}
