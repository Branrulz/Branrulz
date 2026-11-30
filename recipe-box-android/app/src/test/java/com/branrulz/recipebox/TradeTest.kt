package com.branrulz.recipebox

import com.branrulz.recipebox.data.CardColor
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.RecipeJson
import com.branrulz.recipebox.data.SampleRecipes
import com.branrulz.recipebox.nfc.TradeCodec
import com.branrulz.recipebox.nfc.TradeProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** Runs the whole tap exchange with the two phones wired straight together. */
class TradeTest {

    private val bigRecipe = Recipe(
        title = "Grandma's Big Holiday Feast — ünïcödé ✓",
        category = "Holiday",
        servings = "12",
        time = "4 hours",
        color = CardColor.GREEN,
        ingredients = (1..60).map { "Ingredient number $it with a fairly long description, chopped" },
        steps = (1..40).map { "Step $it: do the thing carefully and then wait a while before continuing." },
        notes = "Make ahead the night before.",
    )

    private fun sameContent(a: Recipe, b: Recipe) {
        assertEquals(a.title, b.title)
        assertEquals(a.category, b.category)
        assertEquals(a.servings, b.servings)
        assertEquals(a.time, b.time)
        assertEquals(a.color, b.color)
        assertEquals(a.ingredients, b.ingredients)
        assertEquals(a.steps, b.steps)
        assertEquals(a.notes, b.notes)
    }

    @Test fun codecRoundTrip() {
        (SampleRecipes.all + bigRecipe).forEach { sameContent(it, TradeCodec.decode(TradeCodec.encode(it, "Sam"))) }
    }

    @Test fun fullTapExchange_smallAndMultiChunk() {
        for (recipe in listOf(SampleRecipes.all[0], bigRecipe)) {
            val payload = TradeCodec.encode(recipe, "Sam")
            var done = false
            val sender = TradeProtocol.Sender(payload, onDone = { done = true })
            val apduSizes = mutableListOf<Int>()
            val received = TradeProtocol.receive({ cmd -> sender.process(cmd).also { apduSizes += it.size } })
            assertArrayEquals(payload, received)
            assertTrue("sender should hear DONE", done)
            assertTrue("every response must fit a short APDU", apduSizes.all { it <= 258 })
            sameContent(recipe, TradeCodec.decode(received))
        }
        assertTrue("big recipe should need several pieces", TradeCodec.encode(bigRecipe, "Sam").size > TradeProtocol.CHUNK_SIZE)
    }

    @Test fun receiverExplainsWhenOtherPhoneIsNotSending() {
        val e = assertThrows(TradeProtocol.TradeException::class.java) {
            TradeProtocol.receive({ TradeProtocol.SW_NOT_READY })
        }
        assertTrue(e.message!!.contains("Send"))
    }

    @Test fun corruptedTransferIsRejected() {
        val sender = TradeProtocol.Sender(TradeCodec.encode(bigRecipe, "Sam"))
        var reads = 0
        assertThrows(TradeProtocol.TradeException::class.java) {
            TradeProtocol.receive({ cmd ->
                val resp = sender.process(cmd)
                if (cmd[1] == 0xB0.toByte() && reads++ == 1) resp.also { it[3] = (it[3] + 1).toByte() } else resp
            })
        }
    }

    @Test fun senderRejectsOtherAppsAndBadCommands() {
        val sender = TradeProtocol.Sender(byteArrayOf(1, 2, 3))
        val otherSelect = byteArrayOf(0x00, 0xA4.toByte(), 0x04, 0x00, 0x07, 0xA0.toByte(), 0, 0, 0, 0x03, 0x10, 0x10, 0x00)
        assertArrayEquals(TradeProtocol.SW_UNKNOWN_COMMAND, sender.process(otherSelect))
        assertArrayEquals(TradeProtocol.SW_WRONG_PARAMS, sender.process(TradeProtocol.readCommand(5)))
    }

    /** Passes one card Jo → Sam → Alex → Kim by "tapping", like it would go around in real life. */
    @Test fun cardRemembersEveryoneItWasPassedThrough() {
        fun tap(card: Recipe, sender: String): Recipe {
            val s = TradeProtocol.Sender(TradeCodec.encode(card, sender))
            return TradeCodec.decode(TradeProtocol.receive({ s.process(it) }))
        }
        val written = SampleRecipes.all[1]
        assertEquals(null, written.fromLine)

        val samHas = tap(written, "Grandma Jo")
        assertEquals(listOf("Grandma Jo"), samHas.passedFrom)
        assertEquals("From Grandma Jo", samHas.fromLine)

        val alexHas = tap(samHas, "Sam")
        assertEquals("From Grandma Jo · passed along by Sam", alexHas.fromLine)

        val kimHas = tap(alexHas, "Alex")
        assertEquals(listOf("Grandma Jo", "Sam", "Alex"), kimHas.passedFrom)
        assertEquals("From Grandma Jo · passed along by Sam → Alex", kimHas.fromLine)

        // Sending the same card twice doesn't add your name twice.
        assertEquals(listOf("Grandma Jo", "Sam", "Alex"), tap(kimHas.copy(passedFrom = listOf("Grandma Jo", "Sam", "Alex")), "alex").passedFrom)

        // The chain survives export/import and saving.
        assertEquals(kimHas.passedFrom, RecipeJson.parseImport(RecipeJson.exportBox(listOf(kimHas))).single().passedFrom)
    }

    @Test fun longChainsStayShortOnTheCard() {
        val r = SampleRecipes.all[0].copy(passedFrom = listOf("Jo", "A", "B", "C", "D", "E"))
        assertEquals("From Jo · passed along by … → C → D → E", r.fromLine)
        assertEquals(null, r.copy(passedFrom = listOf("  ", "")).fromLine)
    }

    @Test fun webExportFormatImports() {
        val web = """{"app":"recipe-cards","version":1,"recipes":[{"id":"abc","title":"Soup","category":"Lunch",
            "ingredients":"water\nsalt\n","steps":["boil"],"color":"blue"}]}"""
        val r = RecipeJson.parseImport(web).single()
        assertEquals("abc", r.id)
        assertEquals(listOf("water", "salt"), r.ingredients)
        assertEquals(CardColor.BLUE, r.color)
        val again = RecipeJson.parseImport(RecipeJson.exportBox(listOf(r))).single()
        assertEquals(r, again)
    }
}
