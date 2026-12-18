package app.tallybowl.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import androidx.room.Transaction
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import app.tallybowl.model.*
import java.io.Writer
import java.time.LocalDate
import java.util.concurrent.Callable

@Dao
interface DiaryDao {
    @Query("SELECT * FROM Profile WHERE id = 1") fun profile(): Profile?
    @Query("SELECT * FROM DayPlan ORDER BY day") fun days(): List<DayPlan>
    @Query("SELECT * FROM Item ORDER BY day, rowid") fun entries(): List<Item>
    @Query("SELECT * FROM Item WHERE day = :date") fun entries(date: Long): List<Item>
    @Query("SELECT * FROM Measurement ORDER BY day") fun weights(): List<Measurement>
    @Transaction
    @Query("SELECT * FROM SavedRecipe ORDER BY name COLLATE NOCASE, id") fun savedRecipes(): List<RecipeWithIngredients>
    @Query("SELECT * FROM MealGroup") fun groups(): List<MealGroup>
    @Query("SELECT * FROM MealGroup WHERE day = :day") fun groups(day: Long): List<MealGroup>
    @Query("SELECT * FROM PersonalFood ORDER BY name COLLATE NOCASE, id") fun personalFoods(): List<PersonalFood>
    @Query("SELECT * FROM Favourite") fun favourites(): List<Favourite>
    @Upsert fun put(favourite: Favourite)
    @Query("DELETE FROM Favourite WHERE kind = :kind AND ref = :ref") fun removeFavourite(kind: FoodKind, ref: String)
    @Transaction
    @Query("SELECT * FROM SavedMeal ORDER BY name COLLATE NOCASE, id") fun savedMeals(): List<MealWithComponents>
    @Upsert fun put(meal: SavedMeal)
    @Upsert fun putComponents(components: List<MealComponent>)
    @Query("DELETE FROM MealComponent WHERE mealId = :id") fun removeComponents(id: String)
    @Query("DELETE FROM SavedMeal WHERE id = :id") fun removeMeal(id: String)
    @Query("SELECT EXISTS(SELECT 1 FROM MealOperation WHERE id = :id)") fun applied(id: String): Boolean
    @Upsert fun put(operation: MealOperation)
    @Query("DELETE FROM MealOperation WHERE day < :cutoff") fun pruneOperations(cutoff: Long)
    @Query("DELETE FROM MealGroup WHERE day = :day AND slot = :slot") fun removeGroup(day: Long, slot: Slot)
    @Upsert fun put(food: PersonalFood)
    @Query("DELETE FROM PersonalFood WHERE id = :id") fun removeFood(id: String)
    @Upsert fun put(group: MealGroup)
    @Upsert fun put(profile: Profile)
    @Upsert fun put(plan: DayPlan)
    @Upsert fun put(entry: Item)
    @Upsert fun put(weight: Measurement)
    @Upsert fun put(recipe: SavedRecipe)
    @Upsert fun putIngredients(ingredients: List<SavedIngredient>)
    @Query("DELETE FROM SavedIngredient WHERE recipeId = :id") fun removeIngredients(id: String)
    @Query("DELETE FROM SavedRecipe WHERE id = :id") fun removeRecipe(id: String)
    @Query("DELETE FROM Item WHERE id = :id") fun remove(id: String)
    @Query("DELETE FROM Measurement WHERE day = :day") fun removeWeight(day: Long)
}

@Database(entities = [Profile::class, Item::class, DayPlan::class, Measurement::class,
    SavedRecipe::class, SavedIngredient::class, MealGroup::class, PersonalFood::class, Favourite::class, SavedMeal::class, MealComponent::class, MealOperation::class], version = 6)
abstract class DiaryDatabase : RoomDatabase() {
    abstract fun diary(): DiaryDao
    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Profile ADD COLUMN goalWeightKg REAL")
                db.execSQL("ALTER TABLE Profile ADD COLUMN targetSource TEXT")
            }
        }
        internal val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE SavedRecipe (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, servings INTEGER NOT NULL, directions TEXT NOT NULL)")
                db.execSQL("""
                    CREATE TABLE SavedIngredient (
                        recipeId TEXT NOT NULL, foodSource TEXT NOT NULL, grams REAL NOT NULL,
                        PRIMARY KEY (recipeId, foodSource),
                        FOREIGN KEY (recipeId) REFERENCES SavedRecipe (id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
            }
        }

        internal val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Item ADD COLUMN portionLabel TEXT")
                db.execSQL("CREATE TABLE MealGroup (day INTEGER NOT NULL, slot TEXT NOT NULL, mode TEXT NOT NULL, PRIMARY KEY(day, slot))")
                // Use saved dates, even if a filter left the original plan empty.
                for (slot in Slot.entries) {
                    db.execSQL("""
                        INSERT INTO MealGroup(day, slot, mode)
                        SELECT day, ?, 'AUTOMATIC' FROM (SELECT day FROM DayPlan UNION SELECT day FROM Item)
                    """.trimIndent(), arrayOf(slot.name))
                }
            }
        }

        internal val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Item ADD COLUMN personalFoodId TEXT")
                db.execSQL("ALTER TABLE Item ADD COLUMN servingName TEXT")
                db.execSQL("""
                    CREATE TABLE PersonalFood (
                        id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, kcal REAL NOT NULL,
                        protein REAL, per100g INTEGER NOT NULL, serving TEXT NOT NULL, servingGrams REAL,
                        brand TEXT NOT NULL, allergens TEXT NOT NULL, photo TEXT
                    )
                """.trimIndent())
            }
        }

        internal val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE SavedRecipe ADD COLUMN photo TEXT")
                db.execSQL("ALTER TABLE SavedRecipe ADD COLUMN finishedGrams REAL")
                db.execSQL("ALTER TABLE SavedIngredient ADD COLUMN personalName TEXT")
                db.execSQL("ALTER TABLE SavedIngredient ADD COLUMN personalKcal REAL")
                db.execSQL("ALTER TABLE SavedIngredient ADD COLUMN personalProtein REAL")
                db.execSQL("ALTER TABLE SavedIngredient ADD COLUMN personalAllergens TEXT")
                db.execSQL("ALTER TABLE SavedIngredient ADD COLUMN personalServings REAL")
                db.execSQL("CREATE TABLE Favourite (kind TEXT NOT NULL, ref TEXT NOT NULL, PRIMARY KEY(kind, ref))")
                db.query("SELECT likes FROM Profile").use { rows ->
                    if (rows.moveToFirst()) rows.getString(0).split(',').filter(String::isNotBlank).forEach {
                        db.execSQL("INSERT OR IGNORE INTO Favourite VALUES ('BUILT_IN_RECIPE', ?)", arrayOf(it))
                    }
                }
                db.execSQL("CREATE TABLE SavedMeal (id TEXT NOT NULL PRIMARY KEY, name TEXT NOT NULL, slot TEXT, pinned INTEGER NOT NULL, photo TEXT)")
                db.execSQL("CREATE TABLE MealOperation (id TEXT NOT NULL PRIMARY KEY, day INTEGER NOT NULL)")
                db.execSQL("""
                    CREATE TABLE MealComponent (
                        mealId TEXT NOT NULL, position INTEGER NOT NULL,
                        food_id TEXT NOT NULL, food_day INTEGER NOT NULL, food_name TEXT NOT NULL,
                        food_kcal REAL NOT NULL, food_protein REAL, food_amount REAL NOT NULL,
                        food_recipeId TEXT, food_slot TEXT, food_status TEXT NOT NULL,
                        food_pinned INTEGER NOT NULL, food_source TEXT NOT NULL, food_grams INTEGER NOT NULL,
                        food_portionLabel TEXT, food_personalFoodId TEXT, food_servingName TEXT,
                        PRIMARY KEY(mealId, position),
                        FOREIGN KEY(mealId) REFERENCES SavedMeal(id) ON UPDATE NO ACTION ON DELETE CASCADE
                    )
                """.trimIndent())
            }
        }

        fun open(context: Context) = Room.databaseBuilder(
            context.applicationContext, DiaryDatabase::class.java, "tallybowl.db"
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6).build()
    }
}

// All mutations and the subsequent snapshot share a transaction on the view model's IO worker.
class Store(private val database: DiaryDatabase) {
    private val dao get() = database.diary()

    fun update(today: Long, change: DiaryDao.() -> Unit = {}): Journal =
        database.runInTransaction(Callable {
            val old = dao.profile()
            dao.change()
            val profile = dao.profile()
            if (profile != null) {
                val regenerate = old == null || old.diet != profile.diet || old.minutes != profile.minutes ||
                    old.target != profile.target || old.blocked != profile.blocked || old.avoid != profile.avoid
                for (date in today..today + 1) {
                    plan(profile, date, regenerate)
                }
            }
            snapshot(today, profile)
        })

    private fun snapshot(today: Long, profile: Profile? = dao.profile()) =
        Journal(today, profile, dao.days(), dao.entries(), dao.weights(), dao.savedRecipes(), dao.groups(),
            dao.personalFoods(), dao.favourites().toSet(), dao.savedMeals())

    fun toggleFavourite(today: Long, favourite: Favourite) = update(today) {
        val add = favourite !in favourites()
        if (add) put(favourite) else removeFavourite(favourite.kind, favourite.ref)
        if (favourite.kind == FoodKind.BUILT_IN_RECIPE) {
            profile()?.let { profile ->
                val likes = if (add) profile.favorites() + favourite.ref else profile.favorites() - favourite.ref
                put(profile.copy(likes = likes.joinToString(",")))
            }
        }
    }

    fun saveMeal(today: Long, meal: SavedMeal, foods: List<Item>) = update(today) {
        require(meal.name.isNotBlank() && meal.name.length <= 120 && foods.isNotEmpty())
        require(foods.all { it.status != Status.SKIPPED && it.validPortion() })
        put(meal)
        removeComponents(meal.id)
        putComponents(foods.mapIndexed { i, item -> MealComponent(meal.id, i, item) })
    }

    fun deleteMeal(today: Long, id: String) = update(today) {
        removeMeal(id)
        removeFavourite(FoodKind.SAVED_MEAL, id)
    }

    fun addMeal(today: Long, date: Long, slot: Slot?, foods: List<Item>, planned: Boolean,
                action: MealAction, operation: String, reviewed: Boolean = false, replacesId: String? = null): Pair<Journal, MealChange?> {
        var change: MealChange? = null
        val journal = update(today) {
            require(date <= today + 1 && (!planned || date >= today && slot != null))
            require(planned || date <= today)
            if (applied(operation)) return@update
            val before = snapshot(today)
            require(foods.isNotEmpty() && foods.all { it.validPortion() && it.status != Status.SKIPPED })
            if (action == MealAction.QUICK) {
                if (!before.canQuickAdd(date, slot) || foods.any { it.fit(before) != FoodFit.FITS }) return@update
            }
            if (planned) require(foods.all { it.fit(before) == FoodFit.FITS ||
                reviewed && it.fit(before) == FoodFit.REVIEW })
            val oldGroup = groups(date).find { it.slot == slot }
            val newGroup = slot?.let { MealGroup(date, it, PlanMode.CUSTOM) }
            val members = entries(date).filter { it.slot == slot }
            val pending = members.filter { it.status == Status.PLANNED }
            val previous = when {
                replacesId != null -> listOf(pending.firstOrNull { it.id == replacesId } ?: return@update)
                action == MealAction.SIDE_BY_SIDE -> emptyList()
                else -> pending
            }
            val unaffected = members.filterNot { it in previous }
            val added = foods.mapIndexed { index, item ->
                item.copy(id = "$operation-$index", day = date, slot = slot, pinned = false,
                    status = if (planned) Status.PLANNED else Status.LOGGED)
            }
            previous.forEach { put(it.copy(status = Status.SKIPPED)) }
            newGroup?.let { put(it) }
            added.forEach { put(it) }
            put(MealOperation(operation, today))
            pruneOperations(today - 2)
            change = MealChange(added, previous, oldGroup, newGroup, unaffected)
        }
        return journal to change
    }

    fun undoMeal(today: Long, change: MealChange) = update(today) {
        val date = change.added.first().day
        val current = entries(date).associateBy { it.id }
        val addedIds = change.added.map { it.id }.toSet()
        val previousIds = change.previous.map { it.id }.toSet()
        val appliedSlot = change.appliedGroup?.slot
        val unaffected = current.values.filter { it.slot == appliedSlot && it.id !in addedIds && it.id !in previousIds }
        val allUnedited = unaffected.toSet() == change.unaffected.toSet() &&
            change.added.all { current[it.id] == it || current[it.id] == null }
        change.added.filter { current[it.id] == it }.forEach { remove(it.id) }
        if (allUnedited && change.appliedGroup == groups(date).find { it.slot == change.appliedGroup?.slot }) {
            if (change.previousGroup != null) put(change.previousGroup)
            else change.appliedGroup?.let { removeGroup(date, it.slot) }
            val profile = requireNotNull(profile())
            change.previous.forEach {
                if (current[it.id] == it.copy(status = Status.SKIPPED)) {
                    if (change.previousGroup?.mode == PlanMode.CUSTOM || it.recipe()?.matches(profile) == true) put(it)
                    else remove(it.id)
                }
            }
        }
    }

    private fun Item.validPortion() = amount in .000001..10_000.0 && kcal.isFinite() && kcal >= 0 &&
        (protein == null || protein.isFinite() && protein >= 0)

    fun updateProfile(today: Long, reviewedIds: Set<String>, edit: (Profile) -> Profile) = update(today) {
        val current = profile() ?: return@update
        val proposed = edit(current)
        val affected = snapshot(today).newPlanConflicts(proposed)
        if (reviewedIds.isNotEmpty()) {
            check(affected.all { it.id in reviewedIds }) { "Plan changed during preference review" }
            affected.forEach { remove(it.id) }
            affected.groupBy { it.day to it.slot }.forEach { (destination, _) ->
                val (day, slot) = destination
                if (slot != null && entries(day).none { it.slot == slot && it.status == Status.PLANNED }) {
                    put(MealGroup(day, slot, PlanMode.EMPTY))
                }
            }
        }
        put(proposed)
    }

    fun savePlan(today: Long, draft: DayDraft, reviewed: Set<String>) = update(today) {
        require(draft.day in today..today + 1)
        val journal = snapshot(today)
        val existing = journal.on(draft.day).associateBy { it.id }
        val changes = draft.changed
        val retainedIds = changes.flatMap { meal -> draft.original.first { it.slot == meal.slot }.items }.map { it.id }.toSet()
        val proposed = changes.flatMap { it.items }
        check(proposed.distinctBy { it.id }.size == proposed.size)
        for (meal in changes) {
            val original = draft.original.first { it.slot == meal.slot }
            check(journal.plannedMeal(draft.day, meal.slot) == original) { "Meal changed while editing" }
            require(meal.mode != PlanMode.EMPTY || meal.items.isEmpty())
            require(meal.items.all {
                val fit = it.fit(journal)
                it.validPortion() && it.day == draft.day && it.slot == meal.slot && it.status == Status.PLANNED &&
                    (fit == FoodFit.FITS || fit == FoodFit.REVIEW && it.id in reviewed) &&
                    (it.id in retainedIds || it.id !in existing)
            })
        }
        val ids = proposed.map { it.id }.toSet()
        retainedIds.filterNot { it in ids }.forEach { remove(it) }
        for (meal in changes) {
            put(MealGroup(draft.day, meal.slot, meal.mode))
            meal.items.forEach { put(it) }
        }
    }

    fun confirmMeal(today: Long, day: Long, slot: Slot, ids: Set<String>) = update(today) {
        require(day <= today)
        entries(day).filter { it.slot == slot && it.id in ids && it.status == Status.PLANNED }
            .forEach { put(it.copy(status = Status.LOGGED)) }
    }

    fun saveFood(today: Long, food: PersonalFood, log: Item? = null, replaces: Item? = null) = update(today) {
        require(food.valid)
        put(food)
        if (log != null) {
            require(log == food.log(log.id, log.day, log.slot, log.amount, log.grams))
            record(today, log, replaces)
        }
    }

    fun saveItem(today: Long, item: Item, replaces: Item? = null) = update(today) {
        record(today, item, replaces)
    }

    private fun DiaryDao.record(today: Long, item: Item, replaces: Item?) {
        require(item.amount > 0 && item.amount.isFinite() && item.kcal.isFinite() && item.kcal >= 0)
        require(item.status != Status.LOGGED || item.day <= today)
        if (replaces != null) {
            require(item.day == replaces.day && item.slot == replaces.slot && item.id != replaces.id)
            val current = entries(item.day).single { it.id == replaces.id }
            require(current.status == Status.PLANNED && current.recipeId == replaces.recipeId)
            put(current.copy(status = Status.SKIPPED))
        }
        if (item.slot != null && groups(item.day).none { it.slot == item.slot }) {
            put(MealGroup(item.day, item.slot))
        }
        put(item)
    }

    fun saveRecipe(today: Long, recipe: SavedRecipe, ingredients: List<SavedIngredient>): Journal {
        require(recipe.name.isNotBlank() && recipe.name.length <= 120 && recipe.servings in 1..100)
        require(ingredients.isNotEmpty() && ingredients.map { it.foodSource }.toSet().size == ingredients.size)
        require(recipe.finishedGrams == null || recipe.finishedGrams in .01..100_000.0)
        require(ingredients.all {
            val quantityValid = if (it.personalServings != null) it.personalServings in .000001..100.0 else it.grams in .01..10_000.0
            it.recipeId == recipe.id && quantityValid &&
                it.calories?.let { value -> value.isFinite() && value >= 0 } == true
        })
        return update(today) {
            put(recipe)
            removeIngredients(recipe.id)
            putIngredients(ingredients)
        }
    }

    private fun plan(profile: Profile, day: Long, regenerate: Boolean) {
        val previous = dao.entries(day - 1)
        val current = dao.entries(day)
        dao.put(DayPlan(day, profile.target))
        val groups = dao.groups(day).associateBy { it.slot }
        Slot.entries.forEach { slot ->
            val group = groups[slot] ?: MealGroup(day, slot).also { dao.put(it) }
            if (group.mode != PlanMode.AUTOMATIC) return@forEach
            // Only manage the automatic dish. A drink or side may precede it in the diary.
            val members = current.filter { it.slot == slot }
            val saved = members.firstOrNull { it.isSuggestion() && it.status == Status.PLANNED }
                ?: members.firstOrNull { it.isSuggestion() }
            if (saved?.status == Status.LOGGED || saved?.status == Status.SKIPPED ||
                (saved == null && members.isNotEmpty())) return@forEach
            val recipe = saved?.recipe()
            if (saved != null && recipe != null && recipe.matches(profile) &&
                (!regenerate || saved.pinned)) {
                if (saved.kcal != recipe.kcal || saved.protein != recipe.protein) {
                    dao.put(saved.copy(kcal = recipe.kcal, protein = recipe.protein, source = RECIPE_SOURCE))
                }
                return@forEach
            }
            val last = previous.find { it.slot == slot && it.recipeId != null }?.recipeId
            val selection = Planner.suggest(day, slot, profile, last).firstOrNull()
            if (selection != null) {
                dao.put(selection.copy(id = saved?.id ?: selection.id))
            } else if (saved != null) {
                dao.remove(saved.id)
            }
        }
    }

    fun erase() = database.clearAllTables()
}

fun Journal.writeCsv(out: Writer) {
    fun cell(s: String): String {
        val safe = if (s.trimStart().firstOrNull() in listOf('=', '+', '-', '@')) "'$s" else s
        return "\"" + safe.replace("\"", "\"\"") + "\""
    }
    out.appendLine("Date,Entry,Name,Amount,Unit,Calories,Protein_g,Weight_kg,Source,Meal,Portion")
    items.filter { it.status == Status.LOGGED }.forEach {
        val unit = if (it.grams) "g" else "serving"
        out.appendLine("${LocalDate.ofEpochDay(it.day)},Food,${cell(it.name)},${it.amount},$unit," +
            "${it.calories()},${it.proteinGrams() ?: ""},,${cell(it.source)},${cell(it.slot?.title ?: "Other")}," +
            cell(it.portionLabel ?: "${it.amount} ${it.servingName ?: unit}"))
    }
    weights.forEach { out.appendLine("${LocalDate.ofEpochDay(it.day)},Weight,,,,,,${it.kg},,,") }
}
