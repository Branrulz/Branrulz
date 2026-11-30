package com.branrulz.recipebox.sync

import com.branrulz.recipebox.data.Incoming
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.RecipeJson
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/**
 * Talks to the Recipe Box sync service (sync-server/). Plain HttpURLConnection
 * and org.json, so it needs no extra libraries and is unit-testable on a computer.
 * Every call blocks: run it on a background thread.
 */
class SyncClient(baseUrl: String, private val token: String? = null) {

    companion object {
        const val MAX_PHOTO_BYTES = 40_000
    }

    private val base = baseUrl.trim().trimEnd('/')

    class SyncException(message: String, val status: Int = 0) : Exception(message)

    class Page(val recipes: List<Incoming>, val cursor: Long, val more: Boolean)

    /** Joins the kitchen box shown on the fridge. Returns this phone's token. */
    fun pair(code: String): String =
        call("POST", "/v1/pair", JSONObject().put("code", code)).getString("token")

    /** Creates a new kitchen box (the fridge normally does this). Returns its token. */
    fun createBox(): String = call("POST", "/v1/boxes", null).getString("token")

    /** Asks for a pairing code another device can use to join this box. */
    fun pairCode(): String = call("POST", "/v1/pair-codes", null).getString("code")

    /**
     * Sends cards edited on this phone, each with its small photo ([photo] looks
     * it up). Returns the service's latest revision.
     */
    fun push(recipes: List<Recipe>, photo: (String) -> ByteArray? = { null }): Long {
        // The service takes up to 64 KB per card; a small photo is far under that, but never risk the whole batch.
        val smallEnough: (String) -> ByteArray? = { id -> photo(id)?.takeIf { it.size <= MAX_PHOTO_BYTES } }
        val body = JSONObject().put("recipes", JSONArray(recipes.map { RecipeJson.toJson(it, smallEnough, RecipeJson.PHOTO_SMALL) }))
        return call("POST", "/v1/changes", body).optLong("cursor")
    }

    /** Fetches cards changed on other devices since [since]. */
    fun pull(since: Long): Page {
        val o = call("GET", "/v1/changes?since=$since", null)
        val arr = o.optJSONArray("recipes") ?: JSONArray()
        val recipes = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }.map { RecipeJson.incoming(it) }
        return Page(recipes, o.optLong("cursor", since), o.optBoolean("more"))
    }

    private fun call(method: String, path: String, body: JSONObject?): JSONObject {
        if (base.isEmpty()) throw SyncException("Syncing isn't set up: no sync service address.")
        val conn = try {
            URL(base + path).openConnection() as HttpURLConnection
        } catch (e: Exception) {
            throw SyncException("The sync service address doesn't look right.")
        }
        try {
            conn.requestMethod = method
            conn.connectTimeout = 10_000
            conn.readTimeout = 20_000
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "application/json")
            token?.let { conn.setRequestProperty("Authorization", "Bearer $it") }
            if (body != null) {
                conn.doOutput = true
                conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
            }
            val status = conn.responseCode
            val stream = if (status in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.use { it.readBytes().toString(Charsets.UTF_8) }.orEmpty()
            val json = runCatching { JSONObject(text.ifBlank { "{}" }) }.getOrElse { JSONObject() }
            if (status !in 200..299) throw SyncException(json.optString("error").ifBlank { "The sync service had a problem ($status)." }, status)
            return json
        } catch (e: IOException) {
            throw SyncException("Can't reach the sync service. Check the internet connection.")
        } finally {
            conn.disconnect()
        }
    }
}
