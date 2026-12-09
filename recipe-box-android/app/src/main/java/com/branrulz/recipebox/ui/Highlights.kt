package com.branrulz.recipebox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateRectAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import kotlinx.coroutines.delay
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Which way up the phone must be for a spot to be there (the tabs only show upright). */
enum class Where { ANY, UPRIGHT, SIDEWAYS }

/**
 * The spots the highlight walkthrough points at, in order: trading by tap, then
 * PDFs, then pictures (on the Import screen), then the main screen.
 */
enum class Spot(
    val title: String,
    val text: String,
    val tab: MainTab,
    val where: Where = Where.ANY,
    /** A tip about the whole app, shown in the middle with nothing lit up. */
    val everywhere: Boolean = false,
    /** The spot is on an open card, so the walkthrough opens one (a sample card on a new install). */
    val opensCard: Boolean = false,
) {
    TRADE("Trade by tapping phones", "Open any card and tap Send, then touch the backs of your phones together. To get a card, just have Recipe Box open. Both phones buzz when it's done.", MainTab.HOME, opensCard = true),
    PDF("Bring in a PDF", "Pick a recipe PDF (or a photo already on your phone) and Recipe Box turns it into a card for you to check.", MainTab.IMPORT),
    PHOTO("Scan a picture", "Take a picture of a cookbook page or an old recipe card, and it becomes a card.", MainTab.IMPORT),
    SEARCH("Search", "Find any recipe by its name or by an ingredient.", MainTab.HOME),
    CATEGORIES("Meals", "Tap a meal to see just those cards. Tap All to see everything again.", MainTab.HOME),
    NEW_CARD("New card", "Write a recipe yourself. You can add a photo of the dish too.", MainTab.HOME),
    BOOKS("Cookbooks", "Group your cards into books, like \"Grandma's Recipes\" or \"Holiday Baking\".", MainTab.HOME, Where.UPRIGHT),
    IMPORT("Import", "Come here to bring in a PDF, a picture or a recipe file.", MainTab.HOME, Where.UPRIGHT),
    SETTINGS("Settings", "Change your theme, lettering and name any time. You can take this tour again here.", MainTab.HOME, Where.UPRIGHT),
    MORE("More", "Import and Settings are in here.", MainTab.HOME, Where.SIDEWAYS),
}

/** Where each spot is on screen, filled in by [spot] as the screens lay out. */
class HighlightTargets {
    val bounds = mutableStateMapOf<Spot, Rect>()
}

/** Set while the walkthrough can run; screens tag their spots into it. */
val LocalHighlights = staticCompositionLocalOf<HighlightTargets?> { null }

/** Marks this as a spot the walkthrough can point at. Does nothing when no walkthrough is set up. */
@Composable
fun Modifier.spot(s: Spot): Modifier {
    val targets = LocalHighlights.current ?: return this
    DisposableEffect(targets, s) { onDispose { targets.bounds.remove(s) } }
    return onGloballyPositioned { c ->
        val r = c.boundsInRoot()
        if (r.width > 0f && r.height > 0f && targets.bounds[s] != r) targets.bounds[s] = r
    }
}

/**
 * The highlight walkthrough: the screen dims, and a spotlight moves from spot to
 * spot with a short tip, opening the screen each spot is on ([onShowTab]). Tap
 * anywhere (or Next) to go on; Skip ends it. A spot that doesn't turn up is left out.
 */
@Composable
fun HighlightOverlay(
    targets: HighlightTargets,
    onShowTab: (MainTab) -> Unit,
    onDone: () -> Unit,
    startAt: Int = 0,
    /** Opens a card (true) or closes it again (false), for spots on a card such as Send. */
    onShowCard: (Boolean) -> Unit = {},
) {
    var step by rememberSaveable { mutableStateOf(startAt) }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val upright = maxHeight >= maxWidth
        val steps = Spot.entries.filter { it.where == Where.ANY || (it.where == Where.UPRIGHT) == upright }
        if (step >= steps.size) {
            LaunchedEffect(Unit) { onDone() }
            return@BoxWithConstraints
        }
        val spot = steps[step]
        // A card spot with no card to open (every card deleted): show its tip on its own.
        var plain by remember(spot) { mutableStateOf(false) }
        LaunchedEffect(spot) {
            onShowTab(spot.tab)
            onShowCard(spot.opensCard)
            // Give the screen a moment to appear; if the spot never does, go on without it.
            delay(1500)
            if (!spot.everywhere && spot !in targets.bounds) {
                if (spot.opensCard) plain = true else step++
            }
        }
        BackHandler(onBack = onDone)
        val target = targets.bounds[spot]
        if (spot.everywhere || (plain && target == null)) {
            Spotlight(null, spot, step, steps.size, onNext = { step++ }, onSkip = onDone)
        } else if (target == null) {
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.66f)).pointerInput(Unit) { detectTapGestures { } })
        } else {
            Spotlight(target, spot, step, steps.size, onNext = { step++ }, onSkip = onDone)
        }
    }
}

@Composable
private fun Spotlight(target: Rect?, spot: Spot, step: Int, count: Int, onNext: () -> Unit, onSkip: () -> Unit) {
    val last = step == count - 1
    fun next() = onNext()
    val density = LocalDensity.current
    val pad = with(density) { 6.dp.toPx() }
    val hole by animateRectAsState(
        target?.let { Rect(it.left - pad, it.top - pad, it.right + pad, it.bottom + pad) } ?: Rect.Zero,
        tween(350),
        label = "spotlight",
    )
    val modern = isModern
    val ring = if (modern) M.accent else Palette.Yellow
    // Trading by tap is the main feature: its tip gets a gold frame, a golden glow and a gold tap icon.
    val star = spot == Spot.TRADE
    val tipShape = if (modern) RoundedCornerShape(22.dp) else RectangleShape

    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .semantics { contentDescription = "Tip ${step + 1} of $count: ${spot.title}. ${spot.text}" }
            .pointerInput(step) { detectTapGestures { next() } },
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }) {
            val radius = CornerRadius(18.dp.toPx())
            drawRect(Color.Black.copy(alpha = 0.66f))
            if (target == null) return@Canvas
            // Cut the spot out of the dimming, then ring it (in gold, with a glow, for the main feature).
            drawRoundRect(Color.Black, topLeft = hole.topLeft, size = hole.size, cornerRadius = radius, blendMode = BlendMode.Clear)
            if (star) {
                listOf(14.dp to 0.18f, 8.dp to 0.35f).forEach { (w, a) ->
                    drawRoundRect(Gold.copy(alpha = a), topLeft = hole.topLeft, size = hole.size, cornerRadius = radius, style = Stroke(w.toPx()))
                }
            }
            drawRoundRect(if (star) Gold else ring, topLeft = hole.topLeft, size = hole.size, cornerRadius = radius, style = Stroke((if (star) 4.dp else 3.dp).toPx()))
        }

        // The tip goes below the spot, or above it when the spot is low on the screen.
        val screenH = with(density) { maxHeight.toPx() }
        val below = hole.center.y < screenH / 2
        val gap = 14.dp
        val tipModifier = if (target == null) {
            Modifier.align(Alignment.Center)
        } else if (below) {
            Modifier.align(Alignment.TopCenter).padding(top = with(density) { hole.bottom.toDp() } + gap)
        } else {
            Modifier.align(Alignment.BottomCenter).padding(bottom = with(density) { (screenH - hole.top).toDp() } + gap)
        }
        Column(
            tipModifier
                .padding(horizontal = 20.dp)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .then(if (star) Modifier.shadow(30.dp, tipShape, ambientColor = Gold, spotColor = Gold) else Modifier)
                .paperShadow(8.dp)
                .background(Palette.Paper)
                .then(if (star) Modifier.border(3.dp, Gold, tipShape) else Modifier)
                .pointerInput(Unit) { detectTapGestures { } } // taps on the tip itself don't skip ahead
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (star) {
                    // A small gold badge with the tap icon marks this tip as special.
                    Text("📲", fontSize = 20.sp, modifier = Modifier.padding(end = 10.dp).background(Gold, CircleShape).padding(7.dp))
                }
                Text(spot.title, style = tipTitle(), modifier = Modifier.weight(1f))
                Text("${step + 1} of $count", style = tipSmall())
            }
            Text(spot.text, style = tipBody())
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                // Dots for how far along you are.
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    (0 until count).forEach { i ->
                        Box(Modifier.size(width = if (i == step) 18.dp else 7.dp, height = 7.dp).background(if (i == step) ring else Palette.InkSoft.copy(alpha = 0.3f), CircleShape))
                    }
                }
                if (!last) {
                    Text(
                        "Skip",
                        style = tipSmall().copy(color = Palette.InkSoft),
                        modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable(role = Role.Button, onClick = onSkip).padding(horizontal = 10.dp, vertical = 10.dp),
                    )
                }
                InkButton(if (last) "Got it" else "Next", color = Palette.Yellow, onClick = ::next)
            }
        }
    }
}

/** The gold that marks the main feature (trading by tap) in the intro. */
internal val Gold = Color(0xFFF5C542)

@Composable
private fun tipTitle(): TextStyle = if (isModern) Type.modern(18f, FontWeight.Bold) else Type.title.copy(fontSize = 26.sp)

@Composable
private fun tipBody(): TextStyle = if (isModern) Type.modern(15f, color = M.ink2) else Type.body.copy(fontSize = 18.sp, color = Palette.InkSoft)

@Composable
private fun tipSmall(): TextStyle = if (isModern) Type.modern(13f, FontWeight.SemiBold, M.ink3) else Type.body.copy(fontSize = 15.sp, color = Palette.InkSoft)
