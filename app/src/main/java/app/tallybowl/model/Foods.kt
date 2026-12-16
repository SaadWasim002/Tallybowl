package app.tallybowl.model

// Per 100 g. USDA FoodData Central SR Legacy (April 2018), nutrient IDs 1008 and 1003.
// IDs are retained so that the exact entries can be looked up and audited.
object Foods {
    val oats = Food("Rolled oats (dry)", 379.0, 13.15, "173904")
    val yogurt = Food("Low-fat Greek yogurt", 73.0, 9.95, "170903", "Milk")
    val strawberries = Food("Strawberries", 32.0, 0.67, "167762")
    val blueberries = Food("Blueberries", 57.0, 0.74, "171711")
    val almonds = Food("Almonds", 579.0, 21.15, "170567", "Tree nuts")
    val rice = Food("White rice (cooked)", 130.0, 2.69, "168878")
    val peas = Food("Green peas (cooked)", 84.0, 5.36, "170420")
    val peanuts = Food("Roasted peanuts", 587.0, 24.35, "173806", "Peanuts")
    val lime = Food("Lime", 30.0, 0.7, "168155")
    val oil = Food("Olive oil", 884.0, 0.0, "171413")
    val bread = Food("Whole-wheat bread", 252.0, 12.45, "172688", "Wheat")
    val avocado = Food("Avocado", 160.0, 2.0, "171705")
    val tomato = Food("Tomatoes", 18.0, 0.88, "170457")
    val sesame = Food("Sesame seeds", 573.0, 17.73, "170150", "Sesame")
    val tofu = Food("Firm tofu", 144.0, 17.27, "172475", "Soy")
    val onion = Food("Onion", 40.0, 1.1, "170000")
    val cucumber = Food("Cucumber", 15.0, 0.65, "168409")
    val chickpeas = Food("Chickpeas (cooked)", 164.0, 8.86, "173757")
    val feta = Food("Feta", 265.0, 14.21, "173420", "Milk")
    val spinach = Food("Spinach", 23.0, 2.86, "168462")
    val lemon = Food("Lemon juice", 22.0, 0.35, "167747")
    val beans = Food("Red kidney beans (cooked)", 127.0, 8.67, "175194")
    val mango = Food("Mango", 60.0, 0.82, "169910")
    val seeds = Food("Pumpkin seeds", 559.0, 30.23, "170556")
    val apple = Food("Apple", 52.0, 0.26, "171688")
    val peanutButter = Food("Smooth peanut butter", 598.0, 22.21, "172470", "Peanuts")
    val hummus = Food("Hummus with tahini", 177.0, 4.86, "172454", "Sesame")
    val carrot = Food("Carrots", 41.0, 0.93, "170393")
    val lentils = Food("Lentils (cooked)", 116.0, 9.02, "172421")
    val cumin = Food("Cumin seeds", 375.0, 17.81, "170923")
    val garlic = Food("Garlic", 149.0, 6.36, "169230")
    val roti = Food("Plain wheat roti", 297.0, 11.25, "171844", "Wheat")
    val brownRice = Food("Brown rice (cooked)", 123.0, 2.74, "169704")
    val broccoli = Food("Broccoli", 34.0, 2.82, "170379")
    val pepper = Food("Red bell pepper", 26.0, 0.99, "170108")
    val soy = Food("Soy sauce", 53.0, 8.14, "174277", "Soy", "Wheat")
    val pasta = Food("Wheat pasta (cooked)", 158.0, 5.8, "168928", "Wheat")
    val basil = Food("Basil", 23.0, 3.15, "172232")
    val ginger = Food("Ginger", 80.0, 1.82, "169231")
    val coriander = Food("Coriander leaves", 23.0, 2.13, "169997")
    val banana = Food("Banana", 89.0, 1.09, "173944")
    val milk = Food("Whole milk", 61.0, 3.15, "171265", "Milk")
    val turmeric = Food("Ground turmeric", 312.0, 9.68, "172231")
    val paprika = Food("Paprika", 282.0, 14.14, "171329")
    val egg = Food("Hard-boiled egg", 155.0, 12.58, "173424", "Eggs")
    val sugar = Food("Sugar", 387.0, 0.0, "169655")
    val orange = Food("Orange", 47.0, 0.94, "169097")
    val chicken = Food("Roast chicken breast (cooked)", 165.0, 31.02, "171477")
    val tea = Food("Black tea (brewed)", 1.0, 0.0, "173227")
    val coffee = Food("Black coffee (brewed)", 2.0, 0.3, "171881")
    val cashews = Food("Cashews", 553.0, 18.22, "170162", "Tree nuts")
    val sweetPotato = Food("Baked sweet potato", 90.0, 2.01, "168483")

    // Amul High Protein Paneer label, 85 kcal and 12.5 g protein per 50 g.
    val paneer = Food("Amul high protein paneer", 170.0, 25.0, "Amul", "Milk")

    val all = listOf(
        oats, yogurt, strawberries, blueberries, almonds, rice, peas,
        peanuts, lime, oil, bread, avocado, tomato, sesame,
        tofu, onion, cucumber, chickpeas, feta, spinach, lemon,
        beans, mango, seeds, apple, peanutButter, hummus, carrot,
        lentils, cumin, garlic, roti, brownRice, broccoli, pepper,
        soy, pasta, basil, ginger, coriander, banana, milk,
        turmeric, paprika, egg, sugar, orange, chicken, tea,
        coffee, cashews, sweetPotato, paneer,
    ).sortedBy { it.name }
}
