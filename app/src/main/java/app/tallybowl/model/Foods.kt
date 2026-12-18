package app.tallybowl.model

// Per 100 g. USDA FoodData Central SR Legacy (April 2018), nutrient IDs 1008 and 1003.
// IDs are retained so that the exact entries can be looked up and audited.
object Foods {
    val oats = Food("Rolled oats (dry)", 379.0, 13.15, "173904")
    val yogurt = Food("Plain low-fat Greek yogurt", 73.0, 9.95, "170903", "Milk",
        diet = Diet.VEG, aliases = listOf("yoghurt", "dairy"))
    val strawberries = Food("Strawberries", 32.0, 0.67, "167762")
    val blueberries = Food("Blueberries", 57.0, 0.74, "171711")
    val almonds = Food("Almonds", 579.0, 21.15, "170567", "Tree nuts")
    val rice = Food("White rice (cooked)", 130.0, 2.69, "168878", aliases = listOf("chawal", "rice", "plain rice"))
    val peas = Food("Green peas (cooked)", 84.0, 5.36, "170420")
    val peanuts = Food("Roasted peanuts", 587.0, 24.35, "173806", "Peanuts")
    val lime = Food("Lime (edible portion)", 30.0, 0.7, "168155")
    val limeJuice = Food("Lime juice", 25.0, 0.42, "168156")
    val oil = Food("Olive oil", 884.0, 0.0, "171413")
    val bread = Food("Whole-wheat bread", 252.0, 12.45, "172688", "Wheat",
        aliases = listOf("gluten"))
    val avocado = Food("Avocado", 160.0, 2.0, "171705")
    val tomato = Food("Tomatoes", 18.0, 0.88, "170457")
    val sesame = Food("Sesame seeds", 573.0, 17.73, "170150", "Sesame", aliases = listOf("til"))
    val tofu = Food("Firm tofu", 144.0, 17.27, "172475", "Soy", aliases = listOf("soybeans"))
    val onion = Food("Onion", 40.0, 1.1, "170000")
    val cucumber = Food("Cucumber", 15.0, 0.65, "168409")
    val chickpeas = Food("Chickpeas (cooked)", 164.0, 8.86, "173757",
        aliases = listOf("garbanzo beans", "chana", "Bengal gram"))
    val feta = Food("Vegetarian feta", 265.0, 14.21, "173420", "Milk", diet = Diet.VEG,
        aliases = listOf("dairy"))
    val spinach = Food("Spinach", 23.0, 2.86, "168462")
    val lemon = Food("Lemon juice", 22.0, 0.35, "167747")
    val beans = Food("Red kidney beans (cooked)", 127.0, 8.67, "175194", aliases = listOf("rajma"))
    val mango = Food("Mango", 60.0, 0.82, "169910")
    val seeds = Food("Pumpkin seeds", 559.0, 30.23, "170556")
    val apple = Food("Apple", 52.0, 0.26, "171688")
    val peanutButter = Food("Smooth peanut butter", 598.0, 22.21, "172470", "Peanuts")
    val hummus = Food("Hummus with tahini", 177.0, 4.86, "172454", "Sesame",
        aliases = listOf("chickpeas", "garbanzo beans", "chana", "garlic", "lemon"))
    val carrot = Food("Carrots", 41.0, 0.93, "170393")
    val lentils = Food("Lentils (cooked)", 116.0, 9.02, "172421", aliases = listOf("dal", "daal", "dahl"))
    val cumin = Food("Cumin seeds", 375.0, 17.81, "170923")
    val garlic = Food("Garlic", 149.0, 6.36, "169230")
    val roti = Food("Plain wheat roti", 297.0, 11.25, "171844", "Wheat",
        aliases = listOf("chapati", "chapatti", "phulka", "roti", "gluten"), measure = Measure(PortionUnit.PIECE, 68))
    val brownRice = Food("Brown rice (cooked)", 123.0, 2.74, "169704")
    val broccoli = Food("Broccoli", 34.0, 2.82, "170379")
    val pepper = Food("Red bell pepper", 26.0, 0.99, "170108")
    val soy = Food("Soy sauce with wheat", 53.0, 8.14, "174277", "Soy", "Wheat",
        aliases = listOf("shoyu", "soybeans", "gluten"))
    val pasta = Food("Wheat pasta (cooked)", 158.0, 5.8, "168928", "Wheat",
        aliases = listOf("gluten"))
    val basil = Food("Basil", 23.0, 3.15, "172232")
    val ginger = Food("Ginger", 80.0, 1.82, "169231")
    val coriander = Food("Coriander leaves", 23.0, 2.13, "169997", aliases = listOf("cilantro"))
    val banana = Food("Banana", 89.0, 1.09, "173944")
    val milk = Food("Whole milk", 61.0, 3.15, "171265", "Milk", diet = Diet.VEG, aliases = listOf("dairy"))
    val turmeric = Food("Ground turmeric", 312.0, 9.68, "172231")
    val paprika = Food("Paprika", 282.0, 14.14, "171329")
    val egg = Food("Hard-boiled egg", 155.0, 12.58, "173424", "Eggs", diet = Diet.ANY)
    val sugar = Food("Sugar", 387.0, 0.0, "169655")
    val orange = Food("Orange", 47.0, 0.94, "169097")
    val chicken = Food("Roast chicken breast (cooked)", 165.0, 31.02, "171477", diet = Diet.ANY)
    val tea = Food("Black tea (brewed)", 1.0, 0.0, "173227")
    val coffee = Food("Black coffee (brewed)", 2.0, 0.3, "171881")
    val cashews = Food("Cashews", 553.0, 18.22, "170162", "Tree nuts")
    val sweetPotato = Food("Baked sweet potato", 90.0, 2.01, "168483")

    // Amul High Protein Paneer label, 85 kcal and 12.5 g protein per 50 g.
    val paneer = Food("Amul High Protein Paneer", 170.0, 25.0, "Amul", "Milk",
        diet = Diet.VEG, aliases = listOf("dairy"))

    val quinoa = Food("Quinoa (cooked)", 120.0, 4.4, "168917")
    val millet = Food("Millet (cooked)", 119.0, 3.51, "168871")
    val buckwheat = Food("Buckwheat groats (cooked)", 92.0, 3.38, "170686", aliases = listOf("kasha"))
    val besan = Food("Chickpea flour (besan)", 387.0, 22.39, "174288",
        aliases = listOf("garbanzo flour", "chana", "Bengal gram"))
    val mushrooms = Food("Button mushrooms", 22.0, 3.09, "169251")
    val zucchini = Food("Zucchini", 17.0, 1.21, "169291", aliases = listOf("courgette"))
    val blackBeans = Food("Black beans (cooked)", 132.0, 8.86, "173735")
    val whiteBeans = Food("White beans (cooked)", 139.0, 9.73, "175203")
    val edamame = Food("Shelled edamame (cooked)", 121.0, 11.91, "168411", "Soy",
        aliases = listOf("soybeans"))
    val corn = Food("Sweet corn (cooked)", 96.0, 3.41, "169999", aliases = listOf("maize"))
    val tortilla = Food("Corn tortilla", 218.0, 5.7, "175036", aliases = listOf("maize"))
    val cabbage = Food("Red cabbage", 31.0, 1.43, "169977")
    val kale = Food("Kale", 35.0, 2.92, "168421")
    val cauliflower = Food("Cauliflower", 25.0, 1.92, "169986")
    val celery = Food("Celery", 14.0, 0.69, "169988")
    val chia = Food("Chia seeds", 486.0, 16.54, "170554")
    val walnuts = Food("Walnuts", 654.0, 15.23, "170187", "Tree nuts")
    val dates = Food("Medjool dates (pitted)", 277.0, 1.81, "168191")
    val cottageCheese = Food("Low-fat cottage cheese", 81.0, 10.45, "172182", "Milk",
        diet = Diet.VEG, aliases = listOf("dairy"))
    val pear = Food("Pear", 57.0, 0.36, "169118")
    val kiwi = Food("Green kiwi", 61.0, 1.14, "168153")
    val cocoa = Food("Unsweetened cocoa powder", 228.0, 19.6, "169593")
    val cinnamon = Food("Ground cinnamon", 247.0, 3.99, "171320")
    val mint = Food("Mint leaves", 70.0, 3.75, "173474", aliases = listOf("peppermint"))
    val salmon = Food("Atlantic salmon (cooked)", 206.0, 22.1, "175168", "Fish", diet = Diet.ANY)
    val tuna = Food("Canned light tuna in water (drained)", 116.0, 25.51, "171986", "Fish", diet = Diet.ANY)
    val shrimp = Food("Shrimp (cooked)", 99.0, 23.98, "175180", "Crustacean shellfish",
        diet = Diet.ANY, aliases = listOf("prawns"))

    val tamarind = Food("Tamarind pulp (raw)", 239.0, 2.8, "167763", aliases = listOf("imli"))
    val atta = Food("Whole wheat flour (atta)", 340.0, 13.21, "168893", "Wheat", aliases = listOf("gluten", "atta"))
    val semolina = Food("Semolina (dry)", 360.0, 12.68, "168933", "Wheat", aliases = listOf("rava", "sooji", "suji", "gluten"))
    val okra = Food("Okra (raw)", 33.0, 1.93, "169260", aliases = listOf("bhindi"))
    val dryRice = Food("White rice (dry)", 365.0, 7.13, "169756", aliases = listOf("chawal"))
    val greenBeans = Food("Green beans (raw)", 31.0, 1.83, "169961", aliases = listOf("French beans"))
    val greenCabbage = Food("Green cabbage (raw)", 25.0, 1.28, "169975", aliases = listOf("patta gobi"))
    val coconut = Food("Fresh coconut (raw)", 354.0, 3.33, "170169", aliases = listOf("nariyal"))
    val potato = Food("Potato (boiled, peeled)", 86.0, 1.71, "170440", aliases = listOf("aloo"))
    val dahi = Food("Plain dahi", 61.0, 3.47, "171284", "Milk", diet = Diet.VEG,
        aliases = listOf("curd", "dahi", "plain curd", "whole milk yogurt", "yoghurt", "dairy"),
        measure = Measure(PortionUnit.KATORI, 125))
    val rawEgg = Food("Whole egg (raw, shelled)", 143.0, 12.56, "171287", "Eggs", diet = Diet.ANY)
    val pigeonPeas = Food("Pigeon peas (cooked)", 121.0, 6.76, "172437", aliases = listOf("toor", "arhar", "red gram"))
    val mung = Food("Mung beans (cooked)", 105.0, 7.02, "174257", aliases = listOf("moong", "green gram"))
    val urad = Food("Black gram (dry)", 341.0, 25.21, "174259", aliases = listOf("urad dal", "urad daal"))
    val salt = Food("Table salt", 0.0, 0.0, "173468")
    val water = Food("Drinking water", 0.0, 0.0, "173647")
    val flakes = Food("Flattened rice (dry)", 356.7, 8.03, "vijay-poha", aliases = listOf("poha", "aval", "rice flakes"))

    val all = (listOf(
        oats, yogurt, strawberries, blueberries, almonds, rice, peas, limeJuice,
        peanuts, lime, oil, bread, avocado, tomato, sesame,
        tofu, onion, cucumber, chickpeas, feta, spinach, lemon,
        beans, mango, seeds, apple, peanutButter, hummus, carrot,
        lentils, cumin, garlic, roti, brownRice, broccoli, pepper,
        soy, pasta, basil, ginger, coriander, banana, milk,
        turmeric, paprika, egg, sugar, orange, chicken, tea,
        coffee, cashews, sweetPotato, paneer,
        quinoa, millet, buckwheat, besan, mushrooms, zucchini, blackBeans, whiteBeans, edamame, corn,
        tortilla, cabbage, kale, cauliflower, celery, chia, walnuts, dates, cottageCheese, pear, kiwi,
        cocoa, cinnamon, mint, salmon, tuna, shrimp,
        tamarind, atta, semolina, okra, dryRice, greenBeans, greenCabbage, coconut, potato,
        dahi, rawEgg, pigeonPeas, mung, urad, salt, water, flakes
    ) + indianDishes()).sortedBy { it.name }
    val bySource = all.associateBy { it.source }

    fun search(query: String): List<Food> {
        val term = query.trim()
        if (term.isEmpty()) return all
        return all.mapNotNull { food -> food.searchRank(term)?.let { rank -> rank to food } }
            .sortedWith(compareBy({ it.first }, { it.second.measure == null })).map { it.second }
    }
}
