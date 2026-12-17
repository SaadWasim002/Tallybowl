package app.tallybowl

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import app.tallybowl.data.DiaryDatabase
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

class UiTestApp : TallybowlApp() {
    override val database by lazy { Room.inMemoryDatabaseBuilder(this, DiaryDatabase::class.java).build() }
}

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = UiTestApp::class, sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class AppTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    @After fun closeDatabase() { (ui.activity.application as UiTestApp).database.close() }

    private fun seen(label: String, part: Boolean = false) {
        try {
            ui.waitUntil(6_000) {
                ui.onAllNodesWithText(label, substring = part).fetchSemanticsNodes().isNotEmpty()
            }
        } catch (timeout: ComposeTimeoutException) {
            capture("failed-" + label.take(12))
            throw AssertionError("Expected $label. ${ui.onAllNodes(isRoot()).printToString()}", timeout)
        }
    }

    private fun tap(label: String) {
        seen(label)
        ui.onNode(hasText(label) and hasClickAction()).assertIsEnabled().performClick()
    }

    private fun goToGoal() {
        tap("Start tracking")
        tapInForm("Vegetarian")
        tap("Continue")
        seen("Anything to leave out?")
        tap("Continue")
        seen("What would you like to do?")
    }

    private fun startTrackingOnly() {
        goToGoal()
        tapInForm("Track only")
        tap("Continue")
        tap("Create my plan")
    }

    private fun tapInForm(label: String) {
        seen(label)
        ui.onNode(hasText(label) and hasClickAction() and !hasSetTextAction()).performScrollTo().performClick()
    }

    private fun type(label: String, input: String) {
        ui.onNodeWithText(label).performScrollTo().performTextReplacement(input)
    }

    private fun capture(name: String) {
        val path = System.getenv("TALLYBOWL_SCREENSHOTS") ?: return
        ui.waitForIdle()
        val bitmap = ui.runOnIdle {
            val view = ui.activity.window.decorView
            Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888).also { view.draw(Canvas(it)) }
        }
        File(path, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun firstRunMealAndWeight() {
        seen("Start tracking")
        capture("welcome")
        startTrackingOnly()
        seen("Log meal")
        seen("0")
        capture("today")
        tap("Swap")
        ui.onNode(hasText("more meals", substring = true) and hasClickAction())
            .performScrollTo().performClick()
        ui.onAllNodesWithText("more meals", substring = true).assertCountEquals(0)
        tapInForm("Swap breakfast")
        seen("Log meal")
        tap("Log meal")
        seen("Confirm meal")
        ui.onNodeWithContentDescription("Decrease servings").performClick()
        tap("Confirm meal")
        seen("LUNCH", true)
        capture("lunch")
        tap("Meals")
        seen("Meal plan")
        capture("meals")
        tap("Tomorrow")
        ui.onNodeWithText("Add other food").assertDoesNotExist()
        tap("Progress")
        tap("Log weight")
        seen("Weight (kg)")
        ui.onNodeWithText("Weight (kg)").performTextInput("72.4")
        tap("Save weight")
        seen("Edit today’s weight")
        capture("progress")
        ui.onAllNodesWithText("72.4 kg").onFirst().assertExists()
    }

    @Test fun estimateAndManualDiary() {
        goToGoal()
        tapInForm("Maintain")
        tap("Continue")
        ui.onNode(isToggleable()).performClick()
        type("Age (years)", "30")
        type("Height (cm)", "165")
        type("Weight (kg)", "65")
        tapInForm("Female")
        tap("Continue")
        tapInForm("Low active")
        tap("Review my plan")
        tap("Create my plan")
        seen("2,244")
        capture("personalized")
        tapInForm("Add other food")
        tap("Enter from a label")
        type("Food name", "Chai")
        type("Calories per serving (kcal)", "120")
        tapInForm("Log food")
        seen("2,124")
        tap("Meals")
        tapInForm("Chai")
        type("Servings", "2")
        tapInForm("Save changes")
        seen("240 kcal logged")
    }

    @Test fun manualGoalAndDisplaySettings() {
        goToGoal()
        tapInForm("Lose")
        type("Goal weight (kg, optional)", "65")
        tapInForm("I have a daily target")
        type("Daily target (kcal)", "1800")
        tap("Continue")
        seen("1,800 kcal")
        ui.onNodeWithText("Age (years)").assertDoesNotExist()
        tap("Create my plan")
        seen("1,800")
        tap("Progress")
        tap("Log weight")
        ui.onNodeWithText("Weight (kg)").performTextInput("75")
        tap("Save weight")
        seen("75.0 kg")
        ui.onNodeWithContentDescription("Settings").performClick()
        seen("Weight unit")
        capture("settings-refresh")
        tapInForm("Weight unit")
        tap("Pounds")
        seen("lb")
        tapInForm("Hide calories")
        ui.waitUntil(6_000) {
            ui.onAllNodes(hasText("Hide calories") and isOn() and isEnabled()).fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithContentDescription("Back").performClick()
        seen("165.3 lb")
        ui.onNode(hasText("Today") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Tab))
            .performClick()
        seen("Food diary")
        ui.onNodeWithText("1,800").assertDoesNotExist()
    }

    @Test fun reviewEstimatedLossAndRecalculateAfterProfileEdit() {
        goToGoal()
        tapInForm("Lose")
        tap("Continue")
        ui.onNode(isToggleable()).performClick()
        type("Age (years)", "30")
        type("Height (cm)", "165")
        type("Weight (kg)", "80")
        tapInForm("Female")
        tap("Continue")
        tapInForm("Low active")
        tap("Review my plan")
        seen("2,126 kcal")
        tap("Create my plan")
        seen("2,126")
        ui.onNodeWithContentDescription("Settings").performClick()
        tapInForm("Personal details")
        type("Weight (kg)", "78")
        tap("Review changes")
        seen("Current daily target · 2,126 kcal")
        tapInForm("Use the updated estimate")
        seen("Proposed daily target · 2,101 kcal")
        tap("Confirm changes")
        seen("Goal & target")
        ui.onNodeWithContentDescription("Back").performClick()
        seen("2,101")
    }

    @Test fun createAndLogRecipeUsingACup() {
        startTrackingOnly()
        tapInForm("Add other food")
        tapInForm("New recipe")
        type("Recipe name", "My rice")
        type("Servings in the whole recipe", "2")
        type("Find an ingredient", "White rice")
        tapInForm("White rice (cooked)")
        tapInForm("Cups")
        type("Amount (cups)", "1")
        seen("About 158 g")
        tapInForm("Add ingredient")
        tapInForm("Save recipe")
        ui.waitUntil(6_000) { ui.onAllNodes(hasText("My rice") and hasClickAction() and !hasSetTextAction())
            .fetchSemanticsNodes().isNotEmpty() }
        tapInForm("My rice")
        tapInForm("Log food")
        tap("Meals")
        seen("My rice")
        seen("103 kcal logged")
    }

    @Test
    @Config(sdk = [35], qualifiers = "w320dp-h680dp-night-xhdpi")
    fun compactDarkScreen() {
        startTrackingOnly()
        seen("Log meal")
        capture("compact")
        tapInForm("Log meal")
        tapInForm("I ate something else")
        type("Search foods", "Banana")
        tapInForm("Banana")
        type("Amount (g)", "150")
        tapInForm("Log food")
        seen("134")
        seen("LUNCH", true)
        tap("Meals")
        seen("BREAKFAST · SKIPPED")
        seen("134 kcal logged")
    }
}
