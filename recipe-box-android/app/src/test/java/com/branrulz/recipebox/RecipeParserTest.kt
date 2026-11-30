package com.branrulz.recipebox

import com.branrulz.recipebox.scan.RecipeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Text shaped like what the scanner returns from real photos and PDFs. */
class RecipeParserTest {

    @Test fun cookbookPage_withHeadingsAndWrappedNumberedSteps() {
        val r = RecipeParser.parse(
            """
            Banana Bread
            A moist, easy loaf that uses up
            overripe bananas.
            Serves 8
            Total time: 1 hr 10 min
            Ingredients
            3 ripe bananas, mashed
            1/3 cup melted butter
            ¾ cup sugar
            1 egg, beaten
            1 tsp vanilla
            1 tsp baking soda
            Pinch of salt
            1 ½ cups all-purpose
            flour
            Directions
            1. Preheat the oven to 350°F and butter a
            4x8-inch loaf pan.
            2. In a mixing bowl, mix the butter into the
            mashed bananas.
            3. Mix in the baking soda and salt. Stir in the
            sugar, egg and vanilla. Mix in the flour.
            4. Pour into the pan and bake for 55 to 65
            minutes.
            Notes
            Add a handful of walnuts if you like.
            12
            """.trimIndent(),
        )
        assertEquals("Banana Bread", r.title)
        assertEquals("8", r.servings)
        assertEquals("1 hr 10 min", r.time)
        assertEquals(
            listOf("3 ripe bananas, mashed", "1/3 cup melted butter", "¾ cup sugar", "1 egg, beaten", "1 tsp vanilla",
                "1 tsp baking soda", "Pinch of salt", "1 ½ cups all-purpose flour"),
            r.ingredients,
        )
        assertEquals(4, r.steps.size)
        assertEquals("Preheat the oven to 350°F and butter a 4x8-inch loaf pan.", r.steps[0])
        assertEquals("Pour into the pan and bake for 55 to 65 minutes.", r.steps[3])
        assertTrue(r.notes.contains("walnuts"))
        assertTrue("intro paragraph kept as a note", r.notes.contains("overripe bananas"))
    }

    @Test fun websiteScreenshot_withClutterAndCombinedTimes() {
        val r = RecipeParser.parse(
            """
            www.example.com
            Jump to Recipe
            Print
            Easy Garlic Butter Shrimp
            Prep Time: 5 mins | Cook Time: 10 mins | Servings: 4
            INGREDIENTS
            ▢ 1 lb shrimp, peeled and deveined
            ▢ 3 tbsp butter
            ▢ 4 cloves garlic, minced
            ▢ Salt and pepper
            INSTRUCTIONS
            Melt the butter in a large skillet over medium heat.
            Add the garlic and cook for 30 seconds, until
            fragrant.
            Add the shrimp and cook 2 minutes per side.
            Season with salt and pepper and serve.
            Rate this recipe
            """.trimIndent(),
        )
        assertEquals("Easy Garlic Butter Shrimp", r.title)
        assertEquals("4", r.servings)
        assertEquals("5 mins", r.time)
        assertEquals(listOf("1 lb shrimp, peeled and deveined", "3 tbsp butter", "4 cloves garlic, minced", "Salt and pepper"), r.ingredients)
        assertEquals(4, r.steps.size)
        assertEquals("Add the garlic and cook for 30 seconds, until fragrant.", r.steps[1])
        assertTrue(r.steps.none { it.contains("Rate", ignoreCase = true) })
    }

    @Test fun recipeCard_withNoHeadings() {
        val r = RecipeParser.parse(
            """
            Grandma's Meatloaf
            2 lbs ground beef
            1 cup bread crumbs
            2 eggs
            1 onion, chopped
            1/2 cup ketchup
            salt and pepper
            Preheat oven to 350.
            Mix everything together and press into a loaf pan.
            Bake 1 hour.
            """.trimIndent(),
        )
        assertEquals("Grandma's Meatloaf", r.title)
        assertEquals(listOf("2 lbs ground beef", "1 cup bread crumbs", "2 eggs", "1 onion, chopped", "1/2 cup ketchup", "salt and pepper"), r.ingredients)
        assertEquals(listOf("Preheat oven to 350.", "Mix everything together and press into a loaf pan.", "Bake 1 hour."), r.steps)
    }

    @Test fun allCapsTitle_stepWords_andTipNotes() {
        val r = RecipeParser.parse(
            """
            CLASSIC LEMONADE
            Makes: 6 glasses
            You'll need:
            1 cup fresh lemon juice
            ¾ cup sugar
            5 cups cold water
            Method:
            Step 1: Stir the sugar into 1 cup of hot water until it dissolves.
            Step 2: Add the lemon juice and the rest of the water.
            Step 3: Chill and serve over ice.
            Tip: Add mint leaves for a twist.
            """.trimIndent(),
        )
        assertEquals("Classic Lemonade", r.title)
        assertEquals("6 glasses", r.servings)
        assertEquals(3, r.ingredients.size)
        assertEquals("Stir the sugar into 1 cup of hot water until it dissolves.", r.steps[0])
        assertEquals(3, r.steps.size)
        assertEquals("Add mint leaves for a twist.", r.notes)
    }

    @Test fun lineStartingWithTipIsNotMistakenForANotesHeading() {
        val r = RecipeParser.parse(
            """
            Pan Gravy
            Ingredients
            2 tbsp flour
            1 cup stock
            Directions
            Whisk the flour into the pan drippings.
            Tip the stock in slowly, whisking.
            """.trimIndent(),
        )
        assertEquals(2, r.steps.size)
        assertEquals("", r.notes)
    }

    @Test fun emptyOrUnreadableText_givesAnEditableDraft() {
        val r = RecipeParser.parse("  \n \n")
        assertEquals("Scanned recipe", r.title)
        assertTrue(r.ingredients.isEmpty() && r.steps.isEmpty())
    }
}
