package com.branrulz.recipebox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.branrulz.recipebox.data.Book
import com.branrulz.recipebox.data.BookColor
import com.branrulz.recipebox.data.CardFilter
import com.branrulz.recipebox.data.Recipe
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

@Composable
fun HomeScreen(
    recipes: List<Recipe>,
    onOpen: (Recipe) -> Unit,
    /** New card; the id is the book that's open, so the card starts in it. */
    onNew: (String?) -> Unit,
    onReceive: () -> Unit,
    onExportAll: () -> Unit,
    onImport: () -> Unit,
    onScanPhoto: () -> Unit = {},
    onScanFile: () -> Unit = {},
    onEditName: () -> Unit = {},
    onFridge: () -> Unit = {},
    fridgeMenuLabel: String = "🧊 Link to fridge",
    syncLabel: String? = null,
    books: List<Book> = emptyList(),
    /** Saves a new book (when the first argument is null) or changes one. */
    onSaveBook: (Book?, String, BookColor) -> Unit = { _, _, _ -> },
    onDeleteBook: (String) -> Unit = {},
    initialBook: String? = null,
    /** Lets the activity remember the open book while a card is open. */
    onOpenBookChange: (String?) -> Unit = {},
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var openBook by rememberSaveable { mutableStateOf(initialBook) }
    var menuOpen by remember { mutableStateOf(false) }
    var scanMenuOpen by remember { mutableStateOf(false) }
    var bookDialog by remember { mutableStateOf<Book?>(null) }
    var newBookDialog by remember { mutableStateOf(false) }

    val book = books.firstOrNull { it.id == openBook }
    if (openBook != null && book == null) openBook = null
    val inBook = if (book == null) recipes else recipes.filter { book.id in it.bookIds }
    val categories = inBook.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    if (category != null && category !in categories) category = null
    val visible = CardFilter.apply(recipes, book?.id, category, query)
    val counts = recipes.flatMap { it.bookIds }.groupingBy { it }.eachCount()

    Box(Modifier.fillMaxSize().woodDesk()) {
        Column(Modifier.fillMaxSize()) {
            // ---------- Top bar ----------
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Palette.TopBar.copy(alpha = 0.92f))
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Recipe Box", style = Type.title.copy(fontSize = 36.sp, color = Palette.Cream), modifier = Modifier.weight(1f))
                    InkButton("📲 Receive", onClick = onReceive)
                    Box {
                        InkButton("⋯", onClick = { menuOpen = true })
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(text = { Text("⤓ Export all cards", style = Type.body) }, onClick = { menuOpen = false; onExportAll() })
                            DropdownMenuItem(text = { Text("⤒ Import cards", style = Type.body) }, onClick = { menuOpen = false; onImport() })
                            DropdownMenuItem(text = { Text("✉ Your name on shared cards", style = Type.body) }, onClick = { menuOpen = false; onEditName() })
                            DropdownMenuItem(text = { Text(fridgeMenuLabel, style = Type.body) }, onClick = { menuOpen = false; onFridge() })
                        }
                    }
                }
                if (syncLabel != null) {
                    Text(syncLabel, style = Type.body.copy(fontSize = 15.sp, color = Palette.Cream.copy(alpha = 0.85f)), maxLines = 1)
                }
                Spacer(Modifier.padding(top = 8.dp))
                SearchField(query, placeholder = if (book != null) "Search ${book.name}…" else "Search recipes or ingredients…") { query = it }
                if (categories.isNotEmpty()) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CategoryChip("All", category == null) { category = null }
                        categories.forEach { c -> CategoryChip(c, category == c) { category = if (category == c) null else c } }
                    }
                }
            }

            // ---------- Bookshelf and the desk ----------
            LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 170.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.weight(1f),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "shelf") {
                    Column {
                        BookShelf(
                            books = books,
                            counts = counts,
                            totalCards = recipes.size,
                            selected = book?.id,
                            onSelect = { openBook = it; category = null; onOpenBookChange(it) },
                            onEdit = { bookDialog = it },
                            onNewBook = { newBookDialog = true },
                        )
                        DeskHeading(book, visible.size, query, onEditBook = { book?.let { bookDialog = it } })
                    }
                }
                if (visible.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                        Text(
                            when {
                                query.isNotBlank() || category != null -> "No cards match your search."
                                book != null -> "No cards in this book yet.\nTap + New card, or open a card → Edit → Books to add it."
                                else -> "No cards here yet.\nTap + New card to write one."
                            },
                            style = Type.body.copy(fontSize = 22.sp, color = Palette.Cream, textAlign = TextAlign.Center),
                            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, start = 4.dp, end = 4.dp),
                        )
                    }
                }
                items(visible, key = { it.id }) { r -> DeskCard(r, onClick = { onOpen(r) }) }
            }
        }

        Column(
            Modifier.align(Alignment.BottomEnd).navigationBarsPadding().padding(20.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box {
                InkButton("📷 Scan recipe", onClick = { scanMenuOpen = true })
                DropdownMenu(expanded = scanMenuOpen, onDismissRequest = { scanMenuOpen = false }) {
                    DropdownMenuItem(text = { Text("📷 Take a photo", style = Type.body) }, onClick = { scanMenuOpen = false; onScanPhoto() })
                    DropdownMenuItem(text = { Text("🖼 Choose a photo or PDF", style = Type.body) }, onClick = { scanMenuOpen = false; onScanFile() })
                }
            }
            InkButton("+ New card", color = Palette.Yellow, onClick = { onNew(book?.id) })
        }
    }

    if (newBookDialog) {
        BookDialog(
            existing = null,
            onSave = { name, color -> onSaveBook(null, name, color); newBookDialog = false },
            onDelete = null,
            onDismiss = { newBookDialog = false },
        )
    }
    bookDialog?.let { b ->
        BookDialog(
            existing = b,
            onSave = { name, color -> onSaveBook(b, name, color); bookDialog = null },
            onDelete = {
                onDeleteBook(b.id)
                if (openBook == b.id) { openBook = null; onOpenBookChange(null) }
                bookDialog = null
            },
            onDismiss = { bookDialog = null },
        )
    }
}

/** What's on the desk: the open book's name, and how many cards match a search. */
@Composable
private fun DeskHeading(book: Book?, count: Int, query: String, onEditBook: () -> Unit) {
    val searching = query.isNotBlank()
    if (book == null && !searching) {
        Spacer(Modifier.height(14.dp))
        return
    }
    Row(Modifier.fillMaxWidth().padding(top = 14.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(
            buildString {
                if (book != null) append("📖 ${book.name}") else append("🔍 All cards")
                append(" · $count card${if (count == 1) "" else "s"}")
                if (searching) append(" matching “${query.trim()}”")
            },
            style = Type.title.copy(fontSize = 24.sp, color = Palette.Cream),
            maxLines = 2,
            modifier = Modifier.weight(1f),
        )
        if (book != null) InkButton("✎ Edit book", onClick = onEditBook)
    }
}

@Composable
private fun SearchField(value: String, placeholder: String, onChange: (String) -> Unit) {
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = Type.body.copy(fontSize = 18.sp),
        cursorBrush = SolidColor(Palette.Ink),
        modifier = Modifier
            .fillMaxWidth()
            .background(Palette.Paper, RoundedCornerShape(7.dp))
            .padding(horizontal = 12.dp, vertical = 9.dp),
        decorationBox = { inner ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("🔍 ", style = Type.body.copy(fontSize = 16.sp))
                Box(Modifier.weight(1f)) {
                    if (value.isEmpty()) Text(placeholder, style = Type.body.copy(fontSize = 18.sp, color = Palette.InkSoft), maxLines = 1)
                    inner()
                }
                if (value.isNotEmpty()) {
                    Text(
                        "✕",
                        style = Type.body.copy(fontSize = 20.sp, color = Palette.InkSoft),
                        modifier = Modifier
                            .semantics { contentDescription = "Clear search" }
                            .clickable { onChange("") }
                            .padding(horizontal = 6.dp),
                    )
                }
            }
        },
    )
}

@Composable
private fun CategoryChip(text: String, selected: Boolean, onClick: () -> Unit) {
    InkButton(text, color = if (selected) Palette.Yellow else Palette.Paper, onClick = onClick)
}
