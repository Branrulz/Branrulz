package com.branrulz.recipebox.ui

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.branrulz.recipebox.data.CardColor
import com.branrulz.recipebox.data.Recipe
import com.branrulz.recipebox.nfc.NfcStatus
import com.branrulz.recipebox.nfc.ReceiveState
import com.branrulz.recipebox.nfc.SendState

/** How long the Send screen waits before suggesting the other person wakes their phone. */
private const val SLOW_SEND_MS = 10_000L

@Composable
fun SendSheet(
    recipe: Recipe,
    state: SendState,
    nfc: NfcStatus,
    onOpenNfcSettings: () -> Unit,
    onDone: () -> Unit,
    inDialog: Boolean = true,
) {
    TradeDialog(onDismiss = onDone, inDialog = inDialog) {
        SheetTitle("Sending: ${recipe.title}")
        if (nfc != NfcStatus.READY) {
            NfcProblem(nfc, onOpenNfcSettings)
        } else {
            when (state) {
                is SendState.Sent -> {
                    BigEmoji("✅")
                    Centered("Sent! They have your recipe now.")
                }
                is SendState.Sending -> {
                    TapAnimation()
                    Centered("Sending… keep holding.")
                    Progress(state.sent, state.total)
                }
                is SendState.Failed -> Centered(state.message, color = Palette.RedText)
                else -> {
                    TapAnimation()
                    Centered("Ask them to open Recipe Box.")
                    Centered("Then hold the backs of the phones together.", color = Palette.InkSoft)
                    // Their phone stops listening after a while untouched; a tap on their screen wakes it.
                    var slow by androidx.compose.runtime.remember(state) { androidx.compose.runtime.mutableStateOf(false) }
                    androidx.compose.runtime.LaunchedEffect(state) {
                        kotlinx.coroutines.delay(SLOW_SEND_MS)
                        slow = true
                    }
                    if (slow) Centered("Not working? Ask them to tap their screen once, then touch phones again.", color = Palette.RedText)
                }
            }
        }
        Buttons { InkButton(if (state is SendState.Sent) "Done" else "Stop sending", color = if (state is SendState.Sent) Palette.Yellow else Palette.Paper, onClick = onDone) }
    }
}

@Composable
fun ReceiveSheet(
    state: ReceiveState,
    nfc: NfcStatus,
    duplicateOf: Recipe?,
    onOpenNfcSettings: () -> Unit,
    onAccept: (Recipe) -> Unit,
    onDecline: () -> Unit,
    onCancel: () -> Unit,
    inDialog: Boolean = true,
) {
    TradeDialog(onDismiss = onCancel, inDialog = inDialog) {
        if (state is ReceiveState.Got) {
            SheetTitle("Got it! 🎉")
            Centered("You received:", color = Palette.InkSoft)
            Text(
                state.recipe.title,
                style = Type.title.copy(fontSize = 34.sp, textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth(),
            )
            state.recipe.fromLine?.let { Centered("✉ $it", color = Palette.Ink) }
            val photo = androidx.compose.runtime.remember(state) {
                state.photo?.let { android.graphics.BitmapFactory.decodeByteArray(it, 0, it.size) }?.asImageBitmap()
            }
            if (photo != null) {
                Box(Modifier.fillMaxWidth().padding(vertical = 8.dp), contentAlignment = Alignment.Center) {
                    Polaroid(photo, tilt = -3f, modifier = Modifier.size(width = 150.dp, height = 170.dp))
                }
            }
            if (state.recipe.metaLine.isNotEmpty()) Centered(state.recipe.metaLine, color = Palette.InkSoft)
            Centered("${state.recipe.ingredients.size} ingredients · ${state.recipe.steps.size} steps", color = Palette.InkSoft)
            if (duplicateOf != null) Centered("You already have a card called \"${duplicateOf.title}\". Adding keeps both.", color = Palette.RedText)
            Buttons {
                InkButton("No thanks", onClick = onDecline)
                InkButton("Add to my box", color = Palette.Yellow, onClick = { onAccept(state.recipe) })
            }
            return@TradeDialog
        }

        SheetTitle("Receive a recipe")
        if (nfc != NfcStatus.READY) {
            NfcProblem(nfc, onOpenNfcSettings)
        } else {
            TapAnimation()
            when (state) {
                is ReceiveState.Receiving -> {
                    Centered("Receiving… keep holding.")
                    Progress(state.received, state.total)
                }
                is ReceiveState.Retry -> {
                    Centered(state.message, color = Palette.RedText)
                    Centered("Tap the phones together again.", color = Palette.InkSoft)
                }
                else -> {
                    Centered("Ask them to open a card and tap 📤 Send.")
                    Centered("Then hold the backs of the phones together.", color = Palette.InkSoft)
                }
            }
        }
        Buttons { InkButton("Cancel", onClick = onCancel) }
    }
}

// ---------- Pieces ----------

@Composable
private fun TradeDialog(onDismiss: () -> Unit, inDialog: Boolean, content: @Composable () -> Unit) {
    val card = @Composable {
        Box(Modifier.padding(16.dp).widthIn(max = 520.dp).fillMaxWidth().paperShadow(12.dp)) {
            RuledColumn(CardColor.WHITE, Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) { content() }
            }
        }
    }
    // inDialog = false draws the card in place, for screenshot tests.
    if (inDialog) Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) { card() }
    else card()
}

@Composable
private fun SheetTitle(text: String) {
    Box(Modifier.fillMaxWidth().height(lineDp() * 2).padding(bottom = 6.dp), contentAlignment = Alignment.BottomCenter) {
        Text(text, style = Type.title.copy(fontSize = 28.sp, textAlign = TextAlign.Center), maxLines = 1)
    }
}

@Composable
private fun Centered(text: String, color: androidx.compose.ui.graphics.Color = Palette.Ink) {
    Text(text, style = Type.body.copy(fontSize = 20.sp, color = color, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
}

@Composable
private fun BigEmoji(e: String) {
    Text(e, fontSize = 64.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
}

/** Two phones gently moving together, to show what to do. */
@Composable
private fun TapAnimation() {
    val t = rememberInfiniteTransition(label = "tap")
    val shift by t.animateFloat(0f, 1f, infiniteRepeatable(tween(900), RepeatMode.Reverse), label = "shift")
    Row(
        Modifier.fillMaxWidth().padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("📱", fontSize = 54.sp, modifier = Modifier.graphicsLayer { translationX = shift * 18.dp.toPx(); rotationZ = 8f })
        Text("📱", fontSize = 54.sp, modifier = Modifier.graphicsLayer { translationX = -shift * 18.dp.toPx(); rotationZ = -8f })
    }
}

@Composable
private fun Progress(done: Int, total: Int) {
    LinearProgressIndicator(
        progress = { if (total > 0) done.toFloat() / total else 0f },
        color = Palette.Ink,
        trackColor = Palette.Rule,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp).height(8.dp)
            .background(Palette.Rule, RoundedCornerShape(4.dp)),
    )
}

@Composable
private fun NfcProblem(nfc: NfcStatus, onOpenNfcSettings: () -> Unit) {
    BigEmoji("📵")
    when (nfc) {
        NfcStatus.OFF -> {
            Centered("NFC is turned off.")
            Centered("Turn it on to trade by tapping phones.", color = Palette.InkSoft)
            Buttons { InkButton("Open NFC settings", color = Palette.Yellow, onClick = onOpenNfcSettings) }
        }
        NfcStatus.NO_NFC -> Centered("This phone doesn't have NFC, so it can't trade by tapping. Use Export card to send the file instead.")
        NfcStatus.NO_CARD_EMULATION -> Centered("This phone's NFC can't send by tapping. It may still be able to receive. Use Export card to send the file instead.")
        NfcStatus.READY -> Unit
    }
}

@Composable
private fun Buttons(content: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(top = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
    ) { content() }
}

