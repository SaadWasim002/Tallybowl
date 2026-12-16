# Tallybowl design assets

The built-in ImageGen tool created [meals.png](meals.png) for the design preview. The preview embeds a WebP copy of the same contact sheet. CSS selects a circular area for each dish. These are illustrations of the meal ideas. A photograph cannot establish portion size, ingredient content or nutrition values.

## Original generation prompt

Use case: photorealistic-natural
Asset type: A single editorial food photography contact sheet for the Tallybowl Android UI, used as a CSS sprite.
Create one portrait 3:4 aspect photograph, a perfectly organized grid, exactly THREE equal columns by FOUR equal rows of beautiful individual circular ceramic bowls of food on one continuous pale warm putty limestone backdrop. Straight down 90-degree overhead, no perspective. Exactly 12 dishes. The three bowl centers in each row are at 16.67%, 50%, 83.33% of frame width. The 4 rows are centered at 12.5%, 37.5%, 62.5%, 87.5% of frame height. Each dish takes up 85 percent of its own square cell with a little margin for a natural soft shadow. Even spacing throughout. All rims fully visible. No grid lines, plates never touch or overlap. No writing or numbers anywhere.
Row 1, left to right: creamy berry overnight oats with sliced strawberries and blueberries in a neat arc and granola, bright yellow poha with green peas and lime, golden toasted whole grain bread topped with fanned avocado and halved cherry tomatoes.
Row 2, left to right: beautiful vibrant charred tandoori paneer cubes with long grain white rice cucumbers pickled pink onion and mint chutney, chickpea salad bowl with yellow chickpeas and halved tomatoes feta and greens, rajma red kidney bean curry served beside steamed basmati rice with fresh coriander.
Row 3, left to right: mango chunks with a swirl of thick white yogurt and pumpkin seeds, sliced red apple fanned around a dollop of peanut butter, hummus with bright orange carrot and cucumber sticks.
Row 4, left to right: rich yellow dal tadka with cumin and herbs served with two folded whole wheat rotis, vegetable tofu stir-fry with broccoli, red peppers and brown rice, pasta in red tomato sauce with fresh green basil leaves.
Style: professional Bon Appetit cookbook photography, natural perfectly detailed, appetizing ripples and roasted textures, tiny herbs and garnishes on the food. Subtle handcrafted thin creamy ivory stoneware rims. Gorgeous directional morning sunlight from upper left, soft dimensional shadows, rich warm natural color and fresh green. Keep stone background clean, no human hands, no props, no utensils, no tablecloth, no loose objects, no print, no graphics, no text, no borders.

## Typography

The preview embeds the Latin variable weights of [Fraunces](https://github.com/undercasetype/Fraunces) and [DM Sans](https://github.com/googlefonts/dm-fonts) from Fontsource. Their redistribution terms are included in [the Fraunces license](fraunces-LICENSE.txt) and [the DM Sans license](dm-sans-LICENSE.txt). The bowl mark and line icons are original SVG geometry for this concept.

The Android app bundles static TrueType instances of the Latin fonts at Fraunces 490 and DM Sans 450 and 620. FontTools generated them from the same variable fonts. Both license files are included in the APK. The dish images are drawn from a single WebP copy of the food contact sheet. The illustration for a variation may show a different topping or garnish. Follow the ingredient list in the meal details.
