package com.branrulz.recipebox

import com.branrulz.recipebox.data.BookColor
import com.branrulz.recipebox.data.CardFilter
import com.branrulz.recipebox.data.Incoming
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.RecipeJson
import com.branrulz.recipebox.data.RecipeRepository
import com.branrulz.recipebox.data.SampleRecipes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.nio.file.Files

/** Cookbooks: collections of cards. */
class BookTest {

    private fun newDir() = Files.createTempDirectory("box").toFile()

    @Test fun aNewRecipeBoxStartsWithOneExampleBook() {
        val repo = RecipeRepository(File(newDir(), "recipes.json"))
        assertEquals(listOf("Family Favorites"), repo.books.value.map { it.name })
        assertEquals(2, repo.bookCounts()["sample-book-favorites"])
    }

    @Test fun peopleUpgradingFromAnOlderVersionDontGetTheExampleBook() {
        val dir = newDir()
        File(dir, "recipes.json").writeText("[]")
        assertTrue(RecipeRepository(File(dir, "recipes.json")).books.value.isEmpty())
    }

    @Test fun cardsCanBeInSeveralBooksAndDeletingABookKeepsTheCards() {
        val dir = newDir()
        val repo = RecipeRepository(File(dir, "recipes.json"))
        val holidays = repo.addBook("  Holidays  ", BookColor.GREEN)
        assertEquals("Holidays", holidays.name)
        val cookies = repo.get("sample-cookies")!!
        repo.upsert(cookies.copy(bookIds = listOf(holidays.id, "sample-book-favorites")))
        assertEquals(1, repo.bookCounts()[holidays.id])
        assertEquals(3, repo.bookCounts()["sample-book-favorites"])

        repo.updateBook(holidays.copy(name = "Holiday Baking", color = BookColor.MUSTARD))
        val reopened = RecipeRepository(File(dir, "recipes.json"))
        assertEquals("books are saved", listOf("Family Favorites", "Holiday Baking"), reopened.books.value.map { it.name })
        assertEquals(BookColor.MUSTARD, reopened.book(holidays.id)!!.color)

        reopened.deleteBook(holidays.id)
        assertNull(reopened.book(holidays.id))
        val stillHere = reopened.get("sample-cookies")!!
        assertEquals("card stays, just not in that book", listOf("sample-book-favorites"), stillHere.bookIds)
    }

    @Test fun searchAndCategoriesWorkInsideABook() {
        val cards = SampleRecipes.all
        val inFavorites = CardFilter.apply(cards, "sample-book-favorites", null, "")
        assertEquals(listOf("Buttermilk Pancakes", "Weeknight Chili"), inFavorites.map { it.title })
        assertEquals(listOf("Buttermilk Pancakes"), CardFilter.apply(cards, "sample-book-favorites", null, "flour").map { it.title })
        assertTrue("cookies have flour but aren't in the book", CardFilter.apply(cards, "sample-book-favorites", null, "chocolate").isEmpty())
        assertEquals(listOf("Weeknight Chili"), CardFilter.apply(cards, "sample-book-favorites", "Dinner", "").map { it.title })
        assertEquals("all cards when no book is open", 3, CardFilter.apply(cards, null, null, "").size)
    }

    @Test fun lunchAndSidesAreAlwaysThereInMealtimeOrder() {
        val cards = SampleRecipes.all + Recipe(title = "Pickles", category = "canning") + Recipe(title = "Slaw", category = "sides")
        assertEquals(listOf("Breakfast", "Lunch", "Dinner", "Sides", "Dessert", "canning"), com.branrulz.recipebox.data.Categories.forDesk(cards))
        assertEquals("a card typed as 'sides' shows under Sides", listOf("Slaw"), CardFilter.apply(cards, null, "Sides", "").map { it.title })
        assertTrue("an empty category just shows nothing", CardFilter.apply(SampleRecipes.all, null, "Lunch", "").isEmpty())
    }

    @Test fun exportsKeepTheBooksTheirCardsAreIn() {
        val a = RecipeRepository(File(newDir(), "recipes.json"))
        val empty = a.addBook("Empty Book", BookColor.BLUE)
        val file = RecipeJson.exportBox(a.recipes.value, null, a.books.value)
        val books = RecipeJson.parseBooks(file)
        assertEquals("only books that have cards in the file", listOf("Family Favorites"), books.map { it.name })
        assertFalse(books.any { it.id == empty.id })

        val bDir = newDir()
        File(bDir, "recipes.json").writeText("[]")
        val b = RecipeRepository(File(bDir, "recipes.json"))
        b.importBooks(books)
        b.import(RecipeJson.parseIncoming(file))
        assertEquals(2, b.bookCounts()["sample-book-favorites"])
        assertEquals("a file without books still imports", emptyList<Any>(), RecipeJson.parseBooks("""[{"title":"x"}]"""))
    }

    @Test fun aCardReceivedByTapStartsInNoneOfYourBooks() {
        val repo = RecipeRepository(File(newDir(), "recipes.json"))
        val got = repo.addReceived(Incoming(Recipe(title = "Gift", bookIds = listOf("their-book"))))
        assertTrue(got.bookIds.isEmpty())
    }
}
