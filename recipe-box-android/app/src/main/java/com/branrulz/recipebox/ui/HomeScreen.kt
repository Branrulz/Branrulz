package com.branrulz.recipebox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.branrulz.recipebox.data.Book
import com.branrulz.recipebox.data.BookColor
import com.branrulz.recipebox.data.CardFilter
import com.branrulz.recipebox.data.Categories
import com.branrulz.recipebox.data.Recipe

/** The walkthrough spot for each tab (Home has none: the walkthrough starts there). */
val MainTab.spot: Spot? get() = when (this) {
    MainTab.HOME -> null
    MainTab.BOOKS -> Spot.BOOKS
    MainTab.IMPORT -> Spot.IMPORT
    MainTab.SETTINGS -> Spot.SETTINGS
}

/** The four main screens. On an upright phone they're tabs along the bottom. */
enum class MainTab(val label: String, val icon: String) {
    HOME("Home", "🏠"),
    BOOKS("Books", "📚"),
    IMPORT("Import", "📥"),
    SETTINGS("Settings", "⚙️"),
}

/**
 * The main screens. Upright: four tabs at the bottom (Home, Books, Import,
 * Settings), one simple screen each. Sideways: no tabs; Home shows the
 * bookshelf above the cards, and ⋯ opens Import and Settings.
 */
@Composable
fun HomeScreen(
    recipes: List<Recipe>,
    onOpen: (Recipe) -> Unit,
    /** New card; the id is the book that's open, so the card starts in it. */
    onNew: (String?) -> Unit,
    onExportAll: () -> Unit,
    onImport: () -> Unit,
    onScanPhoto: () -> Unit = {},
    onScanFile: () -> Unit = {},
    onEditName: () -> Unit = {},
    look: AppLook = AppLook(),
    onLookChange: (AppLook) -> Unit = {},
    books: List<Book> = emptyList(),
    /** Saves a new book (when the first argument is null) or changes one. */
    onSaveBook: (Book?, String, BookColor) -> Unit = { _, _, _ -> },
    onDeleteBook: (String) -> Unit = {},
    initialBook: String? = null,
    /** Lets the activity remember the open book while a card is open. */
    onOpenBookChange: (String?) -> Unit = {},
    initialTab: MainTab = MainTab.HOME,
    onTabChange: (MainTab) -> Unit = {},
    userName: String = "",
    /** The highlight walkthrough asks for a tab to be shown. */
    showTab: MainTab? = null,
    onWhatsNew: () -> Unit = {},
    onTour: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(initialTab) }
    var openBook by rememberSaveable { mutableStateOf(initialBook) }
    var bookDialog by remember { mutableStateOf<Book?>(null) }
    var newBookDialog by remember { mutableStateOf(false) }

    val book = books.firstOrNull { it.id == openBook }
    if (openBook != null && book == null) openBook = null
    val counts = recipes.flatMap { it.bookIds }.groupingBy { it }.eachCount()

    fun goTo(t: MainTab) { tab = t; onTabChange(t) }
    androidx.compose.runtime.LaunchedEffect(showTab) { showTab?.let(::goTo) }
    fun openBookAt(id: String?) { openBook = id; onOpenBookChange(id) }
    // Back goes one step: out of an open cookbook, then to the Home tab. On Home itself the
    // activity decides (a quick Back does nothing; holding it closes the app).
    androidx.activity.compose.BackHandler(enabled = openBook != null || tab != MainTab.HOME) {
        if (openBook != null) openBookAt(null) else goTo(MainTab.HOME)
    }

    BoxWithConstraints(Modifier.fillMaxSize().woodDesk()) {
        val upright = maxHeight >= maxWidth

        @Composable
        fun Cards(showShelf: Boolean) = CardsScreen(
            recipes = recipes,
            book = book,
            books = books,
            counts = counts,
            showShelf = showShelf,
            onOpen = onOpen,
            onNew = { onNew(book?.id) },
            onCloseBook = { openBookAt(null) },
            onSelectBook = ::openBookAt,
            onEditBook = { bookDialog = it },
            onNewBook = { newBookDialog = true },
            sidewaysMenu = if (upright) null else ::goTo,
            padForNavBar = !upright,
        )

        if (isModern) {
            // The Modern theme: flat screens, with a floating tab bar when upright.
            val sideways: ((MainTab) -> Unit)? = if (upright) null else ::goTo
            @Composable
            fun ModernCards() = ModernCardsScreen(
                recipes, book, books, counts, userName, onOpen,
                onNew = { onNew(book?.id) }, onCloseBook = { openBookAt(null) }, onSelectBook = ::openBookAt,
                onEditBook = { bookDialog = it }, sidewaysMenu = sideways,
            )
            val back: (() -> Unit)? = if (upright) null else ({ goTo(MainTab.HOME) })
            when (tab) {
                MainTab.HOME -> ModernCards()
                MainTab.BOOKS -> if (upright) ModernBooksScreen(books, counts, recipes.size,
                    onOpen = { openBookAt(it); goTo(MainTab.HOME) }, onEdit = { bookDialog = it }, onNewBook = { newBookDialog = true }) else ModernCards()
                MainTab.IMPORT -> ModernImportScreen(onScanPhoto, onScanFile, onImport, onBack = back)
                MainTab.SETTINGS -> ModernSettingsScreen(userName, onEditName, look, onLookChange, onExportAll, onWhatsNew, onTour, onBack = back)
            }
            if (upright) ModernBottomNav(tab, ::goTo, Modifier.align(Alignment.BottomCenter))
        } else if (upright) {
            Column(Modifier.fillMaxSize()) {
                Box(Modifier.weight(1f)) {
                    when (tab) {
                        MainTab.HOME -> Cards(showShelf = false)
                        MainTab.BOOKS -> BooksScreen(books, counts, recipes.size, book?.id,
                            onOpen = { openBookAt(it); goTo(MainTab.HOME) },
                            onEdit = { bookDialog = it }, onNewBook = { newBookDialog = true })
                        MainTab.IMPORT -> ImportScreen(onScanPhoto, onScanFile, onImport, onBack = null)
                        MainTab.SETTINGS -> SettingsScreen(userName, onEditName, look, onLookChange, onExportAll, onWhatsNew, onTour, onBack = null)
                    }
                }
                BottomTabs(tab, onSelect = ::goTo)
            }
        } else {
            when (tab) {
                MainTab.IMPORT -> ImportScreen(onScanPhoto, onScanFile, onImport, onBack = { goTo(MainTab.HOME) })
                MainTab.SETTINGS -> SettingsScreen(userName, onEditName, look, onLookChange, onExportAll, onWhatsNew, onTour, onBack = { goTo(MainTab.HOME) })
                // Sideways, the bookshelf sits above the cards, so Books and Home are the same screen.
                else -> Cards(showShelf = true)
            }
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
                if (openBook == b.id) openBookAt(null)
                bookDialog = null
            },
            onDismiss = { bookDialog = null },
        )
    }
}

// ---------- Tabs ----------

@Composable
private fun BottomTabs(selected: MainTab, onSelect: (MainTab) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .shadow(8.dp, RectangleShape)
            .background(Palette.TopBar)
            .navigationBarsPadding(),
    ) {
        MainTab.entries.forEach { t ->
            val on = t == selected
            Column(
                Modifier
                    .weight(1f)
                    .then(t.spot?.let { Modifier.spot(it) } ?: Modifier)
                    .semantics { this.selected = on; contentDescription = t.label }
                    .clickable(role = Role.Tab) { onSelect(t) }
                    .padding(top = 6.dp, bottom = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // A little yellow bookmark over the open tab.
                Box(Modifier.padding(bottom = 4.dp).widthIn(min = 28.dp).height(4.dp).background(if (on) Palette.Yellow else Palette.TopBar, RoundedCornerShape(2.dp)))
                Text(t.icon, fontSize = 22.sp)
                Text(t.label, style = Type.body.copy(fontSize = 15.sp, color = if (on) Palette.Yellow else Palette.Cream.copy(alpha = 0.75f)))
            }
        }
    }
}

/** A dark bar across the top with the screen's name. */
@Composable
private fun TopBar(title: String, onBack: (() -> Unit)? = null, actions: @Composable RowScope.() -> Unit = {}, below: @Composable ColumnScope.() -> Unit = {}) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Palette.TopBar.copy(alpha = 0.94f))
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (onBack != null) InkButton("← Home", onClick = onBack)
            Text(
                title,
                style = Type.title.copy(fontSize = 34.sp, color = Palette.Cream),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(start = if (onBack != null) 12.dp else 0.dp),
            )
            actions()
        }
        below()
    }
}

// ---------- Home: the index cards ----------

@Composable
private fun CardsScreen(
    recipes: List<Recipe>,
    book: Book?,
    books: List<Book>,
    counts: Map<String, Int>,
    showShelf: Boolean,
    onOpen: (Recipe) -> Unit,
    onNew: () -> Unit,
    onCloseBook: () -> Unit,
    onSelectBook: (String?) -> Unit,
    onEditBook: (Book) -> Unit,
    onNewBook: () -> Unit,
    /** Sideways only: ⋯ opens Import and Settings. */
    sidewaysMenu: ((MainTab) -> Unit)?,
    padForNavBar: Boolean,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    // The meal tabs can be turned off in Settings; then nothing is filtered by meal.
    val showMeals = LocalLook.current.showMeals
    LaunchedEffect(showMeals) { if (!showMeals) category = null }
    var menuOpen by remember { mutableStateOf(false) }

    val inBook = if (book == null) recipes else recipes.filter { book.id in it.bookIds }
    val categories = Categories.forDesk(inBook)
    if (category != null && category !in categories) category = null
    val visible = CardFilter.apply(recipes, book?.id, category, query)

    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize()) {
            val placeholder = if (book != null) "Search ${book.name}…" else "Search recipes or ingredients…"
            TopBar(
                title = LocalLook.current.theme.colors.titleMark + "Recipe Box",
                actions = {
                    // Sideways there's room for search beside the title, which leaves more height for cards.
                    if (sidewaysMenu != null) {
                        Box(Modifier.weight(1.6f).padding(horizontal = 12.dp).spot(Spot.SEARCH)) { SearchField(query, placeholder) { query = it } }
                    }
                    if (sidewaysMenu != null) {
                        Box {
                            InkButton("⋯", onClick = { menuOpen = true }, modifier = Modifier.spot(Spot.MORE))
                            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                DropdownMenuItem(text = { Text("📥 Import", style = Type.body) }, onClick = { menuOpen = false; sidewaysMenu(MainTab.IMPORT) })
                                DropdownMenuItem(text = { Text("⚙️ Settings", style = Type.body) }, onClick = { menuOpen = false; sidewaysMenu(MainTab.SETTINGS) })
                            }
                        }
                    }
                },
            ) {
                if (sidewaysMenu == null) {
                    Spacer(Modifier.height(8.dp))
                    Box(Modifier.spot(Spot.SEARCH)) { SearchField(query, placeholder) { query = it } }
                }
                if (showMeals) {
                    Row(
                        Modifier.padding(top = 8.dp).spot(Spot.CATEGORIES).horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        CategoryChip("All", category == null) { category = null }
                        categories.forEach { c -> CategoryChip(c, category == c) { category = if (category == c) null else c } }
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 0.dp, bottom = 110.dp),
                verticalArrangement = Arrangement.spacedBy(26.dp),
                horizontalArrangement = Arrangement.spacedBy(24.dp),
                modifier = Modifier.weight(1f),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "heading") {
                    Column {
                        if (showShelf) {
                            BookShelf(books, counts, recipes.size, book?.id, onSelect = onSelectBook, onEdit = onEditBook, onNewBook = onNewBook, scale = 0.8f)
                        }
                        DeskHeading(book, visible.size, query, onCloseBook = onCloseBook, onEditBook = { book?.let(onEditBook) })
                    }
                }
                if (visible.isEmpty()) {
                    item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                        Text(
                            when {
                                query.isNotBlank() || category != null -> "No cards match your search."
                                book != null -> "No cards in this book yet.\nTap + New card, or open a card → Edit → Cookbooks to add it."
                                else -> "No cards here yet.\nTap + New card to write one, or bring some in from Import."
                            },
                            style = Type.body.copy(fontSize = 22.sp, color = Palette.Cream, textAlign = TextAlign.Center),
                            modifier = Modifier.fillMaxWidth().padding(top = 24.dp, start = 4.dp, end = 4.dp),
                        )
                    }
                }
                items(visible, key = { it.id }) { r -> DeskCard(r, onClick = { onOpen(r) }) }
            }
        }

        InkButton(
            "+ New card",
            color = Palette.Yellow,
            onClick = onNew,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .then(if (padForNavBar) Modifier.navigationBarsPadding() else Modifier)
                .padding(20.dp)
                .spot(Spot.NEW_CARD),
        )
    }
}

/** Which book is open (with ✕ to see all cards), and how many cards match a search. */
@Composable
private fun DeskHeading(book: Book?, count: Int, query: String, onCloseBook: () -> Unit, onEditBook: () -> Unit) {
    val searching = query.isNotBlank()
    if (book == null && !searching) {
        Spacer(Modifier.height(18.dp))
        return
    }
    Column(Modifier.fillMaxWidth().padding(top = 14.dp)) {
        if (book != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier
                        .background(book.color.cover(), RoundedCornerShape(18.dp))
                        .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("📖 ${book.name}", style = Type.title.copy(fontSize = 22.sp, color = Palette.Cream), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    Text(
                        "✕",
                        style = Type.body.copy(fontSize = 20.sp, color = Palette.Cream),
                        modifier = Modifier
                            .semantics { contentDescription = "Show all cards" }
                            .clickable(role = Role.Button, onClick = onCloseBook)
                            .padding(horizontal = 10.dp, vertical = 2.dp),
                    )
                }
                Spacer(Modifier.weight(1f))
                Text(
                    "✎ Edit book",
                    style = Type.body.copy(fontSize = 17.sp, color = Palette.Cream),
                    modifier = Modifier.clickable(role = Role.Button, onClick = onEditBook).padding(8.dp),
                )
            }
        }
        if (searching) {
            Text(
                "🔍 $count card${if (count == 1) "" else "s"} matching “${query.trim()}”",
                style = Type.body.copy(fontSize = 19.sp, color = Palette.Cream),
                modifier = Modifier.padding(top = 6.dp),
            )
        }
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

// ---------- Books ----------

@Composable
private fun BooksScreen(
    books: List<Book>,
    counts: Map<String, Int>,
    totalCards: Int,
    selected: String?,
    onOpen: (String?) -> Unit,
    onEdit: (Book) -> Unit,
    onNewBook: () -> Unit,
) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Cookbooks") {
            Text("Tap a book to see its cards.", style = Type.body.copy(fontSize = 17.sp, color = Palette.Cream.copy(alpha = 0.8f)))
        }
        BookGrid(books, counts, totalCards, selected, onOpen, onEdit, onNewBook, Modifier.weight(1f))
    }
}

// ---------- Import ----------

@Composable
private fun ImportScreen(
    onScanPhoto: () -> Unit,
    onScanFile: () -> Unit,
    onOpenFile: () -> Unit,
    onBack: (() -> Unit)?,
) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Import", onBack = onBack) {
            Text("Bring recipes into your box.", style = Type.body.copy(fontSize = 17.sp, color = Palette.Cream.copy(alpha = 0.8f)))
        }
        OptionList(padForNavBar = onBack != null) {
            OptionCard(
                "📷", "Scan a recipe",
                "Take a photo of a recipe, or pick a photo or PDF. Recipe Box reads it and makes a card for you to check.",
            ) {
                InkButton("Take a photo", color = Palette.Yellow, onClick = onScanPhoto, modifier = Modifier.spot(Spot.PHOTO))
                InkButton("Choose a photo or PDF", onClick = onScanFile, modifier = Modifier.spot(Spot.PDF))
            }
            OptionCard(
                "🗂", "Open a recipe file",
                "A Recipe Box file someone sent you, or a backup you saved.",
            ) {
                InkButton("Choose a file", onClick = onOpenFile)
            }
        }
    }
}

// ---------- Settings ----------

@Composable
private fun SettingsScreen(
    userName: String,
    onEditName: () -> Unit,
    look: AppLook,
    onLookChange: (AppLook) -> Unit,
    onBackUp: () -> Unit,
    onWhatsNew: () -> Unit,
    onTour: () -> Unit,
    onBack: (() -> Unit)?,
) {
    Column(Modifier.fillMaxSize()) {
        TopBar("Settings", onBack = onBack)
        OptionList(padForNavBar = onBack != null) {
            OptionCard("🎨", "Theme", "How the app looks.") {
                AppTheme.entries.forEach { t ->
                    ThemeChoice(t, selected = look.theme == t) { onLookChange(look.withTheme(t)) }
                }
            }
            OptionCard("🔤", "Writing", "The lettering on your cards, and how big it is.") {
                CardFont.entries.forEach { f ->
                    // Each choice is written in its own lettering, so you can see it before picking.
                    CompositionLocalProvider(LocalLook provides look.copy(font = f)) {
                        ChoiceButton(f.label, selected = look.font == f, textStyle = Type.title.copy(fontSize = 22.sp)) {
                            onLookChange(look.copy(font = f))
                        }
                    }
                }
            }
            OptionCard("🔍", "Text size", "Bigger writing is easier to read from across the kitchen.") {
                TextSize.entries.forEach { z ->
                    ChoiceButton(z.label, selected = look.size == z, textStyle = Type.body.copy(fontSize = 16.sp * z.scale)) {
                        onLookChange(look.copy(size = z))
                    }
                }
            }
            OptionCard("🍳", "Meal tabs", "The Breakfast, Lunch, Dinner, Sides and Dessert buttons under search on Home.") {
                ChoiceButton("Show", selected = look.showMeals, textStyle = Type.body.copy(fontSize = 18.sp)) { onLookChange(look.copy(showMeals = true)) }
                ChoiceButton("Hide", selected = !look.showMeals, textStyle = Type.body.copy(fontSize = 18.sp)) { onLookChange(look.copy(showMeals = false)) }
            }
            OptionCard(
                "✉", "Your name",
                if (userName.isBlank()) "Cards you send say who they're from. You haven't set your name yet."
                else "Cards you send say “From $userName”.",
            ) {
                InkButton(if (userName.isBlank()) "Set your name" else "Change", onClick = onEditName)
            }
            OptionCard(
                "💾", "Back up your cards",
                "Save every card, with its photo and cookbooks, to one file. Keep it somewhere safe, or use it to move to a new phone.",
            ) {
                InkButton("Back up now", onClick = onBackUp)
            }
            val context = androidx.compose.ui.platform.LocalContext.current
            OptionCard("⭐", "Enjoying Recipe Box?", "A rating on Google Play helps other families find it.") {
                InkButton("Rate on Google Play", onClick = { Rating.openListing(context) })
            }
            OptionCard("🎁", "What's new", "See what changed in this version, or take the welcome tour again to pick your style.") {
                InkButton("What's new", onClick = onWhatsNew)
                InkButton("Welcome tour", onClick = onTour)
            }
            Text(
                "Recipe Box · version ${com.branrulz.recipebox.BuildConfig.VERSION_NAME}",
                style = Type.body.copy(fontSize = 15.sp, color = Palette.Cream.copy(alpha = 0.7f), textAlign = TextAlign.Center),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
    }
}

/** A small preview of a theme's desk and top bar, with its name. */
@Composable
private fun ThemeChoice(theme: AppTheme, selected: Boolean, onClick: () -> Unit) {
    val c = theme.colors
    Column(
        Modifier
            .semantics { this.selected = selected; contentDescription = "${theme.label} theme" }
            .clickable(role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (theme.modern) {
            MiniTheme(
                theme, dark = false,
                Modifier
                    .size(width = 120.dp, height = 90.dp)
                    .border(if (selected) 4.dp else 1.dp, if (selected) c.accent else Palette.InkSoft, RoundedCornerShape(8.dp))
                    .padding(if (selected) 4.dp else 1.dp),
            )
        } else CompositionLocalProvider(LocalLook provides LocalLook.current.copy(theme = theme)) {
            Column(
                Modifier
                    .size(width = 120.dp, height = 90.dp)
                    .border(if (selected) 4.dp else 1.dp, if (selected) c.accent else Palette.InkSoft, RoundedCornerShape(8.dp))
                    .padding(if (selected) 4.dp else 1.dp)
                    .woodDesk(),
            ) {
                Box(Modifier.fillMaxWidth().height(20.dp).background(c.topBar))
                // A tiny index card with its tape.
                Box(Modifier.padding(start = 22.dp, top = 12.dp).size(width = 70.dp, height = 44.dp).background(Palette.Paper)) {
                    Box(Modifier.align(Alignment.TopCenter).size(width = 30.dp, height = 8.dp).tape())
                    Box(Modifier.padding(top = 14.dp).fillMaxWidth().height(1.dp).background(Palette.MarginRed))
                }
            }
        }
        Text((if (selected) "✓ " else "") + theme.label, style = Type.body.copy(fontSize = 17.sp), modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun ChoiceButton(label: String, selected: Boolean, textStyle: androidx.compose.ui.text.TextStyle, onClick: () -> Unit) {
    Box(
        Modifier
            .semantics { this.selected = selected }
            .background(if (selected) Palette.Yellow else Palette.Paper, RoundedCornerShape(8.dp))
            .border(2.dp, if (selected) Palette.Ink else Palette.InkSoft.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(label, style = textStyle)
    }
}

// ---------- Pieces for Import and Settings ----------

@Composable
private fun ColumnScope.OptionList(padForNavBar: Boolean, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier
            .weight(1f)
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .then(if (padForNavBar) Modifier.navigationBarsPadding() else Modifier)
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        content = content,
    )
}

/** One choice, written on an index card: what it is, one plain sentence, and its button(s). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun OptionCard(icon: String, title: String, text: String, modifier: Modifier = Modifier, buttons: @Composable () -> Unit) {
    Column(
        modifier
            .fillMaxWidth()
            .paperShadow(6.dp)
            .background(Palette.Paper)
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(icon, fontSize = 26.sp)
            Text(title, style = Type.title.copy(fontSize = 28.sp), modifier = Modifier.padding(start = 10.dp))
        }
        Text(text, style = Type.body.copy(fontSize = 18.sp, color = Palette.InkSoft), modifier = Modifier.padding(top = 6.dp, bottom = 10.dp))
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            buttons()
        }
    }
}
