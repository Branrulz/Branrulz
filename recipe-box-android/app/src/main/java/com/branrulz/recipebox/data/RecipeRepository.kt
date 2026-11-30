package com.branrulz.recipebox.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import java.io.File

/**
 * Keeps the recipe box in a JSON file in the app's private storage.
 *
 * Deleted cards are kept as small markers (deleted = true) so the deletion can
 * sync to the fridge and other phones; [recipes] only shows the live cards.
 */
class RecipeRepository(private val file: File, val photos: PhotoFiles = NoPhotos) {

    /** Every card, including deletion markers. */
    private var all: List<Recipe> = load()
    private val _recipes = MutableStateFlow(all.filterNot { it.deleted })
    val recipes: StateFlow<List<Recipe>> = _recipes.asStateFlow()

    fun get(id: String?): Recipe? = _recipes.value.firstOrNull { it.id == id }

    fun findByTitle(title: String): Recipe? =
        _recipes.value.firstOrNull { it.title.equals(title.trim(), ignoreCase = true) }

    @Synchronized
    fun upsert(recipe: Recipe) {
        val old = all.firstOrNull { it.id == recipe.id }
        commit(put(all, recipe))
        if (old?.photoId != recipe.photoId) dropPhotoIfUnused(old?.photoId)
    }

    @Synchronized
    fun delete(id: String) {
        val old = all.firstOrNull { it.id == id }
        commit(put(all, Recipe.deletedMarker(id)))
        dropPhotoIfUnused(old?.photoId)
    }

    /** Adds a recipe received from another phone as a brand-new card. */
    @Synchronized
    fun addReceived(incoming: Incoming): Recipe {
        val photoId = incoming.photo?.let { bytes -> Recipe.newId().takeIf { photos.save(it, bytes) } }
        val fresh = incoming.recipe.copy(id = Recipe.newId(), updated = System.currentTimeMillis(), photoId = photoId)
        commit(all + fresh)
        return fresh
    }

    /** Keeps a card's photo if it's already here or came along; otherwise the card arrives without one. */
    private fun withPhoto(item: Incoming): Recipe {
        val r = item.recipe
        val pid = r.photoId ?: return r
        if (photos.has(pid)) return r
        val bytes = item.photo
        return if (bytes != null && photos.save(pid, bytes)) r else r.copy(photoId = null)
    }

    private fun dropPhotoIfUnused(photoId: String?) {
        if (photoId != null && all.none { it.photoId == photoId }) photos.delete(photoId)
    }

    // ---------- Sync ----------

    /** Every card (deletions too) edited after [time], for sending to the sync service. */
    @Synchronized
    fun changedSince(time: Long): List<Recipe> = all.filter { it.updated > time }

    /** Takes cards from the sync service unless this phone has a newer edit. Returns how many changed. */
    @Synchronized
    fun applyRemote(incoming: List<Incoming>): Int {
        var list = all
        val replacedPhotos = mutableListOf<String?>()
        var changed = 0
        for (item in incoming) {
            val mine = list.firstOrNull { it.id == item.recipe.id }
            if (mine == null || item.recipe.updated > mine.updated) {
                val r = withPhoto(item)
                if (mine?.photoId != r.photoId) replacedPhotos += mine?.photoId
                list = put(list, r)
                changed++
            }
        }
        if (changed > 0) {
            commit(list)
            replacedPhotos.forEach(::dropPhotoIfUnused)
        }
        return changed
    }

    private fun put(list: List<Recipe>, r: Recipe): List<Recipe> =
        if (list.any { it.id == r.id }) list.map { if (it.id == r.id) r else it } else list + r

    data class ImportResult(val added: Int, val updated: Int)

    /** How many incoming cards would replace ones already in the box (same id). */
    fun countExisting(incoming: List<Incoming>): Int {
        val ids = _recipes.value.map { it.id }.toSet()
        return incoming.count { it.recipe.id in ids }
    }

    @Synchronized
    fun import(incoming: List<Incoming>): ImportResult {
        val byId = LinkedHashMap<String, Recipe>()
        all.forEach { byId[it.id] = it }
        val replacedPhotos = mutableListOf<String?>()
        var updated = 0
        incoming.forEach { item ->
            val r = withPhoto(item)
            val old = byId.put(r.id, r)
            if (old?.deleted == false) updated++
            if (old?.photoId != r.photoId) replacedPhotos += old?.photoId
        }
        commit(byId.values.toList())
        replacedPhotos.forEach(::dropPhotoIfUnused)
        return ImportResult(added = incoming.size - updated, updated = updated)
    }

    private fun commit(list: List<Recipe>) {
        all = list
        _recipes.value = list.filterNot { it.deleted }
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
