package com.branrulz.recipebox.data

import org.json.JSONArray
import org.json.JSONObject
import java.util.Base64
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
    /** The card's photo, if it has one (see PhotoFiles). */
    val photoId: String? = null,
    /** The cookbooks this card is in (see Book). */
    val bookIds: List<String> = emptyList(),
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

    /** Full-size photo, used in exported files. */
    const val PHOTO_FULL = "photoData"
    /** Small photo, used when syncing (kept small so syncing stays quick). */
    const val PHOTO_SMALL = "photoThumb"

    /**
     * [photo], if given, looks up the photo's bytes so they travel inside the
     * JSON (base64) under [photoKey]. The app's own save file only keeps the id.
     */
    fun toJson(r: Recipe, photo: ((String) -> ByteArray?)? = null, photoKey: String = PHOTO_FULL): JSONObject {
        if (r.deleted) return JSONObject().put("id", r.id).put("deleted", true).put("updated", r.updated)
        val o = fullJson(r)
        if (r.photoId != null) {
            o.put("photoId", r.photoId)
            photo?.invoke(r.photoId)?.let { o.put(photoKey, Base64.getEncoder().encodeToString(it)) }
        }
        return o
    }

    /** A card read from a file or the sync service, with its photo bytes if they came along. */
    fun incoming(o: JSONObject): Incoming = Incoming(fromJson(o), photoBytes(o))

    fun photoBytes(o: JSONObject): ByteArray? {
        val b64 = o.optString(PHOTO_FULL).ifBlank { o.optString(PHOTO_SMALL) }
        if (b64.isBlank()) return null
        return runCatching { Base64.getDecoder().decode(b64) }.getOrNull()
    }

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
        .apply { if (r.bookIds.isNotEmpty()) put("books", JSONArray(r.bookIds)) }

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
        photoId = o.optString("photoId").trim().takeIf { it.isNotEmpty() && it.length <= 64 && it.all { c -> c.isLetterOrDigit() || c == '-' } },
        bookIds = listField(o, "books").filter { it.length <= 64 }.distinct(),
    )

    /** Accepts a JSON array or a newline-separated string, like the web version. */
    private fun listField(o: JSONObject, key: String): List<String> {
        val v = o.opt(key) ?: return emptyList()
        if (v is JSONArray) return (0 until v.length()).map { v.optString(it).trim() }.filter { it.isNotEmpty() }
        return Recipe.lines(v.toString())
    }

    /** [photo] adds full-size photos to the file so a backup keeps them; [books] keeps the cookbooks the cards are in. */
    fun exportBox(recipes: List<Recipe>, photo: ((String) -> ByteArray?)? = null, books: List<Book> = emptyList()): String {
        val used = recipes.flatMap { it.bookIds }.toSet()
        val o = JSONObject()
            .put("app", APP)
            .put("version", 1)
            .put("exported", java.time.Instant.now().toString())
            .put("recipes", JSONArray(recipes.map { toJson(it, photo, PHOTO_FULL) }))
        val keep = books.filter { !it.deleted && it.id in used }
        if (keep.isNotEmpty()) o.put("books", JSONArray(keep.map(BookJson::toJson)))
        return o.toString(2)
    }

    /** The cookbooks listed in an exported file (empty for files without any). */
    fun parseBooks(text: String): List<Book> =
        runCatching { JSONObject(text.trim()).optJSONArray("books") }.getOrNull().let(BookJson::list).filterNot { it.deleted }

    /** Reads a whole-box export, a single-card export, a bare list, or one recipe object. */
    fun parseImport(text: String): List<Recipe> = parseIncoming(text).map { it.recipe }

    /** Like [parseImport], keeping any photos that were in the file. */
    fun parseIncoming(text: String): List<Incoming> {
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
        val recipes = (0 until items.length()).mapNotNull { items.optJSONObject(it) }.map { incoming(it) }.filterNot { it.recipe.deleted }
        if (recipes.isEmpty()) throw IllegalArgumentException("No recipe cards found in this file.")
        return recipes
    }
}

/** A card arriving from outside (file, sync or a tap), with its photo's bytes if any came along. */
class Incoming(val recipe: Recipe, val photo: ByteArray? = null)

/**
 * Where card photos are kept. On the phone that's PhotoStore (files in app
 * storage); tests use a simple in-memory version.
 */
interface PhotoFiles {
    fun has(id: String): Boolean
    /** Saves photo bytes that arrived from elsewhere. Returns false if they weren't a usable picture. */
    fun save(id: String, bytes: ByteArray): Boolean
    fun delete(id: String)
    /** Full-size photo, for exports. */
    fun full(id: String): ByteArray?
    /** Small photo, for tapping phones and syncing. */
    fun small(id: String): ByteArray?
}

object NoPhotos : PhotoFiles {
    override fun has(id: String) = false
    override fun save(id: String, bytes: ByteArray) = false
    override fun delete(id: String) = Unit
    override fun full(id: String): ByteArray? = null
    override fun small(id: String): ByteArray? = null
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
