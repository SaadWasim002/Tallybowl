package app.tallybowl.model

enum class PortionUnit(val label: String) {
    GRAMS("Grams"), CUP("Cups"), TABLESPOON("Tbsp"), TEASPOON("Tsp")
}

// Reference weights from USDA FoodData Central SR Legacy food_portion.
private val cups = mapOf(
    "173904" to 81.0, "168878" to 158.0, "169704" to 202.0, "168917" to 185.0,
    "168871" to 174.0, "170686" to 168.0, "173757" to 164.0, "172421" to 198.0,
    "175194" to 177.0, "173735" to 172.0, "175203" to 179.0, "171265" to 244.0,
    "169999" to 149.0, "170420" to 160.0, "171711" to 148.0
)
private val tablespoons = mapOf(
    "171413" to 13.5, "172470" to 16.0, "171265" to 15.0, "172421" to 12.3,
    "175194" to 11.0, "175203" to 11.2, "167747" to 244.0 / 16, "168156" to 242.0 / 16,
    "172454" to 246.0 / 16
)
private val teaspoons = mapOf("171413" to 4.5, "167747" to 244.0 / 48, "168156" to 242.0 / 48)

fun Food.gramsPer(unit: PortionUnit): Double? = when (unit) {
    PortionUnit.GRAMS -> 1.0
    PortionUnit.CUP -> cups[source]
    PortionUnit.TABLESPOON -> tablespoons[source]
    PortionUnit.TEASPOON -> teaspoons[source]
}

fun Food.portionUnits() = PortionUnit.entries.filter { gramsPer(it) != null }
