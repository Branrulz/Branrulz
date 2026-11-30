package com.branrulz.recipebox

import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.RecipeRepository
import com.branrulz.recipebox.sync.SyncClient
import com.branrulz.recipebox.sync.SyncEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/**
 * Syncs against a real running sync service. Skipped unless SYNC_TEST_URL is set:
 *   (cd sync-server && npm run dev)  then  SYNC_TEST_URL=http://localhost:8787 ./gradlew testDebugUnitTest
 * With SYNC_TEST_CODE (a code shown on the fridge) it links to that fridge instead of a test box.
 */
class SyncIntegrationTest {

    private val url: String? = System.getenv("SYNC_TEST_URL")

    private class MemoryState : SyncEngine.State {
        override var pushedAt = 0L
        override var cursor = 0L
    }

    private fun phone(token: String, photos: PhotoTest.MemoryPhotos = PhotoTest.MemoryPhotos()) = Triple(
        RecipeRepository(File(Files.createTempDirectory("phone").toFile(), "recipes.json"), photos),
        SyncClient(url!!, token),
        MemoryState(),
    )

    @Test fun twoPhonesShareOneKitchenBox() {
        assumeTrue("SYNC_TEST_URL not set", url != null && System.getenv("SYNC_TEST_CODE") == null)
        // One "phone" plays the fridge's part and makes the box; the other joins with a code.
        val tokenA = SyncClient(url!!).createBox()
        val code = SyncClient(url, tokenA).pairCode()
        val tokenB = SyncClient(url).pair(code)

        val photosA = PhotoTest.MemoryPhotos()
        val photosB = PhotoTest.MemoryPhotos()
        val (repoA, clientA, stateA) = phone(tokenA, photosA)
        val (repoB, clientB, stateB) = phone(tokenB, photosB)
        photosA.files["lasagna-photo"] = kotlin.random.Random(7).nextBytes(40_000)
        repoA.upsert(Recipe(title = "Phone A Lasagna", ingredients = listOf("noodles"), photoId = "lasagna-photo"))
        SyncEngine(repoA, clientA, stateA).sync()
        SyncEngine(repoB, clientB, stateB).sync()
        val lasagnaOnB = repoB.recipes.value.single { it.title == "Phone A Lasagna" }
        assertEquals("the photo came along", "lasagna-photo", lasagnaOnB.photoId)
        assertTrue("as the small version", photosB.files["lasagna-photo"]!!.contentEquals(photosA.small("lasagna-photo")))

        val chili = repoB.get("sample-chili")!!
        repoB.upsert(chili.copy(title = "Spicy Chili", updated = System.currentTimeMillis() + 10))
        repoB.delete("sample-cookies")
        SyncEngine(repoB, clientB, stateB).sync()
        val result = SyncEngine(repoA, clientA, stateA).sync()
        assertEquals("Spicy Chili", repoA.get("sample-chili")!!.title)
        assertNull(repoA.get("sample-cookies"))
        assertTrue(result.received >= 2)
    }

    /** Used by the end-to-end check with the fridge app: links to the code it showed. */
    @Test fun linkToFridgeWithItsCode() {
        val code = System.getenv("SYNC_TEST_CODE")
        assumeTrue("SYNC_TEST_URL / SYNC_TEST_CODE not set", url != null && code != null)
        val token = SyncClient(url!!).pair(code!!)
        val (repo, client, state) = phone(token)
        repo.upsert(Recipe(title = "Phone Lasagna", category = "Dinner", ingredients = listOf("noodles", "sauce"), steps = listOf("Layer.", "Bake 45 minutes."), passedFrom = listOf("Grandma Jo")))
        SyncEngine(repo, client, state).sync()
        assertTrue("card written on the fridge reached the phone", repo.recipes.value.any { it.title == "Fridge Note Soup" })

        repo.upsert(repo.get("sample-chili")!!.copy(title = "Phone-Edited Chili", updated = System.currentTimeMillis() + 10))
        repo.delete("sample-cookies")
        SyncEngine(repo, client, state).sync()
    }
}
