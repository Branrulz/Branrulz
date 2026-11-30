package com.branrulz.recipebox

import com.branrulz.recipebox.data.Incoming
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.RecipeJson
import com.branrulz.recipebox.data.RecipeRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** The parts of syncing that live in the recipe box itself. */
class SyncRepositoryTest {

    private fun newRepo(): RecipeRepository = RecipeRepository(File(Files.createTempDirectory("box").toFile(), "recipes.json"))

    @Test fun deletingKeepsAMarkerForSyncButHidesTheCard() {
        val repo = newRepo()
        val id = repo.recipes.value.first().id
        repo.delete(id)
        assertNull(repo.get(id))
        assertTrue(repo.recipes.value.none { it.id == id })
        val marker = repo.changedSince(0).single { it.id == id }
        assertTrue(marker.deleted)
        val json = RecipeJson.toJson(marker)
        assertEquals(setOf("id", "deleted", "updated"), json.keys().asSequence().toSet())
        assertEquals(true, json.getBoolean("deleted"))
    }

    @Test fun newestEditWinsWhenCardsArriveFromTheFridge() {
        val repo = newRepo()
        val mine = repo.recipes.value.first()
        assertEquals(0, repo.applyRemote(listOf(Incoming(mine.copy(title = "Older fridge edit", updated = mine.updated - 1000)))))
        assertEquals(mine.title, repo.get(mine.id)!!.title)
        assertEquals(1, repo.applyRemote(listOf(Incoming(mine.copy(title = "Newer fridge edit", updated = mine.updated + 1000)))))
        assertEquals("Newer fridge edit", repo.get(mine.id)!!.title)

        val fromFridge = Recipe(title = "Fridge Soup", updated = 5)
        repo.applyRemote(listOf(Incoming(fromFridge)))
        assertEquals("Fridge Soup", repo.get(fromFridge.id)!!.title)
        repo.applyRemote(listOf(Incoming(Recipe.deletedMarker(fromFridge.id))))
        assertNull("deleted on the fridge, gone here", repo.get(fromFridge.id))
    }

    @Test fun deletionsSurviveARestartAndStayOutOfExports() {
        val dir = Files.createTempDirectory("box").toFile()
        val repo = RecipeRepository(File(dir, "recipes.json"))
        val id = repo.recipes.value.first().id
        repo.delete(id)
        val reopened = RecipeRepository(File(dir, "recipes.json"))
        assertNull(reopened.get(id))
        assertTrue(reopened.changedSince(0).any { it.id == id && it.deleted })
        assertTrue(RecipeJson.parseImport("""[{"id":"x","deleted":true,"updated":1},{"id":"y","title":"Real"}]""").map { it.id } == listOf("y"))
    }
}
