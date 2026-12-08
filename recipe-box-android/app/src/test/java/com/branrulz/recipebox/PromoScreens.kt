package com.branrulz.recipebox

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.nfc.NfcStatus
import com.branrulz.recipebox.nfc.ReceiveState
import com.branrulz.recipebox.nfc.SendState
import com.branrulz.recipebox.ui.CardScreen
import com.branrulz.recipebox.ui.EditScreen
import com.branrulz.recipebox.ui.ReceiveSheet
import com.branrulz.recipebox.ui.SendSheet
import com.branrulz.recipebox.ui.RecipeBoxTheme
import com.branrulz.recipebox.ui.woodDesk
import org.junit.Rule
import org.junit.Test

/**
 * Real app screens for the 30-second commercial (play-store/promo-video.md), showing
 * the same "Grandma Jo's Biscuits" card the AI stills show. They run with the other
 * screenshot tests, so a UI change that alters them shows up in verifyPaparazziDebug.
 * Re-record just these with
 *   ./gradlew recordPaparazziDebug --tests "com.branrulz.recipebox.PromoScreens"
 */
class PromoScreens {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_6, maxPercentDifference = 0.1)

    private val cardText = """
        GRANDMA JO'S BISCUITS
        Serves 8
        Total time: 25 min
        Ingredients
        2 cups flour
        1 egg
        1 cup buttermilk
        4 Tbsp cold butter
        Directions
        1. Heat the oven to 450°F.
        2. Cut the butter into the flour.
        3. Stir in the egg and buttermilk.
        4. Bake for 12 minutes.
    """.trimIndent()

    private val biscuits: Recipe
        get() = com.branrulz.recipebox.scan.RecipeParser.parse(cardText).copy(title = "Grandma Jo's Biscuits")

    private fun snap(content: @Composable () -> Unit) = paparazzi.snapshot { RecipeBoxTheme { content() } }

    @Composable
    private fun OnDesk(content: @Composable () -> Unit) =
        Box(Modifier.fillMaxSize().woodDesk(), contentAlignment = Alignment.Center) { content() }

    /** Shot 4: the photo of the card has just been turned into a card to check. */
    @Test fun promoScanned() = snap {
        EditScreen(existing = null, draft = biscuits, onSave = {}, onCancel = {})
    }

    /** Shot 6: the granddaughter's phone right after the tap. */
    @Test fun promoGotIt() = snap {
        val r = biscuits.copy(passedFrom = listOf("Grandma Jo"))
        OnDesk { ReceiveSheet(ReceiveState.Got(r, null), NfcStatus.READY, null, {}, {}, {}, {}, inDialog = false) }
    }

    /** Shot 6 tap animation, Grandma's phone: before, during and after the tap. */
    @Test fun promoSendWaiting() = snap {
        OnDesk { SendSheet(biscuits, SendState.Waiting, NfcStatus.READY, {}, {}, inDialog = false) }
    }

    @Test fun promoSending() = snap {
        OnDesk { SendSheet(biscuits, SendState.Sending(3, 5), NfcStatus.READY, {}, {}, inDialog = false) }
    }

    @Test fun promoSent() = snap {
        OnDesk { SendSheet(biscuits, SendState.Sent, NfcStatus.READY, {}, {}, inDialog = false) }
    }

    /** Shot 6 tap animation, the granddaughter's phone before and during the tap (after is promoGotIt). */
    @Test fun promoListening() = snap {
        OnDesk { ReceiveSheet(ReceiveState.Listening, NfcStatus.READY, null, {}, {}, {}, {}, inDialog = false) }
    }

    @Test fun promoReceiving() = snap {
        OnDesk { ReceiveSheet(ReceiveState.Receiving(3, 5), NfcStatus.READY, null, {}, {}, {}, {}, inDialog = false) }
    }

    /** Shot 7: the card on her phone years later. */
    @Test fun promoCard() = snap {
        CardScreen(biscuits.copy(passedFrom = listOf("Grandma Jo")), onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {})
    }
}
