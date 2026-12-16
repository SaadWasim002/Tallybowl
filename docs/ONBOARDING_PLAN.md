# Tallybowl · First run and Settings

**Design proposal** · [Open the animated storyboard locally](../design/onboarding.html) · [Original product plan](PRODUCT_PLAN.md) · [Calculation rules implemented in the development build](../FOOD_DATA.md#limits-of-personalization)

The first screen makes one promise. Setup asks only the questions needed to deliver it. A returning user opens straight into **Today**, even after an update. The welcome screen appears on a fresh install or after deleting all local data.

## 1. First run

**Welcome → Food preferences → Exclusions → Goal → Details if needed → Review → Today**

| Screen | What appears | What happens next |
| --- | --- | --- |
| Welcome | Bowl mark and Tallybowl wordmark, one large dish with two smaller cropped dishes, **“What’s on your plate?”** and “Get daily meal ideas, swap dishes and track your calories and weight. Your diary stays on this phone.” | **Start tracking** is the only interactive element. No selectors, secondary links, progress bar, carousel or tabs. |
| Food preferences | **“How do you like to eat?”** Three large single-select rows. **All foods** includes meat and eggs. **Vegetarian** includes dairy and excludes eggs and meat. **Plant-based** excludes animal ingredients. | Show a check and a subtle green tint. Let the user choose explicitly, then tap **Continue**. |
| Exclude ingredients | **“Anything to leave out?”** Multi-select chips for the catalogue’s allergen tags and one ingredient field with suggestions and removable selections. “Leave this blank if everything works for you.” | **Continue** works with no exclusions. If a meal slot has zero matches, explain which one and keep manual logging available. Never loosen a filter automatically. Remind users to check ingredients, packaging and cross-contact. Flag custom text that matches no catalogue ingredient. |
| Goal | **“What would you like to do?”** Four rows with a short explanation each. Reveal only the follow-up for the chosen goal. | **Track only** goes to review. For other goals offer **Estimate for me** by default, **I have a daily target** and a quiet **Continue without a target**. |
| Details | **“A little about you”**. For an estimate ask for age in years, height in cm, current weight in kg, and the sex input used by the equation. Explain why the input matters. | Next ask **“How active is a typical day?”** Show the four existing activity levels with everyday examples. Skip these screens for manual targets and target-free tracking. |
| Review | **“Your plan”**. Show goal, daily target and its source if present, diet, exclusions, and a matching first dish if available. Tapping a summary opens that step and returns here after editing. | **Create my plan** saves once, then opens Today. A proposed meal stays unlogged. If saving fails, keep all answers visible and allow retry. |

Keep the step indicator out of the welcome screen. During setup use four fixed stages **Food / Exclusions / Goal / Review**, with details and activity inside Goal. Show a thin progress line and the current stage label. This keeps the total stable when someone switches goals. Android Back and the visible back arrow retrace the actual route and keep answers. Moving back to Welcome leaves the draft available in the current session.

## 2. Make each goal feel intentional

| Choice | Suggested wording | Outcome |
| --- | --- | --- |
| Track only | “Keep a diary and get meal ideas without a calorie target.” | Skip body information. Use standard servings and no remaining-calorie budget. |
| Maintain | “We can estimate what you need to stay around your current weight.” | Offer a maintenance estimate or a daily kcal target the user already has. |
| Lose | “Have a goal weight in mind? You can add it now or decide later.” | Optional goal weight. Estimate a gradual loss target, enter an existing daily target, or track without one. |
| Gain | “Set a weight to work toward, or start with a gradual gain plan.” | Optional goal weight. Estimate a gradual gain target, enter an existing daily target, or track without one. |

Separate **goal weight** (kg) from **daily target** (kcal/day). A blank goal weight is valid. Display the unit in each field. Use kg and cm on first run, with the permanent kg/lb preference only in Settings. If a current weight is available, explain a direction mismatch beside the goal weight and let the user change or clear it. Never infer a deadline. Changing goal invalidates the previous estimate and removes irrelevant fields from the saved profile.

### How the estimate works

1. Use the existing [Health Canada adult EER equations](https://www.canada.ca/en/health-canada/services/food-nutrition/healthy-eating/dietary-reference-intakes/tables/equations-estimate-energy-requirement.html) for the maintenance baseline. Use the supported 19+ group. Check eligibility before collecting further details. Preserve the current opt-out for pregnancy, breastfeeding, eating-disorder recovery and prescribed diets. Offer the diary without an automated target. Save no reason for opting out.
2. For Maintain, propose the rounded baseline. For Lose and Gain, propose a separate adjustment below or above baseline using a reviewed gradual pace for each direction. A goal weight is a progress marker. Use the same gradual starting pace if it is blank. Keep adjustment rules separate from the maintenance formula. The [NIDDK Body Weight Planner](https://www.niddk.nih.gov/bwp) is a reference for separating starting information, goals and results.
3. **Open calculation decision.** Before enabling automated loss or gain, review the pace, adjustment method, eligibility, lower and upper limits, and refusal cases with a registered dietitian as proposed in the original plan. Test reference cases at the boundaries. Until reviewed, keep manual or target-free options for these goals and explain when estimation is unavailable. Never label maintenance as a weight-change estimate.
4. On review, show **Estimated daily target** or **Your daily target**, the units and an expandable “How we estimated this” with baseline, adjustment and assumptions. Require confirmation. Offer to record the reference weight as the first weigh-in with clear consent. Never write a goal weight into measurement history.
5. In Settings, show the previous and proposed targets before applying a revision. New weigh-ins alone never change the target. Use the accepted value for suggestions and keep historical diary entries unchanged.

## 3. Settings

Replace the continuous form with a single list. Use a back arrow and **Settings** title, small section labels, flat rows, muted trailing summaries and light dividers. Keep destructive actions inside **Your data**. Preserve the originating tab and scroll position on return.

| Group | Rows and behaviour |
| --- | --- |
| My plan | **Goal & target** → goal, optional goal weight, target source and recalculation. **Personal details** → edit estimation inputs. **Food preferences** → diet, exclusions and maximum prep time. Reuse onboarding controls. |
| Display | **Weight unit** → bottom sheet with kg / lb. **Hide calories** and **Hide weight** → inline switches. Apply display changes immediately without re-planning. Convert only for display and entry. Keep stored kg values unchanged. |
| About & data | **Your data** → on-device storage, backup explanation, CSV export and confirmed deletion. **About Tallybowl** → version, nutrition sources and estimate limitations. |

Use **Save changes** only within an edited plan section. Back discards untouched forms and asks before losing edits. Warn before replacing incompatible pinned suggestions. Respect hidden values in summaries and during transitions. Allow a deliberate reveal in an editor. Default prep limit stays at 30 minutes.

## 4. Visual and motion direction

- Retain warm paper, pine green and a restrained apricot accent. Use Fraunces for headings and DM Sans for controls. Give each screen one dominant heading, 24 dp margins, an 8 dp spacing rhythm and a bottom action above the keyboard. Use existing local photos. Keep text off the imagery.
- Welcome → Food uses a 260 ms crossfade with a small upward movement. Within setup, slide content 24 dp in the direction of navigation and fade over 220 ms. Back reverses direction. Keep the header and footer anchored. Animate the progress line in sync.
- Selection checks fade in over 120 ms. Reveal follow-up fields with a 180 ms expansion. Avoid forced advancement. Review → Today uses a 250 ms fade after the save succeeds. No artificial loading delay.
- Settings editors reuse the same forward/back motion. Main tabs crossfade over 160 ms and retain scroll. Use native sheet motion for compact choices. Respect disabled system animations, prevent repeated navigation on rapid taps and move accessibility focus to the new heading.
- Test dark theme, 320 dp width, 200% text, TalkBack, keyboard navigation and 48 dp touch targets. Let content scroll, shrink decorative photography before reducing type, and keep actions reachable.

## 5. Delivery order and acceptance checks

1. **Flow and welcome.** Separate first run from `Settings.kt` in `Home.kt`. Add an onboarding draft, navigation history and a reusable page layout. Keep draft state through rotation and Android state restoration. Do not create a profile on Start tracking. Verify a clean install, Back, interrupted setup, existing profile and reset.
2. **Preferences and goals.** Share selectors and field validation. Test empty and restrictive exclusion sets, all four goals, switching goals, manual entry, skipped details, invalid values and estimate eligibility. Confirm Track only never asks for age, sex or weight.
3. **Calculation and storage.** Extend `Models.kt` with optional goal weight and target source. Migrate Room v1 without destructive fallback. Keep existing targets as previously saved, with source unknown when ambiguous. Save through the existing transaction in `Store.kt`. Verify one save on double tap, retry on failure, no duplicate weigh-ins, and preservation of history, favourites and valid pins. Release the reviewed weight-change rules only after the checks above.
4. **Settings and motion.** Implement section editors, instant display controls and transitions. Test unit round trips, hidden values, saved and cancelled edits, export, confirmed erasure, reduced motion and keyboard overlap.
5. **Release check.** Update the Compose tests that currently assume one-tap setup. Capture light and dark screens, run build, unit tests and lint, then exercise clean install and upgrade from v0.1.0 on a phone. Verify all setup and planning paths offline.

This proposal covers onboarding, goal estimation, Settings and transitions. It leaves the existing diary, meal logging and progress layouts in place.
