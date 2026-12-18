package app.tallybowl.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tallybowl.model.*
import java.time.LocalDate
import kotlin.math.roundToInt

import androidx.activity.compose.BackHandler
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import app.tallybowl.DiaryViewModel
import app.tallybowl.UiState
import app.tallybowl.data.Reminder
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlin.math.*

enum class DialogType { MEAL, SWAP, FOOD, WEIGHT, DELETE, COPY, SAVE_MEAL, SAVED_MEAL, EDIT_SAVED_MEAL, QUICK, EDIT_PLAN, CONFIRM_MEAL }
data class Panel(val type: DialogType, val day: Long, val itemId: String? = null, val replacesId: String? = null, val slot: Slot? = null,
                 val planned: Boolean = false, val quick: QuickMeal? = null) : java.io.Serializable
class Session(
    val journal: Journal, val vm: DiaryViewModel,
    val show: (Panel?) -> Unit, val plan: (Long) -> Unit, val settings: () -> Unit
) {
    val profile get() = requireNotNull(journal.profile)
    val today get() = journal.today
    fun meal(item: Item) = show(Panel(if (item.recipeId == null) DialogType.FOOD else DialogType.MEAL, item.day, item.id))
    fun swap(item: Item) = show(Panel(DialogType.SWAP, item.day, item.id))
    fun weigh(day: Long) = show(Panel(DialogType.WEIGHT, day))
    fun food(day: Long, slot: Slot? = journal.on(day).firstOrNull { it.status == Status.PLANNED }?.slot) =
        show(Panel(DialogType.FOOD, day, slot = slot))
}

@Composable
fun Tallybowl(state: UiState, vm: DiaryViewModel) = Theme {
    Surface(Modifier.fillMaxSize()) {
        val data = state.journal
        if (data == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        } else if (data.profile == null) {
            Onboarding(vm, state.busy, data.today)
        } else {
            val opacity = remember { Animatable(0f) }
            LaunchedEffect(opacity) { opacity.animateTo(1f, tween(250)) }
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = opacity.value }) {
                AppContent(data, vm, state.busy)
            }
        }
        if (state.error != null) AlertDialog(
            onDismissRequest = { if (data != null) vm.dismissError() }, title = { Heading("Diary unavailable", 22) },
            text = { Text(state.error) }, confirmButton = { TextButton(vm::retry) { Text("Retry") } },
            dismissButton = { if (data != null) TextButton(vm::dismissError) { Text("Cancel") } }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppContent(data: Journal, vm: DiaryViewModel, busy: Boolean) {
    var page by rememberSaveable { mutableIntStateOf(0) }
    var selected by rememberSaveable(data.today) { mutableLongStateOf(data.today) }
    var panel by rememberSaveable(data.today) { mutableStateOf<Panel?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }
    val reminder by vm.reminder.collectAsStateWithLifecycle()
    LaunchedEffect(reminder) {
        val destination = reminder ?: return@LaunchedEffect
        panel = null
        settings = false
        selected = data.today
        page = if (destination == Reminder.WEIGHT) 2 else 1
        vm.openReminder(null)
    }
    val snackbar = remember { SnackbarHostState() }
    val notice by vm.mealNotice.collectAsStateWithLifecycle()
    LaunchedEffect(notice) {
        val current = notice ?: return@LaunchedEffect
        val count = current.change.added.size
        val result = snackbar.showSnackbar("$count ${if (count == 1) "item" else "items"} added to ${current.slot?.title ?: "Other"}",
            actionLabel = "Undo", withDismissAction = true, duration = SnackbarDuration.Long)
        vm.consumeMealNotice(current)
        if (result == SnackbarResult.ActionPerformed) vm.undoMeal(current.change)
    }
    val tabState = rememberSaveableStateHolder()
    val session = Session(data, vm, { panel = it }, { page = 1; selected = it }, { settings = true })
    BackHandler(enabled = page != 0 && !settings && panel == null) { page = 0 }
    AnimatedContent(settings, transitionSpec = {
        fadeIn(tween(220)).togetherWith(fadeOut(tween(160)))
    }, label = "Settings navigation") { showingSettings ->
        if (showingSettings) {
            Settings(session, busy, settings && panel == null) { settings = false }
        } else {
            Scaffold(snackbarHost = { SnackbarHost(snackbar) }, bottomBar = {
                Column(Modifier.navigationBarsPadding()) {
                    HorizontalDivider(color = colors.outlineVariant)
                    NavigationBar(containerColor = colors.surface, windowInsets = WindowInsets(0)) {
                        listOf("Today" to Glyph.HOME, "Meals" to Glyph.BOWL, "Progress" to Glyph.TREND).forEachIndexed { i, (title, icon) ->
                            NavigationBarItem(page == i, onClick = { page = i },
                                icon = { Symbol(icon) }, label = { Text(title) })
                        }
                    }
                }
            }) { padding ->
                AnimatedContent(page, Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.TopCenter,
                    transitionSpec = { fadeIn(tween(160)).togetherWith(fadeOut(tween(100))) },
                    label = "Diary tab") { tab ->
                    tabState.SaveableStateProvider(tab) {
                        Column(Modifier.widthIn(max = 570.dp).fillMaxWidth().verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp, vertical = 12.dp)) {
                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                if (tab == 0) {
                                    BowlMark()
                                    Spacer(Modifier.width(7.dp))
                                }
                                Heading(listOf("Tallybowl", "Meal plan", "Progress")[tab], if (tab == 0) 27 else 31, Modifier.weight(1f))
                                RoundAction("Settings", Glyph.SETTINGS, onClick = session.settings)
                            }
                            Spacer(Modifier.height(18.dp))
                            when (tab) {
                                0 -> Today(session)
                                1 -> Meals(session, selected) { selected = it }
                                else -> Progress(session)
                            }
                            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
    panel?.let { p ->
        if (p.type == DialogType.EDIT_PLAN) {
            DayPlanEditor(session, p.day, p.planned, p.slot) { panel = null }
        } else if (p.type == DialogType.DELETE) {
            AlertDialog(onDismissRequest = { panel = null }, title = { Heading("Delete all data?", 24) },
                text = { Text("This erases your profile, meal diary, personal foods, photos and weight history on this phone. Exported files remain separate.") },
                confirmButton = { TextButton({ panel = null; vm.erase() }) { Text("Delete everything", color = colors.error) } },
                dismissButton = { TextButton({ panel = null }) { Text("Cancel") } })
        } else {
            val entry = data.items.find { it.id == p.itemId }
            val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(onDismissRequest = { panel = null }, sheetState = sheetState, containerColor = colors.surface) {
                key(p) {
                    val scroll = rememberScrollState()
                    Column(Modifier.fillMaxWidth().imePadding().verticalScroll(scroll)
                        .padding(start = 22.dp, end = 22.dp, bottom = 22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        when (p.type) {
                            DialogType.FOOD -> FoodEditor(session, p.day, entry, data.items.find { it.id == p.replacesId }, p.slot, scroll)
                            DialogType.WEIGHT -> WeightEditor(session, p.day)
                            DialogType.MEAL -> entry?.let { MealEditor(session, it) }
                            DialogType.SWAP -> entry?.let { SwapEditor(session, it) }
                            DialogType.COPY -> {
                                val source = data.on(p.day).filter { it.slot == p.slot &&
                                    it.status == if (p.planned) Status.PLANNED else Status.LOGGED }
                                CopyMealEditor(session, if (p.planned) "Copy plan" else "Copy meal", source,
                                    data.today, p.slot, startPlanned = p.planned)
                            }
                            DialogType.SAVE_MEAL -> {
                                val group = data.on(p.day).filter { it.slot == p.slot }
                                val source = group.filter { it.status != Status.SKIPPED }
                                val confirmed = source.filter { it.status == Status.LOGGED }.map { it.id }.toSet()
                                SaveMealEditor(session, source, p.slot, selectedIds = confirmed.ifEmpty { null }) { panel = null }
                            }
                            DialogType.SAVED_MEAL, DialogType.EDIT_SAVED_MEAL -> {
                                val meal = data.savedMeals.find { it.meal.id == p.itemId }
                                if (meal != null && p.type == DialogType.EDIT_SAVED_MEAL) {
                                    SaveMealEditor(session, meal.foods, meal.meal.slot, meal) {
                                        panel = if (vm.state.value.journal?.savedMeals?.any { it.meal.id == meal.meal.id } == true)
                                            p.copy(type = DialogType.SAVED_MEAL) else null
                                    }
                                } else if (meal != null) {
                                    CopyMealEditor(session, meal.meal.name, meal.foods, p.day, p.slot ?: meal.meal.slot,
                                        compareSources = true, onEdit = { panel = p.copy(type = DialogType.EDIT_SAVED_MEAL) },
                                        replacesId = p.replacesId)
                                }
                            }
                            DialogType.QUICK -> p.quick?.let { choice ->
                                var saving by rememberSaveable { mutableStateOf(false) }
                                if (saving) SaveMealEditor(session, choice.items, choice.slot, suggestedName = choice.title) {
                                    saving = false
                                } else CopyMealEditor(session, choice.title, choice.items, p.day, choice.slot,
                                    compareSources = choice.mealId != null, onSaveTemplate = { saving = true },
                                    onEdit = choice.mealId?.let { id -> { panel = p.copy(type = DialogType.EDIT_SAVED_MEAL, itemId = id) } })
                            }
                            DialogType.CONFIRM_MEAL -> p.slot?.let { slot ->
                                ConfirmMealSheet(session, p.day, slot, busy) { panel = null }
                            }
                            DialogType.DELETE, DialogType.EDIT_PLAN -> Unit
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Today(s: Session) {
    val items = s.journal.on(s.today)
    val next = items.firstOrNull { it.status == Status.PLANNED }
    val p = s.profile
    val eaten = items.eaten().roundToInt()
    val target = p.target
    val logged = items.count { it.status == Status.LOGGED }
    val showMeals = p.hideCalories || target == null
    val active = items.filter { it.slot != null && it.status != Status.SKIPPED }.groupBy { it.slot }
    val totalMeals = active.size
    val loggedMeals = active.values.count { group -> group.all { it.status == Status.LOGGED } }
    val ratio = if (showMeals) loggedMeals.toFloat() / totalMeals.coerceAtLeast(1) else eaten.toFloat() / target!!
    val left = target?.minus(eaten)
    val big = when {
        p.hideCalories -> logged.toString()
        left == null -> number(eaten.toDouble())
        else -> number(abs(left.toDouble()))
    }
    val unit = when {
        p.hideCalories -> if (logged == 1) "entry" else "entries"
        left == null -> "kcal logged"
        left >= 0 -> "kcal left"
        else -> "kcal above target"
    }
    val description = when {
        p.hideCalories -> "Food diary"
        target == null -> {
            val protein = items.filter { it.status == Status.LOGGED }.mapNotNull { it.proteinGrams() }
            if (protein.isEmpty()) "Tracking without a target" else "${number(protein.sum())} g protein logged"
        }
        else -> "${number(eaten.toDouble())} of ${number(target.toDouble())} kcal logged"
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Pine)
        .heightIn(min = 166.dp).padding(vertical = 21.dp, horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text("Today  ·  ${date(s.today, "EEE, d MMM")}", color = Paper, fontSize = 14.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.Bottom) {
                Text(big, fontSize = 39.sp, lineHeight = 43.sp, letterSpacing = (-2).sp, color = Paper)
                Text(unit, Modifier.padding(bottom = 5.dp), color = Paper, fontSize = 14.sp)
            }
            Detail(description, color = Color(0xFFD2E3DB))
        }
        if (LocalDensity.current.fontScale < 1.4f) {
            Box(Modifier.fillMaxWidth(.32f).aspectRatio(1f), contentAlignment = Alignment.Center) {
                Canvas(Modifier.fillMaxSize()) {
                    val r = size.minDimension / 2
                    repeat(60) { i ->
                        val a = (i * PI / 30 - PI / 2).toFloat()
                        val unitVector = Offset(cos(a), sin(a))
                        drawLine(if (i < (60 * ratio).roundToInt()) Apricot else Color.White.copy(alpha = .23f),
                            center + unitVector * (r * .76f), center + unitVector * (r * .97f), r * .052f, StrokeCap.Round)
                    }
                }
                val text = when {
                    showMeals -> if (totalMeals > 0) "$loggedMeals/$totalMeals" else "—"
                    ratio > 9.99f -> "999%+"
                    else -> "${(ratio * 100).roundToInt()}%"
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(text, color = Color.White, letterSpacing = (-.6).sp, fontSize = if (text.length > 3) 16.sp else 20.sp)
                    Text(if (showMeals) "meals" else "logged", color = Paper, fontSize = 11.sp, lineHeight = 13.sp)
                }
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Heading(if (next != null) "Up next" else "Your day", 26, Modifier.weight(1f))
        TextButton({ s.plan(s.today) }) { Text("Full plan  "); Symbol(Glyph.ARROW, 17) }
    }
    Spacer(Modifier.height(5.dp))
    if (next != null && next.recipe() != null &&
        items.count { it.slot == next.slot && it.status == Status.PLANNED } == 1) {
        Feature(s, next)
    } else if (next != null) {
        val pending = items.filter { it.slot == next.slot && it.status == Status.PLANNED }
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.tertiaryContainer)
            .padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Eyebrow(next.slot?.title ?: "Other")
            pending.forEach { item ->
                Row(Modifier.fillMaxWidth().clickable { s.meal(item) }, verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    EntryArt(s.journal, item)
                    Text(item.name, Modifier.weight(1f))
                    Detail(amount(item))
                }
            }
            Primary("Log meal", Modifier.fillMaxWidth(), Glyph.CHECK) {
                val slot = next.slot
                if (slot != null) s.show(Panel(DialogType.CONFIRM_MEAL, s.today, slot = slot)) else s.meal(next)
            }
        }
    } else {
        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(colors.tertiaryContainer)
            .padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            val noMatch = s.journal.missing(s.today).size == Slot.entries.size
            Heading(if (noMatch) "No matching recipes" else "Your meals are up to date", 23)
            Primary(if (noMatch) "Plan settings" else "See tomorrow’s plan", Modifier.fillMaxWidth()) {
                if (noMatch) s.settings() else s.plan(s.today + 1)
            }
        }
    }
    if (!p.hideWeight) {
        val latest = s.journal.latest()
        Row(Modifier.fillMaxWidth().padding(top = 17.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f).clickable { s.weigh(s.today) }.padding(vertical = 8.dp)) {
                Detail(if (latest == null) "Weight" else "Latest weight")
                if (latest == null) Text("Add a weigh-in", fontWeight = FontWeight.SemiBold)
                else Text("${weight(p.displayWeight(latest.kg))} ${p.weightUnit()}", fontSize = 26.sp, letterSpacing = (-1).sp)
            }
            if (s.journal.weights.size >= 2) Trend(s.journal.weights, s.today, 7, Modifier.weight(.8f).height(52.dp).padding(end = 17.dp), true)
            RoundAction("Log weight", Glyph.PLUS) { s.weigh(s.today) }
        }
    }
    QuickAdd(s)
    Spacer(Modifier.height(12.dp))
    Secondary("Add food", Modifier.fillMaxWidth(), Glyph.PLUS) { s.food(s.today) }
}

@Composable
private fun Feature(s: Session, item: Item) {
    val recipe = item.recipe() ?: return
    BoxWithConstraints(Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(colors.tertiaryContainer)) {
        val photo = recipe.photo?.takeIf { LocalDensity.current.fontScale <= 1.4f }
        val showPhoto = photo != null
        val compact = maxWidth < 315.dp
        val photoSize = maxWidth * if (compact) .51f else .54f
        if (photo != null) Dish(photo, Modifier.align(Alignment.TopEnd)
            .offset(x = maxWidth * .092f, y = (-18).dp).size(photoSize).rotate(-13f).shadow(8.dp, CircleShape))
        Column(Modifier.fillMaxWidth().padding(18.dp)) {
            Column(Modifier.fillMaxWidth(if (showPhoto) .56f else 1f).heightIn(min = if (showPhoto) photoSize * .66f else 100.dp)
                .clickable { s.meal(item) }, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                Eyebrow("${recipe.slot.title}  ·  ${recipe.minutes} min")
                Heading(item.name, if (compact) 22 else 25)
                Detail(nutrition(item, s.profile), color = colors.onSurface)
            }
            Spacer(Modifier.height(15.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Primary("Log meal", Modifier.weight(1.15f), Glyph.PLUS) { s.meal(item) }
                Secondary("Swap", Modifier.weight(1f).background(colors.tertiaryContainer, CircleShape), Glyph.SWAP) { s.swap(item) }
            }
        }
    }
}

@Composable
private fun Meals(s: Session, day: Long, select: (Long) -> Unit) {
    val items = s.journal.on(day)
    val p = s.profile
    val past = day < s.today
    Choices(listOf("Today", "Tomorrow"), (day - s.today).toInt()) { select(s.today + it) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        RoundAction("Previous day", Glyph.BACK, true) { select(day - 1) }
        Text(date(day, "EEE, d MMM yyyy"), Modifier.weight(1f), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        if (day < s.today + 1) RoundAction("Next day", Glyph.ARROW, true) { select(day + 1) }
        else Spacer(Modifier.size(48.dp))
    }
    if (!past) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton({ s.show(Panel(DialogType.EDIT_PLAN, day)) }) { Text("Edit plan") }
            if (day == s.today + 1) {
                TextButton({ s.show(Panel(DialogType.EDIT_PLAN, day, planned = true)) }) { Text("Copy today to tomorrow") }
            }
        }
    }
    if (!p.hideCalories) {
        FlowRow(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {

            if (!past) Text("${number(items.filter { it.status == Status.PLANNED }.projected())} kcal planned", fontWeight = FontWeight.SemiBold)
            if (day <= s.today) Detail("${number(items.eaten())} kcal logged")
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (past && items.none { it.status == Status.LOGGED }) Note("No food logged on this date.")
        if (!past) {
            val missing = s.journal.missing(day)
            if (missing.isNotEmpty()) Note("No matching recipes for ${missing.joinToString { it.title.lowercase() }}. Your filters are still active.")
        }
        val conflicts = items.filter { it.status == Status.PLANNED && it.fit(s.journal) == FoodFit.CONFLICT }
        if (!past && conflicts.isNotEmpty()) Note("Review your plan · ${conflicts.joinToString { it.name }}")
        val visible = items.filter { !past || it.status == Status.LOGGED }
        val grouped = visible.groupBy { it.slot }
        val slots = if (past) grouped.keys.toList() else Slot.entries + grouped.keys.filter { it == null }
        slots.forEach { slot ->
            val members = grouped[slot].orEmpty()
            if (members.isEmpty()) {
                if (!past && s.journal.plannedMeal(day, requireNotNull(slot)).mode == PlanMode.EMPTY) {
                    SummaryRow(slot.title, "Empty") { s.show(Panel(DialogType.EDIT_PLAN, day, slot = slot)) }
                }
                return@forEach
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(19.dp)).background(colors.surfaceContainer)) {
                if (members.any { it.status != Status.SKIPPED }) {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Eyebrow(members.first().slot?.title ?: "Other")
                        Spacer(Modifier.weight(1f))
                        MealMenu(s, day, members.first().slot, members)
                    }
                }
                members.forEachIndexed { index, item ->
                    if (index > 0) HorizontalDivider(Modifier.padding(horizontal = 14.dp), color = colors.outlineVariant)
                    MealRow(s, item, index == 0 && day <= s.today)
                }
                if (day == s.today && slot != null && members.any { it.status == Status.PLANNED }) {
                    TextButton({ s.show(Panel(DialogType.CONFIRM_MEAL, day, slot = slot)) },
                        Modifier.fillMaxWidth()) { Text("Log ${slot.title.lowercase()}") }
                }
            }
        }
        if (day <= s.today) Secondary("Add food", Modifier.fillMaxWidth(), Glyph.PLUS) { s.food(day) }
    }
}

@Composable
private fun MealRow(s: Session, item: Item, canAdd: Boolean) {
    val p = s.profile
    val status = when {
        item.status == Status.LOGGED -> "Logged"
        item.status == Status.SKIPPED -> "Skipped"
        item.pinned -> "Pinned"
        else -> null
    }
    val label = listOfNotNull(item.slot?.title ?: "Other", status).joinToString(" · ")
    Row(Modifier.fillMaxWidth().clickable { s.meal(item) }.padding(12.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        item.recipe()?.let { RecipeArt(it, Modifier.size(48.dp)) }
        if (item.recipeId == null && item.favourite() != null) FoodThumbnail(itemPhoto(s.journal, item))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Eyebrow(label, if (item.status == Status.LOGGED) colors.secondary else colors.tertiary)
            Text(item.name, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 19.sp)

            val meta = if (item.status == Status.PLANNED && item.recipe() != null) "${item.recipe()?.minutes} min · ${amount(item)}" else amount(item)
            Detail(listOfNotNull(if (p.hideCalories) null else "${number(item.calories())} kcal", meta).joinToString(" · "))
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (item.status == Status.PLANNED && item.recipe() != null && item.slot != null)
                RoundAction("Swap ${item.slot.title}", Glyph.SWAP) { s.swap(item) }
            if (canAdd) RoundAction("Add to ${item.slot?.title ?: "Other"}", Glyph.PLUS, plain = true) {
                s.food(item.day, item.slot)
            } else if (item.status != Status.PLANNED) {
                Symbol(if (item.status == Status.LOGGED) Glyph.CHECK else Glyph.ARROW, color = colors.secondary)
            }
        }
    }
}
