package com.branrulz.recipebox

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.data.SampleRecipes
import com.branrulz.recipebox.nfc.NfcStatus
import com.branrulz.recipebox.nfc.ReceiveState
import com.branrulz.recipebox.nfc.SendState
import com.branrulz.recipebox.ui.CardScreen
import com.branrulz.recipebox.ui.EditScreen
import com.branrulz.recipebox.ui.HomeScreen
import com.branrulz.recipebox.ui.ReceiveSheet
import com.branrulz.recipebox.ui.RecipeBoxTheme
import com.branrulz.recipebox.ui.SendSheet
import com.branrulz.recipebox.ui.woodDesk
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.branrulz.recipebox.ui.LocalLoadPhotosImmediately
import com.branrulz.recipebox.ui.LocalPhotoLoader
import com.android.resources.ScreenOrientation
import com.branrulz.recipebox.ui.MainTab
import com.branrulz.recipebox.ui.AppLook
import com.branrulz.recipebox.ui.AppTheme
import com.branrulz.recipebox.ui.CardFont
import com.branrulz.recipebox.ui.TextSize
import org.junit.Rule
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import org.junit.Test

/**
 * Renders each screen to an image (app/src/test/snapshots) so the look can be
 * checked without a phone. Record with: ./gradlew recordPaparazziDebug
 */
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_6,
        maxPercentDifference = 0.1,
    )

    private val pancakes = SampleRecipes.all[0]

    private fun snap(look: AppLook = AppLook(), content: @Composable () -> Unit) = paparazzi.snapshot {
        RecipeBoxTheme(look) { CompositionLocalProvider(LocalPhotoLoader provides { _, _ -> fakeDish }, LocalLoadPhotosImmediately provides true) { content() } }
    }

    private val fakeDish: ImageBitmap get() = TestPictures.dish

    private val withPhoto = SampleRecipes.all[0].copy(photoId = "photo-1")

    @Test fun home() = snap {
        HomeScreen(SampleRecipes.all, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {})
    }

    private val shelf = listOf(
        com.branrulz.recipebox.data.Book(id = "sample-book-favorites", name = "Family Favorites", color = com.branrulz.recipebox.data.BookColor.RED),
        com.branrulz.recipebox.data.Book(id = "b-grandma", name = "Grandma's Recipes", color = com.branrulz.recipebox.data.BookColor.GREEN),
        com.branrulz.recipebox.data.Book(id = "b-holiday", name = "Holiday Baking", color = com.branrulz.recipebox.data.BookColor.MUSTARD),
    )
    private val shelfCards = SampleRecipes.all.map { if (it.id == "sample-cookies") it.copy(bookIds = listOf("b-holiday", "b-grandma")) else it }

    private val christmas = AppLook(theme = AppTheme.CHRISTMAS)

    @Test fun christmasHome() = snap(christmas) {
        HomeScreen(shelfCards.mapIndexed { i, r -> if (i == 0) r.copy(photoId = "p") else r }, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf)
    }

    @Test fun christmasBooks() = snap(christmas) {
        HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.BOOKS)
    }

    @Test fun christmasCard() = snap(christmas) {
        CardScreen(withPhoto, onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
    }

    @Test fun typewriterCard() = snap(AppLook(font = CardFont.TYPEWRITER)) {
        CardScreen(SampleRecipes.all[1], onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
    }

    @Test fun easyToReadExtraLarge() = snap(AppLook(font = CardFont.EASY, size = TextSize.EXTRA_LARGE)) {
        HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf)
    }

    @Test fun settingsChristmas() = snap(christmas) {
        HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.SETTINGS, userName = "Grandma Jo", look = christmas)
    }

    private val newYears = AppLook(theme = AppTheme.NEW_YEARS)

    @Test fun newYearsHome() = snap(newYears) {
        HomeScreen(shelfCards.mapIndexed { i, r -> if (i == 0) r.copy(photoId = "p") else r }, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf)
    }

    @Test fun newYearsCard() = snap(newYears) {
        CardScreen(withPhoto, onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
    }

    @Test fun newYearsSettings() = snap(newYears) {
        HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.SETTINGS, userName = "Grandma Jo", look = newYears)
    }

    @Test fun bookshelf() = snap {
        HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.BOOKS)
    }

    @Test fun importTab() = snap {
        HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.IMPORT)
    }

    @Test fun settingsTab() = snap {
        HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.SETTINGS, userName = "Grandma Jo")
    }

    @Test fun sidewaysHome() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(orientation = ScreenOrientation.LANDSCAPE))
        snap { HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf) }
    }

    @Test fun bookOpen() = snap {
        HomeScreen(shelfCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialBook = "sample-book-favorites")
    }

    @Test fun editWithBooks() = snap {
        EditScreen(shelfCards[2], onSave = {}, onCancel = {}, books = shelf)
    }

    @Test fun homeWithPhotos() = snap {
        val cards = SampleRecipes.all.mapIndexed { i, r -> if (i != 2) r.copy(photoId = "p$i") else r }
        HomeScreen(cards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {})
    }

    @Test fun cardWithPhoto() = snap {
        CardScreen(withPhoto, onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
    }

    @Test fun editWithPhoto() = snap {
        EditScreen(withPhoto, onSave = {}, onCancel = {}, photos = object : com.branrulz.recipebox.ui.PhotoPicker {
            override fun pick(fromCamera: Boolean, onPicked: (String) -> Unit) = Unit
            override fun discard(photoId: String) = Unit
        })
    }

    @Test fun receivedWithPhoto() = snap {
        val r: Recipe = SampleRecipes.all[1].copy(passedFrom = listOf("Grandma Jo"))
        val jpeg = java.io.ByteArrayOutputStream().also { fakeDishBitmap().compress(Bitmap.CompressFormat.JPEG, 70, it) }.toByteArray()
        OnDesk { ReceiveSheet(ReceiveState.Got(r, jpeg), NfcStatus.READY, null, {}, {}, {}, {}, inDialog = false) }
    }

    private fun fakeDishBitmap(): Bitmap = fakeDish.asAndroidBitmap()

    @Test fun cardFront() = snap {
        CardScreen(pancakes, onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
    }

    @Test fun receivedCard_showsWhoItCameFrom() = snap {
        val passedAround = pancakes.copy(passedFrom = listOf("Grandma Jo", "Sam", "Alex"))
        CardScreen(passedAround, onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
    }

    @Test fun editCard() = snap { EditScreen(SampleRecipes.all[2], onSave = {}, onCancel = {}) }

    /** A photo of a cookbook page, as the text reader returns it, turned into a card to check. */
    @Test fun scannedDraft() = snap {
        val draft = com.branrulz.recipebox.scan.RecipeParser.parse(
            """
            BANANA BREAD
            Serves 8
            Total time: 1 hr 10 min
            Ingredients
            3 ripe bananas, mashed
            1/3 cup melted butter
            3/4 cup sugar
            1 egg, beaten
            1 1/2 cups all-purpose
            flour
            Directions
            1. Preheat the oven to 350°F and butter a
            4x8-inch loaf pan.
            2. Mix the butter into the mashed bananas.
            3. Stir in the sugar, egg and flour.
            4. Bake for 55 to 65 minutes.
            """.trimIndent(),
        )
        EditScreen(existing = null, draft = draft, onSave = {}, onCancel = {})
    }

    @Composable
    private fun OnDesk(content: @Composable () -> Unit) =
        Box(Modifier.fillMaxSize().woodDesk(), contentAlignment = Alignment.Center) { content() }

    @Test fun sendWaiting() = snap {
        OnDesk { SendSheet(pancakes, SendState.Waiting, NfcStatus.READY, onOpenNfcSettings = {}, onDone = {}, inDialog = false) }
    }

    @Test fun sendDone() = snap {
        OnDesk { SendSheet(pancakes, SendState.Sent, NfcStatus.READY, onOpenNfcSettings = {}, onDone = {}, inDialog = false) }
    }

    @Test fun receiveWaiting() = snap {
        OnDesk { ReceiveSheet(ReceiveState.Waiting, NfcStatus.READY, null, {}, {}, {}, {}, inDialog = false) }
    }

    @Test fun receiveGot() = snap {
        val r: Recipe = SampleRecipes.all[1].copy(passedFrom = listOf("Grandma Jo", "Sam"))
        OnDesk { ReceiveSheet(ReceiveState.Got(r, null), NfcStatus.READY, r, {}, {}, {}, {}, inDialog = false) }
    }

    @Test fun nfcOff() = snap {
        OnDesk { ReceiveSheet(ReceiveState.Waiting, NfcStatus.OFF, null, {}, {}, {}, {}, inDialog = false) }
    }

    // ---------- Modern theme ----------

    private val modern = AppLook().withTheme(AppTheme.MODERN).copy(dark = com.branrulz.recipebox.ui.DarkMode.LIGHT)
    private val modernDark = modern.copy(dark = com.branrulz.recipebox.ui.DarkMode.DARK)
    private val modernCards = shelfCards.mapIndexed { i, r ->
        when (i) {
            0 -> r.copy(photoId = "p")
            1 -> r.copy(passedFrom = listOf("Grandma Jo"))
            else -> r
        }
    }

    @Test fun modernHome() = snap(modern) {
        HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, userName = "Grandma Jo", look = modern)
    }

    /** Meal tabs turned off in Settings: no Breakfast / Lunch / Dinner row under search. */
    @Test fun modernHomeNoMeals() = snap(modern.copy(showMeals = false)) {
        HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, userName = "Grandma Jo", look = modern.copy(showMeals = false))
    }

    @Test fun homeNoMeals() = snap(AppLook(showMeals = false)) {
        HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, userName = "Grandma Jo", look = AppLook(showMeals = false))
    }

    @Test fun modernHomeDark() = snap(modernDark) {
        HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, userName = "Grandma Jo", look = modernDark)
    }

    @Test fun modernCard() = snap(modern) {
        CardScreen(withPhoto.copy(passedFrom = listOf("Grandma Jo", "Sam")), onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {}, bookNames = listOf("Family Favorites"))
    }

    @Test fun modernCardDarkNoPhoto() = snap(modernDark) {
        CardScreen(SampleRecipes.all[1], onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
    }

    @Test fun modernBooks() = snap(modern) {
        HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.BOOKS, look = modern)
    }

    @Test fun modernImport() = snap(modern) {
        HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.IMPORT, look = modern)
    }



    @Test fun modernSettings() = snap(modern) {
        HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.SETTINGS, userName = "Grandma Jo", look = modern)
    }

    @Test fun modernSettingsDark() = snap(modernDark) {
        HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = MainTab.SETTINGS, userName = "Grandma Jo", look = modernDark)
    }

    @Test fun modernEdit() = snap(modern) {
        EditScreen(shelfCards[2], onSave = {}, onCancel = {}, books = shelf)
    }

    @Test fun modernSideways() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(orientation = ScreenOrientation.LANDSCAPE))
        snap(modern) { HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, look = modern) }
    }

    @Test fun modernReceive() = snap(modern) {
        val r: Recipe = SampleRecipes.all[1].copy(passedFrom = listOf("Grandma Jo", "Sam"))
        OnDesk { ReceiveSheet(ReceiveState.Got(r, null), NfcStatus.READY, null, {}, {}, {}, {}, inDialog = false) }
    }

    // ---------- Welcome tour and What's new ----------

    @Test fun tourWelcome() = snap { com.branrulz.recipebox.ui.WelcomeTour(AppLook(), {}, "", { _, _ -> }) }

    @Test fun tourWelcomeModern() = snap(modern) { com.branrulz.recipebox.ui.WelcomeTour(modern, {}, "", { _, _ -> }) }

    @Test fun tourStyle() = snap { com.branrulz.recipebox.ui.WelcomeTour(AppLook(), {}, "", { _, _ -> }, startAt = 2) }

    @Test fun tourStyleModernDark() = snap(modernDark) { com.branrulz.recipebox.ui.WelcomeTour(modernDark, {}, "", { _, _ -> }, startAt = 2) }

    @Test fun tourNameModern() = snap(modern) { com.branrulz.recipebox.ui.WelcomeTour(modern, {}, "", { _, _ -> }, startAt = 1) }

    @Test fun tourStyleReplay() = snap { com.branrulz.recipebox.ui.WelcomeTour(AppLook(), {}, "Sam", { _, _ -> }, required = false, startAt = 2) }

    /** The walkthrough's first tip (trading), over the Import screen. */
    private fun highlight(look: AppLook, tab: MainTab, step: Int) = snap(look) {
        val targets = com.branrulz.recipebox.ui.HighlightTargets()
        CompositionLocalProvider(com.branrulz.recipebox.ui.LocalHighlights provides targets) {
            HomeScreen(modernCards, onOpen = {}, onNew = {}, onExportAll = {}, onImport = {}, books = shelf, look = look, initialTab = tab)
        }
        com.branrulz.recipebox.ui.HighlightOverlay(targets, onShowTab = {}, onDone = {}, startAt = step)
    }

    /** The first tip: a card is open and Send is lit up in gold. */
    private fun highlightSend(look: AppLook) = snap(look) {
        val targets = com.branrulz.recipebox.ui.HighlightTargets()
        CompositionLocalProvider(com.branrulz.recipebox.ui.LocalHighlights provides targets) {
            CardScreen(modernCards[0], onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
        }
        com.branrulz.recipebox.ui.HighlightOverlay(targets, onShowTab = {}, onDone = {}, startAt = 0)
    }

    @Test fun highlightTrade() = highlightSend(AppLook())

    @Test fun highlightTradeModern() = highlightSend(modern)

    @Test fun highlightPhotoModernDark() = highlight(modernDark, MainTab.IMPORT, 2)

    @Test fun highlightSearchModern() = highlight(modern, MainTab.HOME, 3)

    @Test fun whatsNew() = snap {
        OnDesk { com.branrulz.recipebox.ui.WhatsNewCard(com.branrulz.recipebox.data.WhatsNew.since(1, 5), onDismiss = {}, onTryModern = {}) }
    }

    @Test fun whatsNewModern() = snap(modern) {
        OnDesk { androidx.compose.foundation.layout.Box(Modifier.padding(24.dp)) { com.branrulz.recipebox.ui.WhatsNewCard(com.branrulz.recipebox.data.WhatsNew.since(0, 2), onDismiss = {}) } }
    }
}
