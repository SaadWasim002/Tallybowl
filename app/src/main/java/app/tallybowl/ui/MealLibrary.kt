package app.tallybowl.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tallybowl.model.*
import java.io.Serializable
import java.util.UUID

@Composable
internal fun FavouriteButton(s: Session, key: Favourite) {
    val selected = key in s.journal.favourites
    RoundAction(if (selected) "Remove from favourites" else "Save to favourites", Glyph.HEART, filled = selected) {
        s.vm.favourite(key)
    }
}

@Composable
internal fun EntryArt(journal: Journal, item: Item) {
    val recipe = item.recipe()
    if (recipe != null) RecipeArt(recipe, Modifier.size(48.dp))
    else FoodThumbnail(itemPhoto(journal, item))
}

internal fun itemPhoto(journal: Journal, item: Item): String? {
    val key = item.favourite() ?: return null
    return when (key.kind) {
        FoodKind.PERSONAL_RECIPE -> journal.savedRecipes.find { it.recipe.id == key.ref }?.recipe?.photo
        FoodKind.PERSONAL_FOOD -> journal.personalFoods.find { it.id == key.ref }?.photo
        else -> null
    }
}

@Composable
internal fun QuickAdd(s: Session) {
    val options = remember(s.journal) { s.journal.quickMeals() }
    if (options.isEmpty()) return
    var expanded by rememberSaveable { mutableStateOf(false) }
    val state by s.vm.state.collectAsStateWithLifecycle()
    Spacer(Modifier.height(18.dp))
    Heading("Quick add", 24)
    Column(Modifier.padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val visible = if (expanded) options else options.take(3)
        visible.forEach { choice ->
            val meal = s.journal.savedMeals.find { it.meal.id == choice.mealId }
            val open = { s.show(Panel(DialogType.QUICK, s.today, slot = choice.slot, quick = choice)) }
            val canApply = s.journal.canQuickAdd(s.today, choice.slot) &&
                (meal == null || choice.items.all { it.latestSnapshot(s.journal) == it })
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainer).padding(6.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.weight(1f).clickable(onClick = open), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (meal?.meal?.photo != null) FoodThumbnail(meal.meal.photo)
                    else EntryArt(s.journal, choice.items.first())
                    Column(Modifier.weight(1f)) {
                        Text(choice.title, fontWeight = FontWeight.SemiBold)
                        Detail(choiceDescription(choice.items, choice.slot))
                    }
                }
                TextButton({
                    if (canApply) s.vm.addMeal(s.today, choice.slot, choice.items, false, MealAction.QUICK, newId())
                    else open()
                }, enabled = !state.busy) { Text(if (choice.repeat) "Repeat" else "Add") }
            }
        }
        if (options.size > 3) TextButton({ expanded = !expanded }) { Text(if (expanded) "Show less" else "See all") }
    }
}

internal fun choiceDescription(items: List<Item>, slot: Slot?) =
    "${slot?.title ?: "Other"} · ${if (items.size == 1) amount(items.single()) else "${items.size} items"}"

internal fun newId() = UUID.randomUUID().toString()

@Composable
internal fun MealMenu(s: Session, day: Long, slot: Slot?, members: List<Item>) {
    var open by remember { mutableStateOf(false) }
    val logged = members.any { it.status == Status.LOGGED }
    val planned = members.any { it.status == Status.PLANNED }
    Box {
        RoundAction("${slot?.title ?: "Other"} actions", Glyph.MORE, plain = true) { open = true }
        DropdownMenu(open, { open = false }) {
            if (logged) DropdownMenuItem(text = { Text("Copy meal") }, onClick = {
                open = false
                s.show(Panel(DialogType.COPY, day, slot = slot))
            })
            if (planned) DropdownMenuItem(text = { Text("Copy plan") }, onClick = {
                open = false
                s.show(Panel(DialogType.COPY, day, slot = slot, planned = true))
            })
            if (logged || planned) DropdownMenuItem(text = { Text("Save as meal") }, onClick = {
                open = false
                s.show(Panel(DialogType.SAVE_MEAL, day, slot = slot))
            })
        }
    }
}

private data class PortionDraft(val item: Item, val text: String = portion(item.amount), val selected: Boolean = true) : Serializable {
    fun selectedItem(): Item? {
        val value = text.toDoubleOrNull()?.takeIf { it > 0 && it <= if (item.grams) 10_000.0 else 100.0 } ?: return null
        return if (selected) item.copy(amount = if (text == portion(item.amount)) item.amount else value,
            portionLabel = item.portionLabel?.takeIf { text == portion(item.amount) }) else null
    }
}

private data class MealDraft(val portions: List<PortionDraft>) : Serializable {
    val items get() = portions.mapNotNull { it.selectedItem() }
    val valid get() = items.isNotEmpty() && portions.count { it.selected } == items.size
    fun set(index: Int, value: PortionDraft) = MealDraft(portions.toMutableList().apply { set(index, value) })
}

@Composable
private fun MealPortions(s: Session, draft: MealDraft, compareSources: Boolean, change: (MealDraft) -> Unit) {
    draft.portions.forEachIndexed { index, part ->
        val item = part.item
        val latest = if (compareSources) item.latestSnapshot(s.journal) else null
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainer).padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                EntryArt(s.journal, item)
                Column(Modifier.weight(1f)) {
                    Text(item.name, fontWeight = FontWeight.SemiBold)
                    Detail(listOf(amount(item), nutrition(item, s.profile)).filter(String::isNotBlank).joinToString(" · "))
                }
                Checkbox(part.selected, { change(draft.set(index, part.copy(selected = it))) },
                    Modifier.semanticsLabel("Include ${item.name}"))
            }
            if (part.selected) {
                Field(if (item.grams) "Amount (g)" else "Servings", part.text, numeric = true) {
                    change(draft.set(index, part.copy(text = it)))
                }
                val fit = item.fit(s.journal)
                if (fit != FoodFit.FITS) Detail(fit.label, color = colors.tertiary)
                if (compareSources && latest != item) {
                    if (latest == null) Detail("Saved portion · Original source unavailable")
                    else {
                        val updated = nutrition(latest, s.profile)
                        Detail(if (updated.isBlank()) "Source updated · ${latest.name}" else "Source updated · ${latest.name} · $updated")
                        TextButton({ change(draft.set(index, part.copy(item = latest))) }) { Text("Use updated values") }
                    }
                }
            }
        }
    }
}

@Composable
internal fun SaveMealEditor(s: Session, source: List<Item>, slot: Slot?, existing: MealWithComponents? = null,
                            suggestedName: String = "", selectedIds: Set<String>? = null, close: () -> Unit) {
    val original = existing?.meal
    val busy by s.vm.state.collectAsStateWithLifecycle()
    val id = rememberSaveable { original?.id ?: newId() }
    var name by rememberSaveable { mutableStateOf(original?.name ?: suggestedName) }
    var destination by rememberSaveable { mutableStateOf(if (original != null) original.slot else slot) }
    var photo by rememberSaveable { mutableStateOf(original?.photo) }
    var pin by rememberSaveable { mutableStateOf(original?.pinned ?: false) }
    var draft by rememberSaveable {
        mutableStateOf(MealDraft(source.map { PortionDraft(it, selected = selectedIds == null || it.id in selectedIds) }))
    }
    BackHandler(onBack = close)
    SheetTitle(if (original == null) "Save as meal" else "Edit saved meal", s, close)
    FoodPhotoField(photo) { photo = it }
    Field("Meal name", name) { name = it }
    PickLabel("Default meal", destination?.title ?: "Other", Slot.entries + listOf(null), { it?.title ?: "Other" }) { destination = it }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text("Pin for Quick add", Modifier.weight(1f))
        Switch(pin, { pin = it }, Modifier.semanticsLabel("Pin for Quick add"))
    }
    MealPortions(s, draft, compareSources = original != null) { draft = it }
    Primary("Save meal", Modifier.fillMaxWidth(), enabled = name.isNotBlank() && draft.valid && !busy.busy) {
        s.vm.saveMeal(SavedMeal(id, name.trim(), destination, pin, photo), draft.items, close)
    }
    if (original != null) ConfirmRemove("Delete saved meal") { s.vm.deleteMeal(original, close) }
}

@Composable
internal fun CopyMealEditor(s: Session, title: String, source: List<Item>, initialDay: Long, initialSlot: Slot?,
                            startPlanned: Boolean = false, compareSources: Boolean = false,
                            onEdit: (() -> Unit)? = null, onSaveTemplate: (() -> Unit)? = null,
                            replacesId: String? = null, close: () -> Unit = { s.show(null) }) {
    var day by rememberSaveable { mutableLongStateOf(initialDay) }
    var slot by rememberSaveable { mutableStateOf(initialSlot) }
    var planned by rememberSaveable { mutableStateOf(startPlanned || day > s.today) }
    var draft by rememberSaveable { mutableStateOf(MealDraft(source.map { PortionDraft(it) })) }
    var replace by rememberSaveable { mutableStateOf(s.journal.canQuickAdd(initialDay, initialSlot)) }
    var reviewed by rememberSaveable { mutableStateOf(false) }
    val operation = rememberSaveable { newId() }
    val busy by s.vm.state.collectAsStateWithLifecycle()
    val pending = s.journal.on(day).any { it.slot == slot && it.status == Status.PLANNED }
    val fits = draft.items.map { it.fit(s.journal) }
    val canUse = !planned || (slot != null && FoodFit.CONFLICT !in fits && (FoodFit.REVIEW !in fits || reviewed))
    BackHandler(onBack = close)
    SheetTitle(title, s, close)
    if (onEdit != null || onSaveTemplate != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (onEdit != null) TextButton(onEdit) { Text("Edit saved meal") }
        if (onSaveTemplate != null) TextButton(onSaveTemplate) { Text("Save as meal") }
    }
    if (replacesId == null) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundAction("Previous date", Glyph.BACK, plain = true) {
                day--
                if (day < s.today) planned = false
            }
            Text(date(day), Modifier.weight(1f))
            if (day < s.today + 1) RoundAction("Next date", Glyph.ARROW, plain = true) {
                day++
                if (day > s.today) planned = true
            }
        }
        Choices(listOf("Today", "Tomorrow"), (day - s.today).toInt()) {
            day = s.today + it
            planned = it == 1
        }
        PickLabel("Meal", slot?.title ?: "Other", Slot.entries + listOf(null), { it?.title ?: "Other" }) { slot = it }
        if (day == s.today) Choices(listOf("Log now", "Add to plan"), if (planned) 1 else 0) { planned = it == 1 }
    } else {
        Detail(choiceDescription(source, slot) + " · " + date(day))
        Detail("This replaces the selected planned item.")
    }
    MealPortions(s, draft, compareSources) { draft = it; reviewed = false }
    if (pending && replacesId == null) Choices(listOf("Add alongside", "Replace planned items"), if (replace) 1 else 0) { replace = it == 1 }
    if (FoodFit.REVIEW in fits) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(reviewed, { reviewed = it }, Modifier.semanticsLabel("I checked these ingredients"))
            Text("I checked these ingredients")
        }
    }
    if (planned && slot == null) Detail("Choose a meal slot for planned foods.")
    if (planned && FoodFit.CONFLICT in fits) Note("Remove items outside your food preferences before adding to the plan.")
    Primary(if (planned) "Add to plan" else "Log ${draft.items.size} ${if (draft.items.size == 1) "item" else "items"}",
        Modifier.fillMaxWidth(), enabled = draft.valid && canUse && (FoodFit.REVIEW !in fits || reviewed) && !busy.busy) {
        val action = if (pending && replace) MealAction.REPLACE_PENDING else MealAction.SIDE_BY_SIDE
        s.vm.addMeal(day, slot, draft.items, planned, action, operation, reviewed, replacesId, close)
    }
}

@Composable
internal fun PlanSavedMealPicker(s: Session, meal: MealWithComponents, add: (List<Item>) -> Unit, close: () -> Unit) {
    var draft by rememberSaveable { mutableStateOf(MealDraft(meal.foods.map { PortionDraft(it) })) }
    SheetTitle(meal.meal.name, s, close)
    MealPortions(s, draft, compareSources = true) { draft = it }
    Primary("Add to plan", Modifier.fillMaxWidth(), enabled = draft.valid) { add(draft.items) }
}

@Composable
internal fun <T> PickLabel(title: String, value: String, options: List<T>, label: (T) -> String, select: (T) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.fillMaxWidth()) {
        SummaryRow(title, value) { open = true }
        DropdownMenu(open, { open = false }) {
            options.forEach { option ->
                DropdownMenuItem(text = { Text(label(option)) }, onClick = { select(option); open = false })
            }
        }
    }
}
