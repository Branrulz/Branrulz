package com.branrulz.recipebox

import com.branrulz.recipebox.data.Incoming
import com.branrulz.recipebox.data.PhotoFiles
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.RecipeJson
import com.branrulz.recipebox.data.RecipeRepository
import com.branrulz.recipebox.nfc.TradeCodec
import com.branrulz.recipebox.nfc.TradeProtocol
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files
import kotlin.random.Random

/** Card photos: kept, cleaned up, and carried along with files, sync and taps. */
class PhotoTest {

    /** Stands in for PhotoStore: "small" is the first half of the bytes, so the two are told apart. */
    class MemoryPhotos : PhotoFiles {
        val files = mutableMapOf<String, ByteArray>()
        var saves = 0
        override fun has(id: String) = id in files
        override fun save(id: String, bytes: ByteArray): Boolean { saves++; files[id] = bytes; return true }
        override fun delete(id: String) { files.remove(id) }
        override fun full(id: String) = files[id]
        override fun small(id: String) = files[id]?.let { it.copyOf(it.size / 2) }
    }

    private fun repo(photos: PhotoFiles) = RecipeRepository(File(Files.createTempDirectory("box").toFile(), "recipes.json"), photos)

    /** A JPEG-sized lump of random bytes (photos don't compress, so random is realistic for size tests). */
    private fun fakePhoto(size: Int) = Random(size).nextBytes(size)

    @Test fun changingOrRemovingAPhotoCleansUpTheOldOne() {
        val photos = MemoryPhotos()
        val repo = repo(photos)
        photos.files["p1"] = fakePhoto(100)
        val card = repo.get("sample-chili")!!.copy(photoId = "p1")
        repo.upsert(card)
        photos.files["p2"] = fakePhoto(100)
        repo.upsert(card.copy(photoId = "p2"))
        assertFalse("replaced photo is deleted", photos.has("p1"))
        repo.delete(card.id)
        assertFalse("deleting the card deletes its photo", photos.has("p2"))
    }

    @Test fun photosArriveWithSyncedCardsAndAreNotDownloadedTwice() {
        val photos = MemoryPhotos()
        val repo = repo(photos)
        val fromFridge = Recipe(title = "Soup", photoId = "abc", updated = 10)
        repo.applyRemote(listOf(Incoming(fromFridge, fakePhoto(50))))
        assertTrue(photos.has("abc"))
        assertEquals("abc", repo.get(fromFridge.id)!!.photoId)

        val savesBefore = photos.saves
        repo.applyRemote(listOf(Incoming(fromFridge.copy(title = "Soup!", updated = 20), fakePhoto(50))))
        assertEquals("same photo isn't saved again", savesBefore, photos.saves)

        val noBytes = Recipe(title = "Stew", photoId = "missing", updated = 10)
        repo.applyRemote(listOf(Incoming(noBytes)))
        assertNull("a photo that didn't come along isn't left dangling", repo.get(noBytes.id)!!.photoId)
    }

    @Test fun exportKeepsFullPhotosAndImportBringsThemBack() {
        val photosA = MemoryPhotos()
        val a = repo(photosA)
        val full = fakePhoto(5000)
        photosA.files["pic"] = full
        a.upsert(a.get("sample-pancakes")!!.copy(photoId = "pic"))
        val file = RecipeJson.exportBox(a.recipes.value, photosA::full)

        val photosB = MemoryPhotos()
        val b = repo(photosB)
        b.import(RecipeJson.parseIncoming(file))
        assertEquals("pic", b.get("sample-pancakes")!!.photoId)
        assertArrayEquals("full-size photo restored", full, photosB.full("pic"))
        // The app's own save file keeps only the id, never the photo bytes.
        assertFalse(RecipeJson.toJson(a.get("sample-pancakes")!!).has(RecipeJson.PHOTO_FULL))
    }

    @Test fun aReceivedCardGetsItsOwnCopyOfThePhoto() {
        val photos = MemoryPhotos()
        val repo = repo(photos)
        val saved = repo.addReceived(Incoming(Recipe(title = "Gift Cake", photoId = "senders-id"), fakePhoto(80)))
        assertNotNull(saved.photoId)
        assertNotEquals("senders-id", saved.photoId)
        assertTrue(photos.has(saved.photoId!!))
    }

    @Test fun aSmallPhotoTravelsByTapAndStillFits() {
        val card = Recipe(title = "Lasagna", ingredients = (1..20).map { "Ingredient $it" }, steps = (1..12).map { "Step $it, explained at some length." })
        val small = fakePhoto(30_000) // a little bigger than a typical 360 px photo
        val payload = TradeCodec.encode(card, "Sam", small)
        assertTrue("fits in one tap", payload.size <= TradeProtocol.MAX_PAYLOAD)

        val sender = TradeProtocol.Sender(payload)
        var exchanges = 0
        val got = TradeCodec.decodeWithPhoto(TradeProtocol.receive({ exchanges++; sender.process(it) }))
        assertEquals("Lasagna", got.recipe.title)
        assertArrayEquals(small, got.photo)
        assertTrue("about 2–4 seconds of holding the phones together, not 20+", exchanges < 220)

        val noPhoto = TradeCodec.decodeWithPhoto(TradeCodec.encode(card, "Sam"))
        assertNull(noPhoto.photo)
    }
}
