package app.tallybowl.model

class Food(
    val name: String,
    val kcal: Double,
    val protein: Double,
    val source: String,
    vararg allergens: String,
    val diet: Diet = Diet.PLANT,
    val aliases: List<String> = emptyList(),
    val measure: Measure? = null,
    val preparation: Preparation? = null
) {
    val allergens = allergens.toSet()
    fun sourceLabel() = when {
        preparation != null -> "Tallybowl recipe #$source"
        source == "Amul" -> "Amul product label"
        source == "vijay-poha" -> "Vijay medium poha label"
        else -> "USDA FoodData Central #$source"
    }

    fun searchRank(query: String) = when {
        name.equals(query, true) -> 0
        aliases.any { it.equals(query, true) } -> 1
        name.startsWith(query, true) -> 2
        name.containsIngredient(query) || aliases.any { it.containsIngredient(query) } -> 3
        allergens.any { it.containsIngredient(query) } -> 4
        else -> null
    }

    fun matchesIngredient(word: String): Boolean = name.containsIngredient(word) ||
        aliases.any { it.containsIngredient(word) } || allergens.any { it.containsIngredient(word) } ||
        preparation?.parts?.any { it.first.matchesIngredient(word) } == true
}

enum class Slot(val title: String, val share: Double) {
    BREAKFAST("Breakfast", .24), LUNCH("Lunch", .30), SNACK("Snack", .12), DINNER("Dinner", .34)
}

class Recipe(
    val id: String,
    val name: String,
    val slot: Slot,
    val minutes: Int,
    val method: String,
    vararg parts: Pair<Food, Int>,
    val photo: Int? = null
) {
    val aliases = when (id) {
        "rajma" -> listOf("rajma chawal", "rajma rice")
        "besan-chilla" -> listOf("besan chilla", "besan cheela", "chilla")
        else -> emptyList()
    }
    val ingredients = parts.toList()
    val kcal = ingredients.sumOf { (food, grams) -> food.kcal * grams / 100 }
    val protein = ingredients.sumOf { (food, grams) -> food.protein * grams / 100 }
    val allergens = ingredients.flatMap { it.first.allergens }.toSet()
    // Diet is ordered from the least restrictive to the most restrictive.
    private val diet = ingredients.minOf { it.first.diet }

    fun matchesIngredient(word: String) =
        name.containsIngredient(word) || aliases.any { it.containsIngredient(word) } || ingredients.any { it.first.matchesIngredient(word) }

    fun matches(profile: Profile) =
        minutes <= profile.minutes && diet >= profile.diet &&
            allergens.none { it in profile.exclusions() } &&
            profile.avoids().none(::matchesIngredient)
}

internal fun String.containsIngredient(word: String): Boolean {
    if (word.isBlank()) return false
    var match = indexOf(word, ignoreCase = true)
    while (match >= 0) {
        if (match == 0 || !this[match - 1].isLetterOrDigit()) return true
        match = indexOf(word, startIndex = match + 1, ignoreCase = true)
    }
    return false
}

private val starterRecipes = with(Foods) {
    listOf(
        Recipe("berry", "Berry overnight oats", Slot.BREAKFAST, 5,
            "Stir the oats and yogurt together with a splash of water. Refrigerate overnight. Finish with berries and almonds.",
            oats to 50, yogurt to 170, strawberries to 80, blueberries to 50, almonds to 15, photo = 0),
        Recipe("peas", "Lemon pea rice", Slot.BREAKFAST, 15,
            "Warm cumin, turmeric and peanuts in the oil. Stir in the cooked rice and peas, heat through and squeeze lime over the top.",
            rice to 180, peas to 90, peanuts to 15, limeJuice to 15, oil to 5, turmeric to 1, cumin to 1),
        Recipe("avo", "Avocado toast", Slot.BREAKFAST, 10,
            "Toast the bread. Mash avocado with lemon, spread on the toast and add tomatoes and sesame seeds.",
            bread to 90, avocado to 100, lemon to 10, tomato to 80, sesame to 6, photo = 2),
        Recipe("fruit", "Berry banana oats", Slot.BREAKFAST, 8,
            "Simmer the oats in water until creamy. Fold in sliced banana, berries and pumpkin seeds.",
            oats to 60, banana to 110, strawberries to 90, blueberries to 40, seeds to 12),
        Recipe("egg", "Egg & avocado toast", Slot.BREAKFAST, 10,
            "Toast the bread. Layer on avocado, sliced boiled eggs and tomatoes. Finish with a squeeze of lemon.",
            bread to 80, egg to 100, avocado to 75, tomato to 60, lemon to 8),

        Recipe("paneer", "Paneer tikka bowl", Slot.LUNCH, 20,
            "Coat the paneer in yogurt, paprika, ginger and cumin. Sear in the oil. Serve on hot rice with cucumber, sliced onion, coriander and lime.",
            paneer to 130, rice to 180, yogurt to 35, oil to 8, cucumber to 60, onion to 25,
            coriander to 5, limeJuice to 12, ginger to 4, paprika to 2, cumin to 1, photo = 3),
        Recipe("salad", "Chickpea salad", Slot.LUNCH, 10,
            "Toss chickpeas, chopped vegetables and spinach with lemon and olive oil. Crumble vegetarian feta on top.",
            chickpeas to 190, feta to 45, spinach to 50, cucumber to 80, tomato to 100, lemon to 15, oil to 8),
        Recipe("rajma", "Rajma rice", Slot.LUNCH, 25,
            "Sauté cumin, onion and ginger in the oil. Add chopped tomatoes and cooked beans. Simmer with water and serve over rice with coriander.",
            beans to 200, rice to 175, oil to 9, tomato to 130, onion to 55, ginger to 5, cumin to 2, coriander to 6, photo = 5),
        Recipe("greens", "Chickpea & greens", Slot.LUNCH, 8,
            "Mix chickpeas with spinach, chopped tomato, cucumber and avocado. Dress with lime and oil. Top with pumpkin seeds.",
            chickpeas to 180, spinach to 50, tomato to 100, cucumber to 90, avocado to 80, oil to 6, limeJuice to 15, seeds to 10),
        Recipe("chicken", "Chicken rice bowl", Slot.LUNCH, 15,
            "Warm the cooked chicken and rice with paprika and cumin in oil. Serve with cucumber, onion, lime and coriander.",
            chicken to 130, rice to 200, oil to 9, paprika to 2, cumin to 2, cucumber to 70, onion to 35, limeJuice to 15, coriander to 6),

        Recipe("mango", "Mango yogurt", Slot.SNACK, 5,
            "Spoon the yogurt into a bowl. Add diced mango and sprinkle pumpkin seeds over it.",
            yogurt to 160, mango to 125, seeds to 10, photo = 6),
        Recipe("apple", "Apple & peanut butter", Slot.SNACK, 3,
            "Slice the apple and serve with peanut butter for dipping.",
            apple to 180, peanutButter to 25, photo = 7),
        Recipe("dips", "Hummus & vegetables", Slot.SNACK, 8,
            "Cut the carrot and cucumber into sticks. Serve with a bowl of tahini hummus.",
            hummus to 95, carrot to 100, cucumber to 100, photo = 8),
        Recipe("fruitplate", "Apple & pumpkin seeds", Slot.SNACK, 5,
            "Slice apple, toss with lemon juice and scatter toasted pumpkin seeds over the slices.",
            apple to 210, seeds to 22, lemon to 8),

        Recipe("dal", "Dal tadka & roti", Slot.DINNER, 25,
            "Simmer the cooked lentils with tomato, turmeric and a little water. Sizzle cumin, garlic and onion in oil. Stir through and serve with warm roti.",
            lentils to 230, roti to 95, oil to 10, tomato to 100, garlic to 6, onion to 45, turmeric to 1, cumin to 2, photo = 9),
        Recipe("tofu", "Tofu stir-fry", Slot.DINNER, 20,
            "Pat the tofu dry and sear in oil. Add broccoli, pepper, garlic and ginger. Stir-fry until tender. Add soy sauce and serve with brown rice.",
            tofu to 165, brownRice to 210, oil to 10, broccoli to 120, pepper to 80, ginger to 6, garlic to 6, soy to 12, photo = 10),
        Recipe("pasta", "Tomato basil pasta", Slot.DINNER, 20,
            "Gently cook garlic and diced tomato in oil. Fold in cooked egg-free pasta and chickpeas. Tear basil over the dish.",
            pasta to 240, tomato to 190, chickpeas to 95, oil to 12, basil to 8, garlic to 7, photo = 11),
        Recipe("lentils", "Lemony dal & rice", Slot.DINNER, 15,
            "Warm cooked lentils and rice with spinach. Sizzle cumin, ginger and garlic in the oil. Stir in and finish with fresh lemon.",
            lentils to 220, rice to 200, spinach to 80, lemon to 18, oil to 12, cumin to 2, ginger to 5, garlic to 4),
        Recipe("pepper", "Chicken & peppers", Slot.DINNER, 15,
            "Sauté the pepper, broccoli, garlic and ginger in oil. Add cooked chicken and brown rice, heat through and finish with lemon.",
            chicken to 150, brownRice to 220, pepper to 100, oil to 10, broccoli to 100, ginger to 6, garlic to 5, lemon to 10)
    )
}
val catalog = starterRecipes + additionalRecipes
val recipesById = catalog.associateBy { it.id }
val allergenOptions = Foods.all.flatMap { it.allergens }.distinct().sorted()
