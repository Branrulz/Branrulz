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
    /**
     * Who this card came from, oldest first: the person who first shared it,
     * then everyone who passed it along. Empty for cards you wrote yourself.
     */
    val passedFrom: List<String> = emptyList(),
    /** A deleted card, kept as a marker so the deletion can sync to other devices. */
    val deleted: Boolean = false,
) {
    /** "From Jo", "From Jo · passed along by Sam → Alex", or null for your own cards. */
    val fromLine: String?
        get() = Provenance.describe(passedFrom)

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

        fun deletedMarker(id: String) = Recipe(id = id, title = "", deleted = true, updated = System.currentTimeMillis())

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

    fun toJson(r: Recipe): JSONObject =
        if (r.deleted) JSONObject().put("id", r.id).put("deleted", true).put("updated", r.updated)
        else fullJson(r)

    private fun fullJson(r: Recipe): JSONObject = JSONObject()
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
        .put("from", JSONArray(r.passedFrom))

    fun fromJson(o: JSONObject): Recipe =
        if (o.optBoolean("deleted")) Recipe(id = o.optString("id").ifBlank { Recipe.newId() }, title = "", deleted = true, updated = o.optLong("updated", System.currentTimeMillis()))
        else fullFromJson(o)

    private fun fullFromJson(o: JSONObject): Recipe = Recipe(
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
        passedFrom = Provenance.clean(listField(o, "from")),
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
        val recipes = (0 until items.length()).mapNotNull { items.optJSONObject(it) }.map { fromJson(it) }.filterNot { it.deleted }
        if (recipes.isEmpty()) throw IllegalArgumentException("No recipe cards found in this file.")
        return recipes
    }
}

/** The chain of people a card has passed through. */
object Provenance {
    const val MAX_NAME = 40
    private const val MAX_PEOPLE = 30

    fun cleanName(name: String): String = name.trim().replace(Regex("\\s+"), " ").take(MAX_NAME)

    fun clean(chain: List<String>): List<String> =
        chain.map(::cleanName).filter { it.isNotEmpty() }.dedupeRuns().takeLast(MAX_PEOPLE)

    /** The chain to send: what came with the card, plus the sender (unless they're already last). */
    fun withSender(chain: List<String>, sender: String): List<String> = clean(chain + sender)

    fun describe(chain: List<String>): String? {
        val c = clean(chain)
        if (c.isEmpty()) return null
        val first = "From ${c.first()}"
        val rest = c.drop(1)
        return when {
            rest.isEmpty() -> first
            rest.size <= 3 -> "$first · passed along by ${rest.joinToString(" → ")}"
            else -> "$first · passed along by … → ${rest.takeLast(3).joinToString(" → ")}"
        }
    }

    /** "Sam, Sam, Alex" → "Sam, Alex" (sending the same card twice shouldn't add the name twice). */
    private fun List<String>.dedupeRuns(): List<String> =
        fold(mutableListOf()) { acc, n -> if (acc.lastOrNull()?.equals(n, ignoreCase = true) != true) acc += n; acc }
}
