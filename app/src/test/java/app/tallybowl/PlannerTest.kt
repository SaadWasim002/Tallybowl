package app.tallybowl

import app.tallybowl.model.*
import app.tallybowl.data.writeCsv
import org.junit.Assert.*
import org.junit.Test
import java.io.StringWriter

class PlannerTest {
    @Test fun adultEnergyEquations() {
        assertEquals(2243.57, maintenance(30, 165.0, 65.0, Equation.FEMALE, ActivityLevel.LOW), .00001)
        assertEquals(2417.17, maintenance(30, 165.0, 65.0, Equation.MALE, ActivityLevel.INACTIVE), .00001)
        assertThrows(IllegalArgumentException::class.java) {
            maintenance(18, 165.0, 65.0, Equation.FEMALE, ActivityLevel.LOW)
        }
    }

    @Test fun nutritionIsCalculatedFromGrams() {
        val berry = recipesById.getValue("berry")
        assertEquals(454.55, berry.kcal, .001)
        assertEquals(27.5685, berry.protein, .001)
        assertEquals(catalog.size, recipesById.size)
        assertTrue(catalog.all { it.ingredients.isNotEmpty() && it.kcal > 0 && it.protein > 0 })
    }

    @Test fun onlyConfirmedFoodCounts() {
        val breakfast = Item("b", 1, "Oats", 420.0, 19.0)
        val lunch = Item("l", 1, "Paneer", 580.0, 30.0, status = Status.PLANNED)
        val options = listOf(lunch, lunch.copy(kcal = 545.0))
        for (option in options) {
            val total = listOf(breakfast, option)
            assertEquals(420.0, total.eaten(), 0.0)
            assertEquals(420 + option.kcal, total.projected(), 0.0)
        }
        val logged = options.last().copy(status = Status.LOGGED, amount = .5)
        assertEquals(692.5, listOf(breakfast, logged).eaten(), 0.0)
        assertEquals(420.0, listOf(breakfast, lunch.copy(status = Status.SKIPPED)).projected(), 0.0)
    }

    @Test fun filteredSwapsStayEligible() {
        val strict = Profile(diet = Diet.PLANT, blocked = "Peanuts,Soy,Tree nuts", avoid = "onion, avocado", minutes = 20)
        val expected = setOf("fruit", "fruitplate", "dips", "pasta", "lentils")
        assertEquals(expected, catalog.filter { it.matches(strict) }.map { it.id }.toSet())
        for (slot in Slot.entries) {
            val suggestions = Planner.suggest(3, slot, strict)
            for (meal in suggestions) {
                val swaps = Planner.suggest(3, slot, strict, swap = meal)
                assertTrue(swaps.all { it.recipeId != meal.recipeId && it.recipeId in expected })
            }
        }
        assertTrue(Planner.suggest(0, Slot.DINNER, Profile(minutes = 10)).isEmpty())
    }

    @Test fun profileChangesPortionsAndRecipesRotate() {
        for (slot in Slot.entries) {
            val meals = Planner.suggest(100, slot, Profile())
            assertTrue(meals.size >= 3)
            val tomorrow = Planner.suggest(101, slot, Profile(), previous = meals.first().recipeId)
            assertNotEquals(meals.first().recipeId, tomorrow.first().recipeId)
            val lunch = Planner.suggest(100, slot, Profile(goal = Goal.MAINTAIN, target = 2900))
            assertTrue(lunch.any { it.amount != 1.0 })
        }
    }

    @Test fun calendarAverageAndUnitConversions() {
        val history = listOf(Measurement(1, 40.0), Measurement(4, 73.0), Measurement(5, 72.0), Measurement(9, 71.0))
        assertNull(history.meanAt(11))
        assertEquals(72.0, history.meanAt(9)!!, .00001)
        val profile = Profile(pounds = true)
        assertEquals(72.4, profile.toKg(profile.displayWeight(72.4)), .00001)
    }

    @Test fun compareOnlyWeeksWithEnoughData() {
        val week = listOf(Measurement(8, 70.0), Measurement(9, 71.0), Measurement(14, 69.0))
        assertNull(week.compareWeeks(14))
        val previous = listOf(Measurement(1, 72.0), Measurement(2, 70.0), Measurement(7, 71.0))
        val all = listOf(Measurement(0, 90.0)) + previous + week
        assertEquals(WeekReview(3, 3, -1.0), all.compareWeeks(14))
    }

    @Test fun csvOnlyExportsLoggedRecords() {
        val items = listOf(Item("f", 1, "=formula, test", 60.0, null), Item("p", 1, "Pending", 200.0, 5.0, status = Status.PLANNED))
        val text = StringWriter()
        Journal(1, null, emptyList(), items, listOf(Measurement(1, 70.5))).writeCsv(text)
        assertFalse(text.toString().contains("Pending"))
        assertTrue(text.toString().contains("'=formula, test"))
        assertTrue(text.toString().contains("70.5"))
    }
}
