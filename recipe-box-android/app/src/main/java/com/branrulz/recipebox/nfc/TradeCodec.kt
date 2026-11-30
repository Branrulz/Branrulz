package com.branrulz.recipebox.nfc

import com.branrulz.recipebox.data.CardColor
import com.branrulz.recipebox.data.Provenance
import com.branrulz.recipebox.data.Recipe
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import java.util.zip.Inflater

/**
 * Packs a recipe into as few bytes as possible so the tap is quick.
 * Uses the same short keys and raw-deflate compression as the web version's
 * QR codes.
 */
object TradeCodec {

    /** [sender] is added to the end of the card's "passed along" chain. */
    fun encode(r: Recipe, sender: String): ByteArray {
        val json = JSONObject()
            .put("t", r.title)
            .put("c", r.category)
            .put("s", r.servings)
            .put("m", r.time)
            .put("o", r.color.key)
            .put("i", JSONArray(r.ingredients))
            .put("d", JSONArray(r.steps))
            .put("n", r.notes)
            .put("f", JSONArray(Provenance.withSender(r.passedFrom, sender)))
            .toString()
        return deflate(json.toByteArray(Charsets.UTF_8))
    }

    fun decode(bytes: ByteArray): Recipe {
        val o = try {
            JSONObject(String(inflate(bytes), Charsets.UTF_8))
        } catch (e: Exception) {
            throw TradeProtocol.TradeException("Couldn't read the recipe that was sent.")
        }
        val title = o.optString("t").trim()
        if (title.isEmpty()) throw TradeProtocol.TradeException("Couldn't read the recipe that was sent.")
        fun list(key: String): List<String> {
            val a = o.optJSONArray(key) ?: return emptyList()
            return (0 until a.length()).map { a.optString(it).trim() }.filter { it.isNotEmpty() }
        }
        return Recipe(
            title = title,
            category = o.optString("c").trim(),
            servings = o.optString("s").trim(),
            time = o.optString("m").trim(),
            color = CardColor.fromKey(o.optString("o")),
            ingredients = list("i"),
            steps = list("d"),
            notes = o.optString("n").trim(),
            passedFrom = Provenance.clean(list("f")),
        )
    }

    private fun deflate(input: ByteArray): ByteArray {
        val d = Deflater(Deflater.BEST_COMPRESSION, /* nowrap = raw deflate */ true)
        d.setInput(input)
        d.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return out.toByteArray()
    }

    private fun inflate(input: ByteArray): ByteArray {
        val inf = Inflater(true)
        // Raw-deflate streams need one extra dummy byte at the end for java.util.zip.
        inf.setInput(input + byteArrayOf(0))
        val out = ByteArrayOutputStream()
        val buf = ByteArray(1024)
        while (!inf.finished()) {
            val n = inf.inflate(buf)
            if (n == 0 && (inf.needsInput() || inf.needsDictionary())) break
            out.write(buf, 0, n)
            if (out.size() > 1_000_000) throw IllegalStateException("too large")
        }
        inf.end()
        return out.toByteArray()
    }
}
