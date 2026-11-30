package com.branrulz.recipebox.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.io.File

/** Keeps the recipe box in a JSON file in the app's private storage. */
class RecipeRepository(private val file: File) {

    private val _recipes = MutableStateFlow(load())
    val recipes: StateFlow<List<Recipe>> = _recipes.asStateFlow()

    fun get(id: String?): Recipe? = _recipes.value.firstOrNull { it.id == id }

    fun findByTitle(title: String): Recipe? =
        _recipes.value.firstOrNull { it.title.equals(title.trim(), ignoreCase = true) }

    fun upsert(recipe: Recipe) {
        val list = _recipes.value
        val updated = if (list.any { it.id == recipe.id }) list.map { if (it.id == recipe.id) recipe else it } else list + recipe
        commit(updated)
    }

    fun delete(id: String) = commit(_recipes.value.filterNot { it.id == id })

    /** Adds a recipe received from another phone as a brand-new card. */
    fun addReceived(recipe: Recipe): Recipe {
        val fresh = recipe.copy(id = Recipe.newId(), updated = System.currentTimeMillis())
        commit(_recipes.value + fresh)
        return fresh
    }

    data class ImportResult(val added: Int, val updated: Int)

    /** How many incoming cards would replace ones already in the box (same id). */
    fun countExisting(incoming: List<Recipe>): Int {
        val ids = _recipes.value.map { it.id }.toSet()
        return incoming.count { it.id in ids }
    }

    fun import(incoming: List<Recipe>): ImportResult {
        val byId = LinkedHashMap<String, Recipe>()
        _recipes.value.forEach { byId[it.id] = it }
        var updated = 0
        incoming.forEach { if (byId.put(it.id, it) != null) updated++ }
        commit(byId.values.toList())
        return ImportResult(added = incoming.size - updated, updated = updated)
    }

    private fun commit(list: List<Recipe>) {
        _recipes.value = list
        save(list)
    }

    private fun load(): List<Recipe> {
        if (!file.exists()) return SampleRecipes.all
        return try {
            val arr = JSONArray(file.readText())
            (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { RecipeJson.fromJson(it) }
        } catch (e: Exception) {
            // Keep the unreadable file aside rather than overwriting someone's recipes.
            file.copyTo(File(file.parentFile, file.name + ".broken"), overwrite = true)
            emptyList()
        }
    }

    private fun save(list: List<Recipe>) {
        val tmp = File(file.parentFile, file.name + ".tmp")
        tmp.writeText(JSONArray(list.map { RecipeJson.toJson(it) }).toString())
        if (!tmp.renameTo(file)) {
            file.writeText(tmp.readText())
            tmp.delete()
        }
    }
}

/** Starter cards for a new recipe box. Fixed ids keep their tilt on the desk the same every time. */
object SampleRecipes {
    val all = listOf(
        Recipe(
            id = "sample-pancakes", title = "Buttermilk Pancakes", category = "Breakfast", servings = "4", time = "25 min", color = CardColor.YELLOW,
            ingredients = listOf("2 cups flour", "2 tbsp sugar", "2 tsp baking powder", "1/2 tsp baking soda", "1/2 tsp salt", "2 cups buttermilk", "2 eggs", "3 tbsp melted butter"),
            steps = listOf("Whisk the dry ingredients in a large bowl.", "In another bowl, whisk buttermilk, eggs and butter.", "Pour wet into dry and stir until just combined (lumps are fine).", "Heat a greased griddle over medium heat.", "Pour 1/4 cup batter per pancake; flip when bubbles form.", "Cook until golden on the second side."),
            notes = "Let the batter rest 5 minutes for fluffier pancakes.",
        ),
        Recipe(
            id = "sample-chili", title = "Weeknight Chili", category = "Dinner", servings = "6", time = "45 min",
            ingredients = listOf("1 lb ground beef", "1 onion, diced", "3 cloves garlic", "2 tbsp chili powder", "1 tsp cumin", "1 can (28 oz) crushed tomatoes", "2 cans kidney beans, drained", "Salt & pepper"),
            steps = listOf("Brown the beef with the onion in a large pot.", "Add garlic, chili powder and cumin; cook 1 minute.", "Stir in tomatoes and beans.", "Simmer 30 minutes, stirring now and then.", "Season with salt and pepper to taste."),
            notes = "Even better the next day.",
        ),
        Recipe(
            id = "sample-cookies", title = "Chocolate Chip Cookies", category = "Dessert", servings = "24 cookies", time = "30 min", color = CardColor.PINK,
            ingredients = listOf("1 cup butter, softened", "3/4 cup sugar", "3/4 cup brown sugar", "2 eggs", "1 tsp vanilla", "2 1/4 cups flour", "1 tsp baking soda", "1 tsp salt", "2 cups chocolate chips"),
            steps = listOf("Preheat oven to 375°F.", "Cream butter and both sugars.", "Beat in eggs and vanilla.", "Mix in flour, baking soda and salt.", "Fold in chocolate chips.", "Drop spoonfuls onto a baking sheet; bake 9–11 minutes."),
        ),
    )
}
