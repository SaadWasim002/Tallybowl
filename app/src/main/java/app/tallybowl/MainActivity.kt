package app.tallybowl

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.tallybowl.data.*
import app.tallybowl.model.*
import app.tallybowl.ui.Tallybowl
import java.time.LocalDate
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

open class TallybowlApp : Application() {
    open val foodPhotos by lazy { FoodPhotos(this) }
    open val database by lazy { DiaryDatabase.open(this) }
}

class MainActivity : ComponentActivity() {
    private val vm: DiaryViewModel by viewModels {
        viewModelFactory { initializer { DiaryViewModel(application) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) openReminder(intent)
        enableEdgeToEdge()
        setContent { Tallybowl(vm.state.collectAsStateWithLifecycle().value, vm) }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        openReminder(intent)
    }

    private fun openReminder(intent: Intent) {
        val name = intent.getStringExtra(REMINDER_DESTINATION) ?: return
        vm.openReminder(Reminder.entries.firstOrNull { it.name == name })
    }

    override fun onResume() {
        super.onResume()
        ReminderSchedule(this).restore(replace = false)
        vm.refresh()
    }
}

data class UiState(val journal: Journal? = null, val busy: Boolean = false, val error: String? = null)

class DiaryViewModel(app: Application) : AndroidViewModel(app) {
    private val store by lazy { Store((app as TallybowlApp).database) }
    private val mutableState = MutableStateFlow(UiState())
    val state = mutableState.asStateFlow()
    private val pendingReminder = MutableStateFlow<Reminder?>(null)
    val reminder = pendingReminder.asStateFlow()
    fun openReminder(reminder: Reminder?) { pendingReminder.value = reminder }
    private val mutex = Mutex()
    private val today get() = LocalDate.now().toEpochDay()

    init {
        viewModelScope.launch {
            while (isActive) {
                delay(30_000)
                if (state.value.journal?.today != today && state.value.error == null) refresh()
            }
        }
    }

    private var retryChange: (() -> Unit)? = null

    fun dismissError() {
        retryChange = null
        mutableState.update { it.copy(error = null) }
    }

    fun retry() {
        val retry = retryChange
        if (retry == null) refresh() else retry()
    }

    private fun runChange(onSaved: () -> Unit = {}, block: () -> Journal) {
        viewModelScope.launch {
            mutex.withLock {
                retryChange = null
                mutableState.update { it.copy(busy = true, error = null) }
                try {
                    val next = withContext(Dispatchers.IO) { block() }
                    mutableState.value = UiState(next)
                    onSaved()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (error: Exception) {
                    retryChange = { runChange(onSaved, block) }
                    android.util.Log.e("Tallybowl", "Diary operation failed (${error.javaClass.simpleName})")
                    mutableState.update { it.copy(busy = false, error = "Couldn’t save or load the diary. Check storage and try again.") }
                }
            }
        }
    }

    private val photos = (app as TallybowlApp).foodPhotos
    private var cleaned = false

    fun refresh() = runChange {
        store.update(today).also { journal ->
            if (!cleaned) {
                photos.cleanup((journal.personalFoods.mapNotNull { it.photo } + journal.savedMeals.mapNotNull { it.meal.photo } +
                    journal.savedRecipes.mapNotNull { it.recipe.photo }).toSet())
                cleaned = true
            }
        }
    }

    fun saveFood(food: PersonalFood, log: Item?, replaces: Item?, onSaved: () -> Unit) = runChange(onSaved) {
        val old = state.value.journal?.personalFoods?.find { it.id == food.id }?.photo
        if (food.photo != null && food.photo != old) require(photos.complete(food.photo))
        store.saveFood(today, food, log, replaces).also {
            if (old != null && old != food.photo) photos.remove(old)
        }
    }

    fun deleteFood(food: PersonalFood, onSaved: () -> Unit) = runChange(onSaved) {
        store.update(today) { removeFood(food.id); removeFavourite(FoodKind.PERSONAL_FOOD, food.id) }.also { food.photo?.let(photos::remove) }
    }

    fun finishSetup(profile: Profile, firstWeightKg: Double?) = runChange {
        val date = today
        store.update(date) {
            if (profile() != null) return@update
            put(profile)
            if (firstWeightKg != null) put(Measurement(date, firstWeightKg))
        }
    }

    fun updateProfile(onSaved: () -> Unit = {}, removeFromPlan: Set<String> = emptySet(),
                      change: (Profile) -> Profile) = runChange(onSaved) {
        store.updateProfile(today, removeFromPlan, change)
    }

    fun favorite(id: String) = favourite(Favourite(FoodKind.BUILT_IN_RECIPE, id))

    fun favourite(favourite: Favourite) = runChange { store.toggleFavourite(today, favourite) }

    data class MealNotice(val change: MealChange, val slot: Slot?)
    private val pendingMealNotice = MutableStateFlow<MealNotice?>(null)
    val mealNotice = pendingMealNotice.asStateFlow()
    fun consumeMealNotice(notice: MealNotice) { pendingMealNotice.compareAndSet(notice, null) }
    fun undoMeal(change: MealChange) = runChange { store.undoMeal(today, change) }

    fun addMeal(day: Long, slot: Slot?, foods: List<Item>, planned: Boolean, action: MealAction,
                operation: String, reviewed: Boolean = false, replacesId: String? = null, onSaved: () -> Unit = {}) {
        var change: MealChange? = null
        runChange({
            change?.let { pendingMealNotice.value = MealNotice(it, slot) }
            onSaved()
        }) {
            store.addMeal(today, day, slot, foods, planned, action, operation, reviewed, replacesId)
                .let { (journal, result) -> change = result; journal }
        }
    }

    fun saveMeal(meal: SavedMeal, foods: List<Item>, onSaved: () -> Unit) = runChange(onSaved) {
        val old = state.value.journal?.savedMeals?.find { it.meal.id == meal.id }?.meal?.photo
        if (meal.photo != null && meal.photo != old) require(photos.complete(meal.photo))
        store.saveMeal(today, meal, foods).also { if (old != null && old != meal.photo) photos.remove(old) }
    }

    fun deleteMeal(meal: SavedMeal, onSaved: () -> Unit) = runChange(onSaved) {
        store.deleteMeal(today, meal.id).also { meal.photo?.let(photos::remove) }
    }

    fun saveRecipe(recipe: SavedRecipe, ingredients: List<SavedIngredient>, onSaved: () -> Unit) = runChange(onSaved) {
        val old = state.value.journal?.savedRecipes?.find { it.recipe.id == recipe.id }?.recipe?.photo
        if (recipe.photo != null && recipe.photo != old) require(photos.complete(recipe.photo))
        store.saveRecipe(today, recipe, ingredients).also { if (old != null && old != recipe.photo) photos.remove(old) }
    }

    fun deleteRecipe(id: String, onSaved: () -> Unit) = runChange(onSaved) {
        val photo = state.value.journal?.savedRecipes?.find { it.recipe.id == id }?.recipe?.photo
        store.update(today) { removeRecipe(id); removeFavourite(FoodKind.PERSONAL_RECIPE, id) }
            .also { photo?.let(photos::remove) }
    }

    fun savePlan(draft: DayDraft, reviewed: Set<String>, onSaved: () -> Unit) = runChange(onSaved) {
        store.savePlan(today, draft, reviewed)
    }

    fun confirmMeal(day: Long, slot: Slot, ids: Set<String>, onSaved: () -> Unit) = runChange(onSaved) {
        store.confirmMeal(today, day, slot, ids)
    }

    fun save(item: Item, replaces: Item? = null, onSaved: () -> Unit = {}) = runChange(onSaved) {
        store.saveItem(today, item, replaces)
    }
    fun remove(item: Item) = runChange {
        store.update(today) {
            val group = groups(item.day).find { it.slot == item.slot }
            if (item.isSuggestion() && group?.mode == PlanMode.AUTOMATIC)
                put(item.copy(status = Status.PLANNED, amount = 1.0))
            else remove(item.id)
        }
    }
    fun weigh(date: Long, kg: Double?) = runChange {
        val now = today
        store.update(now) {
            require(date <= now)
            if (kg == null) removeWeight(date)
            else {
                require(kg in 1.0..700.0)
                put(Measurement(date, kg))
            }
        }
    }
    fun erase() = runChange {
        store.erase()
        pendingMealNotice.value = null
        photos.erase()
        ReminderSchedule(getApplication()).clear()
        store.update(today)
    }

    fun export(uri: Uri, onComplete: (Boolean) -> Unit) {
        val data = state.value.journal ?: return
        viewModelScope.launch {
            val success = withContext(Dispatchers.IO) {
                try {
                    val stream = getApplication<Application>().contentResolver.openOutputStream(uri, "wt")
                        ?: return@withContext false
                    stream.bufferedWriter().use { data.writeCsv(it) }
                    true
                } catch (_: Exception) { false }
            }
            onComplete(success)
        }
    }
}
