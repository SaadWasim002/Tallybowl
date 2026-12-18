package app.tallybowl.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tallybowl.model.*

@Composable
internal fun DayPlanEditor(s: Session, day: Long, copyToday: Boolean, initialSlot: Slot?, dismiss: () -> Unit) {
    val busy by s.vm.state.collectAsStateWithLifecycle()
    val baseline = rememberSaveable { s.journal.draft(day) }
    val logged = s.journal.on(day).filter { it.status == Status.LOGGED }
    var draft by rememberSaveable {
        mutableStateOf(if (copyToday) copyDay(baseline, s.journal.on(s.today)) else baseline)
    }
    var selected by rememberSaveable { mutableStateOf(initialSlot ?: Slot.BREAKFAST) }
    var picker by rememberSaveable { mutableStateOf(false) }
    var review by rememberSaveable { mutableStateOf(copyToday) }
    var copy by rememberSaveable { mutableStateOf(false) }
    var discarded by rememberSaveable { mutableStateOf(false) }
    var reviewed by rememberSaveable { mutableStateOf(arrayListOf<String>()) }
    val scroll = rememberScrollState()
    val meal = draft.meals.first { it.slot == selected }
    val needsReview = draft.changed.flatMap { it.items }.filter { it.fit(s.journal) == FoodFit.REVIEW }
    val conflicts = draft.items.filter { it.fit(s.journal) == FoodFit.CONFLICT }
    val current = s.journal.draft(day)
    val stale = draft.changed.any { change -> current.original.first { it.slot == change.slot } !=
        baseline.original.first { it.slot == change.slot } }
    fun requestClose() {
        if (busy.busy) return
        if (draft.changed.isEmpty()) dismiss() else discarded = true
    }
    fun back() {
        when {
            picker -> picker = false
            review -> review = false
            else -> requestClose()
        }
    }
    fun addItems(items: List<Item>) {
        val copies = items.map { it.inPlan(day, selected) }
        draft = draft.update(meal.custom(meal.items + copies))
        picker = false
    }
    fun suggest(slot: Slot): PlannedMeal {
        val previous = s.journal.on(day - 1).firstOrNull { it.slot == slot && it.recipeId != null }?.recipeId
        val suggestion = if (logged.none { it.slot == slot }) Planner.suggest(day, slot, s.profile, previous).take(1) else emptyList()
        return PlannedMeal(slot, PlanMode.AUTOMATIC, suggestion)
    }

    LaunchedEffect(picker, review, selected) { scroll.scrollTo(0) }
    Dialog(::back, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BackHandler(onBack = ::back)
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
                Column(Modifier.widthIn(max = 570.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        RoundAction("Back", Glyph.BACK, plain = true, onClick = ::back)
                        Heading(if (picker) "Add item" else if (review) "Review plan" else "Edit plan", 28, Modifier.weight(1f))
                        RoundAction("Close plan editor", Glyph.CLOSE, plain = true, onClick = ::requestClose)
                    }
                    Detail(date(day, "EEEE, d MMM yyyy"), Modifier.padding(start = 12.dp, bottom = 10.dp))
                    HorizontalDivider(color = colors.outlineVariant)
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll).padding(vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when {
                            picker -> key(selected) {
                                FoodEditor(s, day, null, null, selected, scroll, addToPlan = ::addItems,
                                    close = { picker = false })
                            }
                            review -> {
                                if (copyToday) Note("Review the meals copied from today. Saving replaces tomorrow’s pending items.")
                                if (!s.profile.hideCalories) {
                                    val before = baseline.items.projected()
                                    val after = draft.items.projected()
                                    val proteinBefore = baseline.items.proteinTotal()
                                    val proteinAfter = draft.items.proteinTotal()
                                    val loggedProtein = logged.proteinTotal()?.let { " · ${number(it)} g protein" }.orEmpty()
                                    val plannedProtein = if (proteinBefore != null || proteinAfter != null) {
                                        val from = proteinBefore?.let { "${number(it)} g" } ?: "—"
                                        val to = proteinAfter?.let { "${number(it)} g" } ?: "—"
                                        "\nPlanned protein · $from → $to"
                                    } else ""
                                    Note("Logged · ${number(logged.eaten())} kcal$loggedProtein\nPlanned · ${number(before)} → ${number(after)} kcal$plannedProtein")
                                } else Note("${logged.size} logged · ${draft.items.size} planned")
                                draft.meals.forEach { group ->
                                    Heading(group.slot.title, 20)
                                    val consumed = logged.filter { it.slot == group.slot }
                                    consumed.forEach { item -> Detail("${item.name} · ${amount(item)} · Logged") }
                                    group.items.forEach { item -> Detail("${item.name} · ${amount(item)} · Planned") }
                                    if (group.items.isEmpty() && consumed.isEmpty()) Detail("Empty")
                                }
                                if (conflicts.isNotEmpty()) Note("Remove or replace ${conflicts.joinToString { it.name }} to save this plan.")
                                if (needsReview.isNotEmpty()) {
                                    Note("Check ingredients for ${needsReview.joinToString { it.name }}.")
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        val checked = needsReview.all { it.id in reviewed }
                                        Checkbox(checked, { ok ->
                                            reviewed = if (ok) ArrayList(needsReview.map { it.id }) else arrayListOf()
                                        }, Modifier.semanticsLabel("I checked these ingredients"))
                                        Text("I checked these ingredients")
                                    }
                                }
                                if (stale) Note("The saved plan changed while this editor was open. Close and reopen the editor to use the latest plan.")
                            }
                            else -> {
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton({
                                        draft = draft.copy(meals = draft.meals.map { group ->
                                            if (group.mode == PlanMode.AUTOMATIC) group.custom(group.items.filter(Item::pinned))
                                            else group
                                        })
                                    }) { Text("Build my own") }
                                    TextButton({
                                        draft = draft.copy(meals = draft.meals.map { group ->
                                            if (group.items.isEmpty() && logged.none { it.slot == group.slot }) suggest(group.slot) else group
                                        })
                                    }) { Text("Suggest for empty meals") }
                                }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Slot.entries.forEach { slot ->
                                        FilterChip(selected == slot, { selected = slot }, label = { Text(slot.title) })
                                    }
                                }
                                Heading(selected.title, 24)
                                logged.filter { it.slot == selected }.forEach {
                                    Detail("${it.name} · ${amount(it)} · Logged")
                                }
                                if (meal.items.isEmpty()) Detail(if (meal.mode == PlanMode.EMPTY) "Intentionally empty" else "No planned items")
                                meal.items.forEach { item ->
                                    key(item.id) {
                                        PlanItem(s, item, { revised ->
                                            draft = draft.update(meal.custom(meal.items.map { if (it.id == item.id) revised else it }))
                                        }, { destination ->
                                            val target = draft.meals.first { it.slot == destination }
                                            draft = draft.update(meal.custom(meal.items.filterNot { it.id == item.id }))
                                                .update(target.custom(target.items + item.copy(slot = destination)))
                                        }, {
                                            draft = draft.update(meal.custom(meal.items.filterNot { it.id == item.id }))
                                        })
                                    }
                                }
                                Secondary("Add item", Modifier.fillMaxWidth(), Glyph.PLUS) { picker = true }
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    TextButton({ copy = true }) { Text("Copy another meal") }
                                    TextButton({ draft = draft.update(suggest(selected)) }) { Text("Reset this meal") }
                                    TextButton({ draft = draft.update(meal.custom(emptyList())) }) { Text("Leave empty") }
                                }
                            }
                        }
                    }
                    if (!picker) {
                        HorizontalDivider(color = colors.outlineVariant)
                        if (review) Primary("Save plan", Modifier.fillMaxWidth().padding(vertical = 10.dp),
                            enabled = !busy.busy && !stale && conflicts.isEmpty() && needsReview.all { it.id in reviewed }) {
                            s.vm.savePlan(draft, reviewed.toSet(), dismiss)
                        } else Primary("Review plan", Modifier.fillMaxWidth().padding(vertical = 10.dp)) { review = true }
                    }
                }
            }
        }
        if (discarded) AlertDialog(onDismissRequest = { discarded = false },
            title = { Text("Discard plan changes?") },
            confirmButton = { TextButton(dismiss) { Text("Discard") } },
            dismissButton = { TextButton({ discarded = false }) { Text("Keep editing") } })
        if (copy) CopyIntoDraft(s, day, selected, close = { copy = false }) { items, replace ->
            val copies = items.map { it.inPlan(day, selected) }
            draft = draft.update(meal.custom(if (replace) copies else meal.items + copies))
            copy = false
        }
    }
}

private fun List<Item>.proteinTotal() = mapNotNull { it.proteinGrams() }.takeIf { it.isNotEmpty() }?.sum()

private fun Item.inPlan(day: Long, slot: Slot) = copy(id = newId(), day = day, slot = slot,
    status = Status.PLANNED, pinned = false)

private fun copyDay(draft: DayDraft, source: List<Item>): DayDraft = draft.copy(
    meals = draft.meals.map { meal ->
        meal.custom(source.filter { it.slot == meal.slot && it.status != Status.SKIPPED }
            .map { it.inPlan(draft.day, meal.slot) })
    }
)

@Composable
private fun PlanItem(s: Session, item: Item, edit: (Item) -> Unit, move: (Slot) -> Unit, remove: () -> Unit) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    var quantity by rememberSaveable(item.amount) { mutableStateOf(portion(item.amount)) }
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(colors.surfaceContainer).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            EntryArt(s.journal, item)
            Column(Modifier.weight(1f)) {
                Text(item.name, fontWeight = FontWeight.SemiBold)
                Detail(listOf(amount(item), nutrition(item, s.profile)).filter(String::isNotBlank).joinToString(" · "))
            }
            RoundAction("Edit ${item.name}", Glyph.MORE, plain = true) { expanded = !expanded }
        }
        val fit = item.fit(s.journal)
        if (fit != FoodFit.FITS) Detail(fit.label, color = colors.tertiary)
        if (expanded) {
            Field(if (item.grams) "Amount (g)" else "Servings", quantity, numeric = true) { quantity = it }
            val value = quantity.toDoubleOrNull()?.takeIf { it > 0 && it <= if (item.grams) 10_000.0 else 100.0 }
            TextButton({
                if (value != null) edit(item.copy(amount = value,
                    portionLabel = item.portionLabel?.takeIf { value == item.amount }))
                expanded = false
            }, enabled = value != null) { Text("Set amount") }
            PickLabel("Move to", item.slot?.title.orEmpty(), Slot.entries.filterNot { it == item.slot }, { it.title }, move)
            TextButton(remove) { Text("Remove item", color = colors.error) }
        }
    }
}

@Composable
private fun CopyIntoDraft(s: Session, day: Long, destination: Slot, close: () -> Unit,
                          apply: (List<Item>, Boolean) -> Unit) {
    var sourceDay by rememberSaveable { mutableLongStateOf(s.today) }
    var sourceSlot by rememberSaveable { mutableStateOf(Slot.BREAKFAST) }
    var replace by rememberSaveable { mutableStateOf(false) }
    val source = s.journal.on(sourceDay).filter { it.slot == sourceSlot && it.status != Status.SKIPPED }
    AlertDialog(onDismissRequest = close, title = { Heading("Copy to ${destination.title.lowercase()}", 24) }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            PickLabel("Source date", date(sourceDay), listOf(s.today - 1, s.today, s.today + 1), { date(it) }) { sourceDay = it }
            PickLabel("Source meal", sourceSlot.title, Slot.entries, { it.title }) { sourceSlot = it }
            if (sourceDay == day && sourceSlot == destination) Detail("Choose a different source meal.")
            else source.forEach { Detail("${it.name} · ${amount(it)}") }
            Choices(listOf("Add alongside", "Replace planned items"), if (replace) 1 else 0) { replace = it == 1 }
        }
    }, confirmButton = {
        TextButton({ apply(source, replace) }, enabled = source.isNotEmpty() && (sourceDay != day || sourceSlot != destination)) {
            Text("Copy items")
        }
    }, dismissButton = { TextButton(close) { Text("Cancel") } })
}

@Composable
internal fun ConfirmMealSheet(s: Session, day: Long, slot: Slot, busy: Boolean, close: () -> Unit) {
    val items = s.journal.on(day).filter { it.slot == slot }
    val pending = items.filter { it.status == Status.PLANNED }
    SheetTitle("Log ${slot.title.lowercase()}", s, close)
    items.filter { it.status != Status.SKIPPED }.forEach {
        Column {
            Text(it.name, fontWeight = FontWeight.SemiBold)
            Detail(listOf(amount(it), if (it.status == Status.LOGGED) "Logged" else "Planned",
                nutrition(it, s.profile)).filter(String::isNotBlank).joinToString(" · "))
        }
    }
    if (pending.isEmpty()) Detail("All items are already logged.")
    else Primary("Confirm meal", Modifier.fillMaxWidth(), Glyph.CHECK, enabled = day <= s.today && !busy) {
        s.vm.confirmMeal(day, slot, pending.map { it.id }.toSet(), close)
    }
}
