# Tallybowl product plan

This is the original design proposal. The [README](../README.md) describes the current Android build. The screen concepts and sample meals in this plan use fictional nutrition values. For the actual ingredient sources, see [Food data and estimates](../FOOD_DATA.md).

[Illustrated brief](../Tallybowl.pdf) · [Design assets](../design/ASSETS.md)

## 1. The daily experience

| Moment | What the user sees | What the app does |
| --- | --- | --- |
| First open | Choose a goal, food preferences and units. Skip any optional questions. | Build a first menu on the phone. No account needed. |
| Morning | See breakfast on **Today**. Confirm a portion or enter something else. | Add only confirmed food to the diary. Show calories eaten and, if enabled, the amount left. |
| Lunch | Open **Swap** for two alternatives with serving, time, calories and protein. | Preview the effect on the day. Replace just that meal. Preserve breakfast and other choices. |
| Afternoon | Add a chai, snack or homemade dish from search or recent foods. | Update the diary. Offer to adjust the remaining suggestions, with an explicit preview. |
| Evening | Check **Meals** for dinner or preview tomorrow. | Let the user save favourites, pin a meal, repeat a day or skip a suggestion. |
| Weekly review | See the weight trend, measurement dates and number of days logged. | Show what changed. Leave calorie targets alone unless the user confirms a change. |

**The defining rule is that planned and eaten are separate.** If the user logs a different lunch, offer to mark the planned lunch as replaced. Never count both without an explicit second log.

### A sample day

These fictional serving values illustrate how swaps and diary totals work. Production values need ingredient weights and review.

| Slot | First suggestion | Alternative 1 | Alternative 2 |
| --- | --- | --- | --- |
| Breakfast | Berry overnight oats · 420 kcal | Pea poha · 395 kcal | Avocado toast · 440 kcal |
| Lunch | Paneer tikka bowl · 580 kcal | Chickpea salad · 545 kcal | Rajma rice · 605 kcal |
| Snack | Mango yogurt · 230 kcal | Apple & peanut butter · 245 kcal | Hummus & vegetables · 210 kcal |
| Dinner | Dal tadka & roti · 720 kcal | Tofu stir-fry · 695 kcal | Tomato basil pasta · 735 kcal |

With breakfast logged, the diary reads **420 kcal** and the proposed day totals **1,950 kcal**. Choosing chickpea salad drops the proposed day to **1,915 kcal**. The diary stays at 420. Logging one serving brings it to **965 kcal**. Logging half a serving instead gives **692.5 kcal**, displayed as 693. Keep full precision until display.

## 2. What goes into the first Android release

| Screen | Essential behaviour |
| --- | --- |
| **Setup** | Choose maintain, gain, lose or track only. Ask for dietary pattern, allergies, exclusions and typical prep time. Offer metric and imperial units. See the reason for each optional measurement. |
| **Today** | One compact calorie summary, one next meal and the latest weight. One tap opens a portion confirmation. Quick access to unplanned food and weigh-ins. A neutral end-of-day state replaces the next meal when all slots are resolved. |
| **Meals** | Today and tomorrow with breakfast, lunch, dinner and optional snacks. See ingredients, amounts, instructions, prep time, allergens and a short reason for each suggestion. Swap, pin, skip, log or favourite. |
| **Food entry** | Search the offline catalogue, pick recent or favourite items, enter calories from a label or save a recipe. Edit grams, household units or servings. Allow backdating, undo, editing and deletion. Show the source for each value. |
| **Progress** | Log, correct or remove weight in kg or lb. Compare raw entries with the seven-day moving average. Switch between 7, 30 and 90 days. Offer a text summary and history list. |
| **Settings** | Change profile, goal, meals, exclusions and units. Optionally hide calories or weight, turn on discreet reminders, export CSV or delete all local data. Explain backup behaviour. |

The prototype explores a smaller slice of this release. Use the **Today**, **Meals** and **Progress** tabs, swap a meal, change a serving and try a sample weigh-in. The example menu is vegetarian and mixes Indian and international dishes. Cuisine and dietary choices belong to the user in the Android app.

## 3. Personalization

### A starting estimate the user can understand

1. **Start with the person's intent.** In track-only mode, omit calorie targets. Allow meal ideas based on food preferences alone. Make weight, goals and numerical summaries optional.
2. **Estimate maintenance when requested.** For eligible adults aged 19 and over, use the age, height in cm, weight in kg, activity category and sex-specific equation from [Health Canada's adult Estimated Energy Requirement tables](https://www.canada.ca/en/health-canada/services/food-nutrition/healthy-eating/dietary-reference-intakes/tables/equations-estimate-energy-requirement.html). Explain the formula input and allow skipping it. Offer an example day for each activity category. Never guess missing inputs or add exercise calories again.
3. **Agree on a goal.** Display a rounded starting estimate with its inputs and limitations. For maintenance the user can accept it. For gain or loss, support a user-supplied target agreed with a professional. Before enabling automatic adjustments, have a registered dietitian review the proposed changes, contraindications and safety bounds. Until then, offer logging and preferences-based planning without prescribing an adjustment.
4. **Keep the estimate optional.** Limit automated targets to the supported adult group. During pregnancy, breastfeeding, eating-disorder recovery or care involving a prescribed diet, offer a food journal without automatic targets or weight-change prompts. Do not retain a medical reason for opting out. Refer people needing individual clinical advice to a qualified professional. See the [NIDDK planner's intended population and cautions](https://www.niddk.nih.gov/bwp).
5. **Review deliberately.** On a profile change, offer a recalculation with the old and new estimates. After two weeks, offer a trend review if both weeks have enough entries. Never change the goal because of one measurement, a missed meal or a day above target. No compensatory fasting or skipped meals.

**Engineering check.** The low-active female equation for a fictional 30-year-old at 165 cm and 65 kg gives 575.77 − 7.01 × 30 + 6.60 × 165 + 12.14 × 65 = 2,243.57 kcal/day. Use this as a unit test for the formula. The demo's 1,950 kcal is an independent sample value.

### How the daily menu is built

1. **Filter first.** Apply dietary pattern, allergies and excluded ingredients to every meal, component, garnish and swap. Exclude items with unresolved ingredients for a declared allergy. Recheck saved plans after preference changes. Provide ingredient lists and a reminder to verify labels and cross-contact. [FDA guidance on food allergies](https://www.fda.gov/food/nutrition-food-labeling-and-critical-foods/food-allergies) explains why recipe information alone cannot guarantee safety.
2. **Create suitable portions.** Start from reviewed recipes. Calculate per-serving nutrients from edible amounts, cooking state, added oil and final yield. If a calorie target is enabled, distribute it over preferred meal times, then consider practical serving sizes. Without a target, use the recipe's standard serving.
3. **Rank the choices.** Respect prep-time limits. Prefer familiar cuisines, saved meals and ingredients already on the menu. Rotate primary ingredients and avoid repeating yesterday's dish unless pinned. Factor in balance across the day using dietitian-reviewed criteria. Give a reason such as “Vegetarian, ready in 10 minutes and uses your leftover chickpeas.”
4. **Offer two real alternatives.** Aim for similar energy per serving when targets are enabled. As a starting search rule, try within 10% of the original meal. Show actual differences. Broaden only the calorie window with clear labels if necessary. Show fewer options when eligible recipes run out. Never relax an allergy or dietary exclusion.
5. **Make tomorrow stable.** Generate once per local date and save the choices. Keep pinned, skipped and logged slots intact when replanning. Show the proposed changes before saving. If no recipe matches, explain which filters limited the menu and offer manual entry.

## 4. Design direction

The visual reference is a modern cookbook. A warm paper background, pine-green ink, a muted apricot accent and one large dish photo give the next choice priority. Use the rising sun over a bowl as the app mark.

| Element | Direction |
| --- | --- |
| Colour | Paper `#F9F8F3`, pine `#163F34`, ink `#19352D`, apricot `#FFBE82`, sand `#F2E8D9`. Use a deep evergreen surface in dark mode. |
| Type | Fraunces for the wordmark and dish names. DM Sans for actions, measurements and totals. Use tabular figures for numbers that change. |
| Layout | Three labelled tabs. Use 20–24 dp screen margins, an 8 dp spacing rhythm, generous tap areas and a compact bottom sheet for quick edits. |
| Tone | Use plain descriptions such as “420 kcal logged” and “Last weighed yesterday.” No streak penalties, body scores or red warnings for ordinary weight changes. |
| Accessibility | Follow the [Compose guidance on 48 dp touch targets](https://developer.android.com/develop/ui/compose/accessibility/api-defaults). Include TalkBack labels, 200% type tests, dark theme, reduced motion and contrast checks. Pair each chart with text and each colour state with a label or symbol. |

## 5. Implementation plan

**Recommended platform.** Kotlin, Jetpack Compose and Material 3 with custom theme tokens. Use a single activity, Navigation Compose, ViewModels and StateFlow. Keep calculation and meal selection in plain Kotlin so the rules can be tested without a device. Start with a single app module organised by feature.

**Offline data.** Follow [Android's offline-first guidance](https://developer.android.com/topic/architecture/data-layer/offline-first). Room holds the profile, daily plans, recipes and diary. DataStore holds presentation preferences. Generate the day at first open or local date change. Use WorkManager for optional non-exact reminder jobs. The core flow needs no remote model, sign-in or internet connection.

| Record | Fields and invariants |
| --- | --- |
| Profile and target revision | Optional age, height, weight reference, activity, formula choice, preferences, goal, accepted target and effective date. Preserve historical targets. |
| Food and recipe | Source ID, version, ingredients, raw or cooked state, edible grams, household conversions, yield, nutrition, prep time and reviewed exclusion tags. |
| Plan slot | Local date, meal type, recipe version, serving, pin and state. Keep a unique slot ID. An accepted replacement updates that slot only. |
| Food log | Entry ID, time, diary date, portion, nutrients at time of logging and optional slot ID. Make confirmation idempotent. A recipe edit must leave old logs unchanged. |
| Weigh-in | Time, local date, canonical kg and original unit. Retain edits and deletion controls. Use the latest measurement per local date for trend calculations. |

**Data quality.** Seed the offline catalogue with a curated subset of [USDA FoodData Central](https://fdc.nal.usda.gov/faq/). Verify food matches, local product labels, licensing and regional portion sizes before shipping. Start with approximately 60 reviewed recipes across the four slots, including Indian home cooking. Expand based on gaps in the menu coverage tests. Treat missing nutrients as unknown. Avoid generating nutrition values from a photo or free text.

**Calculations.** Daily intake sums confirmed logs on the diary date. Projected intake adds only pending slots. Round once for display. For each trend point, average daily measurements in the trailing seven calendar days, with a minimum of three distinct measured days. Leave gaps when coverage is lower. A missing day contributes no value. Compare non-overlapping weeks and show coverage alongside the change.

**Privacy.** Keep personal records in app-private storage. Exclude health records from automatic backups and device transfer by default. Keep weights, food entries and filters out of telemetry, crash reports and notification previews. Request notification permission only for enabled reminders. Export through the system file picker after a privacy notice. Wipe the database, preferences and scheduled work after explicit confirmation. Explain that previously exported files remain under the user's control.

## 6. Delivery and acceptance

The schedule assumes one experienced Android developer and part-time design and nutrition review. It is an estimate for a closed beta. Catalogue review runs in parallel and may extend the schedule.

| Time | Work | Acceptance check |
| --- | --- | --- |
| Week 1 | Test the prototype, agree on first cuisines, review safety rules and create the Compose theme. | In five usability sessions, at least four people can swap lunch and explain what has been counted without help. |
| Weeks 2–3 | Build profile, units, offline storage, food entry and weight history. | Restart in airplane mode and recover all entries. Editing and deleting an entry fixes that day's totals. |
| Weeks 4–5 | Implement the optional estimate, daily menu, portions, swaps and favourites. | Pass formula fixtures and the sample-day arithmetic. Every returned choice passes ingredient checks, including after a settings change. |
| Week 6 | Add trends, review flows, privacy controls and reminders. | Missing measurements produce gaps. Exports match saved records. Deletion clears personal data and reminders. |
| Weeks 7–8 | Test accessibility, device sizes, midnight, time-zone changes, migrations and duplicate taps. Review recipes and prepare a closed Play test. | Testers can plan tomorrow offline. No double logging or critical safety defects. Complete content and privacy reviews before distribution. |

For Play distribution, check the [Health apps declaration](https://support.google.com/googleplay/android-developer/answer/14738291?hl=en) under Nutrition and Weight Management, the [Health Content and Services policy](https://support.google.com/googleplay/android-developer/answer/16679511?rd=2), the privacy policy, Data safety answers and the store listing's medical disclaimer. Verify the name and package ID before publication.

**Later releases.** Prioritise a weekly grocery list and a recipe builder with shared portions. Consider barcode lookup, more languages and opt-in Health Connect weight import once the core diary is reliable. Leave photo estimates and account sync for a separate accuracy and privacy review.
