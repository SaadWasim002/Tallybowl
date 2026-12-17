package app.tallybowl.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.*
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.foundation.focusable
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.tallybowl.DiaryViewModel
import app.tallybowl.model.*

private enum class SetupPage(val stage: Int) {
    WELCOME(0), FOOD(1), EXCLUSIONS(2), GOAL(3), DETAILS(3), ACTIVITY(3), REVIEW(4)
}

@Composable
internal fun Onboarding(vm: DiaryViewModel, busy: Boolean, day: Long) {
    val base = remember { Profile() }
    var page by rememberSaveable { mutableStateOf(SetupPage.WELCOME) }
    var returnToReview by rememberSaveable { mutableStateOf(false) }
    var food by rememberSaveable { mutableStateOf(FoodDraft()) }
    var goal by rememberSaveable { mutableStateOf(GoalDraft()) }
    var body by rememberSaveable { mutableStateOf(BodyDraft()) }
    var eligible by rememberSaveable { mutableStateOf(false) }
    var weighIn by rememberSaveable { mutableStateOf(false) }
    var showEstimate by rememberSaveable { mutableStateOf(false) }
    val focus = LocalFocusManager.current
    val estimate = goal.estimate(base, body)
    val availableEstimate = (estimate as? TargetEstimate.Available)?.value
    val profile = goal.applyTo(food.applyTo(base), body)
    val distance = with(LocalDensity.current) { 24.dp.roundToPx() }

    fun go(from: SetupPage, to: SetupPage) {
        if (page == from && !busy) {
            focus.clearFocus()
            page = to
        }
    }

    fun reviewOr(from: SetupPage, next: SetupPage) {
        val to = if (returnToReview) SetupPage.REVIEW else next
        returnToReview = false
        go(from, to)
    }

    fun back() {
        if (busy) return
        if (returnToReview) {
            returnToReview = false
            if (!goal.valid(base) || (goal.estimates && (!eligible || availableEstimate == null))) {
                go(page, SetupPage.GOAL)
            } else {
                go(page, SetupPage.REVIEW)
            }
            return
        }
        val previous = when (page) {
            SetupPage.WELCOME -> return
            SetupPage.FOOD -> SetupPage.WELCOME
            SetupPage.EXCLUSIONS -> SetupPage.FOOD
            SetupPage.GOAL -> SetupPage.EXCLUSIONS
            SetupPage.DETAILS -> SetupPage.GOAL
            SetupPage.ACTIVITY -> SetupPage.DETAILS
            SetupPage.REVIEW -> if (goal.estimates) SetupPage.ACTIVITY else SetupPage.GOAL
        }
        go(page, previous)
    }

    fun skipEstimate(from: SetupPage) {
        if (page != from || busy) return
        goal = goal.copy(mode = TargetMode.NONE)
        weighIn = false
        reviewOr(from, SetupPage.REVIEW)
    }

    BackHandler(page != SetupPage.WELCOME) { back() }
    val progress by animateFloatAsState(page.stage / 4f, tween(220), label = "Setup progress")
    val transition = updateTransition(page, label = "Setup page")
    Box(Modifier.fillMaxSize().safeDrawingPadding().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 570.dp).fillMaxSize().padding(horizontal = 24.dp, vertical = 12.dp)) {
            if (page != SetupPage.WELCOME) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    RoundAction("Back", Glyph.BACK, plain = true, onClick = ::back)
                    Eyebrow(listOf("", "Food", "Exclusions", "Goal", "Review")[page.stage], colors.primary)
                    LinearProgressIndicator({ progress }, Modifier.weight(1f).height(4.dp).clip(RoundedCornerShape(3.dp)))
                }
                Spacer(Modifier.height(10.dp))
            }
            transition.AnimatedContent(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                transitionSpec = {
                    val forward = if (targetState > initialState) 1 else -1
                    val welcome = initialState == SetupPage.WELCOME || targetState == SetupPage.WELCOME
                    if (welcome) {
                        (fadeIn(tween(260)) + slideInVertically(tween(260)) { forward * distance / 2 })
                            .togetherWith(fadeOut(tween(150)))
                    } else {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { forward * distance })
                            .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(220)) { -forward * distance })
                    }
                }
            ) { visible ->
                Column(
                    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    when (visible) {
                        SetupPage.WELCOME -> Welcome()
                        SetupPage.FOOD -> {
                            PageHeading("How do you like to eat?", visible == page)
                            Detail("We’ll use this to pick your daily meals.")
                            DietOptions(food) { if (visible == page) food = it }
                        }
                        SetupPage.EXCLUSIONS -> {
                            PageHeading("Anything to leave out?", visible == page)
                            Detail("Choose as many as you like. Leave this blank if everything works for you.")
                            ExclusionOptions(food) { if (visible == page) food = it }
                        }
                        SetupPage.GOAL -> {
                            PageHeading("What would you like to do?", visible == page)
                            GoalOptions(goal, base, null) { next ->
                                if (visible == page) {
                                    if (next.goal != goal.goal) weighIn = false
                                    goal = next
                                }
                            }
                        }
                        SetupPage.DETAILS -> {
                            PageHeading("A little about you", visible == page)
                            EstimateEligibility(eligible, goal.goal) { if (visible == page) eligible = it }
                            if (eligible) BodyFields(body, base) { if (visible == page) body = it }
                        }
                        SetupPage.ACTIVITY -> {
                            PageHeading("How active is a typical day?", visible == page)
                            Detail("Include work, errands and exercise.")
                            ActivityOptions(body) { if (visible == page) body = it }
                            if (estimate is TargetEstimate.Unavailable) {
                                Note(estimate.reason.message())
                            }
                        }
                        SetupPage.REVIEW -> {
                            PageHeading("Your plan", visible == page)
                            profile.target?.let { kcal ->
                                Surface(shape = RoundedCornerShape(22.dp), color = colors.secondaryContainer) {
                                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Eyebrow(if (goal.estimates) "Estimated daily target" else "Your daily target", colors.primary)
                                        Heading("${number(kcal.toDouble())} kcal", 34)
                                        if (availableEstimate != null) {
                                            Detail(when (profile.goal) {
                                                Goal.LOSE -> "A starting estimate for gradual weight loss."
                                                Goal.GAIN -> "A starting estimate for gradual weight gain."
                                                else -> "A starting estimate for maintenance."
                                            })
                                            TextButton({ showEstimate = !showEstimate }) {
                                                Text(if (showEstimate) "Hide estimate details" else "How we estimated this")
                                            }
                                            AnimatedVisibility(showEstimate) {
                                                EstimateBreakdown(availableEstimate)
                                            }
                                        }
                                    }
                                }
                            }
                            fun edit(to: SetupPage) {
                                if (page == visible && !busy) {
                                    returnToReview = true
                                    go(visible, to)
                                }
                            }
                            SummaryRow("Goal", profile.goal.label) { edit(SetupPage.GOAL) }
                            profile.goalWeightKg?.let { SummaryRow("Goal weight", "${portion(it)} kg") { edit(SetupPage.GOAL) } }
                            SummaryRow("Food preferences", profile.diet.label) { edit(SetupPage.FOOD) }
                            val ignored = profile.exclusions() + profile.avoids()
                            SummaryRow("Exclusions", ignored.joinToString().ifEmpty { "None" }) { edit(SetupPage.EXCLUSIONS) }
                            if (goal.estimates && profile.target != null) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Checkbox(weighIn, { weighIn = it })
                                    Text("Log this weight as my first weigh-in")
                                }
                            }
                            Slot.entries.firstNotNullOfOrNull { slot -> Planner.suggest(day, slot, profile).firstOrNull() }
                                ?.let { item ->
                                    item.recipe()?.let { recipe ->
                                        Surface(shape = RoundedCornerShape(22.dp), color = colors.tertiaryContainer) {
                                            Row(Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Eyebrow(item.slot?.title.orEmpty() + " idea")
                                                    Heading(recipe.name, 23)
                                                }
                                                RecipeArt(recipe, Modifier.size(72.dp))
                                            }
                                        }
                                    }
                                }
                        }
                    }
                }
            }
            val enabled = when (page) {
                SetupPage.FOOD -> food.diet != null
                SetupPage.GOAL -> goal.valid(base)
                SetupPage.DETAILS -> eligible && body.complete(false)
                SetupPage.ACTIVITY -> availableEstimate != null
                SetupPage.REVIEW -> !goal.estimates || eligible && profile.target != null
                else -> true
            }
            val action = when (page) {
                SetupPage.WELCOME -> "Start tracking"
                SetupPage.ACTIVITY -> "Review my plan"
                SetupPage.REVIEW -> if (busy) "Saving…" else "Create my plan"
                else -> "Continue"
            }
            if ((page == SetupPage.DETAILS || page == SetupPage.ACTIVITY) && !busy) {
                TextButton({ skipEstimate(page) }, Modifier.fillMaxWidth()) { Text("Continue without an estimate") }
            }
            Spacer(Modifier.height(8.dp))
            Primary(action, Modifier.fillMaxWidth(), Glyph.ARROW,
                enabled = enabled && !busy && transition.currentState == page) {
                when (page) {
                    SetupPage.WELCOME -> go(SetupPage.WELCOME, SetupPage.FOOD)
                    SetupPage.FOOD -> reviewOr(SetupPage.FOOD, SetupPage.EXCLUSIONS)
                    SetupPage.EXCLUSIONS -> reviewOr(SetupPage.EXCLUSIONS, SetupPage.GOAL)
                    SetupPage.GOAL -> if (goal.estimates) go(SetupPage.GOAL, SetupPage.DETAILS)
                        else reviewOr(SetupPage.GOAL, SetupPage.REVIEW)
                    SetupPage.DETAILS -> go(SetupPage.DETAILS, SetupPage.ACTIVITY)
                    SetupPage.ACTIVITY -> reviewOr(SetupPage.ACTIVITY, SetupPage.REVIEW)
                    SetupPage.REVIEW -> vm.finishSetup(profile, body.kg(false).takeIf { weighIn && goal.estimates })
                }
            }
        }
    }
}

@Composable
internal fun PageHeading(title: String, active: Boolean = true) {
    val focus = remember { FocusRequester() }
    Heading(title, 34, Modifier.semantics { heading() }.focusRequester(focus).focusable())
    LaunchedEffect(title, active) { if (active) focus.requestFocus() }
}

@Composable
private fun Welcome() {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BowlMark()
        Spacer(Modifier.width(7.dp))
        Heading("Tallybowl", 29)
    }
    BoxWithConstraints(
        Modifier.fillMaxWidth().heightIn(max = 360.dp).aspectRatio(1.05f)
            .clip(RoundedCornerShape(topStart = 112.dp, topEnd = 112.dp, bottomStart = 32.dp, bottomEnd = 32.dp))
            .background(colors.tertiaryContainer)
    ) {
        Dish(3, Modifier.align(Alignment.TopCenter).offset(y = 14.dp).size(maxWidth * .75f))
        Dish(0, Modifier.align(Alignment.BottomStart).offset(x = -maxWidth * .06f, y = maxWidth * .10f).size(maxWidth * .51f))
        Dish(8, Modifier.align(Alignment.BottomEnd).offset(x = maxWidth * .06f, y = maxWidth * .10f).size(maxWidth * .53f))
    }
    Text(
        "What’s on your plate?", Modifier.fillMaxWidth().semantics { heading() },
        fontFamily = DisplayFont, fontSize = 39.sp, lineHeight = 42.sp,
        letterSpacing = (-1.2).sp, textAlign = TextAlign.Center
    )
    Text(
        "Get daily meal ideas, swap dishes and track your calories and weight. Your diary stays on this phone.",
        Modifier.fillMaxWidth().padding(horizontal = 5.dp),
        color = colors.onSurfaceVariant, fontSize = 15.sp, lineHeight = 22.sp, textAlign = TextAlign.Center
    )
}

@Composable
internal fun SummaryRow(title: String, value: String = "", action: () -> Unit) {
    Surface(onClick = action) {
        Column {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val valueWidth = maxWidth * .42f
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(vertical = 9.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(title, Modifier.weight(1f))
                    if (value.isNotEmpty()) Text(value, Modifier.widthIn(max = valueWidth), color = colors.onSurfaceVariant,
                        fontSize = 13.sp, lineHeight = 18.sp, textAlign = TextAlign.End)
                    Symbol(Glyph.NEXT, 16, colors.onSurfaceVariant)
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
        }
    }
}
