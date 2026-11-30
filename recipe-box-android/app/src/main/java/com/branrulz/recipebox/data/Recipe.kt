package com.branrulz.recipebox.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class CardColor(val key: String) {
    WHITE("white"), YELLOW("yellow"), PINK("pink"), BLUE("blue"), GREEN("green");

    companion object {
        fun fromKey(key: String?): CardColor = entries.firstOrNull { it.key == key } ?: WHITE
    }
}

data class Recipe(
    val id: String = newId(),
    val title: String,
    val category: String = "",
    val servings: String = "",
    val time: String = "",
    val color: CardColor = CardColor.WHITE,
    val ingredients: List<String> = emptyList(),
    val steps: List<String> = emptyList(),
    val notes: String = "",
    val updated: Long = System.currentTimeMillis(),
) {
    /** "Serves 4 · ⏱ 25 min", or empty when neither is set. */
    val metaLine: String
        get() = listOfNotNull(
            servings.takeIf { it.isNotBlank() }?.let { "Serves $it" },
            time.takeIf { it.isNotBlank() }?.let { "⏱ $it" },
        ).joinToString(" · ")

    fun matches(query: String): Boolean {
        if (query.isBlank()) return true
        val q = query.trim().lowercase()
        return (listOf(title, category, notes) + ingredients + steps).any { it.lowercase().contains(q) }
    }

    companion object {
        fun newId(): String = UUID.randomUUID().toString()

        /** Splits text typed one-item-per-line into a clean list. */
        fun lines(text: String): List<String> = text.split("\n").map { it.trim() }.filter { it.isNotEmpty() }
    }
}

/**
 * JSON in the same shape the web version of Recipe Box uses, so exported files
 * work in both.
 */
object RecipeJson {
    private const val APP = "recipe-cards"

    fun toJson(r: Recipe): JSONObject = JSONObject()
        .put("id", r.id)
        .put("title", r.title)
        .put("category", r.category)
        .put("servings", r.servings)
        .put("time", r.time)
        .put("color", r.color.key)
        .put("ingredients", JSONArray(r.ingredients))
        .put("steps", JSONArray(r.steps))
        .put("notes", r.notes)
        .put("updated", r.updated)

    fun fromJson(o: JSONObject): Recipe = Recipe(
        id = o.optString("id").ifBlank { Recipe.newId() },
        title = o.optString("title").trim().ifBlank { "Untitled" },
        category = o.optString("category").trim(),
        servings = o.optString("servings").trim(),
        time = o.optString("time").trim(),
        color = CardColor.fromKey(o.optString("color")),
        ingredients = listField(o, "ingredients"),
        steps = listField(o, "steps"),
        notes = o.optString("notes").trim(),
        updated = o.optLong("updated", System.currentTimeMillis()),
    )

    /** Accepts a JSON array or a newline-separated string, like the web version. */
    private fun listField(o: JSONObject, key: String): List<String> {
        val v = o.opt(key) ?: return emptyList()
        if (v is JSONArray) return (0 until v.length()).map { v.optString(it).trim() }.filter { it.isNotEmpty() }
        return Recipe.lines(v.toString())
    }

    fun exportBox(recipes: List<Recipe>): String = JSONObject()
        .put("app", APP)
        .put("version", 1)
        .put("exported", java.time.Instant.now().toString())
        .put("recipes", JSONArray(recipes.map { toJson(it) }))
        .toString(2)

    /** Reads a whole-box export, a single-card export, a bare list, or one recipe object. */
    fun parseImport(text: String): List<Recipe> {
        val trimmed = text.trim()
        val items: JSONArray = when {
            trimmed.startsWith("[") -> JSONArray(trimmed)
            trimmed.startsWith("{") -> {
                val o = JSONObject(trimmed)
                when {
                    o.optJSONArray("recipes") != null -> o.getJSONArray("recipes")
                    o.has("title") -> JSONArray().put(o)
                    else -> throw IllegalArgumentException("No recipe cards found in this file.")
                }
            }
            else -> throw IllegalArgumentException("This isn't a recipe file.")
        }
        val recipes = (0 until items.length()).mapNotNull { items.optJSONObject(it) }.map { fromJson(it) }
        if (recipes.isEmpty()) throw IllegalArgumentException("No recipe cards found in this file.")
        return recipes
    }
}
