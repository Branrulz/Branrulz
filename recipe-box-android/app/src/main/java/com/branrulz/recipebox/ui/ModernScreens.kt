package com.branrulz.recipebox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.branrulz.recipebox.BuildConfig
import com.branrulz.recipebox.data.Book
import com.branrulz.recipebox.data.CardFilter
import com.branrulz.recipebox.data.Categories
import com.branrulz.recipebox.data.Recipe

/** Room left at the bottom of a scrolling screen for the floating tab bar (and the New card button). */
private val NavRoom = 110.dp

// ---------- Home ----------

@Composable
fun ModernCardsScreen(
    recipes: List<Recipe>,
    book: Book?,
    books: List<Book>,
    counts: Map<String, Int>,
    userName: String,
    onOpen: (Recipe) -> Unit,
    onNew: () -> Unit,
    onCloseBook: () -> Unit,
    onSelectBook: (String?) -> Unit,
    onEditBook: (Book) -> Unit,
    /** Sideways only: ⋯ opens Import and Settings. */
    sidewaysMenu: ((MainTab) -> Unit)?,
) {
    val m = M
    val upright = sidewaysMenu == null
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
    val first = userName.trim().substringBefore(' ')

    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            columns = GridCells.Adaptive(340.dp),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = if (upright) NavRoom + 90.dp else 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "top") {
                Column {
                    ModernHeader(
                        title = book?.name ?: "Recipe Box",
                        subtitle = when {
                            book != null -> "Cookbook · ${counts[book.id] ?: 0} cards"
                            first.isNotEmpty() -> "Hi, $first"
                            else -> "Your recipes"
                        },
                        side = 0.dp,
                    ) {
                        if (book != null) {
                            MIconButton(Ic.edit, "Edit book", kind = IconKind.OUTLINE) { onEditBook(book) }
                            Spacer(Modifier.width(8.dp))
                            MIconButton(Ic.close, "Show all cards", kind = IconKind.OUTLINE, onClick = onCloseBook)
                        } else if (first.isNotEmpty() && upright) {
                            Box(
                                Modifier.size(44.dp).background(Brush.linearGradient(listOf(Color(0xFFF4B183), Color(0xFFE8603C))), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) { Text(first.take(1).uppercase(), style = Type.modern(16f, FontWeight.Bold, Color.White)) }
                        }
                        if (sidewaysMenu != null) {
                            Box {
                                MIconButton(Ic.more, "More", kind = IconKind.OUTLINE, modifier = Modifier.spot(Spot.MORE)) { menuOpen = true }
                                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                                    MenuItem(Ic.import, "Import") { menuOpen = false; sidewaysMenu(MainTab.IMPORT) }
                                    MenuItem(Ic.settings, "Settings") { menuOpen = false; sidewaysMenu(MainTab.SETTINGS) }
                                }
                            }
                        }
                    }
                    ModernSearch(query, if (book != null) "Search ${book.name}" else "Search recipes or ingredients", { query = it }, Modifier.padding(top = 16.dp, bottom = 14.dp).spot(Spot.SEARCH))
                    if (showMeals) Row(Modifier.spot(Spot.CATEGORIES).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MChip("All", category == null) { category = null }
                        categories.forEach { c -> MChip(c, category == c, dot = categoryColor(c)) { category = if (category == c) null else c } }
                    }
                    if (!upright && books.isNotEmpty()) {
                        // Sideways there are no tabs, so the cookbooks sit here.
                        Row(Modifier.horizontalScroll(rememberScrollState()).padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            MChip("All cards", book == null) { onSelectBook(null) }
                            books.forEach { b -> MChip(b.name, book?.id == b.id, dot = b.color.cover()) { onSelectBook(if (book?.id == b.id) null else b.id) } }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 0.dp), verticalAlignment = Alignment.Bottom) {
                        Text(if (query.isNotBlank()) "Results" else "Your cards", style = Type.modern(18f, FontWeight.Bold), modifier = Modifier.weight(1f))
                        Text("${visible.size} card${if (visible.size == 1) "" else "s"}", style = Type.modern(14f, FontWeight.SemiBold, m.accentStrong))
                    }
                }
            }
            if (visible.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                    Text(
                        when {
                            query.isNotBlank() || category != null -> "No cards match your search."
                            book != null -> "No cards in this book yet.\nTap New card, or open a card, tap Edit and pick this book."
                            else -> "No cards here yet.\nTap New card to write one, or bring some in from Import."
                        },
                        style = Type.modern(16f, color = m.ink2).copy(textAlign = TextAlign.Center),
                        modifier = Modifier.fillMaxWidth().padding(top = 30.dp),
                    )
                }
            }
            items(visible, key = { it.id }) { r -> ModernRecipeRow(r, onClick = { onOpen(r) }) }
        }

        MFab(
            "New card", Ic.plus, onClick = onNew,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 20.dp, bottom = if (upright) 100.dp else 20.dp)
                .spot(Spot.NEW_CARD),
        )
    }
}

@Composable
private fun MenuItem(icon: ImageVector, text: String, color: Color = M.ink, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(text, style = Type.modern(15.5f, FontWeight.Medium, color)) },
        leadingIcon = { LineIcon(icon, color) },
        onClick = onClick,
    )
}

// ---------- Books ----------

@Composable
fun ModernBooksScreen(
    books: List<Book>,
    counts: Map<String, Int>,
    totalCards: Int,
    onOpen: (String?) -> Unit,
    onEdit: (Book) -> Unit,
    onNewBook: () -> Unit,
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(150.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = NavRoom),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(span = { GridItemSpan(maxLineSpan) }, key = "top") {
            ModernHeader(
                "Cookbooks",
                subtitle = "${books.size} book${if (books.size == 1) "" else "s"} · $totalCards cards",
                modifier = Modifier.padding(bottom = 6.dp),
                side = 0.dp,
            ) {
                MButton("New book", icon = Ic.plus, kind = ButtonKind.TONAL, small = true, onClick = onNewBook)
            }
        }
        item(key = "all") {
            BookTile("All cards", "$totalCards cards", Ic.list, null, onClick = { onOpen(null) })
        }
        items(books, key = { it.id }) { b ->
            BookTile(b.name, "${counts[b.id] ?: 0} card${if ((counts[b.id] ?: 0) == 1) "" else "s"}", Ic.book, b.color.cover(), onClick = { onOpen(b.id) }, onEdit = { onEdit(b) })
        }
        item(key = "new") {
            val m = M
            Column(
                Modifier
                    .height(190.dp)
                    .border(2.dp, m.line, TileShape)
                    .clip(TileShape)
                    .clickable(role = Role.Button, onClick = onNewBook),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                LineIcon(Ic.plus, m.ink2, size = 26.dp)
                Text("New book", style = Type.modern(15f, FontWeight.SemiBold, m.ink2), modifier = Modifier.padding(top = 8.dp))
            }
        }
    }
}

/** A cookbook as a colored tile, or "All cards" in white when [cover] is null. */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BookTile(name: String, count: String, icon: ImageVector, cover: Color?, onClick: () -> Unit, onEdit: (() -> Unit)? = null) {
    val m = M
    val onTile = if (cover == null) m.ink else Color.White
    Box(
        Modifier
            .height(190.dp)
            .then(
                if (cover == null) Modifier.mCard(22.dp)
                else Modifier.mCard(22.dp).background(Brush.linearGradient(listOf(lerp(cover, Color.White, 0.2f), cover)))
            )
            .semantics { contentDescription = "$name, $count" }
            .combinedClickable(role = Role.Button, onClick = onClick, onLongClick = onEdit),
    ) {
        if (cover != null) Box(Modifier.width(14.dp).fillMaxHeight().background(Color.Black.copy(alpha = 0.14f)))
        // A soft circle in the corner, for a little depth.
        Box(Modifier.align(Alignment.TopEnd).offset(x = 40.dp, y = (-40).dp).size(140.dp).background(if (cover == null) m.accentSoft else Color.White.copy(alpha = 0.12f), CircleShape))
        Column(Modifier.fillMaxSize().padding(start = 24.dp, end = 16.dp, top = 16.dp, bottom = 16.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Box(
                    Modifier.size(40.dp).background(if (cover == null) m.accentSoft else Color.White.copy(alpha = 0.2f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) { LineIcon(icon, if (cover == null) m.accentStrong else Color.White) }
                Spacer(Modifier.weight(1f))
                if (onEdit != null) {
                    Box(
                        Modifier.size(34.dp).clip(CircleShape).semantics { contentDescription = "Edit $name" }.clickable(role = Role.Button, onClick = onEdit),
                        contentAlignment = Alignment.Center,
                    ) { LineIcon(Ic.more, Color.White.copy(alpha = 0.9f)) }
                }
            }
            Column {
                Text(name, style = Type.modern(17f, FontWeight.Bold, onTile), maxLines = 3, overflow = TextOverflow.Ellipsis)
                Text(count, style = Type.modern(13f, FontWeight.Medium, onTile.copy(alpha = 0.85f)))
            }
        }
    }
}

// ---------- Import ----------

@Composable
fun ModernImportScreen(
    onScanPhoto: () -> Unit,
    onScanFile: () -> Unit,
    onOpenFile: () -> Unit,
    onBack: (() -> Unit)?,
) {
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = if (onBack == null) NavRoom else 24.dp)
            .navigationBarsPadding(),
    ) {
        ModernHeader("Import", subtitle = "Bring recipes into your box") { if (onBack != null) MButton("Home", icon = Ic.back, kind = ButtonKind.SECONDARY, small = true, onClick = onBack) }
        Spacer(Modifier.height(10.dp))
        ImportCard(Ic.camera, Color(0xFFE8603C), "Scan a recipe", "Take a photo of a recipe, or pick a photo or PDF. Recipe Box reads it and makes a card for you to check.") {
            MButton("Take a photo", icon = Ic.camera, onClick = onScanPhoto, modifier = Modifier.spot(Spot.PHOTO))
            MButton("Photo or PDF", icon = Ic.photo, kind = ButtonKind.SECONDARY, onClick = onScanFile, modifier = Modifier.spot(Spot.PDF))
        }
        ImportCard(Ic.file, Color(0xFF3E9C6B), "Open a recipe file", "A Recipe Box file someone sent you, or a backup you saved.") {
            MButton("Choose a file", icon = Ic.file, kind = ButtonKind.SECONDARY, onClick = onOpenFile)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ImportCard(icon: ImageVector, hue: Color, title: String, text: String, modifier: Modifier = Modifier, buttons: @Composable () -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 7.dp).then(modifier).fillMaxWidth().mCard().padding(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconSquare(icon, hue)
            Text(title, style = Type.modern(18f, FontWeight.Bold))
        }
        Text(text, style = Type.modern(14.5f, color = M.ink2), modifier = Modifier.padding(top = 10.dp, bottom = 14.dp))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) { buttons() }
    }
}

// ---------- Settings ----------

@Composable
fun ModernSettingsScreen(
    userName: String,
    onEditName: () -> Unit,
    look: AppLook,
    onLookChange: (AppLook) -> Unit,
    onBackUp: () -> Unit,
    onWhatsNew: () -> Unit,
    onTour: () -> Unit,
    onBack: (() -> Unit)?,
) {
    var fontMenu by remember { mutableStateOf(false) }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = if (onBack == null) NavRoom else 24.dp)
            .navigationBarsPadding(),
    ) {
        ModernHeader("Settings") { if (onBack != null) MButton("Home", icon = Ic.back, kind = ButtonKind.SECONDARY, small = true, onClick = onBack) }

        GroupTitle("Appearance")
        Group {
            SettingRow(Ic.sparkle, Color(0xFFE8603C), "Theme", "How the app looks", divider = false)
            Row(
                Modifier.horizontalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                AppTheme.entries.forEach { t ->
                    ThemePreview(t, dark = t.modern && LocalDark.current, label = t.label, selected = look.theme == t, width = 92.dp) { onLookChange(look.withTheme(t)) }
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(M.line))
            if (look.theme.darkColors != null) {
                SettingRow(Ic.moon, Color(0xFF6E6A63), "Dark mode", divider = false)
                MSegmented(DarkMode.entries, look.dark, { it.label }, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp)) { onLookChange(look.copy(dark = it)) }
                Box(Modifier.fillMaxWidth().height(1.dp).background(M.line))
            }
            Box {
                SettingRow(Ic.type, Color(0xFF4C6FD1), "Lettering", onClick = { fontMenu = true }) { RowValue(look.font.label) }
                DropdownMenu(expanded = fontMenu, onDismissRequest = { fontMenu = false }, modifier = Modifier.background(M.surface)) {
                    CardFont.entries.forEach { f ->
                        // Each choice is written in its own lettering, so you can see it before picking.
                        CompositionLocalProvider(LocalLook provides look.copy(font = f)) {
                            DropdownMenuItem(
                                text = { Text(f.label, style = recipeTitle(17f)) },
                                trailingIcon = { if (look.font == f) LineIcon(Ic.check, M.accent) },
                                onClick = { fontMenu = false; onLookChange(look.copy(font = f)) },
                            )
                        }
                    }
                }
            }
            SettingRow(Ic.text, Color(0xFF9B6BD3), "Text size") { TextSizePicker(look.size) { onLookChange(look.copy(size = it)) } }
            SettingRow(Ic.list, Color(0xFFE9972B), "Meal tabs", "Breakfast, Lunch, Dinner… on Home", divider = false) {
                androidx.compose.material3.Switch(
                    checked = look.showMeals,
                    onCheckedChange = { onLookChange(look.copy(showMeals = it)) },
                    colors = androidx.compose.material3.SwitchDefaults.colors(checkedTrackColor = M.accent, checkedThumbColor = Color.White, uncheckedTrackColor = M.surface2, uncheckedBorderColor = M.line),
                )
            }
        }

        GroupTitle("Sharing")
        Group {
            SettingRow(Ic.user, Color(0xFF3E9C6B), "Your name", if (userName.isBlank()) "Not set yet: shown on cards you send" else "On cards you send", divider = false, onClick = onEditName) {
                RowValue(userName.ifBlank { "Set" })
            }
        }

        GroupTitle("Your data")
        Group {
            SettingRow(Ic.save, Color(0xFFE9972B), "Back up your cards", "Includes photos and books", divider = false) {
                MButton("Back up", kind = ButtonKind.TONAL, small = true, onClick = onBackUp)
            }
        }

        GroupTitle("About")
        val context = androidx.compose.ui.platform.LocalContext.current
        Group {
            SettingRow(Ic.heart, Color(0xFFE9972B), "Rate Recipe Box", "Leave a rating on Google Play", onClick = { Rating.openListing(context) }) { LineIcon(Ic.chev, M.ink3, size = 18.dp) }
            SettingRow(Ic.gift, Color(0xFFE2577A), "What's new", "See what changed in this version", onClick = onWhatsNew) { LineIcon(Ic.chev, M.ink3, size = 18.dp) }
            SettingRow(Ic.sparkle, Color(0xFF4C6FD1), "Welcome tour", "Take the tour and pick your style again", divider = false, onClick = onTour) { LineIcon(Ic.chev, M.ink3, size = 18.dp) }
        }
        Text(
            "Recipe Box · version ${BuildConfig.VERSION_NAME}",
            style = Type.modern(13f, color = M.ink3).copy(textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth().padding(top = 18.dp),
        )
    }
}

// ---------- One card, open ----------

private enum class Side(val label: String) { INGREDIENTS("Ingredients"), DIRECTIONS("Directions") }

@Composable
fun ModernCardScreen(
    recipe: Recipe,
    onClose: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onSend: () -> Unit,
    onExport: () -> Unit,
    bookNames: List<String> = emptyList(),
) {
    val m = M
    var side by rememberSaveable(recipe.id) { mutableStateOf(Side.INGREDIENTS) }
    // Ticked-off ingredients, as "0,2,3" so it survives the screen turning.
    var ticked by rememberSaveable(recipe.id) { mutableStateOf("") }
    val tickedSet = ticked.split(',').mapNotNull { it.toIntOrNull() }.toSet()
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf(false) }
    val c = recipeColor(recipe)

    BackHandler(onBack = onClose)

    Box(Modifier.fillMaxSize().background(m.bg)) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 120.dp).navigationBarsPadding()) {
            val photo = recipe.photoId
            val topButtons = @Composable { glass: Boolean ->
                Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    MIconButton(Ic.back, "Back", kind = if (glass) IconKind.GLASS else IconKind.OUTLINE, onClick = onClose)
                    Spacer(Modifier.weight(1f))
                    Box {
                        MIconButton(Ic.more, "More", kind = if (glass) IconKind.GLASS else IconKind.OUTLINE) { menuOpen = true }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }, modifier = Modifier.background(m.surface)) {
                            MenuItem(Ic.export, "Export card") { menuOpen = false; onExport() }
                            MenuItem(Ic.trash, "Delete card", color = m.danger) { menuOpen = false; confirmDelete = true }
                        }
                    }
                }
            }
            if (photo != null) {
                Box(Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp))) {
                    CardPhoto(photo, small = false, placeholder = m.surface2, modifier = Modifier.fillMaxSize().clickable(onClickLabel = "See the photo bigger") { viewingPhoto = true })
                    topButtons(true)
                }
            } else {
                topButtons(false)
            }

            Column(Modifier.padding(start = 20.dp, end = 20.dp, top = 18.dp)) {
                if (recipe.category.isNotBlank()) {
                    Row(
                        Modifier.background(c.copy(alpha = 0.14f), RoundedCornerShape(14.dp)).padding(horizontal = 11.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(Modifier.size(6.dp).background(c, CircleShape))
                        Text(recipe.category, style = Type.modern(12.5f, FontWeight.Bold, if (LocalDark.current) lerp(c, Color.White, 0.2f) else c))
                    }
                }
                Text(recipe.title, style = recipeTitle(27f).copy(fontWeight = FontWeight.ExtraBold), modifier = Modifier.padding(top = 10.dp, bottom = 8.dp))
                recipe.fromLine?.let { FromChip(it, Modifier.padding(bottom = 6.dp)) }
                if (bookNames.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 2.dp)) {
                        LineIcon(Ic.book, m.ink2, size = 16.dp)
                        Text(bookNames.joinToString(", "), style = Type.modern(13.5f, FontWeight.Medium, m.ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                val stats = listOfNotNull(
                    recipe.time.takeIf { it.isNotBlank() }?.let { Triple(Ic.clock, it, "Total time") },
                    recipe.servings.takeIf { it.isNotBlank() }?.let { Triple(Ic.users, it, "Servings") },
                    recipe.ingredients.size.takeIf { it > 0 }?.let { Triple(Ic.list, "$it", "Ingredients") },
                )
                if (stats.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        stats.forEach { (icon, value, label) ->
                            Column(Modifier.weight(1f).mCard(16.dp).padding(12.dp)) {
                                LineIcon(icon, m.accent)
                                Text(value, style = Type.modern(16f, FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                                Text(label, style = Type.modern(12f, FontWeight.Medium, m.ink2), maxLines = 1)
                            }
                        }
                    }
                }

                MSegmented(Side.entries, side, { it.label }, Modifier.padding(top = 18.dp, bottom = 6.dp)) { side = it }

                when (side) {
                    Side.INGREDIENTS -> {
                        if (recipe.ingredients.isEmpty()) Empty("No ingredients listed.")
                        recipe.ingredients.forEachIndexed { i, ing ->
                            val done = i in tickedSet
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable(role = Role.Checkbox) { ticked = (if (done) tickedSet - i else tickedSet + i).joinToString(",") }
                                    .padding(vertical = 12.dp, horizontal = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                            ) {
                                MCheck(done)
                                Text(
                                    ing,
                                    style = recipeBody(15.5f, if (done) m.ink3 else m.ink).copy(
                                        fontWeight = FontWeight.Medium,
                                        textDecoration = if (done) TextDecoration.LineThrough else null,
                                    ),
                                )
                            }
                            Box(Modifier.fillMaxWidth().height(1.dp).background(m.line))
                        }
                        if (recipe.ingredients.isNotEmpty()) {
                            Text("Tap an ingredient to tick it off as you cook.", style = Type.modern(12.5f, color = m.ink3), modifier = Modifier.padding(top = 10.dp))
                        }
                    }
                    Side.DIRECTIONS -> {
                        if (recipe.steps.isEmpty()) Empty("No directions listed.")
                        recipe.steps.forEachIndexed { i, s ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                                Box(Modifier.size(28.dp).background(m.accentSoft, CircleShape), contentAlignment = Alignment.Center) {
                                    Text("${i + 1}", style = Type.modern(13.5f, FontWeight.Bold, m.accentStrong))
                                }
                                Text(s, style = recipeBody(15.5f), modifier = Modifier.weight(1f).padding(top = 3.dp))
                            }
                        }
                        if (recipe.notes.isNotBlank()) {
                            Column(Modifier.padding(top = 12.dp).fillMaxWidth().background(m.surface2, RoundedCornerShape(16.dp)).padding(16.dp)) {
                                Text("Notes", style = Type.modern(13f, FontWeight.Bold, m.ink2))
                                Text(recipe.notes, style = recipeBody(15f).copy(fontStyle = FontStyle.Italic), modifier = Modifier.padding(top = 4.dp))
                            }
                        }
                    }
                }
            }
        }

        // The action bar, fading the list out behind it.
        Row(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(0f to m.bg.copy(alpha = 0f), 0.3f to m.bg))
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = 30.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MButton("Edit", icon = Ic.edit, kind = ButtonKind.SECONDARY, large = true, onClick = onEdit)
            MButton("Send by tap", icon = Ic.tap, large = true, onClick = onSend, modifier = Modifier.weight(1f).spot(Spot.TRADE))
        }
    }

    if (viewingPhoto && recipe.photoId != null) PhotoViewer(recipe.photoId) { viewingPhoto = false }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this card?", style = Type.modern(20f, FontWeight.Bold)) },
            text = { Text("\"${recipe.title}\" will be deleted from your recipe box.", style = Type.modern(15f, color = m.ink2)) },
            confirmButton = { TextButton(onClick = { confirmDelete = false; onDelete() }) { Text("Delete", style = Type.modern(15f, FontWeight.SemiBold, m.danger)) } },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Keep it", style = Type.modern(15f, FontWeight.SemiBold, m.ink)) } },
        )
    }
}

@Composable
private fun Empty(text: String) {
    Text(text, style = Type.modern(15f, color = M.ink2), modifier = Modifier.padding(vertical = 14.dp))
}
