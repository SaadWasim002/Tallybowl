# Tallybowl v0.4 · Quick add and personal meal plans

**Proposed Android release** · Based on the v0.3 development build, commit `b4d690f`.

Someone who eats two rotis, a katori of dal and a bowl of dahi most days should be able to save that lunch once. Tomorrow they can log it in one tap, change the amounts, or put it in their plan for later. Each component remains editable.

## 1. Where everything lives

Keep the three existing tabs. Put quick actions on **Today**, day planning in **Meals**, and the personal food library inside **Add food**. Use the same library when choosing an item for a future meal. Keep **Progress** and the first-run flow focused on their current jobs.

| Current control | Proposed control | Result |
| --- | --- | --- |
| Add other food | **Add food** | Open search with the date and meal visible. |
| Enter from a label | **Create food** | Enter a food you know the nutrition for, with an optional photo. |
| New recipe | **Create recipe** | Combine ingredients and divide the batch into servings. |
| Recently logged | **Recent** | Reuse an individual item in its last logged portion. |
| I ate something else | **Choose a different meal** | Pick a replacement with the original date and meal already selected. |

Use **Create food** even when search has no results. For example, searching “Mum’s paratha” offers **Create “Mum’s paratha”** and carries the name into the form. Use one spelling, **Favourites**, throughout the English interface.

### Screen outline

| Today | Add food | Meals |
| --- | --- | --- |
| Existing daily summary and next meal | Date and meal selector | Today / Tomorrow and **Edit plan** |
| **Quick add** with up to three relevant rows | Search foods, recipes and meals | Breakfast, Lunch, Snack, Dinner |
| Yesterday’s breakfast · **Repeat** | Recent · Favourites · Saved meals | A short list of items within each meal |
| Usual lunch · **+** | Matching rows with circular thumbnails | **Add item**, edit portions and more actions |
| Masala chai · **+** | **Create food** and **Create recipe** | **Review plan** and **Save plan** |
| **Add food** | | |

Use the current warm paper background, pine actions, Fraunces headings and DM Sans labels. Give the food name the most space. Each row has one 48 dp circular thumbnail, a short serving description and a single action at the right. Tapping the name opens details. Keep copy, save, rename and delete in the meal’s overflow menu. Hide empty Quick add sections on first use.

## 2. Create food and crop a photo

**Add food → Create food → Add photo → Choose from gallery / Take photo → Adjust photo → Use photo → Save food**

The form starts with a circular placeholder and **Add photo**, followed by name, nutrition basis, calories and optional protein. Offer **Per serving** and **Per 100 g**. A serving can have a name like “1 paratha” and an optional gram weight. Require a positive reference weight to convert between servings and grams. For packaged foods, allow optional brand and allergen information. Store unknown protein separately from zero.

- **Save food** adds it to the library. When opened from the diary, offer **Save & log** with the selected date, meal and quantity visible. From a plan, offer **Save & add to plan**. Creating a reusable food alone never increases calories eaten.
- Tapping an existing image offers **Adjust**, **Replace** and **Remove**. Apply the same optional photo control to recipes and saved meals. A saved meal can use its first item's image or the bowl icon until the user adds a cover.
- Use Android’s system photo picker for a single image and the camera app for a full-resolution capture into an app-owned temporary file. Import the selected photo to the device. Tallybowl works offline and uploads no image to a server. [Android photo picker](https://developer.android.com/training/data-storage/shared/photo-picker) · [TakePicture](https://developer.android.com/reference/androidx/activity/result/contract/ActivityResultContracts.TakePicture) · [FileProvider setup](https://developer.android.com/training/secure-file-sharing/setup-sharing)
- Open the same full-screen crop editor after either route. Show **Cancel** and **Use photo**, a large fixed circular guide with dimmed corners, pinch-to-zoom, drag to reposition, 90° rotation and **Reset**. Provide labelled buttons for zooming and nudging the image. Keep the frame filled at every zoom level.
- Respect image orientation. Use a memory-bounded preview, preserve the crop in normalized image coordinates and render a square thumbnail up to 768 × 768 pixels. Clip it to a circle wherever it appears. The frame the user approved must match the diary thumbnail.
- Keep a bounded, orientation-corrected local source for future recropping. Strip metadata from stored copies. Cancelling, camera failure, low storage, unsupported images or losing photo access must preserve the draft and previously saved image. Recover the draft after rotation and interrupted selection. Remove orphan files on cleanup and all private copies on data erasure.
- A photo identifies the food visually. Nutrition comes from user input or the ingredient calculation.

## 3. Quick add, favourites and saved meals

### Give each meal a reliable identity

Today, an extra food has no meal slot. A planned recipe uses one stable ID for its day and slot. Give each day four meal groups so a breakfast can contain a main dish, two sides and a drink. Every item has its own ID and belongs to one group or **Other**. Keep an explicit **Other** choice for old entries and unassigned snacks.

When opening **Add food** from a meal, inherit its date and slot. From **Today**, suggest the next open meal and allow changing it before logging. Label the destination directly beside the action. Preserve earlier unassigned entries as Other and allow moving them into a meal. Avoid guessing their slot from the time or name.

| Action | Exact behaviour |
| --- | --- |
| **Repeat yesterday’s breakfast** | Use confirmed items from the previous local calendar day, including actual portions and additions. Show only when yesterday has a logged breakfast and today’s breakfast is still open. Tap **Repeat** once to log the group today. Offer **Undo**. |
| **Copy meal** | From any recorded meal, choose source items, date, destination slot and **Log now** or **Add to plan**. Default to all logged items. Copy planned items separately through **Copy plan**. Future dates allow planning only. |
| **Favourite** | Heart any catalogue food, custom food, built-in recipe, personal recipe or saved meal. Favourites appear in search and Quick add. Retain existing heart selections and the planner’s current preference for favourite recipes. |
| **Save as meal** | Select items from a meal, name the combination and save exact portions. Allow an optional cover, default meal slot, pin and later editing. Saving the template adds zero diary entries. |
| **Quick add a combination** | Tap **+** next to a saved meal to log all items in one transaction. Tap the row instead to preview, deselect components or adjust amounts. |
| **Create recipe** | Extend the current builder with personal foods, a cover photo, preparation notes, batch yield and optional finished weight. Show nutrition per serving. Logging a serving counts one dish. |

**Recipe example** — A batch of moong dal khichdi makes four servings. Log one serving and count one quarter of the batch nutrients.

**Saved meal example** — “Office lunch” contains two rotis, dal and dahi. Adding it creates three editable entries. Removing the dahi changes only this lunch.

### Make one tap predictable

- Put a pinned combination for the selected meal first, then yesterday’s matching meal, then a frequent food or saved combination. Use confirmed logs from the last 28 local days, ranked by distinct days used with recency as a tie-breaker. Remove duplicate suggestions. Put the rest behind **See all**.
- Offer **Save as meal** when the same combination appears on three different days. Display a simple suggested name such as “Usual breakfast”. Recognize a repeat by stable food identities, regardless of row order. Let users choose the quantities before saving.
- One tap logs to an empty slot or replaces a pending automatic suggestion. In the latter case, remove the pending suggestion from projected intake. If the destination already contains logged items, a pin or a hand-built plan, show the components and ask before changing it. **Add alongside** preserves logged entries. **Replace planned items** affects only unlogged items.
- Preserve previous values in copied diary entries. For a saved template whose recipe has changed, show the differences and let the user update the template or keep the saved serving. If a source was deleted, retain the saved snapshot with its name and nutrition. Require review when a component lacks the information needed to validate a current exclusion.
- Use one operation ID per tap, disable repeat submission while writing and show a snackbar such as **“3 items added to Lunch · Undo”**. Undo reverses that operation and restores the prior suggestion if still applicable. Preserve any later edits. Show a clear retry on failure.
- Recheck dietary preferences, ingredient exclusions and allergen tags before offering a one-tap action or planning a meal. Suppress incompatible or unresolved shortcuts. Let people record actual intake through the manual diary. Respect Hide calories and Hide weight across search, previews, confirmations and accessibility labels.

## 4. Personal meal planning

**Meals → Today or Tomorrow → Edit plan → Choose a meal → Add, remove or adjust items → Review plan → Save plan**

1. Start with the existing daily suggestions. Offer **Build my own** to clear unconfirmed suggestions from the draft. Keep logged food in view.
2. For each slot, allow a mix of individual foods, personal recipes, saved combinations and suggested recipes. Allow changing amounts, moving pending items, copying another meal and leaving a slot empty on purpose.
3. Offer **Suggest for empty meals** and **Reset this meal**. An intentionally empty meal stays empty until the user requests a suggestion. Keep hand-built meals fixed through refreshes, date changes and target recalculation. Call out conflicts when the user changes exclusions and allow replacement or removal before applying them.
4. Show a compact review with items grouped by slot and separate **Logged** and **Planned** totals. Preview changes to projected calories and protein when visible. **Save plan** writes the draft once. Back offers to discard unsaved edits.
5. On the selected day, **Log meal** confirms all pending components once. Allow individual confirmation, changing actual portions, skipping an item or recording an alternative. Reopening the meal shows which components were already counted.
6. Support **Copy today to tomorrow** with a preview of affected slots. Use planned portions for pending items and actual portions for completed meals. Leave skipped items out. Save the copied day as a plan. The first release uses Tallybowl’s existing today-and-tomorrow horizon.

### Worked example

Yesterday’s breakfast was two idlis, sambar and chai. Today suggests porridge. **Repeat** records the three breakfast items and removes the pending porridge from today’s projection. **Undo** restores the porridge. **Save as meal** creates a reusable “Idli breakfast”. Adding it to tomorrow’s plan leaves tomorrow’s logged total at zero until someone confirms the meal.

## 5. Everyday Indian foods

Start with **30 proposed additions** in two batches. Check existing entries before adding a new identity. Reuse the existing roti, cooked white rice, rajma rice, besan chilla and other exact matches. Give them familiar search terms and portions. Keep related preparations separate when their ingredients or cooking method differ.

| Batch | Group | Proposed additions |
| --- | --- | --- |
| 1 | Breakfast | Kanda poha, vegetable upma, plain idli, plain dosa, aloo paratha |
| 1 | Dal and rice | Toor dal, moong dal, masoor dal, jeera rice, moong dal khichdi |
| 1 | Sides and drinks | Plain dahi, cucumber raita, salted chaas, milk chai with sugar, unsweetened milk chai |
| 2 | Sabzi | Aloo gobi, bhindi masala, aloo matar, cabbage sabzi, beans poriyal |
| 2 | Curries | Chole, rajma masala, sambar, palak paneer, egg curry |
| 2 | More staples | Plain paratha, paneer bhurji, egg bhurji, chicken curry, vegetable pulao |

**Search.** Support roti / chapati / phulka, chawal / rice, dahi / curd, chana / chickpea, dal / daal, bhindi / okra, poha / flattened rice and chaas / buttermilk. Rank exact names and aliases first. Distinguish raw ingredients from prepared dishes, sweetened from unsweetened chai, and single dishes from combined meals. For example, rajma masala and rajma rice have different compositions.

**Portions.** Offer grams for every item. Add pieces for rotis, idlis and dosas, katoris for dal and sabzi, and cups or glasses for chai and chaas. Show the specific gram equivalent of every measure before saving. Support half portions. A katori size is a reference that the user can adjust. Calibrate each preparation separately. Avoid universal bowl-to-gram or millilitre-to-gram conversions.

**Recipe data.** Use measured edible quantities, oil or ghee, sugar, finished cooked weight and serving yield. Derive calories and protein from the ingredients. Keep a source ID, preparation state, portion reference, version and diet/allergen tags. Allow **Make my version** to duplicate a dish into a personal recipe for changes like less oil or extra paneer. Keep the existing diary snapshots intact.

**Sources and review.** Use traceable, permitted food records, manufacturer labels and original weighed recipes. Check the Indian Food Composition Tables for relevant ingredients and obtain the publisher’s permission before embedding data from that publication in the app. Verify preparation and portion weights, review allergen tags including dairy, wheat, peanut and sesame, and rerun swap coverage before including a dish in automatic planning. A standalone side or drink can be available in search without being offered as an entire lunch. [USDA FoodData Central](https://fdc.nal.usda.gov/download-datasets/) · [ICMR–NIN, Indian Food Composition Tables 2017, publication terms](https://www.nin.res.in/ebooks/IFCT2017_16122024.pdf#page=3)

## 6. Implementation sequence

Start from `feature/goal-personalization`, which includes the expanded catalogue and recipe builder. Use focused commits and keep previous branches. Ship database changes with their migration tests.

| Order | Proposed branch | Deliverable and exit check |
| --- | --- | --- |
| 1 | `feature/meal-groups` | Add meal grouping and independent item IDs. Upgrade existing diaries and verify logged totals, pins, skips, favourites and dates. |
| 2 | `feature/personal-foods` | Rename the entry points, persist custom foods and add camera, gallery and circular crop. Create and reuse one food with and without a photo. |
| 3 | `feature/quick-add` | Add favourites, recent foods, meal templates, repeat, copy and undo. Extend recipe ingredients and covers. Verify a three-item lunch logs exactly once. |
| 4 | `feature/custom-meal-plans` | Build the day editor, preview, automatic fill and partial confirmation. Reopen the app and check that user choices survive replanning. |
| 5 | `feature/indian-staples` | Add the two food batches, aliases and calibrated portions. Data work can begin alongside step 1. Verify source coverage and search before enabling suggestions. |
| 6 | Integration and release checks | Test upgrades, offline use, camera and gallery on a phone, compact and large text, dark mode and accessibility. Build a debug APK and verify its signature and checksum. |

### Storage and compatibility

- **Room migration from v3.** Introduce a meal group keyed by day and slot with a planning mode such as automatic, custom or intentionally empty. Separate the group key from the item ID. Backfill existing planned recipes using their saved slot and keep old unassigned food under Other. Preserve the current history and status of each item. Avoid destructive migration.
- **Library.** Give custom foods, recipe ingredients, typed favourites, saved meals and their ordered components durable IDs. Migrate `Profile.likes` into favourites for built-in recipes while preserving planner ranking. Keep ingredient amounts, nutrition and units as snapshots where history or templates depend on them. Keep photo references separate from food identity.
- **Planning.** Update `Store.plan` to respect custom groups. Replace the single-item-per-slot assumption in `Models.kt`, `Home.kt`, `Editors.kt` and replacement handling in `MainActivity.kt`. Update missing-slot checks, swaps, favourite ranking, Today’s next meal and CSV export together.
- **Consistency.** Perform copy, repeat, undo and plan replacement as Room transactions. Give copied items new IDs. Store enough information to repair incomplete photo writes and remove unused private files. Data erasure clears all new tables, caches and image files. Preserve existing CSV columns and append meal and portion labels. Keep photos out of CSV.
- **Privacy.** Keep personal foods, photos and usage history on the device. Use the existing backup and offline defaults. Keep photos and meal names out of notifications and diagnostic logs.

## 7. Release acceptance

- [ ] **Create food** appears in every entry route, including empty search. Saving alone adds zero logged calories. Saving and logging adds the chosen amount once.
- [ ] Camera and gallery both lead to the circular editor. Portrait, landscape, rotated and large images crop correctly. Cancel, failed capture, missing camera and restart preserve the draft or previous image.
- [ ] Repeat includes confirmed items only. An empty yesterday, a skipped meal, a date change, a fast double tap and Undo each produce the expected diary state.
- [ ] Copy works across meal slots and days. A partially logged destination preserves confirmed components. Copying to tomorrow creates a plan with zero new logged intake.
- [ ] Favourites, saved combinations and personal recipes survive app restart. Template or recipe edits and deletions leave past nutrition values intact.
- [ ] A manually built or intentionally empty meal survives refresh and target changes. New exclusions surface conflicts. Confirming a single side and then logging the rest counts each component once.
- [ ] Indian searches return the right preparation. Serving and gram totals agree within display rounding. Every published entry has a checked source, serving basis and allergen review.
- [ ] Upgrades from existing database versions preserve history, targets and reminder settings. Export and data erasure cover the new features.
- [ ] Build, tests and lint pass. Check dark mode, TalkBack, reduced motion, large text and camera/picker behaviour on Android devices. Record any remaining gaps in the release notes.
