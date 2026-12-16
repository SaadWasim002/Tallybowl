package app.tallybowl.model

class Food(
    val name: String,
    val kcal: Double,
    val protein: Double,
    val source: String,
    vararg allergens: String
) {
    val allergens = allergens.toSet()
    fun sourceLabel() = if (source == "Amul") "Amul product label" else "USDA FoodData Central #$source"
}

enum class Slot(val title: String, val share: Double) {
    BREAKFAST("Breakfast", .24), LUNCH("Lunch", .30), SNACK("Snack", .12), DINNER("Dinner", .34)
}

class Recipe(
    val id: String,
    val name: String,
    val photo: Int,
    val minutes: Int,
    val method: String,
    vararg parts: Pair<Food, Int>
) {
    val ingredients = parts.toList()
    val kcal = ingredients.sumOf { (food, grams) -> food.kcal * grams / 100 }
    val protein = ingredients.sumOf { (food, grams) -> food.protein * grams / 100 }
    val allergens = ingredients.flatMap { it.first.allergens }.toSet()
    val slot = Slot.entries[photo / 3]

    fun matches(profile: Profile): Boolean {
        if (minutes > profile.minutes) return false
        if (allergens.any { it in profile.exclusions() }) return false
        if (profile.diet != Diet.ANY && ingredients.any { it.first == Foods.chicken }) return false
        if (profile.diet != Diet.ANY && "Eggs" in allergens) return false
        if (profile.diet == Diet.PLANT && "Milk" in allergens) return false
        return profile.avoids().none { word ->
            name.contains(word, true) || ingredients.any { it.first.name.contains(word, true) }
        }
    }
}

val catalog = with(Foods) {
    listOf(
        Recipe("berry", "Berry overnight oats", 0, 5,
            "Stir the oats and yogurt together with a splash of water. Refrigerate overnight. Finish with berries and almonds.",
            oats to 50, yogurt to 170, strawberries to 80, blueberries to 50, almonds to 15),
        Recipe("peas", "Lemon pea rice", 1, 15,
            "Warm cumin, turmeric and peanuts in the oil. Stir in the cooked rice and peas, heat through and squeeze lime over the top.",
            rice to 180, peas to 90, peanuts to 15, lime to 15, oil to 5, turmeric to 1, cumin to 1),
        Recipe("avo", "Avocado toast", 2, 10,
            "Toast the bread. Mash avocado with lemon, spread on the toast and add tomatoes and sesame seeds.",
            bread to 90, avocado to 100, lemon to 10, tomato to 80, sesame to 6),
        Recipe("fruit", "Berry banana oats", 0, 8,
            "Simmer the oats in water until creamy. Fold in sliced banana, berries and pumpkin seeds.",
            oats to 60, banana to 110, strawberries to 90, blueberries to 40, seeds to 12),
        Recipe("egg", "Egg & avocado toast", 2, 10,
            "Toast the bread. Layer on avocado, sliced boiled eggs and tomatoes. Finish with a squeeze of lemon.",
            bread to 80, egg to 100, avocado to 75, tomato to 60, lemon to 8),

        Recipe("paneer", "Paneer tikka bowl", 3, 20,
            "Coat the paneer in yogurt, paprika, ginger and cumin. Sear in the oil. Serve on hot rice with cucumber, sliced onion, coriander and lime.",
            paneer to 130, rice to 180, yogurt to 35, oil to 8, cucumber to 60, onion to 25,
            coriander to 5, lime to 12, ginger to 4, paprika to 2, cumin to 1),
        Recipe("salad", "Chickpea salad", 4, 10,
            "Toss chickpeas, chopped vegetables and spinach with lemon and olive oil. Crumble vegetarian feta on top.",
            chickpeas to 190, feta to 45, spinach to 50, cucumber to 80, tomato to 100, lemon to 15, oil to 8),
        Recipe("rajma", "Rajma rice", 5, 25,
            "Sauté cumin, onion and ginger in the oil. Add chopped tomatoes and cooked beans. Simmer with water and serve over rice with coriander.",
            beans to 200, rice to 175, oil to 9, tomato to 130, onion to 55, ginger to 5, cumin to 2, coriander to 6),
        Recipe("greens", "Chickpea & greens", 4, 8,
            "Mix chickpeas with spinach, chopped tomato, cucumber and avocado. Dress with lime and oil. Top with pumpkin seeds.",
            chickpeas to 180, spinach to 50, tomato to 100, cucumber to 90, avocado to 80, oil to 6, lime to 15, seeds to 10),
        Recipe("chicken", "Chicken rice bowl", 3, 15,
            "Warm the cooked chicken and rice with paprika and cumin in oil. Serve with cucumber, onion, lime and coriander.",
            chicken to 130, rice to 200, oil to 9, paprika to 2, cumin to 2, cucumber to 70, onion to 35, lime to 15, coriander to 6),

        Recipe("mango", "Mango yogurt", 6, 5,
            "Spoon the yogurt into a bowl. Add diced mango and sprinkle pumpkin seeds over it.",
            yogurt to 160, mango to 125, seeds to 10),
        Recipe("apple", "Apple & peanut butter", 7, 3,
            "Slice the apple and serve with peanut butter for dipping.",
            apple to 180, peanutButter to 25),
        Recipe("dips", "Hummus & vegetables", 8, 8,
            "Cut the carrot and cucumber into sticks. Serve with a bowl of tahini hummus.",
            hummus to 95, carrot to 100, cucumber to 100),
        Recipe("fruitplate", "Apple & pumpkin seeds", 7, 5,
            "Slice apple, toss with lemon juice and scatter toasted pumpkin seeds over the slices.",
            apple to 210, seeds to 22, lemon to 8),

        Recipe("dal", "Dal tadka & roti", 9, 25,
            "Simmer the cooked lentils with tomato, turmeric and a little water. Sizzle cumin, garlic and onion in oil. Stir through and serve with warm roti.",
            lentils to 230, roti to 95, oil to 10, tomato to 100, garlic to 6, onion to 45, turmeric to 1, cumin to 2),
        Recipe("tofu", "Tofu stir-fry", 10, 20,
            "Pat the tofu dry and sear in oil. Add broccoli, pepper, garlic and ginger. Stir-fry until tender. Add soy sauce and serve with brown rice.",
            tofu to 165, brownRice to 210, oil to 10, broccoli to 120, pepper to 80, ginger to 6, garlic to 6, soy to 12),
        Recipe("pasta", "Tomato basil pasta", 11, 20,
            "Gently cook garlic and diced tomato in oil. Fold in cooked egg-free pasta and chickpeas. Tear basil over the dish.",
            pasta to 240, tomato to 190, chickpeas to 95, oil to 12, basil to 8, garlic to 7),
        Recipe("lentils", "Lemony dal & rice", 9, 15,
            "Warm cooked lentils and rice with spinach. Sizzle cumin, ginger and garlic in the oil. Stir in and finish with fresh lemon.",
            lentils to 220, rice to 200, spinach to 80, lemon to 18, oil to 12, cumin to 2, ginger to 5, garlic to 4),
        Recipe("pepper", "Chicken & peppers", 10, 15,
            "Sauté the pepper, broccoli, garlic and ginger in oil. Add cooked chicken and brown rice, heat through and finish with lemon.",
            chicken to 150, brownRice to 220, pepper to 100, oil to 10, broccoli to 100, ginger to 6, garlic to 5, lemon to 10)
    )
}
val recipesById = catalog.associateBy { it.id }
val allergenOptions = Foods.all.flatMap { it.allergens }.distinct().sorted()
