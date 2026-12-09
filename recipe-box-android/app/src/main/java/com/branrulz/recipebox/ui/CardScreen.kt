package com.branrulz.recipebox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.branrulz.recipebox.data.CardColor
import com.branrulz.recipebox.data.Recipe

/** Bigger writing for a card that fills the screen. */
private val bigBody: TextStyle @Composable get() = Type.body.copy(fontSize = Type.body.fontSize * 1.16f)
private val bigLabel: TextStyle @Composable get() = Type.label.copy(fontSize = 27.sp)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CardScreen(
    recipe: Recipe,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSend: () -> Unit,
    onExport: () -> Unit,
    /** Names of the cookbooks this card is in. */
    bookNames: List<String> = emptyList(),
) {
    if (isModern) {
        ModernCardScreen(recipe, onClose, onEdit, onDelete, onSend, onExport, bookNames)
        return
    }
    var flipped by rememberSaveable(recipe.id) { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf(false) }
    val rotation by animateFloatAsState(if (flipped) 180f else 0f, tween(600), label = "flip")

    BackHandler(onBack = onClose)

    Column(
        Modifier
            .fillMaxSize()
            .woodDesk()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
    ) {
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .graphicsLayer {
                    rotationY = rotation
                    cameraDistance = 14f * density
                },
        ) {
            CompositionLocalProvider(LocalLine provides 36.sp) {
                if (rotation <= 90f) {
                    CardFace(recipe.color, "Directions ↻", onFlip = { flipped = true }, fromLine = recipe.fromLine) {
                        CardTitle(recipe, titleSize = 34.sp)
                        if (recipe.metaLine.isNotEmpty()) LineText(recipe.metaLine, bigBody.copy(color = Palette.InkSoft))
                        if (bookNames.isNotEmpty()) LineText("📖 " + bookNames.joinToString(", "), bigBody.copy(fontSize = 18.sp, color = Palette.InkSoft), maxLines = 1)
                        recipe.photoId?.let { pid ->
                            // Exactly 7 ruled lines tall, so the writing below stays on the lines.
                            Box(Modifier.fillMaxWidth().height(lineDp() * 7), contentAlignment = Alignment.Center) {
                                Polaroid(
                                    pid,
                                    small = false,
                                    tilt = -2f,
                                    modifier = Modifier
                                        .fillMaxHeight(0.9f)
                                        .aspectRatio(0.95f)
                                        .clickable(onClickLabel = "See the photo bigger") { viewingPhoto = true },
                                )
                            }
                        }
                        LineText("Ingredients", bigLabel)
                        if (recipe.ingredients.isEmpty()) LineText("None listed", bigBody.copy(color = Palette.InkSoft))
                        recipe.ingredients.forEach { ListLine("•", it, style = bigBody) }
                    }
                } else {
                    // The back is drawn turned around so it reads correctly once flipped.
                    Box(Modifier.graphicsLayer { rotationY = 180f }) {
                        CardFace(recipe.color, "↺ Ingredients", onFlip = { flipped = false }, fromLine = recipe.fromLine) {
                            CardTitle(recipe, suffix = " (back)", titleSize = 34.sp)
                            LineText("Directions", bigLabel)
                            if (recipe.steps.isEmpty()) LineText("None listed", bigBody.copy(color = Palette.InkSoft))
                            recipe.steps.forEachIndexed { i, s -> ListLine("${i + 1}.", s, markerWidth = 34.dp, style = bigBody) }
                            if (recipe.notes.isNotBlank()) {
                                LineText("Notes", bigLabel)
                                LineText(recipe.notes, bigBody.copy(color = Palette.InkSoft, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic))
                            }
                        }
                    }
                }
            }
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            InkButton("📤 Send", color = Palette.Yellow, onClick = onSend, modifier = Modifier.spot(Spot.TRADE))
            InkButton("Edit", onClick = onEdit)
            InkButton("⤓ Export", onClick = onExport)
            InkButton("Delete", color = Palette.Danger, onClick = { confirmDelete = true })
            InkButton("Close", onClick = onClose)
        }
    }

    if (viewingPhoto && recipe.photoId != null) PhotoViewer(recipe.photoId) { viewingPhoto = false }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Throw away this card?", style = Type.title.copy(fontSize = 26.sp)) },
            text = { Text("\"${recipe.title}\" will be deleted from your recipe box.", style = Type.body) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete", style = Type.body.copy(color = Palette.RedText)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it", style = Type.body) } },
        )
    }
}

/** One side of the open card: ruled paper that scrolls, with the folded corner on top. */
@Composable
private fun CardFace(
    color: CardColor,
    flipLabel: String,
    onFlip: () -> Unit,
    fromLine: String?,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize().shadow(10.dp, RectangleShape)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val minHeight = maxHeight
            RuledColumn(
                color,
                Modifier
                    .verticalScroll(rememberScrollState())
                    .fillMaxWidth()
                    .heightIn(min = minHeight),
                bottomLines = if (fromLine != null) 5 else 3, // keep the last line clear of the corner
                content = content,
            )
        }
        if (fromLine != null) FromNote(fromLine, color, Modifier.align(Alignment.BottomStart).padding(bottom = 74.dp))
        DogEar(flipLabel, color, onClick = onFlip, modifier = Modifier.align(Alignment.BottomEnd), size = 70.dp)
    }
}

/** Small handwritten note of who the card came from, like a name pencilled on the corner. */
@Composable
private fun FromNote(text: String, color: CardColor, modifier: Modifier = Modifier) {
    Text(
        "✉ $text",
        style = Type.body.copy(fontSize = 16.sp, color = Palette.InkSoft, fontStyle = androidx.compose.ui.text.font.FontStyle.Italic),
        maxLines = 2,
        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
        modifier = modifier
            .fillMaxWidth()
            .background(color.paper())
            .padding(horizontal = 20.dp, vertical = 4.dp)
            .semantics { contentDescription = text },
    )
}
