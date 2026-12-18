package app.tallybowl

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.provider.MediaStore
import org.robolectric.Shadows.shadowOf
import android.graphics.Canvas
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import app.tallybowl.data.DiaryDatabase
import app.tallybowl.model.Foods
import app.tallybowl.model.Slot
import app.tallybowl.model.item
import org.junit.After
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

class UiTestApp : TallybowlApp() {
    override val foodPhotos by lazy { testFoodPhotos(this) }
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
        ui.onNodeWithText("Add food").assertDoesNotExist()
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
        tapInForm("Add food")
        tap("Create food")
        type("Food name", "Chai")
        type("Calories per serving (kcal)", "120")
        tapInForm("Save & log")
        seen("2,124")
        tap("Meals")
        tapInForm("Chai")
        type("Servings", "2")
        tapInForm("Save changes")
        seen("240 kcal logged")
    }

    @Test fun createFromSearchThenLogFromLibrary() {
        startTrackingOnly()
        tapInForm("Add food")
        type("Search foods", "My flatbread")
        tapInForm("Create “My flatbread”")
        ui.onNodeWithText("Food name").assertTextContains("My flatbread")
        tapInForm("Per 100 g")
        type("Calories per 100 g (kcal)", "200")
        type("Grams per serving (optional)", "70")
        tapInForm("Save food")
        seen("MY FOODS")
        ui.onNodeWithContentDescription("Close").performClick()
        seen("0")
        tap("Meals")
        ui.onNodeWithContentDescription("Add to Lunch").performScrollTo().performClick()
        tapInForm("My flatbread")
        tapInForm("Servings")
        ui.onNode(hasText("Servings") and hasSetTextAction()).performTextReplacement("1.5")
        tapInForm("Log food")
        seen("210 kcal logged")
        seen("LUNCH · LOGGED")
    }

    @Test fun repeatBreakfastAndUndoFromToday() {
        startTrackingOnly()
        val app = ui.activity.application as UiTestApp
        val yesterday = java.time.LocalDate.now().toEpochDay() - 1
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            app.database.diary().put(Foods.rice.item("previous-rice", yesterday, Slot.BREAKFAST))
            app.database.diary().put(Foods.peas.item("previous-peas", yesterday, Slot.BREAKFAST))
        }
        ui.activityRule.scenario.recreate()
        seen("Yesterday’s breakfast")
        tapInForm("Repeat")
        seen("2 items added to Breakfast")
        seen("214")
        tap("Undo")
        seen("0")
        seen("Repeat")
    }

    @Test fun customKatoriAndPersonalVersion() {
        startTrackingOnly()
        tapInForm("Add food")
        type("Search foods", "arhar daal")
        tapInForm("Toor dal")
        type("Grams per katori", "180")
        type("Amount (katoris)", ".5")
        seen("About 90 g")
        tapInForm("Log food")
        tap("Meals")
        seen("0.5 katoris · 90 g", true)
        tapInForm("Add food")
        type("Search foods", "idly")
        tapInForm("Plain idli")
        seen("About 30 g")
        tapInForm("Make my version")
        seen("My Plain idli", true)
        seen("Black gram (dry)")
        tapInForm("Save recipe")
        seen("MY RECIPES")
        tapInForm("My Plain idli")
        seen("One serving is 1 of 8 from the whole recipe.")
    }

    @Test fun editTomorrowAndSaveCustomFoodPlan() {
        startTrackingOnly()
        tap("Meals")
        tap("Tomorrow")
        tapInForm("Edit plan")
        tapInForm("Build my own")
        tapInForm("Add item")
        type("Search foods", "White rice")
        tapInForm("White rice (cooked)")
        type("Amount (g)", "150")
        tapInForm("Add to plan")
        tap("Review plan")
        seen("White rice (cooked) · 150 g · Planned")
        tap("Save plan")
        seen("195 kcal planned")
        ui.onNode(hasText("Today") and SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)).performClick()
        seen("0 kcal logged")
        tap("Tomorrow")
        seen("195 kcal planned")
        tapInForm("Edit plan")
        seen("White rice (cooked)")
        tapInForm("Leave empty")
        ui.onNodeWithContentDescription("Close plan editor").performClick()
        seen("Discard plan changes?")
        tap("Discard")
        seen("195 kcal planned")
    }

    @Test fun galleryDraftSurvivesRecreation() {
        startTrackingOnly()
        tapInForm("Add food")
        tapInForm("Create food")
        type("Food name", "My juice")
        type("Calories per serving (kcal)", "90")
        tapInForm("Add photo")
        tap("Choose from gallery")
        ui.runOnIdle {
            val activity = shadowOf(ui.activity)
            val uri = Uri.parse("content://gallery/juice")
            val bitmap = Bitmap.createBitmap(320, 640, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.GREEN)
            val bytes = java.io.ByteArrayOutputStream().also {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }.toByteArray()
            shadowOf(ui.activity.contentResolver).registerInputStreamSupplier(uri) { bytes.inputStream() }
            activity.receiveResult(activity.nextStartedActivityForResult.intent, Activity.RESULT_OK, Intent().setData(uri))
        }
        seen("Use photo")
        ui.activityRule.scenario.recreate()
        seen("Use photo")
        tapInForm("Use photo")
        seen("Edit photo")
        ui.onNodeWithText("Food name").assertTextContains("My juice")
        tapInForm("Save & log")
        seen("90")
    }

    @Test fun takeAndReuseFoodPhoto() {
        startTrackingOnly()
        tapInForm("Add food")
        tapInForm("Create food")
        type("Food name", "Home tea")
        type("Calories per serving (kcal)", "80")
        tapInForm("Add photo")
        tap("Take photo")
        ui.runOnIdle {
            val activity = shadowOf(ui.activity)
            val intent = activity.nextStartedActivityForResult.intent
            val uri = requireNotNull(intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT, Uri::class.java))
            val bitmap = Bitmap.createBitmap(800, 400, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(Color.RED)
            ui.activity.contentResolver.openOutputStream(uri)!!.use { bitmap.compress(Bitmap.CompressFormat.JPEG, 95, it) }
            activity.receiveResult(intent, Activity.RESULT_OK, Intent())
        }
        seen("Use photo")
        ui.onNodeWithContentDescription("Zoom in").performClick()
        tap("Rotate 90°")
        tapInForm("Use photo")
        seen("Edit photo")
        tapInForm("Save food")
        seen("MY FOODS")
        ui.onNodeWithContentDescription("Edit Home tea").performScrollTo().performClick()
        tapInForm("Edit photo")
        tap("Adjust photo")
        seen("Use photo")
        tap("Cancel")
        tapInForm("Edit photo")
        tap("Choose from gallery")
        ui.runOnIdle {
            val activity = shadowOf(ui.activity)
            activity.receiveResult(activity.nextStartedActivityForResult.intent, Activity.RESULT_CANCELED, null)
        }
        seen("Edit photo")
        tapInForm("Back to foods")
        tapInForm("Home tea")
        tapInForm("Log food")
        seen("80")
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
        tapInForm("Add food")
        tapInForm("Create recipe")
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
        tapInForm("Choose a different meal")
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
