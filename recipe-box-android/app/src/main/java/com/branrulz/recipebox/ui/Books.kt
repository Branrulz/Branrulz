package com.branrulz.recipebox.ui

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.branrulz.recipebox.data.Book
import com.branrulz.recipebox.data.BookColor

fun BookColor.cover(): Color = when (this) {
    BookColor.RED -> Color(0xFFA63A32)
    BookColor.GREEN -> Color(0xFF3F6E44)
    BookColor.BLUE -> Color(0xFF34557F)
    BookColor.BROWN -> Color(0xFF6E4A2E)
    BookColor.MUSTARD -> Color(0xFFC1902B)
    BookColor.PURPLE -> Color(0xFF66447A)
}

/**
 * The bookshelf above the cards: "All cards", then each cookbook, then
 * "+ New book". Tap a book to open it; press and hold (or use ✎) to edit it.
 */
@Composable
fun BookShelf(
    books: List<Book>,
    counts: Map<String, Int>,
    totalCards: Int,
    selected: String?,
    onSelect: (String?) -> Unit,
    onEdit: (Book) -> Unit,
    onNewBook: () -> Unit,
    scale: Float = 1f,
) = CompositionLocalProvider(LocalCoverScale provides scale) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .horizontalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, top = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            BoxCover(totalCards, selected == null) { onSelect(null) }
            books.forEach { b ->
                BookCover(b, counts[b.id] ?: 0, selected == b.id, onClick = { onSelect(if (selected == b.id) null else b.id) }, onLongClick = { onEdit(b) })
            }
            NewBookCover(onNewBook)
        }
        // The shelf plank the books stand on.
        Box(
            Modifier
                .fillMaxWidth()
                .height(12.dp)
                .shadow(4.dp)
                .background(Brush.verticalGradient(listOf(Color(0xFF7A5232), Color(0xFF5C3B22)))),
        )
    }
}

private val coverWidth = 108.dp
private val coverHeight = 124.dp

/** Covers are drawn bigger on the Books tab than on the shelf. */
private val LocalCoverScale = compositionLocalOf { 1f }

/** "All cards": the recipe box itself. */
@Composable
private fun BoxCover(count: Int, selected: Boolean, onClick: () -> Unit) {
    CoverFrame(selected, onClick = onClick, onLongClick = null, label = "All cards, $count") {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .background(Brush.verticalGradient(listOf(Color(0xFFC79A6A), Color(0xFF9E7148))), RoundedCornerShape(6.dp))
                .border(2.dp, Color(0xFF6E4A2E), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("🗂", fontSize = 30.sp * LocalCoverScale.current)
                Text("All cards", style = Type.title.copy(fontSize = 20.sp * LocalCoverScale.current, color = Palette.Cream))
                Text("$count", style = Type.body.copy(fontSize = 14.sp * LocalCoverScale.current, color = Palette.Cream.copy(alpha = 0.85f)))
            }
        }
    }
}

@Composable
private fun BookCover(book: Book, count: Int, selected: Boolean, onClick: () -> Unit, onLongClick: () -> Unit) {
    val cover = book.color.cover()
    CoverFrame(selected, onClick = onClick, onLongClick = onLongClick, label = "${book.name}, $count cards") {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .background(cover, RoundedCornerShape(topEnd = 6.dp, bottomEnd = 6.dp, topStart = 2.dp, bottomStart = 2.dp))
                .drawBehind {
                    // Darker spine down the left edge, and two gold bands across it.
                    drawRect(Color.Black.copy(alpha = 0.25f), size = Size(10.dp.toPx(), size.height))
                    val band = Color(0xFFE2C275).copy(alpha = 0.8f)
                    drawRect(band, topLeft = Offset(0f, 14.dp.toPx()), size = Size(10.dp.toPx(), 3.dp.toPx()))
                    drawRect(band, topLeft = Offset(0f, size.height - 17.dp.toPx()), size = Size(10.dp.toPx(), 3.dp.toPx()))
                },
        ) {
            // Paper label on the front.
            Column(
                Modifier
                    .align(Alignment.Center)
                    .padding(start = 15.dp, end = 6.dp)
                    .fillMaxWidth()
                    .background(Palette.Paper, RoundedCornerShape(3.dp))
                    .padding(horizontal = 3.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    book.name,
                    style = Type.title.copy(fontSize = 17.sp * LocalCoverScale.current, lineHeight = 18.sp * LocalCoverScale.current, textAlign = TextAlign.Center),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Text("$count card${if (count == 1) "" else "s"}", style = Type.body.copy(fontSize = 12.sp * LocalCoverScale.current, color = Palette.InkSoft))
            }
        }
    }
}

@Composable
private fun NewBookCover(onClick: () -> Unit) {
    CoverFrame(false, onClick = onClick, onLongClick = null, label = "New book") {
        Box(
            Modifier
                .fillMaxWidth()
                .fillMaxHeight()
                .border(2.dp, Palette.Cream.copy(alpha = 0.7f), RoundedCornerShape(6.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("+ New\nbook", style = Type.title.copy(fontSize = 20.sp * LocalCoverScale.current, color = Palette.Cream, textAlign = TextAlign.Center))
        }
    }
}

/** Same size for every cover; the open one sits raised a little off the shelf. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun CoverFrame(selected: Boolean, onClick: () -> Unit, onLongClick: (() -> Unit)?, label: String, content: @Composable () -> Unit) {
    Box(
        Modifier
            .size(coverWidth * LocalCoverScale.current, coverHeight * LocalCoverScale.current)
            .offset(y = if (selected) (-10).dp else 0.dp)
            .shadow(if (selected) 10.dp else 3.dp, RoundedCornerShape(6.dp))
            .semantics { contentDescription = label + if (selected) ", open" else "" }
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onLongClick),
    ) { content() }
}

/**
 * The Books tab: big covers in a grid. Tap a cover to see its cards; "✎ Edit"
 * under each book renames, recolors or deletes it.
 */
@Composable
fun BookGrid(
    books: List<Book>,
    counts: Map<String, Int>,
    totalCards: Int,
    selected: String?,
    onOpen: (String?) -> Unit,
    onEdit: (Book) -> Unit,
    onNewBook: () -> Unit,
    modifier: Modifier = Modifier,
) {
    CompositionLocalProvider(LocalCoverScale provides 1.3f) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(150.dp),
            contentPadding = PaddingValues(20.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            modifier = modifier,
        ) {
            item(key = "all") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BoxCover(totalCards, selected == null) { onOpen(null) }
                }
            }
            items(books, key = { it.id }) { b ->
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    BookCover(b, counts[b.id] ?: 0, selected == b.id, onClick = { onOpen(b.id) }, onLongClick = { onEdit(b) })
                    TextButton(onClick = { onEdit(b) }) { Text("✎ Edit", style = Type.body.copy(fontSize = 16.sp, color = Palette.Cream)) }
                }
            }
            item(key = "new") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) { NewBookCover(onNewBook) }
            }
        }
    }
}

/** Create a cookbook, or rename / recolor / delete one. */
@Composable
fun BookDialog(existing: Book?, onSave: (String, BookColor) -> Unit, onDelete: (() -> Unit)?, onDismiss: () -> Unit) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var color by remember { mutableStateOf(existing?.color ?: BookColor.RED) }
    var confirmDelete by remember { mutableStateOf(false) }

    if (confirmDelete && existing != null && onDelete != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete \"${existing.name}\"?", style = Type.title.copy(fontSize = 26.sp)) },
            text = { Text("The book goes away, but its cards stay in your recipe box.", style = Type.body) },
            confirmButton = { TextButton(onClick = onDelete) { Text("Delete book", style = Type.body.copy(color = Palette.RedText)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it", style = Type.body) } },
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New cookbook" else "Edit cookbook", style = Type.title.copy(fontSize = 28.sp)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= Book.MAX_NAME) name = it },
                    singleLine = true,
                    placeholder = { Text("e.g. Grandma's Recipes", style = Type.body.copy(color = Palette.InkSoft)) },
                    textStyle = Type.body,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.Ink, cursorColor = Palette.Ink),
                )
                Text("Cover", style = Type.body.copy(color = Palette.InkSoft))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BookColor.entries.forEach { c ->
                        Box(
                            Modifier
                                .size(34.dp)
                                .semantics { contentDescription = "${c.key} cover" + if (c == color) ", selected" else "" }
                                .then(if (c == color) Modifier.border(3.dp, Palette.Yellow, CircleShape).padding(4.dp) else Modifier)
                                .background(c.cover(), CircleShape)
                                .clickable(role = Role.RadioButton) { color = c },
                        )
                    }
                }
                if (existing != null && onDelete != null) {
                    TextButton(onClick = { confirmDelete = true }) { Text("Delete this book", style = Type.body.copy(color = Palette.RedText)) }
                }
            }
        },
        confirmButton = {
            TextButton(enabled = Book.cleanName(name).isNotEmpty(), onClick = { onSave(name, color) }) {
                Text(if (existing == null) "Create book" else "Save", style = Type.body)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel", style = Type.body) } },
    )
}

/** Pick which books a card is in. Used on the edit screen. */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun BookPicker(books: List<Book>, selected: Set<String>, onToggle: (String) -> Unit) {
    androidx.compose.foundation.layout.FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        books.forEach { b ->
            val on = b.id in selected
            Row(
                Modifier
                    .background(if (on) b.color.cover() else Palette.Paper, RoundedCornerShape(16.dp))
                    .border(2.dp, b.color.cover(), RoundedCornerShape(16.dp))
                    .semantics { contentDescription = b.name + if (on) ", in this book" else ", not in this book" }
                    .clickable(role = Role.Checkbox) { onToggle(b.id) }
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(if (on) "✓ " else "", style = Type.body.copy(fontSize = 16.sp, color = Color(0xFFFFF6E0)))
                Text(b.name, style = Type.body.copy(fontSize = 16.sp, color = if (on) Color(0xFFFFF6E0) else Palette.Ink))
            }
        }
    }
}
