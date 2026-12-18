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
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun SheetTitle(text: String, s: Session, close: () -> Unit = { s.show(null) }) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Heading(text, 26, Modifier.weight(1f))
        RoundAction("Close", Glyph.CLOSE, plain = true, onClick = close)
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
        RoundAction(if (favorite) "Remove from favourites" else "Save to favourites", Glyph.HEART, filled = favorite) {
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
                    Text("Choose a different meal")
                }
            }
        }
    } else {
        Primary("Restore to plan", Modifier.fillMaxWidth()) { apply(item.copy(status = Status.PLANNED)) }
    }
    if (!logged && !skipped) {
        val reason = if (favorite) "One of your favourites." else "Fits your ${s.profile.minutes}-minute prep limit."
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
fun FoodEditor(s: Session, day: Long, entry: Item?, replaces: Item?, initialSlot: Slot?, scroll: ScrollState,
               addToPlan: ((List<Item>) -> Unit)? = null, close: () -> Unit = { s.show(null) }) {
    var slot by rememberSaveable { mutableStateOf(entry?.slot ?: replaces?.slot ?: initialSlot) }
    var input by rememberSaveable { mutableStateOf("") }
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var builtInId by rememberSaveable { mutableStateOf<String?>(null) }
    var mealId by rememberSaveable { mutableStateOf<String?>(null) }
    val addItem: ((Item) -> Unit)? = addToPlan?.let { add -> { item -> add(listOf(item)) } }
    var builder by rememberSaveable { mutableStateOf<String?>(null) }
    var personalEditor by rememberSaveable { mutableStateOf<String?>(null) }
    var personalId by rememberSaveable { mutableStateOf<String?>(null) }
    var recipeId by rememberSaveable { mutableStateOf<String?>(null) }
    var catalogueId by rememberSaveable { mutableStateOf<String?>(null) }
    var recentId by rememberSaveable { mutableStateOf<String?>(null) }
    val id = rememberSaveable { entry?.id ?: UUID.randomUUID().toString() }
    val p = s.profile
    val foods = s.journal.personalFoods
    val query = input.trim()
    LaunchedEffect(builder, personalEditor, personalId, recipeId, catalogueId, recentId, builtInId, mealId) { scroll.scrollTo(0) }
    builder?.let { recipeKey ->
        val template = Foods.all.find { it.sourceLabel() == catalogueId }?.personalVersion(recipeKey)
            ?: recipesById[builtInId]?.personalVersion(recipeKey)
        RecipeBuilder(s, recipeKey, template) {
            builder = null
            catalogueId = null
            builtInId = null
            input = ""
            tab = 0
        }
        return
    }
    personalEditor?.let {
        PersonalFoodForm(s, it, query, day, slot, replaces, id, addItem) {
            personalEditor = null
            input = ""
        }
        return
    }
    val chosenMeal = s.journal.savedMeals.find { it.meal.id == mealId }
    if (chosenMeal != null && addToPlan != null) {
        PlanSavedMealPicker(s, chosenMeal, addToPlan) { mealId = null }
        return
    }
    if (addToPlan == null) SheetTitle(if (entry == null) "Add food" else "Edit food", s, close)
    MealDestination(day, slot, replaces == null && addToPlan == null) { slot = it }
    if (replaces != null) Note("Logging this food will mark ${replaces.name} as skipped. You can restore it in Meals.")
    val personal = foods.find { it.id == personalId }
    val snapshot = entry ?: s.journal.items.find { it.id == recentId }
    val saved = s.journal.savedRecipes.find { it.recipe.id == recipeId && it.usable }
    val selection = Foods.all.find { it.sourceLabel() == (snapshot?.source ?: catalogueId) }
    val builtIn = recipesById[builtInId]
    if (personal == null && snapshot == null && selection == null && saved == null && builtIn == null) {
        Field("Search foods", input) { input = it }
        Choices(listOf("All foods", "Favourites", "Saved meals"), tab) { tab = it }
        fun visible(kind: FoodKind, ref: String) = tab == 0 || tab == 1 && Favourite(kind, ref) in s.journal.favourites
        val mine = foods.filter { visible(FoodKind.PERSONAL_FOOD, it.id) &&
            (it.name.contains(query, true) || it.brand.contains(query, true)) }
        val recipes = s.journal.savedRecipes.filter { visible(FoodKind.PERSONAL_RECIPE, it.recipe.id) && it.recipe.name.contains(query, true) }
        val matches = Foods.search(query).filter { visible(FoodKind.CATALOGUE, it.source) }
        val builtIns = catalog.filter { (tab == 1 || query.isNotBlank() || addToPlan != null) &&
            visible(FoodKind.BUILT_IN_RECIPE, it.id) &&
            (it.name.contains(query, true) || it.aliases.any { alias -> alias.contains(query, true) }) }
            .sortedBy { if (it.name.equals(query, true) || it.aliases.any { alias -> alias.equals(query, true) }) 0 else 1 }
        val meals = s.journal.savedMeals.filter { it.meal.name.contains(query, true) &&
            (tab == 2 || visible(FoodKind.SAVED_MEAL, it.meal.id)) }
        val empty = mine.isEmpty() && recipes.isEmpty() && matches.isEmpty() && builtIns.isEmpty() && meals.isEmpty()
        if (tab != 0 && empty) Detail(if (tab == 1) "Foods and meals you favourite appear here." else "Save a combination from Meals to find it here.")
        if (tab == 0) {
        if (empty) Detail("No matches yet. Save this food to use it again.")
        Secondary(if (empty) "Create “$query”" else "Create food", Modifier.fillMaxWidth(), Glyph.PLUS) {
            personalEditor = UUID.randomUUID().toString()
        }
        Secondary("Create recipe", Modifier.fillMaxWidth(), Glyph.PLUS) { builder = UUID.randomUUID().toString() }
        }
        if (meals.isNotEmpty() && (tab != 0 || query.isNotBlank())) {
            meals.forEach { meal ->
                val key = Favourite(FoodKind.SAVED_MEAL, meal.meal.id)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clickable {
                        if (addToPlan != null) mealId = meal.meal.id
                        else s.show(Panel(DialogType.SAVED_MEAL, day, itemId = meal.meal.id, slot = slot, replacesId = replaces?.id))
                    }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (meal.meal.photo != null) FoodThumbnail(meal.meal.photo)
                        else EntryArt(s.journal, meal.foods.first())
                        Column(Modifier.weight(1f)) {
                            Text(meal.meal.name)
                            Detail(choiceDescription(meal.foods, meal.meal.slot))
                        }
                    }
                    val ready = s.journal.canQuickAdd(day, slot) && meal.foods.all {
                        it.fit(s.journal) == FoodFit.FITS && it.latestSnapshot(s.journal) == it
                    }
                    FavouriteButton(s, key)
                    RoundAction("Add ${meal.meal.name}", Glyph.PLUS, plain = true) {
                        if (addToPlan != null) mealId = meal.meal.id
                        else if (ready && day <= s.today && replaces == null) {
                            s.vm.addMeal(day, slot, meal.foods, false, MealAction.QUICK, newId(), onSaved = { s.show(null) })
                        } else s.show(Panel(DialogType.SAVED_MEAL, day, itemId = meal.meal.id, slot = slot, replacesId = replaces?.id))
                    }
                }
            }
        }
        if (mine.isNotEmpty()) Eyebrow("My foods")
        mine.forEach { food ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clickable { personalId = food.id }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    FoodThumbnail(food.photo)
                    Column(Modifier.weight(1f)) {
                        Text(food.name, fontWeight = FontWeight.SemiBold)
                        val basis = if (food.per100g) "100 g" else food.serving.ifBlank { "serving" }
                        Detail(listOfNotNull(food.brand.takeIf { it.isNotBlank() },
                            if (p.hideCalories) basis else "${number(food.kcal)} kcal / $basis").joinToString(" · "))
                    }
                }
                FavouriteButton(s, Favourite(FoodKind.PERSONAL_FOOD, food.id))
                RoundAction("Edit ${food.name}", Glyph.SETTINGS, plain = true) { personalEditor = food.id }
            }
        }
        if (recipes.isNotEmpty()) Eyebrow("My recipes")
        recipes.forEach { recipe ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    Row(Modifier.fillMaxWidth().clickable {
                        if (!recipe.usable) builder = recipe.recipe.id else recipeId = recipe.recipe.id
                    }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FoodThumbnail(recipe.recipe.photo)
                        Text(recipe.recipe.name, Modifier.weight(1f))
                    }
                }
                FavouriteButton(s, Favourite(FoodKind.PERSONAL_RECIPE, recipe.recipe.id))
                RoundAction("Edit ${recipe.recipe.name}", Glyph.SETTINGS, plain = true) { builder = recipe.recipe.id }
            }
        }
        val recent = s.journal.items.asReversed().filter { it.recipeId == null && it.status == Status.LOGGED }
            .distinctBy { it.personalFoodId ?: it.source + it.name }.take(4)
        if (tab == 0 && recent.isNotEmpty() && query.isEmpty()) {
            Eyebrow("Recent")
            recent.forEach { item ->
                TextButton({ recentId = item.id }) {
                    if (item.personalFoodId != null) {
                        FoodThumbnail(foods.find { it.id == item.personalFoodId }?.photo)
                        Spacer(Modifier.width(12.dp))
                    }
                    Text(item.name + " · " + amount(item))
                }
            }
        }
        val exact = if (query.isBlank()) emptyList() else matches.takeWhile { (it.searchRank(query) ?: 2) < 2 }
        exact.forEach { food -> CatalogueRow(food, p) { catalogueId = food.sourceLabel() } }
        builtIns.forEach { recipe ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f).clickable { builtInId = recipe.id }.padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecipeArt(recipe, Modifier.size(48.dp))
                    Column(Modifier.weight(1f)) {
                        Text(recipe.name)
                        Detail("Meal · ${recipe.slot.title}")
                    }
                }
                FavouriteButton(s, Favourite(FoodKind.BUILT_IN_RECIPE, recipe.id))
            }
        }
        if (matches.size > exact.size) Eyebrow("Food catalogue")
        matches.drop(exact.size).forEach { food -> CatalogueRow(food, p) { catalogueId = food.sourceLabel() } }
        return
    }
    fun back() {
        personalId = null
        recipeId = null
        catalogueId = null
        recentId = null
        builtInId = null
    }
    if (personal != null) {
        FoodThumbnail(personal.photo, 80.dp)
        Heading(personal.name, 22)
        if (personal.brand.isNotBlank()) Detail(personal.brand)
        if (personal.allergens.isNotBlank()) Note("Allergens · ${personal.allergens}")
        PersonalPortion(s, personal, day, slot, id, true, false, replaces, addItem)
    } else {
        val base = when {
            snapshot != null -> snapshot.copy(id = id, day = day, slot = slot)
            selection != null -> Item(id, day, selection.name, selection.kcal / 100, selection.protein / 100,
                100.0, slot = slot, source = selection.sourceLabel(), grams = true)
            saved != null -> saved.item(day, slot).copy(id = id)
            builtIn != null -> Item(id, day, builtIn.name, builtIn.kcal, builtIn.protein,
                recipeId = builtIn.id, slot = slot, source = CATALOGUE_RECIPE_SOURCE)
            else -> return
        }
        if (base.personalFoodId != null) FoodThumbnail(foods.find { it.id == base.personalFoodId }?.photo, 80.dp)
        if (saved != null) FoodThumbnail(saved.recipe.photo, 80.dp)
        if (builtIn != null) RecipeArt(builtIn, Modifier.size(80.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Heading(base.name, 22, Modifier.weight(1f))
            base.favourite()?.let { FavouriteButton(s, it) }
        }
        if (selection != null) {
            val batch = selection.preparation
            if (batch == null) Detail(selection.sourceLabel()) else {
                Detail("Estimated batch · ${batch.finishedGrams} g · ${batch.servings} portions")
                Detail(batch.parts.joinToString(" · ") { (food, weight) -> "${food.name} $weight g" })
            }
            if (selection.allergens.isNotEmpty()) Note("Contains ${selection.allergens.joinToString().lowercase()}.")
        }
        if (saved != null) {
            Detail("One serving is 1 of ${saved.recipe.servings} from the whole recipe.")
            if (saved.recipe.directions.isNotBlank()) Detail(saved.recipe.directions)
            val allergens = saved.allergens.toSortedSet()
            if (allergens.isNotEmpty()) Note("Contains ${allergens.joinToString().lowercase()}.")
        }
        FoodPortion(s, base, selection, entry != null, replaces, addItem, snapshot == null)
        if (snapshot == null && (selection?.measure != null || builtIn != null)) {
            Secondary("Make my version", Modifier.fillMaxWidth()) { builder = newId() }
        }
    }
    if (entry?.status == Status.PLANNED) {
        if (entry.day <= s.today) TextButton({
            s.show(Panel(DialogType.FOOD, entry.day, replacesId = entry.id, slot = entry.slot))
        }) { Text("Choose a different meal") }
        TextButton({ s.vm.save(entry.copy(status = Status.SKIPPED)) { s.show(null) } }) { Text("Skip this item") }
    } else if (entry?.status == Status.SKIPPED && entry.day >= s.today) {
        TextButton({ s.vm.save(entry.copy(status = Status.PLANNED)) { s.show(null) } }) { Text("Restore to plan") }
    }
    if (entry != null) ConfirmRemove("Delete entry") { s.vm.remove(entry); s.show(null) }
    else TextButton(::back) { Text("Choose another food") }
}

@Composable
private fun CatalogueRow(food: Food, profile: Profile, choose: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = choose).heightIn(min = 54.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(food.name, fontSize = 15.sp)
            val measure = food.measure
            val weight = measure?.grams ?: 100
            val serving = measure?.let { "1 ${it.unit.singular} · $weight g" } ?: "100 g"
            val energy = if (profile.hideCalories) "" else " · ${number(food.kcal * weight / 100)} kcal"
            Detail(serving + energy)
        }
        Symbol(Glyph.PLUS, 18, colors.primary)
    }
    HorizontalDivider(color = colors.outlineVariant)
}

@Composable
private fun FoodPortion(s: Session, base: Item, selection: Food?, editing: Boolean, replaces: Item?,
                        addToPlan: ((Item) -> Unit)?, fresh: Boolean) {
    val reference = selection?.measure?.takeIf { fresh }
    var quantity by rememberSaveable { mutableStateOf(if (reference == null) portion(base.amount) else "1") }
    var unit by rememberSaveable { mutableStateOf(reference?.unit ?: PortionUnit.GRAMS) }
    var weight by rememberSaveable(unit) { mutableStateOf(selection?.gramsPer(unit)?.let(::portion).orEmpty()) }
    var name by rememberSaveable { mutableStateOf(base.name) }
    var calories by rememberSaveable { mutableStateOf(portion(base.kcal)) }
    var protein by rememberSaveable { mutableStateOf(base.protein?.let(::portion).orEmpty()) }
    val manual = base.source == "Manual entry"
    if (manual) {
        Field("Food name", name) { name = it }
        Field("Calories per serving (kcal)", calories, numeric = true) { calories = it }
        Field("Protein per serving (g, optional)", protein, numeric = true) { protein = it }
    }
    if (selection == null) {
        base.servingName?.let { Detail("One serving · $it") }
        Field(if (base.grams) "Amount (g)" else "Servings", quantity, numeric = true) { quantity = it }
    } else PortionField(selection, unit, quantity, onUnit = {
        unit = it
        quantity = if (selection.measure?.unit == it) "1" else ""
    }, onQuantity = { quantity = it }, weight = weight, onWeight = { weight = it })
    val qty = when {
        unit == PortionUnit.GRAMS && quantity == portion(base.amount) -> base.amount
        selection != null -> selection.convertToGrams(unit, quantity, weight)
        else -> quantity.toDoubleOrNull()
    }
    val kcal = if (calories == portion(base.kcal)) base.kcal else calories.toDoubleOrNull()
    val grams = if (protein == base.protein?.let(::portion).orEmpty()) base.protein else protein.toDoubleOrNull()
    val result = if (name.isNotBlank() && qty != null && qty > 0 && qty <= (if (base.grams) 10000.0 else 100.0) &&
        kcal != null && (!manual || kcal in 0.0..50000.0 && (protein.isBlank() || grams != null && grams in 0.0..10000.0)))
        base.copy(name = name.trim(), kcal = kcal, protein = grams, amount = qty,
            portionLabel = when {
                unit == PortionUnit.GRAMS -> base.portionLabel?.takeIf { qty == base.amount }
                selection?.measure?.unit == unit -> {
                    val label = if (quantity.toDoubleOrNull() == 1.0) unit.singular else unit.label.lowercase()
                    "${portion(quantity.toDouble())} $label · ${portion(qty)} g"
                }
                else -> "$quantity ${unit.label}"
            })
    else null
    if (result != null) nutrition(result, s.profile).takeIf { it.isNotBlank() }?.let { Note(it) }
    val state by s.vm.state.collectAsStateWithLifecycle()
    val canConfirm = base.status == Status.PLANNED && base.day <= s.today
    if (canConfirm && addToPlan == null) {
        Primary("Log this item", Modifier.fillMaxWidth(), enabled = result != null && !state.busy) {
            result?.let { s.vm.save(it.copy(status = Status.LOGGED)) { s.show(null) } }
        }
    }
    val label = when {
        addToPlan != null -> "Add to plan"
        base.status == Status.PLANNED -> "Save planned portion"
        editing -> "Save changes"
        else -> "Log food"
    }
    Primary(label, Modifier.fillMaxWidth(), enabled = result != null && !state.busy) {
        result?.let { if (addToPlan != null) addToPlan(it) else s.vm.save(it, replaces) { s.show(null) } }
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
