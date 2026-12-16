# Food data and estimates

The catalogue contains 60 original meal ideas, with 15 each for breakfast, lunch, snacks and dinner. The [starter recipes](app/src/main/java/app/tallybowl/model/Catalog.kt) and [catalogue expansion](app/src/main/java/app/tallybowl/model/AdditionalRecipes.kt) list ingredients in edible grams for one serving. Recipe energy and protein sum each per-100 g value multiplied by the weight in grams and divided by 100. Portions scale these sums. The diary keeps the values at the time of logging. Display rounding happens after addition.

## Ingredient sources

* The 80 generic foods were checked against the U.S. Department of Agriculture's [FoodData Central SR Legacy dataset](https://fdc.nal.usda.gov/download-datasets). They use nutrient IDs 1008 for energy in kcal and 1003 for protein in grams. The FDC IDs are preserved in [Foods.kt](app/src/main/java/app/tallybowl/model/Foods.kt). The [USDA data usage terms](https://fdc.nal.usda.gov/api-guide) identify the data as public domain under CC0.
* The paneer recipe specifically uses the [Amul High Protein Paneer label](https://shop.amul.com/en/product/amul-high-protein-paneer-400-g-or-pack-of-24). A 50 g serving lists 85 kcal and 12.5 g protein. Ordinary paneer and other brands may differ substantially.
* Food photos are illustrations. A photo may represent related dishes. Use each recipe's ingredient list and measured amounts.

Amounts refer to the state shown in the food name. Prep times assume cooked beans, rice, lentils or other cooked ingredients are ready when specified. Overnight oats require additional chilling time. Water adds no energy. Added oils are included. Brands, cooking, portions and substitutions affect totals. Use manual entry to log a different label or preparation.

For example, the white bean and quinoa salad uses 155 g cooked quinoa, 145 g cooked white beans, 90 g cucumber, 45 g celery, 9 g olive oil, 18 g lemon juice and 6 g basil. That works out to about 492 kcal and 22 g protein for one serving. The catalogue update uses squeezed lime juice values for recipes that call for squeezing lime. Already logged servings retain their recorded nutrition. Today's and tomorrow's pending servings receive the corrected nutrition and keep their portions and valid pins.

## Diet and allergy filters

Vegetarian suggestions can include dairy. Meat, fish, shellfish and eggs appear with **All foods**. Plant-based suggestions use plant ingredients. Choose egg-free pasta, plain breads and tortillas suited to your diet, and feta made with vegetarian rennet. Packaged products can contain added ingredients.

The catalogue labels the nine FDA major allergens represented by its ingredients. Soy sauce is tagged for soy and wheat, tahini hummus for sesame, tuna and salmon for fish, and shrimp for crustacean shellfish. Recipe tags combine ingredient tags. The free-text filter also recognizes common names such as chana, garbanzo beans and prawns. [FDA food allergy guidance](https://www.fda.gov/food/nutrition-food-labeling-and-critical-foods/food-allergies).

| Tested filter example | Breakfast | Lunch | Snack | Dinner |
| --- | ---: | ---: | ---: | ---: |
| Plant-based, all nine listed allergens excluded, plus onion and avocado, up to 10 minutes | 7 | 3 | 7 | 4 |

The coverage table counts available recipes before choosing a suggestion. One fewer remains available as a swap. It checks tags and recipe names. The filters cannot assess packaged product ingredients, cross-contact or medical suitability. Always check labels and preparation, especially for allergies. The catalogue has had a source and ingredient review. Independent nutrition and allergy review and kitchen testing are pending.

## Limits of personalization

The calculator in [Models.kt](app/src/main/java/app/tallybowl/model/Models.kt) uses the [Health Canada adult EER equations for age 19 and over](https://www.canada.ca/en/health-canada/services/food-nutrition/healthy-eating/dietary-reference-intakes/tables/equations-estimate-energy-requirement.html). It provides an optional maintenance estimate and no automatic weight-change prescription. Review the eligibility notice in the calculator. The [NIDDK planner](https://www.niddk.nih.gov/bwp) also describes limitations of estimates. A manual goal is an input, with no clinical assessment of its suitability.

The planner rotates dishes and uses an approximate 24%, 30%, 12%, 34% energy split across breakfast, lunch, snack and dinner when a target is set. Portions round to quarter servings and suggestions stay between one half and two servings. This is a product heuristic. Some totals differ from the goal and filters can leave slots empty.

The comma-separated avoid list matches the beginning of words in recipe names, ingredient names, common aliases and allergen tags. The food search in the diary shows the whole catalogue so you can record what you ate.
