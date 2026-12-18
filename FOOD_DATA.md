# Food data and estimates

The catalogue contains 60 original meal ideas, with 15 each for breakfast, lunch, snacks and dinner. The [starter recipes](app/src/main/java/app/tallybowl/model/Catalog.kt) and [catalogue expansion](app/src/main/java/app/tallybowl/model/AdditionalRecipes.kt) list ingredients in edible grams for one serving. Recipe energy and protein sum each per-100 g value multiplied by the weight in grams and divided by 100. Portions scale these sums. The diary keeps the values at the time of logging. Display rounding happens after addition.

## Ingredient sources

* The 96 generic foods were checked against the U.S. Department of Agriculture's [FoodData Central SR Legacy dataset](https://fdc.nal.usda.gov/download-datasets). They use nutrient IDs 1008 for energy in kcal and 1003 for protein in grams. The FDC IDs are preserved in [Foods.kt](app/src/main/java/app/tallybowl/model/Foods.kt). The [USDA data usage terms](https://fdc.nal.usda.gov/api-guide) identify the data as public domain under CC0.
* The paneer dishes use the [Amul High Protein Paneer label](https://shop.amul.com/en/product/amul-high-protein-paneer-400-g-or-pack-of-24). A 50 g serving lists 85 kcal and 12.5 g protein. Ordinary paneer and other brands may differ substantially.
* Dry flattened rice uses the [Vijay Medium Poha nutrition label](https://www.bigbasket.com/pd/40216184/vijay-medium-poha-1-kg/) with 356.7 kcal and 8.03 g protein per 100 g.
* Food photos are illustrations. A photo may represent related dishes. Use each recipe's ingredient list and measured amounts.

Amounts refer to the state shown in the food name. Prep times assume cooked beans, rice, lentils or other cooked ingredients are ready when specified. Overnight oats require additional chilling time. Water adds no energy. Added oils are included. Brands, cooking, portions and substitutions affect totals. Use manual entry to log a different label or preparation.

For example, the white bean and quinoa salad uses 155 g cooked quinoa, 145 g cooked white beans, 90 g cucumber, 45 g celery, 9 g olive oil, 18 g lemon juice and 6 g basil. That works out to about 492 kcal and 22 g protein for one serving. The catalogue update uses squeezed lime juice values for recipes that call for squeezing lime. Already logged servings retain their recorded nutrition. Today's and tomorrow's pending servings receive the corrected nutrition and keep their portions and valid pins.

## Everyday Indian foods

The 127 searchable entries include 96 USDA foods, two product labels and 29 [reference preparations](app/src/main/java/app/tallybowl/model/IndianDishes.kt). The 30 Indian additions are those preparations plus plain dahi, represented by plain whole-milk yogurt (FDC 171284). You can log these foods directly, add them to a custom plan or use **Make my version** to adjust ingredients and yield. Automatic suggestions still draw from the 60 original meal ideas.

Each preparation lists the ingredient weights, including oil or sugar where used, and its estimated finished weight in grams per portion multiplied by the number of portions. Energy and protein per 100 g equal the batch totals multiplied by 100 and divided by that finished weight. Ingredient records also determine diet and allergen tags. Cooked pigeon peas, mung beans and lentils stand in for cooked toor, moong and masoor dal respectively. Actual recipes and cooking losses vary.

A piece of roti uses the 68 g USDA reference (FDC 171844). The 30 g idli follows the example of four idlis weighing 120 g in the [Indian food portion guide, page 25](https://www.ispad.org/static/0abb644c-0eff-4524-aa6df914bc56d1d9/2021-Carb-Counting-Indian-food.pdf#page=25). Other Indian household measures are dish-specific estimates. The batches have yet to be weighed in a kitchen or independently reviewed. Weigh your own portion and enter the grams per piece, katori, glass or cup for a closer match.

## Diet and allergy filters

Vegetarian suggestions can include dairy. Meat, fish, shellfish and eggs appear with **All foods**. Plant-based suggestions use plant ingredients. Choose egg-free pasta, plain breads and tortillas suited to your diet, and feta made with vegetarian rennet. Packaged products can contain added ingredients.

The catalogue labels the nine FDA major allergens represented by its ingredients. Soy sauce is tagged for soy and wheat, tahini hummus for sesame, tuna and salmon for fish, and shrimp for crustacean shellfish. Recipe tags combine ingredient tags. The free-text filter also recognizes common names such as chana, garbanzo beans and prawns. [FDA food allergy guidance](https://www.fda.gov/food/nutrition-food-labeling-and-critical-foods/food-allergies).

| Tested filter example | Breakfast | Lunch | Snack | Dinner |
| --- | ---: | ---: | ---: | ---: |
| Plant-based, all nine listed allergens excluded, plus onion and avocado, up to 10 minutes | 7 | 3 | 7 | 4 |

The coverage table counts available recipes before choosing a suggestion. One fewer remains available as a swap. It checks tags and recipe names. The filters cannot assess packaged product ingredients, cross-contact or medical suitability. Always check labels and preparation, especially for allergies. The catalogue has had a source and ingredient review. Independent nutrition and allergy review and kitchen testing are pending.

## Limits of personalization

The [target calculator](app/src/main/java/app/tallybowl/model/EnergyTargets.kt) uses the [Health Canada adult EER equations for age 19 and over](https://www.canada.ca/en/health-canada/services/food-nutrition/healthy-eating/dietary-reference-intakes/tables/equations-estimate-energy-requirement.html) to estimate maintenance. The development build offers starting weight-change estimates with a fixed 300 kcal/day adjustment in the selected direction. This is an app calculation rule. NHS guidance describes gradually increasing calories for gain and uses smaller steps to reduce intake for loss. [NHS weight gain guidance](https://www.nhs.uk/live-well/healthy-weight/managing-your-weight/healthy-ways-to-gain-weight/) · [NHS calorie counting guidance](https://www.nhs.uk/better-health/lose-weight/calorie-counting/).

Weight-change estimates start at age 20 and require the user to confirm eligibility. The loss path requires a current BMI of at least 25. The gain path requires a current BMI from 18.5 to below 25. If supplied, goal weight must be in the selected direction, with BMI at least 18.5 and below 25 for gain. Both maintenance and the proposed weight-change target must fall within the app’s 1,500–4,500 kcal/day calculation range for this feature. BMI serves as a screening input. The optional goal weight is a progress marker and does not change the daily adjustment. Estimates give no schedule for how quickly weight will change. Manual calorie targets and target-free tracking remain available. Independent review of the adjustment and limits is pending. [CDC adult BMI categories](https://www.cdc.gov/bmi/adult-calculator/bmi-categories.html) · [NIDDK Body Weight Planner](https://www.niddk.nih.gov/bwp).

The planner rotates dishes and uses an approximate 24%, 30%, 12%, 34% energy split across breakfast, lunch, snack and dinner when a target is set. Portions round to quarter servings and suggestions stay between one half and two servings. This is a product heuristic. Some totals differ from the goal and filters can leave slots empty.

The comma-separated avoid list matches the beginning of words in recipe names, ingredient names, common aliases and allergen tags. The food search in the diary shows the whole catalogue so you can record what you ate.

Other household units use food-specific [USDA FoodData Central SR Legacy portion weights](https://fdc.nal.usda.gov/download-datasets). Where appropriate, one US cup is divided into 16 tablespoons or 48 teaspoons. The diary saves the converted grams. Product preparation and packing can change the weight a measuring cup holds.
