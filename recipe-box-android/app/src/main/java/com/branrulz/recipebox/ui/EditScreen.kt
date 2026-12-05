package com.branrulz.recipebox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.remember
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.branrulz.recipebox.data.Book
import com.branrulz.recipebox.data.Categories
import androidx.compose.foundation.shape.RoundedCornerShape
import com.branrulz.recipebox.data.CardColor
import com.branrulz.recipebox.data.Recipe

@Composable
fun EditScreen(
    existing: Recipe?,
    onSave: (Recipe) -> Unit,
    onCancel: () -> Unit,
    draft: Recipe? = null,
    photos: PhotoPicker? = null,
    books: List<Book> = emptyList(),
    /** For a new card: the book that was open, so the card starts in it. */
    startInBook: String? = null,
) {
    // A draft is a new card filled in from a scan; the person checks it before saving.
    val start = existing ?: draft
    var title by rememberSaveable { mutableStateOf(start?.title ?: "") }
    var category by rememberSaveable { mutableStateOf(start?.category ?: "") }
    var servings by rememberSaveable { mutableStateOf(start?.servings ?: "") }
    var time by rememberSaveable { mutableStateOf(start?.time ?: "") }
    var ingredients by rememberSaveable { mutableStateOf(start?.ingredients?.joinToString("\n") ?: "") }
    var steps by rememberSaveable { mutableStateOf(start?.steps?.joinToString("\n") ?: "") }
    var notes by rememberSaveable { mutableStateOf(start?.notes ?: "") }
    var color by rememberSaveable { mutableStateOf(start?.color ?: CardColor.WHITE) }
    var photoId by rememberSaveable { mutableStateOf(start?.photoId) }
    // Saved as text so it survives the screen rotating.
    var bookIdsText by rememberSaveable { mutableStateOf((start?.bookIds ?: listOfNotNull(startInBook)).joinToString("\n")) }
    val bookIds = bookIdsText.split("\n").filter { it.isNotEmpty() }.toSet()
    var photoMenu by remember { mutableStateOf(false) }

    // A photo added here but never saved shouldn't be left behind.
    fun cancel() {
        photoId?.let { if (it != start?.photoId) photos?.discard(it) }
        onCancel()
    }

    BackHandler(onBack = ::cancel)

    fun save() {
        if (title.isBlank()) return
        val base = existing ?: draft ?: Recipe(title = title)
        onSave(
            base.copy(
                title = title.trim(),
                category = category.trim(),
                servings = servings.trim(),
                time = time.trim(),
                color = color,
                ingredients = Recipe.lines(ingredients),
                steps = Recipe.lines(steps),
                notes = notes.trim(),
                updated = System.currentTimeMillis(),
                photoId = photoId,
                // Keep any book ids this phone doesn't know about (e.g. from another device) untouched.
                bookIds = (bookIds.filter { id -> books.any { it.id == id } } + (start?.bookIds ?: emptyList()).filter { id -> books.none { it.id == id } }).distinct(),
            ),
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .woodDesk()
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .padding(16.dp),
    ) {
        if (draft != null && existing == null) {
            Text(
                "📷 Scanned! Check everything and fix anything the scanner got wrong.",
                style = Type.body.copy(fontSize = 18.sp, color = Palette.Cream),
                modifier = Modifier.padding(bottom = 10.dp),
            )
        }
        CompositionLocalProvider(LocalLine provides 34.sp) {
            // Modern's clean letters read best a little smaller than handwriting.
            val modernFont = LocalLook.current.font == CardFont.MODERN
            val body = Type.body.copy(fontSize = if (modernFont) 17.sp else 21.sp)
            val label = if (modernFont) Type.label else Type.label.copy(fontSize = 25.sp)
            val hint = body.copy(color = Palette.InkSoft.copy(alpha = 0.6f))
            Box(Modifier.weight(1f).fillMaxWidth().paperShadow()) {
                RuledColumn(color, Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    // Title sits in the two-line header above the red line.
                    Box(Modifier.fillMaxWidth().height(lineDp() * 2).padding(bottom = 6.dp), contentAlignment = Alignment.BottomStart) {
                        CardField(title, { title = it }, "Recipe name", Type.title.copy(fontSize = if (modernFont) 24.sp else 32.sp), singleLine = true, plain = true, words = true)
                    }
                    InlineField("Category", category, { category = it }, "Dinner", body, hint)
                    // One-tap picks for the usual meals; typing your own still works.
                    CategoryPicks(selected = category) { category = if (category.equals(it, ignoreCase = true)) "" else it }
                    InlineField("Serves", servings, { servings = it }, "4", body, hint)
                    InlineField("Time", time, { time = it }, "30 min", body, hint)
                    if (photos != null) {
                        // Four ruled lines tall, so the writing below stays on the lines.
                        Row(Modifier.fillMaxWidth().height(lineDp() * 4), verticalAlignment = Alignment.CenterVertically) {
                            val current = photoId
                            if (current != null) {
                                Polaroid(current, small = true, tilt = -3f, border = 5.dp, modifier = Modifier.size(width = 92.dp, height = 106.dp))
                                Column(Modifier.padding(start = 20.dp)) {
                                    InkButton("📷 Change photo", onClick = { photoMenu = true })
                                    InkButton("Remove photo", onClick = {
                                        if (current != start?.photoId) photos.discard(current)
                                        photoId = null
                                    })
                                }
                            } else {
                                InkButton("📷 Add a photo", onClick = { photoMenu = true })
                            }
                            DropdownMenu(expanded = photoMenu, onDismissRequest = { photoMenu = false }) {
                                fun choose(camera: Boolean) {
                                    photoMenu = false
                                    photos.pick(camera) { newId ->
                                        photoId?.let { if (it != start?.photoId) photos.discard(it) }
                                        photoId = newId
                                    }
                                }
                                DropdownMenuItem(text = { Text("📷 Take a photo", style = Type.body) }, onClick = { choose(camera = true) })
                                DropdownMenuItem(text = { Text("🖼 Choose from your photos", style = Type.body) }, onClick = { choose(camera = false) })
                            }
                        }
                    }
                    if (books.isNotEmpty()) {
                        LineText("Cookbooks  (tap to add or remove)", label)
                        Box(Modifier.snapToLines()) {
                            BookPicker(books, bookIds) { id ->
                                bookIdsText = (if (id in bookIds) bookIds - id else bookIds + id).joinToString("\n")
                            }
                        }
                    }
                    LineText("Ingredients  (one per line)", label)
                    CardField(ingredients, { ingredients = it }, "2 cups flour\n1 tsp salt", body, minLines = 5)
                    LineText("Directions  (one step per line)", label)
                    CardField(steps, { steps = it }, "Preheat oven to 350°F\nMix dry ingredients", body, minLines = 5)
                    LineText("Notes", label)
                    CardField(notes, { notes = it }, "Grandma's tip…", body, minLines = 2)
                    Row(
                        Modifier.fillMaxWidth().height(lineDp() * 2),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text("Card color", style = body.copy(color = Palette.InkSoft))
                        CardColor.entries.forEach { c -> Swatch(c, selected = c == color) { color = c } }
                    }

                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(top = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        ) {
            InkButton("Cancel", onClick = ::cancel)
            InkButton("Save card", color = Palette.Yellow, enabled = title.isNotBlank(), onClick = ::save)
        }
    }
}

@Composable
private fun InlineField(label: String, value: String, onChange: (String) -> Unit, placeholder: String, body: TextStyle, hint: TextStyle) {
    Row(verticalAlignment = Alignment.Bottom) {
        LineText("$label: ", body.copy(color = Palette.InkSoft))
        Box(Modifier.weight(1f)) { CardField(value, onChange, placeholder, body, singleLine = true, hintStyle = hint) }
    }
}

/** A text field that writes straight onto the ruled lines. */
@Composable
private fun CardField(
    value: String,
    onChange: (String) -> Unit,
    placeholder: String,
    style: TextStyle,
    singleLine: Boolean = false,
    minLines: Int = 1,
    plain: Boolean = false,
    words: Boolean = false,
    hintStyle: TextStyle = style.copy(color = Palette.InkSoft.copy(alpha = 0.6f)),
) {
    val textStyle = if (plain) style else style.onLines()
    BasicTextField(
        value = value,
        onValueChange = onChange,
        textStyle = textStyle,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else minLines,
        cursorBrush = SolidColor(Palette.Ink),
        keyboardOptions = KeyboardOptions(capitalization = if (words) KeyboardCapitalization.Words else KeyboardCapitalization.Sentences),
        modifier = Modifier.fillMaxWidth(),
        decorationBox = { inner ->
            Box {
                if (value.isEmpty()) Text(placeholder, style = if (plain) hintStyle.copy(fontSize = style.fontSize, fontFamily = style.fontFamily) else hintStyle.onLines())
                inner()
            }
        },
    )
}

@Composable
private fun Swatch(c: CardColor, selected: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(30.dp)
            .semantics { contentDescription = "${c.key} card" + if (selected) ", selected" else "" }
            .then(if (selected) Modifier.border(3.dp, Palette.Yellow, CircleShape).padding(3.dp) else Modifier)
            .background(c.paper(), CircleShape)
            .border(2.dp, if (selected) Palette.Ink else Palette.InkSoft, CircleShape)
            .clickable(role = Role.RadioButton, onClick = onClick),
    )
}

/** Lets the edit screen ask for a photo; the activity runs the camera or photo picker. */
interface PhotoPicker {
    /** Takes or picks a photo, saves it, and calls [onPicked] with its id. */
    fun pick(fromCamera: Boolean, onPicked: (String) -> Unit)
    /** Deletes a photo that was added but not kept. */
    fun discard(photoId: String)
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun CategoryPicks(selected: String, onPick: (String) -> Unit) {
    Box(Modifier.snapToLines()) {
        androidx.compose.foundation.layout.FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(vertical = 4.dp),
        ) {
            Categories.standard.forEach { c ->
                val on = selected.trim().equals(c, ignoreCase = true)
                Text(
                    (if (on) "✓ " else "") + c,
                    style = Type.body.copy(fontSize = 16.sp, color = if (on) Palette.Ink else Palette.InkSoft),
                    modifier = Modifier
                        .background(if (on) Palette.Yellow else Palette.Paper.copy(alpha = 0.7f), RoundedCornerShape(14.dp))
                        .border(1.5.dp, if (on) Palette.Ink else Palette.InkSoft.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                        .clickable(role = Role.RadioButton) { onPick(c) }
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}
