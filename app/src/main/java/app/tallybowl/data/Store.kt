package app.tallybowl.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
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
    @Upsert fun put(profile: Profile)
    @Upsert fun put(plan: DayPlan)
    @Upsert fun put(entry: Item)
    @Upsert fun put(weight: Measurement)
    @Query("DELETE FROM Item WHERE id = :id") fun remove(id: String)
    @Query("DELETE FROM Measurement WHERE day = :day") fun removeWeight(day: Long)
}

@Database(entities = [Profile::class, Item::class, DayPlan::class, Measurement::class], version = 2)
abstract class DiaryDatabase : RoomDatabase() {
    abstract fun diary(): DiaryDao
    companion object {
        internal val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE Profile ADD COLUMN goalWeightKg REAL")
                db.execSQL("ALTER TABLE Profile ADD COLUMN targetSource TEXT")
            }
        }

        fun open(context: Context) = Room.databaseBuilder(
            context.applicationContext, DiaryDatabase::class.java, "tallybowl.db"
        ).addMigrations(MIGRATION_1_2).build()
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
            Journal(today, profile, dao.days(), dao.entries(), dao.weights())
        })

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
