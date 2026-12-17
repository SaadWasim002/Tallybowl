package app.tallybowl.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity
data class PersonalFood(
    @PrimaryKey val id: String,
    val name: String,
    val kcal: Double,
    val protein: Double?,
    val per100g: Boolean = false,
    val serving: String = "",
    val servingGrams: Double? = null,
    val brand: String = "",
    val allergens: String = "",
    val photo: String? = null
) {
    val valid get() = id.isNotBlank() && name.isNotBlank() && name.length <= 120 &&
        kcal in 0.0..50000.0 && (protein == null || protein in 0.0..10000.0) &&
        (servingGrams == null || servingGrams in .01..10000.0)

    fun log(entryId: String, day: Long, slot: Slot?, amount: Double, grams: Boolean): Item {
        require(valid && amount > 0 && amount <= (if (grams) 10000.0 else 100.0))
        val factor = when {
            per100g && grams -> .01
            per100g -> requireNotNull(servingGrams) / 100
            grams -> 1 / requireNotNull(servingGrams)
            else -> 1.0
        }
        return Item(entryId, day, name, kcal * factor, protein?.times(factor), amount,
            slot = slot, source = "Personal food", grams = grams, personalFoodId = id,
            servingName = serving.takeIf { !grams && it.isNotBlank() })
    }
}
