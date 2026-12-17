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
    SavedRecipe::class, SavedIngredient::class], version = 3)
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

        fun open(context: Context) = Room.databaseBuilder(
            context.applicationContext, DiaryDatabase::class.java, "tallybowl.db"
        ).addMigrations(MIGRATION_1_2, MIGRATION_2_3).build()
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
            Journal(today, profile, dao.days(), dao.entries(), dao.weights(), dao.savedRecipes())
        })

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
        Slot.entries.forEach { slot ->
            val saved = current.find { it.slot == slot }
            if (saved?.status == Status.LOGGED) return@forEach
            val recipe = saved?.recipe()
            if (saved != null && recipe != null && recipe.matches(profile) &&
                (!regenerate || saved.pinned || saved.status == Status.SKIPPED)) {
                if (saved.kcal != recipe.kcal || saved.protein != recipe.protein) {
                    dao.put(saved.copy(kcal = recipe.kcal, protein = recipe.protein, source = RECIPE_SOURCE))
                }
                return@forEach
            }
            val last = previous.find { it.slot == slot }?.recipeId
            val selection = Planner.suggest(day, slot, profile, last).firstOrNull()
            if (selection != null) {
                dao.put(selection.copy(status = saved?.status ?: Status.PLANNED))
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
    out.appendLine("Date,Entry,Name,Amount,Unit,Calories,Protein_g,Weight_kg,Source")
    items.filter { it.status == Status.LOGGED }.forEach {
        val unit = if (it.grams) "g" else "serving"
        out.appendLine("${LocalDate.ofEpochDay(it.day)},Food,${cell(it.name)},${it.amount},$unit," +
            "${it.calories()},${it.proteinGrams() ?: ""},,${cell(it.source)}")
    }
    weights.forEach { out.appendLine("${LocalDate.ofEpochDay(it.day)},Weight,,,,,,${it.kg},") }
}
