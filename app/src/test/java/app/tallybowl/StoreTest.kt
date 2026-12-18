package app.tallybowl

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.tallybowl.data.*
import app.tallybowl.model.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class StoreTest {
    @Test fun savedRecipeEditsAndDeletionKeepLoggedNutrition() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DiaryDatabase::class.java).allowMainThreadQueries().build()
        try {
            val store = Store(db)
            val day = 20700L
            val recipe = SavedRecipe("test", "Rice with lemon", 2, "Mix")
            val ingredients = listOf(SavedIngredient(recipe.id, Foods.rice.source, 200.0))
            val saved = store.saveRecipe(day, recipe, ingredients).savedRecipes.single()
            assertEquals(130.0, saved.kcal, .001)
            val log = Item("log", day, saved.recipe.name, saved.kcal, saved.protein, source = saved.source)
            store.update(day) { put(log) }
            val updated = store.saveRecipe(day, recipe.copy(name = "Plain rice", servings = 1), ingredients)
            assertEquals(260.0, updated.savedRecipes.single().kcal, .001)
            assertEquals(log, updated.items.single())
            val removed = store.update(day) { removeRecipe(recipe.id) }
            assertTrue(removed.savedRecipes.isEmpty())
            assertEquals(log, removed.items.single())
        } finally {
            db.close()
        }
    }

    @Test fun recipeKeepsPersonalIngredientSnapshotAfterDeletion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DiaryDatabase::class.java).allowMainThreadQueries().build()
        try {
            val store = Store(db)
            val day = 20700L
            val food = PersonalFood("flour", "My flour mix", 100.0, null)
            store.update(day) { put(food) }
            val serving = food.log("ingredient", day, null, 2.0, false)
            val recipe = SavedRecipe("bread", "My bread", 4, "Bake", finishedGrams = 380.0)
            val ingredient = SavedIngredient(recipe.id, "personal:${food.id}", 0.0, food.name,
                serving.calories(), serving.proteinGrams(), food.allergens, 2.0)
            store.saveRecipe(day, recipe, listOf(ingredient))
            val kept = store.update(day) { removeFood(food.id) }.savedRecipes.single()
            assertTrue(kept.usable)
            assertEquals(50.0, kept.kcal, .001)
            assertNull(kept.protein)
            assertEquals(380.0, kept.recipe.finishedGrams)
        } finally {
            db.close()
        }
    }

    @Test fun catalogueRefreshPreservesHistoryAndPinnedPortion() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val day = 20700L
        val recipe = recipesById.getValue("peas")
        val pending = Item(
            "$day-BREAKFAST", day, recipe.name, recipe.kcal + .75, recipe.protein + .042,
            amount = 1.25, recipeId = recipe.id, slot = Slot.BREAKFAST, status = Status.PLANNED,
            pinned = true, source = "Recipe v1"
        )
        val logged = pending.copy(id = "${day - 1}-BREAKFAST", day = day - 1, status = Status.LOGGED)
        val db = Room.inMemoryDatabaseBuilder(context, DiaryDatabase::class.java).allowMainThreadQueries().build()
        try {
            val journal = Store(db).update(day) {
                put(Profile())
                put(pending)
                put(logged)
            }
            assertEquals(logged, journal.on(day - 1).single())
            val refreshed = journal.on(day).first()
            assertEquals(recipe.id, refreshed.recipeId)
            assertEquals(1.25, refreshed.amount, 0.0)
            assertTrue(refreshed.pinned)
            assertEquals(recipe.kcal, refreshed.kcal, 0.0)
            assertEquals("Recipe v2", refreshed.source)
        } finally {
            db.close()
        }
    }

    @Test fun upgradeKeepsDiaryAndExistingTarget() {
        for (version in 1..5) checkUpgrade(version)
    }

    private fun checkUpgrade(version: Int) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "diary-upgrade-test.db"
        val schema = JSONObject(File("schemas/app.tallybowl.data.DiaryDatabase/$version.json").readText())
            .getJSONObject("database")
        context.deleteDatabase(name)
        try {
            context.openOrCreateDatabase(name, Context.MODE_PRIVATE, null).use { old ->
                val entities = schema.getJSONArray("entities")
                for (index in 0 until entities.length()) {
                    val entity = entities.getJSONObject(index)
                    old.execSQL(entity.getString("createSql").replace("\${TABLE_NAME}", entity.getString("tableName")))
                }
                val setup = schema.getJSONArray("setupQueries")
                for (index in 0 until setup.length()) old.execSQL(setup.getString(index))
                old.execSQL("""
                    INSERT INTO Profile (id, goal, target, diet, minutes, blocked, avoid, likes, pounds, hideCalories, hideWeight)
                    VALUES (1, 'MAINTAIN', 2200, 'VEG', 30, 'Peanuts', '', 'berry', 1, 1, 0)
                """.trimIndent())
                old.execSQL("INSERT INTO Measurement (day, kg) VALUES (20699, 72.5)")
                old.execSQL("""
                    INSERT INTO Item (id, day, name, kcal, amount, status, pinned, source, grams)
                    VALUES ('old-food', 20699, 'Chai', 120, 1, 'LOGGED', 0, 'Manual entry', 0)
                """.trimIndent())
                old.execSQL("INSERT INTO DayPlan VALUES (20700,2200)")
                old.execSQL("""
                    INSERT INTO Item (id, day, name, kcal, amount, status, pinned, source, grams, slot, recipeId)
                    VALUES ('20700-BREAKFAST',20700,'Berry overnight oats',200,1.5,'PLANNED',1,'Recipe',0,'BREAKFAST','berry'),
                           ('20700-LUNCH',20700,'Skipped',350,1,'SKIPPED',0,'Recipe',0,'LUNCH','old'),
                           ('20699-DINNER',20699,'Yesterday',400,0.5,'LOGGED',0,'Recipe',0,'DINNER','old')
                """.trimIndent())
                if (version >= 4) Slot.entries.forEach {
                    old.execSQL("INSERT INTO MealGroup VALUES (20699, ?, 'AUTOMATIC')", arrayOf(it.name))
                }
                old.version = version
            }
            val db = Room.databaseBuilder(context, DiaryDatabase::class.java, name)
                .addMigrations(DiaryDatabase.MIGRATION_1_2, DiaryDatabase.MIGRATION_2_3, DiaryDatabase.MIGRATION_3_4,
                    DiaryDatabase.MIGRATION_4_5, DiaryDatabase.MIGRATION_5_6).allowMainThreadQueries().build()
            try {
                val diary = Store(db).update(20700)
                val profile = requireNotNull(diary.profile)
                assertEquals(2200, profile.target)
                assertEquals("Peanuts", profile.blocked)
                assertEquals(setOf("berry"), profile.favorites())
                assertTrue(Favourite(FoodKind.BUILT_IN_RECIPE, "berry") in diary.favourites)
                assertTrue(profile.pounds && profile.hideCalories)
                assertNull(profile.targetSource)
                assertNull(profile.goalWeightKg)
                assertEquals(72.5, diary.latest()?.kg)
                assertEquals(320.0, diary.on(20699).eaten(), 0.0)
                assertNull(diary.items.single { it.id == "old-food" }.slot)
                assertEquals(Slot.DINNER, diary.items.single { it.id == "20699-DINNER" }.slot)
                assertEquals(4, diary.groups.count { it.day == 20699L })
                assertEquals(1.5, diary.on(20700).first().amount, 0.0)
                assertTrue(diary.on(20700).first().pinned)
                assertEquals(Status.SKIPPED, diary.on(20700)[1].status)
            } finally {
                db.close()
            }
        } finally {
            context.deleteDatabase(name)
        }
    }

    @Test fun libraryPersistenceAndAtomicLogging() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "foods-test.db"
        context.deleteDatabase(dbName)
        fun open() = Room.databaseBuilder(context, DiaryDatabase::class.java, dbName).allowMainThreadQueries().build()
        val day = 20700L
        val food = PersonalFood("p", "Home bread", 220.0, null, true, "1 slice", 50.0)
        val log = food.log("first", day, Slot.LUNCH, 1.5, false)
        assertEquals(165.0, log.calories(), .0001)
        assertNull(log.proteinGrams())
        val byGram = food.copy(per100g = false, kcal = 110.0, protein = 0.0)
            .log("equivalent", day, Slot.LUNCH, 75.0, true)
        assertEquals(log.calories(), byGram.calories(), .0001)
        assertEquals(0.0, byGram.proteinGrams())
        assertTrue(runCatching { food.copy(servingGrams = null).log("invalid", day, null, 1.0, false) }.isFailure)
        fun withDatabase(block: (Store) -> Unit) {
            val db = open()
            try { block(Store(db)) } finally { db.close() }
        }
        withDatabase { store ->
            store.update(day) { put(Profile()) }
            val saved = store.saveFood(day, food)
            assertEquals(0.0, saved.on(day).eaten(), 0.0)
            assertTrue(runCatching {
                store.saveFood(day, food.copy(name = "Changed"), log.copy(day = day + 1))
            }.isFailure)
        }
        withDatabase { store ->
            assertEquals(food, store.update(day).personalFoods.single())
            repeat(2) { store.saveFood(day, food, log) }
            val edited = store.saveFood(day, food.copy(name = "More bread", kcal = 500.0))
            assertEquals(165.0, edited.on(day).eaten(), .0001)
            val deleted = store.update(day) { removeFood(food.id) }
            assertEquals(log, deleted.items.single { it.personalFoodId == food.id })
            store.erase()
            assertTrue(store.update(day).personalFoods.isEmpty())
        }
        context.deleteDatabase(dbName)
    }

    @Test fun repeatAndUndoUseConfirmedSnapshotsAndPreserveLaterEdits() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DiaryDatabase::class.java).allowMainThreadQueries().build()
        try {
            val store = Store(db)
            val day = 20700L
            val breakfast = listOf(Foods.rice, Foods.peas, Foods.carrot).map {
                it.item(it.source, day - 1, Slot.BREAKFAST)
            }
            val baseline = store.update(day) {
                put(Profile())
                breakfast.forEach { put(it) }
                put(Foods.oats.item("skipped", day - 1, Slot.BREAKFAST).copy(status = Status.SKIPPED))
            }
            val repeat = baseline.quickMeals().single { it.repeat }
            assertEquals(3, repeat.items.size)
            val (added, receipt) = store.addMeal(day, day, Slot.BREAKFAST, repeat.items, false, MealAction.QUICK, "repeat")
            assertEquals(3, added.on(day).count { it.status == Status.LOGGED })
            assertEquals(breakfast.eaten(), added.on(day).eaten(), .001)
            assertEquals(1, added.on(day).count { it.slot == Slot.BREAKFAST && it.status == Status.SKIPPED })
            val duplicate = store.addMeal(day, day, Slot.BREAKFAST, repeat.items, false, MealAction.QUICK, "repeat")
            assertNull(duplicate.second)
            val undone = store.undoMeal(day, requireNotNull(receipt))
            assertEquals(baseline.on(day), undone.on(day))
            val new = store.addMeal(day, day, Slot.BREAKFAST, repeat.items, false, MealAction.QUICK, "other")
            val edited = new.first.on(day).first { it.status == Status.LOGGED }.copy(amount = 150.0)
            store.saveItem(day, edited)
            val partial = store.undoMeal(day, requireNotNull(new.second))
            assertEquals(listOf(edited), partial.on(day).filter { it.status == Status.LOGGED })
        } finally {
            db.close()
        }
    }

    @Test fun savedCombinationAndFavouritesCopyToTomorrow() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DiaryDatabase::class.java).allowMainThreadQueries().build()
        try {
            val store = Store(db)
            val day = 20700L
            val parts = listOf(Foods.rice.item("r", day, Slot.LUNCH, 120.0), Foods.peas.item("p", day, Slot.LUNCH))
            store.update(day) { put(Profile()) }
            val meal = SavedMeal("meal", "Rice and peas", Slot.LUNCH, true, null)
            val saved = store.saveMeal(day, meal, parts)
            assertEquals(parts, saved.savedMeals.single().foods)
            assertEquals(0.0, saved.on(day).eaten(), 0.0)
            val favourite = Favourite(FoodKind.SAVED_MEAL, meal.id)
            assertTrue(favourite in store.toggleFavourite(day, favourite).favourites)
            val journal = store.addMeal(day, day + 1, Slot.DINNER, parts, true, MealAction.REPLACE_PENDING, "copy").first
            assertEquals(0.0, journal.on(day + 1).eaten(), 0.0)
            assertEquals(parts.map { it.amount }, journal.on(day + 1).filter {
                it.slot == Slot.DINNER && it.status == Status.PLANNED
            }.map { it.amount })
        } finally {
            db.close()
        }
    }

    @Test fun customAndEmptySlotsSurviveReopenAndConfirmExactlyOnce() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "custom-plan.db"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context, DiaryDatabase::class.java, name).allowMainThreadQueries().build()
        val day = 20700L
        val profile = Profile()
        val db = open()
        val store = Store(db)
        val baseline = store.update(day) { put(profile) }
        val tomorrow = day + 1
        val draft = baseline.draft(tomorrow)
        val rice = Foods.rice.item("my-rice", tomorrow, Slot.LUNCH, 150.0).copy(status = Status.PLANNED)
        val peas = Foods.peas.item("my-peas", tomorrow, Slot.LUNCH, 80.0).copy(status = Status.PLANNED)
        val changed = draft.update(draft.meals.first { it.slot == Slot.LUNCH }.custom(listOf(rice, peas)))
            .update(draft.meals.first { it.slot == Slot.DINNER }.custom(emptyList()))
        val saved = store.savePlan(day, changed, emptySet())
        assertEquals(0.0, saved.on(tomorrow).eaten(), 0.0)
        assertEquals(changed.meals.first { it.slot == Slot.LUNCH }, saved.plannedMeal(tomorrow, Slot.LUNCH))
        assertTrue(runCatching { store.confirmMeal(day, tomorrow, Slot.LUNCH, setOf(rice.id, peas.id)) }.isFailure)
        db.close()
        val reopened = open()
        try {
            val again = Store(reopened)
            val refreshed = again.update(tomorrow) { put(profile.copy(target = 2100)) }
            assertEquals(listOf(rice, peas), refreshed.plannedMeal(tomorrow, Slot.LUNCH).items)
            assertEquals(PlanMode.EMPTY, refreshed.plannedMeal(tomorrow, Slot.DINNER).mode)
            assertFalse(Slot.DINNER in refreshed.missing(tomorrow))
            again.saveItem(tomorrow, rice.copy(status = Status.LOGGED, amount = 100.0))
            val partial = again.confirmMeal(tomorrow, tomorrow, Slot.LUNCH, setOf(rice.id, peas.id))
            assertEquals(130.0 + peas.calories(), partial.on(tomorrow).eaten(), .001)
            assertEquals(partial.on(tomorrow), again.confirmMeal(tomorrow, tomorrow, Slot.LUNCH,
                setOf(rice.id, peas.id)).on(tomorrow))
        } finally {
            reopened.close()
            context.deleteDatabase(name)
        }
    }

    @Test fun preferenceUpdateReviewsCustomFoodsBeforeRemovingThem() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DiaryDatabase::class.java).allowMainThreadQueries().build()
        try {
            val store = Store(db)
            val day = 20700L
            val profile = Profile()
            val current = store.update(day) { put(profile) }
            val draft = current.draft(day)
            val milk = Foods.yogurt.item("yogurt", day, Slot.SNACK).copy(status = Status.PLANNED)
            val food = draft.meals.first { it.slot == Slot.SNACK }.custom(listOf(milk))
            val planned = store.savePlan(day, draft.update(food), emptySet())
            val proposed = profile.copy(blocked = "Milk")
            assertEquals(listOf(milk), planned.newPlanConflicts(proposed))
            val updated = store.updateProfile(day, setOf(milk.id)) { proposed }
            assertTrue(updated.plannedMeal(day, Slot.SNACK).items.isEmpty())
            assertEquals(PlanMode.EMPTY, updated.plannedMeal(day, Slot.SNACK).mode)
            assertEquals(0.0, updated.on(day).eaten(), .001)
        } finally {
            db.close()
        }
    }

    @Test fun groupedSidesSurviveSwapAndReplanning() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, DiaryDatabase::class.java).allowMainThreadQueries().build()
        try {
            val store = Store(db)
            val day = 20700L
            val profile = Profile()
            val first = store.update(day) { put(profile) }.on(day).first()
            val side = Item("side", day, "Toast", 80.0, null, slot = Slot.BREAKFAST)
            store.saveItem(day, side)
            val swap = Planner.suggest(day, Slot.BREAKFAST, profile, swap = first).first()
            assertEquals(first.id, swap.id)
            val revised = store.saveItem(day, swap)
            assertEquals(2, revised.on(day).count { it.slot == Slot.BREAKFAST })
            val drink = side.copy(id = "drink", name = "Chai", kcal = 60.0, portionLabel = "1 cup")
            val log = store.saveItem(day, drink, swap)
            assertEquals(Status.SKIPPED, log.items.single { it.id == swap.id }.status)
            assertEquals(140.0, log.on(day).eaten(), 0.0)
            val csv = java.io.StringWriter().also { log.writeCsv(it) }.toString()
            assertTrue(csv.contains("\"Breakfast\",\"1 cup\""))
            store.saveItem(day, side.copy(slot = null))
            val updated = store.update(day) {
                put(MealGroup(day, Slot.LUNCH, PlanMode.EMPTY))
                remove(log.on(day).single { it.slot == Slot.LUNCH }.id)
                put(MealGroup(day, Slot.DINNER, PlanMode.CUSTOM))
                put(profile.copy(target = 2300))
            }
            assertEquals(140.0, updated.on(day).eaten(), 0.0)
            assertTrue(updated.on(day).none { it.slot == Slot.LUNCH })
            assertTrue(updated.missing(day).isEmpty())
            assertEquals(log.on(day).single { it.slot == Slot.DINNER }, updated.on(day).single { it.slot == Slot.DINNER })
        } finally {
            db.close()
        }
    }

    @Test fun mealLifecycleAndPersistence() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val name = "diary-test.db"
        context.deleteDatabase(name)
        fun open() = Room.databaseBuilder(context, DiaryDatabase::class.java, name).allowMainThreadQueries().build()
        val day = 20700L
        val prefs = Profile(target = 1950, goal = Goal.MAINTAIN)
        val db = open()
        val store = Store(db)
        val initial = store.update(day) { put(prefs) }
        assertEquals(8, initial.items.size)
        assertEquals(0.0, initial.on(day).eaten(), 0.0)
        val first = initial.on(day).first().copy(status = Status.LOGGED)
        val breakfast = store.update(day) { put(first) }
        val lunch = breakfast.on(day)[1]
        val swap = Planner.suggest(day, Slot.LUNCH, prefs, swap = lunch).first()
        val revised = store.update(day) { put(swap) }
        assertEquals(first.calories(), revised.on(day).eaten(), 0.0)
        val logged = swap.copy(status = Status.LOGGED, amount = .5)
        repeat(2) { store.update(day) { put(logged) } }
        db.close()
        val db2 = open()
        val again = Store(db2)
        val read = again.update(day)
        assertEquals(first.calories() + logged.calories(), read.on(day).eaten(), .00001)
        assertEquals(4, read.on(day).size)
        assertEquals(initial.on(day+1), read.on(day+1))
        val next = again.update(day+1)
        assertEquals(read.on(day+1), next.on(day+1))
        assertEquals(0.0, next.on(day+1).eaten(), 0.0)
        assertEquals(read.on(day), next.on(day))
        val change = again.update(day+1) { put(prefs.copy(blocked="Milk,Soy,Peanuts,Tree nuts")) }
        assertEquals(read.on(day), change.on(day))
        assertTrue(change.on(day+1).all { it.recipe()!!.matches(change.profile!!) })
        again.erase()
        assertNull(again.update(day).profile)
        db2.close()
        context.deleteDatabase(name)
    }
}
