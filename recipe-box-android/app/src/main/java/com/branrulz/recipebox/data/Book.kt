package com.branrulz.recipebox.data

import org.json.JSONArray
import org.json.JSONObject

/** Cover colors for cookbooks. */
enum class BookColor(val key: String) {
    RED("red"), GREEN("green"), BLUE("blue"), BROWN("brown"), MUSTARD("mustard"), PURPLE("purple");

    companion object {
        fun fromKey(key: String?): BookColor = entries.firstOrNull { it.key == key } ?: RED
    }
}

/**
 * A cookbook: a named collection of cards ("Grandma's Recipes", "Holidays").
 * A card can be in any number of books (Recipe.bookIds); deleting a book
 * leaves its cards in the recipe box.
 */
data class Book(
    val id: String = Recipe.newId(),
    val name: String,
    val color: BookColor = BookColor.RED,
    val updated: Long = System.currentTimeMillis(),
    val deleted: Boolean = false,
) {
    companion object {
        const val MAX_NAME = 40
        fun cleanName(name: String) = name.trim().replace(Regex("\\s+"), " ").take(MAX_NAME)
    }
}

object BookJson {
    fun toJson(b: Book): JSONObject =
        if (b.deleted) JSONObject().put("id", b.id).put("deleted", true).put("updated", b.updated)
        else JSONObject().put("id", b.id).put("name", b.name).put("color", b.color.key).put("updated", b.updated)

    fun fromJson(o: JSONObject): Book? {
        val id = o.optString("id").trim().takeIf { it.isNotEmpty() && it.length <= 64 } ?: return null
        val updated = o.optLong("updated", System.currentTimeMillis())
        if (o.optBoolean("deleted")) return Book(id = id, name = "", deleted = true, updated = updated)
        val name = Book.cleanName(o.optString("name")).ifEmpty { return null }
        return Book(id = id, name = name, color = BookColor.fromKey(o.optString("color")), updated = updated)
    }

    fun list(arr: JSONArray?): List<Book> =
        if (arr == null) emptyList() else (0 until arr.length()).mapNotNull { arr.optJSONObject(it)?.let(::fromJson) }
}

/** The meal categories everyone gets, in mealtime order. People can still type their own. */
object Categories {
    val standard = listOf("Breakfast", "Lunch", "Dinner", "Sides", "Dessert")

    /** The category buttons for the desk: the standard ones, then any others the cards use. */
    fun forDesk(cards: List<Recipe>): List<String> {
        val custom = cards.map { it.category.trim() }
            .filter { c -> c.isNotEmpty() && standard.none { it.equals(c, ignoreCase = true) } }
            .distinctBy { it.lowercase() }
            .sortedBy { it.lowercase() }
        return standard + custom
    }
}

/** Which cards to show on the desk: the open book, a category, and what's typed in search. */
object CardFilter {
    fun apply(recipes: List<Recipe>, bookId: String?, category: String?, query: String): List<Recipe> =
        recipes
            .filter { bookId == null || bookId in it.bookIds }
            .filter { category == null || it.category.trim().equals(category, ignoreCase = true) }
            .filter { it.matches(query) }
            .sortedBy { it.title.lowercase() }
}
