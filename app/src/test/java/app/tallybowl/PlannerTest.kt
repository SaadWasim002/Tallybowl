package app.tallybowl

import app.tallybowl.model.*
import app.tallybowl.data.writeCsv
import org.junit.Assert.*
import org.junit.Test
import java.io.StringWriter

class PlannerTest {
    @Test fun estimatesMaintenanceLossAndGainWithLimits() {
        val input = EnergyInputs(30, 165.0, 65.0, Equation.FEMALE, ActivityLevel.LOW)
        assertEquals(TargetEstimate.Available(EnergyEstimate(2244, 0)), estimateTarget(Goal.MAINTAIN, input))
        assertEquals(TargetEstimate.Available(EnergyEstimate(2244, 300)), estimateTarget(Goal.GAIN, input, 67.0))
        assertEquals(TargetEstimate.Available(EnergyEstimate(2426, -300)),
            estimateTarget(Goal.LOSE, input.copy(weightKg = 80.0), 70.0))
        assertEquals(TargetEstimate.Unavailable(EstimateLimit.CURRENT_WEIGHT), estimateTarget(Goal.LOSE, input))
        assertEquals(TargetEstimate.Unavailable(EstimateLimit.WEIGHT_CHANGE_AGE),
            estimateTarget(Goal.GAIN, input.copy(age = 19)))
        assertEquals(TargetEstimate.Unavailable(EstimateLimit.GOAL_WEIGHT), estimateTarget(Goal.GAIN, input, 85.0))
        assertEquals(TargetEstimate.Unavailable(EstimateLimit.GOAL_DIRECTION), estimateTarget(Goal.GAIN, input, 60.0))
        assertEquals(TargetEstimate.Unavailable(EstimateLimit.ENERGY_RANGE),
            estimateTarget(Goal.LOSE, EnergyInputs(90, 145.0, 55.0, Equation.FEMALE, ActivityLevel.INACTIVE)))
    }

    @Test fun householdPortionsUseFoodSpecificWeights() {
        assertEquals(158.0, Foods.rice.gramsPer(PortionUnit.CUP)!!, .001)
        assertEquals(202.0, Foods.brownRice.gramsPer(PortionUnit.CUP)!!, .001)
        assertEquals(16.0, Foods.peanutButter.gramsPer(PortionUnit.TABLESPOON)!!, .001)
        assertNull(Foods.paneer.gramsPer(PortionUnit.CUP))
    }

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
        val profiles = Diet.entries.map { Profile(diet = it, minutes = 10) } + listOf(
            Profile(diet = Diet.VEG, blocked = "Wheat,Peanuts", minutes = 15),
            Profile(diet = Diet.PLANT, blocked = "Peanuts,Soy,Tree nuts", avoid = "onion, avocado", minutes = 20),
            Profile(diet = Diet.PLANT, blocked = allergenOptions.joinToString(","), avoid = "onion, avocado", minutes = 10)
        )
        for (profile in profiles) {
            for (slot in Slot.entries) {
                val suggestions = Planner.suggest(3, slot, profile)
                assertTrue("$slot needs a suggestion and two swaps for $profile", suggestions.size >= 3)
                for (meal in suggestions) {
                    val swaps = Planner.suggest(3, slot, profile, swap = meal)
                    assertEquals(suggestions.size - 1, swaps.size)
                    assertTrue(swaps.all { it.recipeId != meal.recipeId && it.recipe()!!.matches(profile) })
                }
            }
        }
        assertTrue(Planner.suggest(0, Slot.DINNER, Profile(minutes = 1)).isEmpty())
    }

    @Test fun indianFoodsHaveUniqueIdentitiesAndTraceablePortions() {
        val dishes = Foods.all.filter { it.preparation != null }
        assertEquals(29, dishes.size)
        assertEquals(Foods.all.size, Foods.bySource.size)
        assertEquals(Foods.all.size, Foods.all.map { it.sourceLabel() }.distinct().size)
        for (food in dishes + Foods.dahi + Foods.roti) {
            val measure = requireNotNull(food.measure)
            val grams = food.convertToGrams(measure.unit, "0.5", measure.grams.toString())!!
            assertEquals(measure.grams / 2.0, grams, .00001)
            val version = food.personalVersion("copy")
            assertTrue(version.usable)
            assertEquals(version.kcal / 2, food.item("log", 1, Slot.LUNCH, grams).calories(), .00001)
            assertEquals(version.protein!! / 2, food.item("log", 1, Slot.LUNCH, grams).proteinGrams()!!, .00001)
            assertEquals(food.allergens, version.allergens)
            assertEquals(version.ingredients.size, version.ingredients.map { it.foodSource }.distinct().size)
            assertTrue(version.ingredients.all { it.grams > 0 && it.foodSource in Foods.bySource })
            assertEquals(measure.grams.toDouble() * version.recipe.servings, version.recipe.finishedGrams!!, 0.0)
        }
        val dal = Foods.search("arhar daal").first()
        assertEquals(112.5, dal.convertToGrams(PortionUnit.KATORI, ".75", "150")!!, .00001)
        assertNull(dal.convertToGrams(PortionUnit.KATORI, "1", "0"))
        assertNull(dal.convertToGrams(PortionUnit.PIECE, "1", "100"))
        assertNull(dal.convertToGrams(PortionUnit.KATORI, "-1", "100"))
    }

    @Test fun indianAliasesAndIngredientFilters() {
        assertEquals(Foods.roti, Foods.search("PHULKA").first())
        assertEquals(Foods.rice, Foods.search("chawal").first())
        assertEquals(Foods.dahi, Foods.search("curd").first())
        assertEquals("Salted chaas", Foods.search("buttermilk").first().name)
        assertEquals("Plain idli", Foods.search("idly").first().name)
        assertEquals("Rajma masala", Foods.search("rajma masala").single().name)
        assertTrue("rajma chawal" in recipesById.getValue("rajma").aliases)
        assertEquals("Kanda poha", Foods.search("poha").first().name)
        assertTrue(Foods.search("daal").any { it.name == "Toor dal" })
        assertTrue(Foods.search("bhindi").any { it.name == "Bhindi masala" })
        assertTrue(Foods.search("okra").any { it.name == "Bhindi masala" })
        assertFalse(Foods.search("kanda poha").first().fits(Profile(blocked = "Peanuts")))
        assertFalse(Foods.search("aloo paratha").first().fits(Profile(blocked = "Wheat")))
        assertFalse(Foods.search("egg bhurji").first().fits(Profile(diet = Diet.VEG)))
        assertFalse(Foods.search("chicken curry").first().fits(Profile(diet = Diet.VEG)))
        assertFalse(Foods.search("chaas").first().fits(Profile(blocked = "Milk")))
        assertFalse(Foods.search("chole").first().fits(Profile(avoid = "onion")))
        assertFalse(Foods.search("sambar").first().fits(Profile(avoid = "imli")))
        val chai = Foods.search("chai")
        assertEquals(2, chai.size)
        val sweet = chai.single { it.name == "Milk chai with sugar" }
        val plain = chai.single { it.name == "Unsweetened milk chai" }
        assertTrue(plain.fits(Profile(avoid = "sugar")))
        assertFalse(sweet.fits(Profile(avoid = "sugar")))
        assertEquals(23.17, (sweet.kcal - plain.kcal) * 1.5, .001)
    }

    @Test fun expandedCatalogueNutritionAndFilters() {
        assertEquals(60, catalog.size)
        assertEquals(127, Foods.all.size)
        assertEquals(9, allergenOptions.size)
        Slot.entries.forEach { slot -> assertEquals(15, catalog.count { it.slot == slot }) }
        catalog.forEach { recipe ->
            assertEquals(recipe.ingredients.size, recipe.ingredients.map { it.first }.toSet().size)
            assertTrue(recipe.ingredients.all { (food, grams) -> food in Foods.all && grams > 0 })
            assertTrue(recipe.kcal.isFinite() && recipe.protein.isFinite())
        }
        val salad = recipesById.getValue("white-bean-quinoa")
        assertEquals(492.25, salad.kcal, .001)
        assertEquals(22.076, salad.protein, .001)
        val shrimp = recipesById.getValue("shrimp-corn-rice")
        assertTrue(shrimp.matches(Profile(diet = Diet.ANY)))
        assertFalse(shrimp.matches(Profile(diet = Diet.ANY, blocked = "Crustacean shellfish")))
        assertFalse(shrimp.matches(Profile(diet = Diet.VEG)))
        assertFalse(shrimp.matches(Profile(diet = Diet.ANY, avoid = "prawns")))
        val salmon = recipesById.getValue("salmon-millet")
        assertFalse(salmon.matches(Profile(diet = Diet.ANY, blocked = "Fish")))
        val cottage = recipesById.getValue("berry-cottage-toast")
        assertTrue(cottage.matches(Profile(diet = Diet.VEG)))
        assertFalse(cottage.matches(Profile(diet = Diet.PLANT)))
        assertFalse(recipesById.getValue("dips").matches(Profile(avoid = "garbanzo beans")))
        assertFalse(recipesById.getValue("rajma").matches(Profile(avoid = "kidney beans")))
        assertTrue(recipesById.getValue("pear-buckwheat").matches(Profile(avoid = "wheat")))
        assertFalse(recipesById.getValue("avo").matches(Profile(avoid = "wheat")))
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
