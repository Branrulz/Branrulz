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
import com.branrulz.recipebox.data.Recipe

@Composable
fun HomeScreen(
    recipes: List<Recipe>,
    onOpen: (Recipe) -> Unit,
    onNew: () -> Unit,
    onReceive: () -> Unit,
    onExportAll: () -> Unit,
    onImport: () -> Unit,
    onScanPhoto: () -> Unit = {},
    onScanFile: () -> Unit = {},
    onEditName: () -> Unit = {},
    onFridge: () -> Unit = {},
    fridgeMenuLabel: String = "🧊 Link to fridge",
    syncLabel: String? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf<String?>(null) }
    var menuOpen by remember { mutableStateOf(false) }
    var scanMenuOpen by remember { mutableStateOf(false) }

    val categories = recipes.map { it.category }.filter { it.isNotBlank() }.distinct().sorted()
    if (category != null && category !in categories) category = null
    val visible = recipes
        .filter { category == null || it.category == category }
        .filter { it.matches(query) }
        .sortedBy { it.title.lowercase() }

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
                SearchField(query) { query = it }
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

            // ---------- The desk ----------
            if (visible.isEmpty()) {
                Text(
                    if (recipes.isEmpty()) "No cards here yet.\nTap + New card to write one." else "No cards match your search.",
                    style = Type.body.copy(fontSize = 22.sp, color = Palette.Cream, textAlign = TextAlign.Center),
                    modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 24.dp, end = 24.dp),
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(300.dp),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 170.dp),
                    verticalArrangement = Arrangement.spacedBy(26.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    items(visible, key = { it.id }) { r -> DeskCard(r, onClick = { onOpen(r) }) }
                }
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
            InkButton("+ New card", color = Palette.Yellow, onClick = onNew)
        }
    }
}

@Composable
private fun SearchField(value: String, onChange: (String) -> Unit) {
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
            Box {
                if (value.isEmpty()) Text("Search recipes or ingredients…", style = Type.body.copy(fontSize = 18.sp, color = Palette.InkSoft))
                inner()
            }
        },
    )
}

@Composable
private fun CategoryChip(text: String, selected: Boolean, onClick: () -> Unit) {
    InkButton(text, color = if (selected) Palette.Yellow else Palette.Paper, onClick = onClick)
}
