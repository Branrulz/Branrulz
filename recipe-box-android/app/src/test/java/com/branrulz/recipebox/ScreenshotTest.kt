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
import org.junit.Rule
import org.junit.Test

/**
 * Renders each screen to an image (app/src/test/snapshots) so the look can be
 * checked without a phone. Record with: ./gradlew recordPaparazziDebug
 */
class ScreenshotTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, maxPercentDifference = 0.1)

    private val pancakes = SampleRecipes.all[0]

    private fun snap(content: @Composable () -> Unit) = paparazzi.snapshot { RecipeBoxTheme { content() } }

    @Test fun home() = snap {
        HomeScreen(SampleRecipes.all, onOpen = {}, onNew = {}, onReceive = {}, onExportAll = {}, onImport = {})
    }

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
        OnDesk { ReceiveSheet(ReceiveState.Got(r), NfcStatus.READY, r, {}, {}, {}, {}, inDialog = false) }
    }

    @Test fun nfcOff() = snap {
        OnDesk { ReceiveSheet(ReceiveState.Waiting, NfcStatus.OFF, null, {}, {}, {}, {}, inDialog = false) }
    }
}
