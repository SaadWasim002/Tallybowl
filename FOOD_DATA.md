# Food data and estimates

The 19 starter recipes in [Catalog.kt](app/src/main/java/app/tallybowl/model/Catalog.kt) are original suggestions. Each ingredient has a gram weight for one serving. Recipe energy and protein are the sum of each per-100 g value multiplied by its weight in grams and divided by 100. Portions multiply these sums. The diary keeps the values at the time of logging. Display rounding happens after addition.

## Ingredient sources

* U.S. Department of Agriculture, Agricultural Research Service. [FoodData Central, SR Legacy, April 2018](https://fdc.nal.usda.gov/download-datasets). The 52 generic food entries use nutrient IDs 1008 for energy in kcal and 1003 for protein in grams. The FDC IDs are preserved in [Foods.kt](app/src/main/java/app/tallybowl/model/Foods.kt). The [USDA data usage terms](https://fdc.nal.usda.gov/api-guide) identify the data as public domain under CC0.
* The paneer recipe specifically uses the [Amul High Protein Paneer label](https://shop.amul.com/en/product/amul-high-protein-paneer-400-g-or-pack-of-24). A 50 g serving lists 85 kcal and 12.5 g protein. Ordinary paneer and other brands may differ substantially.
* Food photos are illustrations. A photo may represent related dishes. Use each recipe's ingredient list and measured amounts.

Amounts refer to the state shown in the food name. Prep times assume cooked beans, rice, lentils or other cooked ingredients are ready when specified. Overnight oats require additional chilling time. Water adds no energy. Added oils are included. Brands, cooking, portions and substitutions affect totals. Use manual entry to log a different label or preparation.

## Limits of personalization

The calculator in [Models.kt](app/src/main/java/app/tallybowl/model/Models.kt) uses the [Health Canada adult EER equations for age 19 and over](https://www.canada.ca/en/health-canada/services/food-nutrition/healthy-eating/dietary-reference-intakes/tables/equations-estimate-energy-requirement.html). It provides an optional maintenance estimate and no automatic weight-change prescription. Review the eligibility notice in the calculator. The [NIDDK planner](https://www.niddk.nih.gov/bwp) also describes limitations of estimates. A manual goal is an input, with no clinical assessment of its suitability.

The planner rotates dishes and uses an approximate 24%, 30%, 12%, 34% energy split across breakfast, lunch, snack and dinner when a target is set. Portions round to quarter servings and suggestions stay between one half and two servings. This is a product heuristic. Some totals differ from the goal and filters can leave slots empty.

Allergy tags and the optional comma-separated avoid list filter suggestions. Text exclusions match substrings of listed names. The food search is a diary for recording what was eaten and shows the whole catalogue. Packaged ingredients can vary and cross-contact cannot be assessed from a recipe. Always check labels and preparation, especially for allergies. See [FDA food allergy guidance](https://www.fda.gov/food/nutrition-food-labeling-and-critical-foods/food-allergies).
