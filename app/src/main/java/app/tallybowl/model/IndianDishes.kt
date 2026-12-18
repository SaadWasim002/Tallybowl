package app.tallybowl.model

import app.tallybowl.model.PortionUnit.*

// Reference batches specify edible ingredient weights and an estimated finished yield.
// Added water affects yield. Energy and protein come from the ingredient records.
class Preparation(val parts: List<Pair<Food, Int>>, val finishedGrams: Int, val servings: Int)

private fun dish(
    id: String, name: String, aliases: List<String>, unit: PortionUnit, grams: Int,
    servings: Int, vararg parts: Pair<Food, Int>
): Food {
    val finishedWeight = grams * servings
    val allergens = parts.flatMap { it.first.allergens }.distinct()
    return Food(
        name, parts.sumOf { (food, weight) -> food.kcal * weight } / finishedWeight,
        parts.sumOf { (food, weight) -> food.protein * weight } / finishedWeight,
        "in-$id-v1", *allergens.toTypedArray(), diet = parts.minOf { it.first.diet },
        aliases = aliases, measure = Measure(unit, grams),
        preparation = Preparation(parts.toList(), finishedWeight, servings)
    )
}

// Plain dahi uses its own USDA whole-milk yogurt record in Foods.
internal fun Foods.indianDishes() = listOf(
    dish("poha", "Kanda poha", listOf("poha", "flattened rice", "onion poha"), KATORI, 145, 2,
        flakes to 100, onion to 55, peanuts to 14, oil to 8, turmeric to 1, lemon to 10, water to 130),
    dish("upma", "Vegetable upma", listOf("upma", "rava upma", "suji upma"), KATORI, 160, 2,
        semolina to 85, onion to 35, carrot to 35, peas to 30, ginger to 4, oil to 9, water to 190),
    dish("idli", "Plain idli", listOf("idli", "idly", "steamed rice cake"), PIECE, 30, 8,
        dryRice to 72, urad to 24, water to 155, salt to 2),
    dish("dosa", "Plain dosa", listOf("dosa", "dosai", "sada dosa"), PIECE, 80, 3,
        dryRice to 100, urad to 32, oil to 12, water to 220, salt to 2),
    dish("aloo-paratha", "Aloo paratha", listOf("aloo parantha", "potato paratha"), PIECE, 125, 2,
        atta to 100, potato to 110, cumin to 2, coriander to 5, oil to 12, water to 65),
    dish("toor", "Toor dal", listOf("arhar dal", "toor daal", "arhar daal", "pigeon pea dal"), KATORI, 155, 2,
        pigeonPeas to 190, tomato to 45, garlic to 4, turmeric to 1, cumin to 2, oil to 7, water to 100),
    dish("moong", "Moong dal", listOf("mung dal", "moong daal", "mung daal"), KATORI, 150, 2,
        mung to 190, ginger to 5, cumin to 2, turmeric to 1, oil to 6, water to 130),
    dish("masoor", "Masoor dal", listOf("masoor daal", "red lentil dal"), KATORI, 160, 2,
        lentils to 190, tomato to 50, onion to 32, turmeric to 1, oil to 7, water to 95),
    dish("jeera-rice", "Jeera rice", listOf("jeera chawal", "cumin rice"), KATORI, 145, 2,
        rice to 280, cumin to 3, oil to 7),
    dish("khichdi", "Moong dal khichdi", listOf("khichdi", "khichri", "moong daal khichdi"), KATORI, 180, 2,
        rice to 160, mung to 115, ginger to 4, turmeric to 1, cumin to 2, oil to 7, water to 100),
    dish("raita", "Cucumber raita", listOf("kheera raita", "raita"), KATORI, 130, 2,
        dahi to 180, cucumber to 76, cumin to 2, mint to 2),
    dish("chaas", "Salted chaas", listOf("chaas", "buttermilk", "chhaas", "mattha"), GLASS, 200, 2,
        dahi to 145, water to 250, salt to 2, cumin to 1, mint to 2),
    dish("chai-sugar", "Milk chai with sugar", listOf("sweet chai", "sweetened chai", "milk tea with sugar"), CUP, 150, 2,
        tea to 150, milk to 140, sugar to 12, ginger to 3),
    dish("chai-plain", "Unsweetened milk chai", listOf("unsweetened chai", "plain milk tea"), CUP, 150, 2,
        tea to 160, milk to 140, ginger to 3),

    dish("aloo-gobi", "Aloo gobi", listOf("aloo gobhi", "potato cauliflower"), KATORI, 130, 2,
        potato to 130, cauliflower to 150, tomato to 40, turmeric to 1, cumin to 2, oil to 11),
    dish("bhindi", "Bhindi masala", listOf("bhindi", "okra", "okra masala"), KATORI, 110, 2,
        okra to 240, onion to 55, tomato to 40, turmeric to 1, paprika to 2, oil to 12),
    dish("aloo-matar", "Aloo matar", listOf("aloo mattar", "potato and peas"), KATORI, 155, 2,
        potato to 125, peas to 90, tomato to 75, onion to 35, cumin to 2, oil to 10, water to 50),
    dish("cabbage", "Cabbage sabzi", listOf("patta gobi sabzi", "cabbage sabji"), KATORI, 105, 2,
        greenCabbage to 260, onion to 35, turmeric to 1, cumin to 2, oil to 9),
    dish("poriyal", "Beans poriyal", listOf("green beans poriyal"), KATORI, 115, 2,
        greenBeans to 240, coconut to 24, cumin to 2, oil to 8),
    dish("chole", "Chole", listOf("chana masala", "chickpea curry", "chhole"), KATORI, 165, 2,
        chickpeas to 210, tomato to 85, onion to 50, ginger to 5, garlic to 4, cumin to 2, oil to 10, water to 50),
    dish("rajma", "Rajma masala", listOf("kidney bean curry", "rajma curry"), KATORI, 160, 2,
        beans to 200, tomato to 90, onion to 40, garlic to 5, ginger to 4, cumin to 2, oil to 9, water to 60),
    dish("sambar", "Sambar", listOf("sambhar", "sambaar"), KATORI, 170, 2,
        pigeonPeas to 105, carrot to 35, greenBeans to 35, tomato to 50, onion to 30, tamarind to 8,
        cumin to 2, turmeric to 1, oil to 6, water to 130),
    dish("palak-paneer", "Palak paneer", listOf("spinach paneer"), KATORI, 150, 2,
        paneer to 130, spinach to 220, onion to 50, tomato to 40, garlic to 6, ginger to 4, oil to 12),
    dish("egg-curry", "Egg curry", listOf("anda curry", "anda masala"), KATORI, 160, 2,
        egg to 100, tomato to 140, onion to 75, ginger to 5, garlic to 5, cumin to 2, oil to 11, water to 80),
    dish("paratha", "Plain paratha", listOf("paratha", "parantha"), PIECE, 70, 2,
        atta to 100, oil to 14, water to 60, salt to 1),
    dish("paneer-bhurji", "Paneer bhurji", listOf("scrambled paneer"), KATORI, 125, 2,
        paneer to 165, tomato to 65, onion to 55, pepper to 40, turmeric to 1, oil to 9),
    dish("egg-bhurji", "Egg bhurji", listOf("anda bhurji", "scrambled eggs"), KATORI, 120, 2,
        rawEgg to 180, tomato to 45, onion to 55, turmeric to 1, coriander to 5, oil to 9),
    dish("chicken", "Chicken curry", listOf("murgh curry", "chicken masala"), KATORI, 175, 2,
        chicken to 175, tomato to 130, onion to 75, ginger to 6, garlic to 6, turmeric to 1, oil to 12, water to 80),
    dish("pulao", "Vegetable pulao", listOf("veg pulao", "vegetable pilaf", "pulao"), KATORI, 165, 2,
        rice to 215, peas to 35, carrot to 35, greenBeans to 35, onion to 35, cumin to 2, oil to 10)
)
