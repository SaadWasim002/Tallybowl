<p align="center">
  <img src="design/header.svg" width="100%" alt="Tallybowl · Meal planning and weight tracking for Android">
</p>

<p align="center">
  <strong>Android 8.0+</strong> &nbsp; · &nbsp; Kotlin &nbsp; · &nbsp; Jetpack Compose &nbsp; · &nbsp; Room
</p>

<p align="center">
  <a href="https://github.com/SaadWasim002/Tallybowl/releases/download/v0.4.0-dev/Tallybowl-0.4.0-dev-debug.apk"><strong>Download v0.4.0-dev Android APK</strong></a> (debug prerelease) &nbsp; · &nbsp;
  <a href="https://github.com/SaadWasim002/Tallybowl/releases/tag/v0.4.0-dev">Release notes and checksum</a> &nbsp; · &nbsp;
  <a href="https://github.com/SaadWasim002/Tallybowl/releases">All releases</a>
</p>

**Tallybowl** suggests a daily menu and keeps a private food and weight diary on your phone. Swap a paneer bowl for a quicker chickpea salad and the day's plan updates immediately. Your calorie log changes only when you confirm what you ate.

<p align="center">
  <a href="design/android/personalized.png"><img src="design/android/personalized.png" width="30%" alt="Today with a calorie estimate, breakfast suggestion and latest weight"></a>
  &nbsp;
  <a href="design/android/meals.png"><img src="design/android/meals.png" width="30%" alt="Meal plan with breakfast logged and three dishes still planned"></a>
  &nbsp;
  <a href="design/android/progress.png"><img src="design/android/progress.png" width="30%" alt="Progress with a weight chart and dated measurements"></a>
</p>

<p align="center">
  <a href="design/android/welcome.png">First launch</a> &nbsp; · &nbsp;
  <a href="design/android/settings.png">Settings</a> &nbsp; · &nbsp;
  <a href="design/android/compact.png">Compact dark mode</a> &nbsp; · &nbsp;
  <a href="#build-and-run">Build and run</a> &nbsp; · &nbsp;
  <a href="Tallybowl.pdf">Illustrated brief</a>
</p>

The v0.4 prerelease includes personal foods with photos, Quick add, custom meal plans and 30 everyday Indian foods. See the [feature plan](docs/QUICK_ADD_PLAN.md) for the full scope.

## A day with Tallybowl

| Screen | What you can do |
| --- | --- |
| **Today** | See the next suggested dish, adjust the serving and log it. Use **Choose a different meal** to skip the suggestion and record what you ate. |
| **Meals** | Plan today and tomorrow. Compare swaps by prep time, calories and protein. Pin a meal, save a favourite, check ingredients or edit a past entry. |
| **Progress** | Log weight in kg or lb and explore 7, 30 and 90 days. Compare weekly averages once both weeks have at least three recorded days. |

### Make the menu yours

Choose **Start tracking** to set your diet, ingredient exclusions and goal, then review your plan. **Track only** skips body measurements and uses standard meal servings. Returning users open directly into Today.

Choose **Estimate for me** under **Maintain**, **Lose** or **Gain** to review a starting daily target based on age, height, weight, activity and a sex-specific equation. **Lose** and **Gain** accept an optional goal weight. You can also enter a daily target you already have or keep tracking without one. When you change details in Settings, review the current and proposed values before confirming. A new weigh-in leaves your target as it is.

Use **Settings** to edit your plan, change kg or lb, hide measurements, or manage your diary data.

### Everyday logging

- **Reminders** in Settings lets you pick a local time for each meal and for weigh-ins. Reminders start off and use private, generic Android notifications. Delivery may be delayed by Android.
- Tap **+** beside a meal to add a side or drink. Change the meal in the food editor to move an entry. Earlier unassigned foods appear under **Other**.
- **Add food → Create food** saves your own nutrition values per serving or per 100 g. Add a serving weight to use both units. **Save food** adds it to **My foods**. **Save & log** also records a portion in the selected meal.
- **Add photo** opens the camera or gallery. Drag, zoom or rotate inside the circular preview, then tap **Use photo**. Edit a saved food to adjust, replace or remove its picture. Photos stay on the device and are excluded from CSV exports.
- **Quick add** on Today shows repeat breakfasts, favourite foods and familiar meals. Use the meal menu in **Meals** to copy a meal or save a combination with its portions. Undo is available after adding a combination.
- **Add food → Create recipe** combines catalogue ingredients and your own foods. Set the batch yield and optionally add a cover photo, finished weight and preparation notes. Log it from **My recipes**. Past diary entries retain the nutrition recorded when you logged them.
- In **Meals → Edit plan**, build today’s or tomorrow’s menu with foods, recipes and saved meals. Review your planned portions before saving. On the day, confirm each item individually or log the whole meal together.
- Food and ingredient amounts support grams, plus cups, tablespoons or teaspoons for items with a reference weight for that measure.

The catalogue has **60 meal suggestions and 127 searchable foods**, with 15 suggestions in each meal slot. Search for **arhar daal**, select **Toor dal**, then enter half a katori. Adjust the grams per katori to match your bowl and check the weight before saving.

Use **Make my version** to adapt a dish, change its ingredients and save a personal recipe. The original and your past diary entries stay intact. [Food data and estimates](FOOD_DATA.md) explains serving calculations, sources and filter coverage.

> **Food allergies** · Recipe filters use the listed ingredients. Check product labels and preparation for possible cross-contact. The photos illustrate each dish and may show different garnishes.

### Your data

The app works offline without an account or internet permission. It stores entries in a local Room database and disables Android backup. You can hide weight or calories, export your confirmed food and weight records to CSV, or delete all app data in settings. CSV exports include the meal and portion for each logged food. A CSV is a readable record. The app cannot import it to restore a diary.

## Build and run

Use **JDK 17** with **Android SDK Platform 37.0** and **Build Tools 36.0.0**. Set `ANDROID_HOME` or select the SDK location in Android Studio. The repository includes the Gradle wrapper.

```sh
git clone https://github.com/SaadWasim002/Tallybowl.git
cd Tallybowl
```

Open the project in Android Studio and run the `app` configuration on an Android 8.0 or newer device or emulator. For a terminal build, run these commands from the repository root.

| Task | Windows PowerShell | macOS or Linux |
| --- | --- | --- |
| Build a debug APK | `.\gradlew.bat :app:assembleDebug` | `./gradlew :app:assembleDebug` |
| Install on a connected device | `.\gradlew.bat :app:installDebug` | `./gradlew :app:installDebug` |
| Run tests and lint | `.\gradlew.bat :app:testDebugUnitTest :app:lintDebug` | `./gradlew :app:testDebugUnitTest :app:lintDebug` |

The first build and test run download dependencies. The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

## Explore the code

- [Meal planner and calculations](app/src/main/java/app/tallybowl/model) — Recipe selection, ingredient values, energy estimates and weight trends.
- [Storage](app/src/main/java/app/tallybowl/data/Store.kt) — Room transactions, saved plans and CSV export.
- [Android interface](app/src/main/java/app/tallybowl/ui) — Compose screens, meal editors and light and dark themes.
- [Tests](app/src/test/java/app/tallybowl) — Calculation fixtures, database reopen tests and Robolectric UI flows. The screenshots above come from these tests with sample data.

## Project status

This is a development build. Physical-device testing and independent review of nutrition estimates, recipes and allergy tags are still pending. The [product plan](docs/PRODUCT_PLAN.md) records the original scope.

The [onboarding and Settings plan](docs/ONBOARDING_PLAN.md) covers the design. The [food and estimate notes](FOOD_DATA.md) give the calculation rules used in development builds.

[Design assets and font credits](design/ASSETS.md) · [Nutrition sources](FOOD_DATA.md)
