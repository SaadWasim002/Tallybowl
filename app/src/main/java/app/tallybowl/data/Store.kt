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
    SavedRecipe::class, SavedIngredient::class, MealGroup::class, PersonalFood::class], version = 5)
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

        fun open(context: Context) = Room.databaseBuilder(
            context.applicationContext, DiaryDatabase::class.java, "tallybowl.db"
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5).build()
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
            Journal(today, profile, dao.days(), dao.entries(), dao.weights(), dao.savedRecipes(), dao.groups(), dao.personalFoods())
        })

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
        require(ingredients.all { it.recipeId == recipe.id && it.grams in .01..10_000.0 && it.foodSource in Foods.bySource })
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
            val saved = members.firstOrNull { it.recipeId != null }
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
