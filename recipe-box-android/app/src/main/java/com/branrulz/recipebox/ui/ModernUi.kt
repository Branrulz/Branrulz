package com.branrulz.recipebox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.branrulz.recipebox.data.Recipe

// ---------- Line icons (24 × 24, drawn with a rounded pen) ----------

private fun circle(cx: Float, cy: Float, r: Float) = "M${cx - r} ${cy}a$r $r 0 1 0 ${2 * r} 0a$r $r 0 1 0 ${-2 * r} 0"

private fun lineIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach {
            addPath(
                addPathNodes(it),
                stroke = SolidColor(Color.Black),
                strokeLineWidth = 1.9f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            )
        }
    }.build()

/** The Modern theme's icons. */
object Ic {
    val home = lineIcon("home", "M3.5 10.5 12 3.5l8.5 7V20a1 1 0 0 1-1 1H15v-6h-6v6H4.5a1 1 0 0 1-1-1z")
    val book = lineIcon("book", "M4.5 19.5v-14A2.5 2.5 0 0 1 7 3h12.5v16H7a2.5 2.5 0 0 0-2.5 2.5Zm0 0A2.5 2.5 0 0 1 7 17h12.5")
    val import = lineIcon("import", "M12 3.5v11M7.5 10l4.5 4.5 4.5-4.5M4.5 15.5v3a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-3")
    val settings = lineIcon("settings", "M4 7h9M17 7h3M4 12h3M11 12h9M4 17h11M19 17h1", circle(15f, 7f, 2f), circle(9f, 12f, 2f), circle(17f, 17f, 2f))
    val search = lineIcon("search", circle(11f, 11f, 6.5f), "m20 20-4.2-4.2")
    val plus = lineIcon("plus", "M12 5v14M5 12h14")
    val clock = lineIcon("clock", circle(12f, 12f, 8.5f), "M12 7.5V12l3 2")
    val users = lineIcon("users", circle(9f, 8.5f, 3.5f), "M3 20c0-3.3 2.7-6 6-6s6 2.7 6 6M16 5a3.5 3.5 0 0 1 0 7M21 20c0-2.7-1.7-5-4-5.8")
    val list = lineIcon("list", "M9 6h11M9 12h11M9 18h11M4.5 6h.01M4.5 12h.01M4.5 18h.01")
    val send = lineIcon("send", "M20.5 3.5 10 14M20.5 3.5 14 20.5l-4-6.5-6.5-4z")
    val tap = lineIcon("tap", "M8.5 9a4.5 4.5 0 0 1 0 6M5.5 6.5a8 8 0 0 1 0 11M15 4h3a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2h-3a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2Z")
    val edit = lineIcon("edit", "M4 20h4L19 9a2.8 2.8 0 0 0-4-4L4 16z")
    val trash = lineIcon("trash", "M4 7h16M10 11v6M14 11v6M6 7l1 12.5a1.5 1.5 0 0 0 1.5 1.5h7a1.5 1.5 0 0 0 1.5-1.5L18 7M9 7V4.5h6V7")
    val heart = lineIcon("heart", "M12 20s-7.5-4.6-7.5-10.2A4.3 4.3 0 0 1 12 7a4.3 4.3 0 0 1 7.5 2.8C19.5 15.4 12 20 12 20Z")
    val more = lineIcon("more", circle(5.5f, 12f, 1.2f), circle(12f, 12f, 1.2f), circle(18.5f, 12f, 1.2f))
    val back = lineIcon("back", "m15 18-6-6 6-6")
    val chev = lineIcon("chev", "m9 6 6 6-6 6")
    val check = lineIcon("check", "m5 12.5 4.5 4.5L19 7.5")
    val close = lineIcon("close", "M6.5 6.5l11 11M17.5 6.5l-11 11")
    val camera = lineIcon("camera", "M4 8.5h3l2-3h6l2 3h3V19H4z", circle(12f, 13.5f, 3.3f))
    val sparkle = lineIcon("sparkle", "M12 3.5 13.8 10l6.7 2-6.7 2L12 20.5 10.2 14l-6.7-2 6.7-2z")
    val type = lineIcon("type", "M5 7.5V5h14v2.5M12 5v14M9 19h6")
    val moon = lineIcon("moon", "M19.5 14.5A8 8 0 0 1 9.5 4.5a8 8 0 1 0 10 10Z")
    val user = lineIcon("user", circle(12f, 8f, 4f), "M4.5 20.5c0-4 3.4-6.5 7.5-6.5s7.5 2.5 7.5 6.5")
    val save = lineIcon("save", "M5 4h11l3 3v13H5zM8 4v5h7V4M8 20v-6h8v6")
    val text = lineIcon("text", "M4 18 9 6l5 12M5.6 14h6.8M15 18l2.5-6 2.5 6M15.8 16.2h3.4")
    val info = lineIcon("info", circle(12f, 12f, 8.5f), "M12 11v5M12 8h.01")
    val file = lineIcon("file", "M14 3.5H7a2 2 0 0 0-2 2v13a2 2 0 0 0 2 2h10a2 2 0 0 0 2-2V8.5zM14 3.5v5h5")
    val photo = lineIcon("photo", "M5 4.5h14a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1H5a1 1 0 0 1-1-1v-13a1 1 0 0 1 1-1Z", circle(9f, 9.5f, 1.6f), "m20 15.5-5-5-9 9")
    val export = lineIcon("export", "M12 14.5v-11M7.5 8 12 3.5 16.5 8M4.5 15.5v3a2 2 0 0 0 2 2h11a2 2 0 0 0 2-2v-3")
    val gift = lineIcon("gift", "M4 9h16v3H4zM5.5 12v8.5h13V12M12 9v11.5M12 9C10 4.5 6.5 5.5 7.5 7.5 8.3 9 12 9 12 9Zm0 0c2-4.5 5.5-3.5 4.5-1.5C15.7 9 12 9 12 9Z")
}

@Composable
fun LineIcon(icon: ImageVector, tint: Color, modifier: Modifier = Modifier, size: Dp = 22.dp, description: String? = null) {
    Icon(icon, contentDescription = description, tint = tint, modifier = modifier.size(size))
}

// ---------- Colors for meals ----------

/** Each usual meal has its own color in the Modern theme. */
@Composable
fun categoryColor(category: String, fallback: Color = M.accent): Color = when (category.trim().lowercase()) {
    "breakfast" -> Color(0xFFE9972B)
    "lunch" -> Color(0xFF3E9C6B)
    "dinner" -> Color(0xFF4C6FD1)
    "sides", "side" -> Color(0xFF9B6BD3)
    "dessert" -> Color(0xFFE2577A)
    else -> fallback
}

/** A recipe's own color: its meal, or its card color if it has no usual meal. */
@Composable
fun recipeColor(r: Recipe): Color = categoryColor(r.category, fallback = r.color.accent())

/** A recipe's title in the lettering chosen in Settings, at about [sp] in Modern's own letters. */
@Composable
fun recipeTitle(sp: Float) =
    if (LocalLook.current.font == CardFont.MODERN) Type.modern(sp, FontWeight.Bold)
    else Type.title.copy(fontSize = (sp * 1.3f).sp(), color = M.ink)

/** A recipe's writing (ingredients, steps) in the lettering chosen in Settings. */
@Composable
fun recipeBody(sp: Float, color: Color = M.ink) =
    if (LocalLook.current.font == CardFont.MODERN) Type.modern(sp, color = color)
    else Type.body.copy(fontSize = (sp * 1.15f).sp(), color = color)

private fun Float.sp() = androidx.compose.ui.unit.TextUnit(this, androidx.compose.ui.unit.TextUnitType.Sp)

// ---------- Surfaces ----------

/** A white (or dark gray) rounded card with a soft shadow. */
@Composable
fun Modifier.mCard(radius: Dp = 20.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    val shadowColor = if (LocalDark.current) Color(0x66000000) else Color(0x1F1E1C19)
    return shadow(4.dp, shape, ambientColor = shadowColor, spotColor = shadowColor).background(M.surface, shape).clip(shape)
}

// ---------- Buttons ----------

enum class ButtonKind { PRIMARY, SECONDARY, TONAL, TEXT, DANGER }

/** The Modern theme's button: at least 48 dp tall, rounded, flat. */
@Composable
fun MButton(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    kind: ButtonKind = ButtonKind.PRIMARY,
    small: Boolean = false,
    large: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val m = M
    val shape = RoundedCornerShape(if (small) 11.dp else if (large) 16.dp else 14.dp)
    val (bg, fg) = when {
        !enabled -> m.surface2 to m.ink3
        kind == ButtonKind.PRIMARY -> m.accent to m.onAccent
        kind == ButtonKind.SECONDARY -> m.surface to m.ink
        kind == ButtonKind.TONAL -> m.accentSoft to m.accentStrong
        kind == ButtonKind.DANGER -> m.dangerSoft to m.danger
        else -> Color.Transparent to m.accentStrong
    }
    Row(
        modifier
            .then(if (kind == ButtonKind.PRIMARY && enabled) Modifier.shadow(6.dp, shape, ambientColor = m.accent, spotColor = m.accent) else Modifier)
            .heightIn(min = if (small) 38.dp else if (large) 56.dp else 48.dp)
            .background(bg, shape)
            .then(if (kind == ButtonKind.SECONDARY && enabled) Modifier.border(1.5.dp, m.line, shape) else Modifier)
            .clip(shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = if (kind == ButtonKind.TEXT) 10.dp else if (small) 14.dp else 20.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) LineIcon(icon, fg, size = if (small) 17.dp else 21.dp)
        Text(text, style = Type.modern(if (small) 14f else if (large) 16.5f else 15.5f, FontWeight.SemiBold, fg), maxLines = 1)
    }
}

enum class IconKind { FILLED, TONAL, OUTLINE, PLAIN, GLASS }

/** A round button with just an icon. */
@Composable
fun MIconButton(icon: ImageVector, description: String, modifier: Modifier = Modifier, kind: IconKind = IconKind.PLAIN, size: Dp = 44.dp, onClick: () -> Unit) {
    val m = M
    val (bg, fg) = when (kind) {
        IconKind.FILLED -> m.accent to m.onAccent
        IconKind.TONAL -> m.accentSoft to m.accentStrong
        IconKind.OUTLINE -> m.surface to m.ink
        IconKind.PLAIN -> Color.Transparent to m.ink
        IconKind.GLASS -> Color(0xE6FFFFFF) to Color(0xFF1E1C19)
    }
    Box(
        modifier
            .size(size)
            .then(if (kind == IconKind.GLASS) Modifier.shadow(4.dp, CircleShape) else Modifier)
            .background(bg, CircleShape)
            .then(if (kind == IconKind.OUTLINE) Modifier.border(1.5.dp, m.line, CircleShape) else Modifier)
            .clip(CircleShape)
            .semantics { contentDescription = description }
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { LineIcon(icon, fg) }
}

/** The big floating "+ New card" button. */
@Composable
fun MFab(text: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val m = M
    val shape = RoundedCornerShape(18.dp)
    Row(
        modifier
            .shadow(10.dp, shape, ambientColor = m.accent, spotColor = m.accent)
            .height(56.dp)
            .background(m.accent, shape)
            .clip(shape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 18.dp, end = 22.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        LineIcon(icon, m.onAccent)
        Text(text, style = Type.modern(15.5f, FontWeight.Bold, m.onAccent))
    }
}

// ---------- Chips and switches ----------

@Composable
fun MChip(text: String, selected: Boolean, dot: Color? = null, onClick: () -> Unit) {
    val m = M
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier
            .height(36.dp)
            .background(if (selected) m.ink else m.surface, shape)
            .then(if (!selected) Modifier.border(1.5.dp, m.line, shape) else Modifier)
            .clip(shape)
            .semantics { this.selected = selected }
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        if (dot != null && !selected) Box(Modifier.size(8.dp).background(dot, CircleShape))
        Text(text, style = Type.modern(13.5f, FontWeight.SemiBold, if (selected) m.bg else m.ink), maxLines = 1)
    }
}

/** Two or three choices side by side, like "Ingredients | Directions". */
@Composable
fun <T> MSegmented(options: List<T>, selected: T, label: (T) -> String, modifier: Modifier = Modifier, onSelect: (T) -> Unit) {
    val m = M
    Row(modifier.background(m.surface2, RoundedCornerShape(14.dp)).padding(4.dp)) {
        options.forEach { o ->
            val on = o == selected
            Box(
                Modifier
                    .weight(1f)
                    .height(40.dp)
                    .then(if (on) Modifier.shadow(1.dp, RoundedCornerShape(11.dp)).background(m.surface, RoundedCornerShape(11.dp)) else Modifier)
                    .clip(RoundedCornerShape(11.dp))
                    .semantics { this.selected = on }
                    .clickable(role = Role.Tab) { onSelect(o) },
                contentAlignment = Alignment.Center,
            ) {
                Text(label(o), style = Type.modern(14.5f, FontWeight.SemiBold, if (on) m.ink else m.ink2), maxLines = 1)
            }
        }
    }
}

/** "A A A": small, normal and big text. */
@Composable
fun TextSizePicker(selected: TextSize, onSelect: (TextSize) -> Unit) {
    val m = M
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        TextSize.entries.forEach { z ->
            val on = z == selected
            Box(
                Modifier
                    .size(width = 40.dp, height = 36.dp)
                    .background(if (on) m.ink else m.surface2, RoundedCornerShape(10.dp))
                    .clip(RoundedCornerShape(10.dp))
                    .semantics { this.selected = on; contentDescription = "${z.label} text" }
                    .clickable(role = Role.RadioButton) { onSelect(z) },
                contentAlignment = Alignment.Center,
            ) {
                Text("A", style = Type.modern(12f + 3f * z.ordinal, FontWeight.Bold, if (on) m.bg else m.ink2))
            }
        }
    }
}

/** A round tick box, for crossing off ingredients. */
@Composable
fun MCheck(checked: Boolean) {
    val m = M
    Box(
        Modifier
            .size(24.dp)
            .background(if (checked) m.accent else Color.Transparent, CircleShape)
            .then(if (!checked) Modifier.border(2.dp, m.line, CircleShape) else Modifier),
        contentAlignment = Alignment.Center,
    ) {
        if (checked) LineIcon(Ic.check, m.onAccent, size = 16.dp)
    }
}

// ---------- Header, search and tabs ----------

/** Big bold screen title, with a small line above it and something on the right. */
@Composable
fun ModernHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier, side: Dp = 20.dp, trailing: @Composable RowScope.() -> Unit = {}) {
    Row(
        modifier.fillMaxWidth().statusBarsPadding().padding(start = side, end = side, top = 14.dp),
        verticalAlignment = Alignment.Bottom,
    ) {
        Column(Modifier.weight(1f)) {
            if (subtitle != null) Text(subtitle, style = Type.modern(14f, FontWeight.Medium, M.ink2), maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(title, style = Type.modern(30f, FontWeight.ExtraBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        trailing()
    }
}

@Composable
fun ModernSearch(value: String, placeholder: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    val m = M
    BasicTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        textStyle = Type.modern(15.5f),
        cursorBrush = SolidColor(m.accent),
        modifier = modifier.fillMaxWidth().mCard(16.dp).heightIn(min = 52.dp),
        decorationBox = { inner ->
            Row(Modifier.padding(start = 16.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                LineIcon(Ic.search, m.ink3)
                Box(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    if (value.isEmpty()) Text(placeholder, style = Type.modern(15.5f, color = m.ink3), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
                if (value.isNotEmpty()) MIconButton(Ic.close, "Clear search", size = 38.dp) { onChange("") }
            }
        },
    )
}

/** The floating tab bar along the bottom. */
@Composable
fun ModernBottomNav(selected: MainTab, onSelect: (MainTab) -> Unit, modifier: Modifier = Modifier) {
    val m = M
    val shape = RoundedCornerShape(26.dp)
    val shadowColor = if (LocalDark.current) Color(0x99000000) else Color(0x331E1C19)
    Row(
        modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = 14.dp)
            .shadow(14.dp, shape, ambientColor = shadowColor, spotColor = shadowColor)
            .background(m.surface, shape)
            .height(72.dp)
            .padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MainTab.entries.forEach { t ->
            val on = t == selected
            val tint = if (on) m.accentStrong else m.ink3
            Column(
                Modifier
                    .weight(1f)
                    .then(t.spot?.let { Modifier.spot(it) } ?: Modifier)
                    .clip(RoundedCornerShape(16.dp))
                    .semantics { this.selected = on; contentDescription = t.label }
                    .clickable(role = Role.Tab) { onSelect(t) }
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    Modifier.size(width = 56.dp, height = 32.dp).background(if (on) m.accentSoft else Color.Transparent, RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center,
                ) { LineIcon(t.lineIcon, tint) }
                Text(t.label, style = Type.modern(11.5f, FontWeight.SemiBold, tint), modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

val MainTab.lineIcon: ImageVector get() = when (this) {
    MainTab.HOME -> Ic.home
    MainTab.BOOKS -> Ic.book
    MainTab.IMPORT -> Ic.import
    MainTab.SETTINGS -> Ic.settings
}

// ---------- Recipe rows ----------

/** One recipe in the Modern list: meal, title, time and servings, with its photo on the right. */
@Composable
fun ModernRecipeRow(recipe: Recipe, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val m = M
    val c = recipeColor(recipe)
    Row(
        modifier
            .fillMaxWidth()
            .mCard()
            .semantics { contentDescription = "Open ${recipe.title}" }
            .clickable(role = Role.Button, onClick = onClick)
            .drawBehind {
                // A colored stripe down the left edge.
                drawRoundRect(c, topLeft = Offset(0f, 14.dp.toPx()), size = Size(4.dp.toPx(), size.height - 28.dp.toPx()), cornerRadius = CornerRadius(2.dp.toPx()))
            }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(start = 6.dp, end = 12.dp)) {
            if (recipe.category.isNotBlank()) {
                Text(recipe.category.uppercase(), style = Type.modern(11.5f, FontWeight.Bold, c).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.5f, androidx.compose.ui.unit.TextUnitType.Sp)), maxLines = 1)
            }
            Text(recipe.title, style = recipeTitle(17f), maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp, bottom = 5.dp))
            MetaRow(recipe)
            val from = recipe.fromLine
            if (from != null) FromChip(from, Modifier.padding(top = 7.dp))
            else if (recipe.ingredients.isNotEmpty()) {
                val more = recipe.ingredients.size - 4
                Text(
                    recipe.ingredients.take(4).joinToString(", ") + if (more > 0) " +$more" else "",
                    style = Type.modern(13f, color = m.ink3),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
        val shape = RoundedCornerShape(14.dp)
        val photo = recipe.photoId
        if (photo != null) {
            CardPhoto(photo, small = true, modifier = Modifier.size(86.dp).clip(shape), placeholder = m.surface2)
        } else {
            Box(Modifier.size(86.dp).background(m.surface2, shape), contentAlignment = Alignment.Center) {
                LineIcon(Ic.camera, m.ink3, size = 26.dp)
            }
        }
    }
}

/** "⏱ 25 min   👥 Serves 4" with line icons. */
@Composable
fun MetaRow(recipe: Recipe) {
    val m = M
    if (recipe.time.isBlank() && recipe.servings.isBlank()) return
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        if (recipe.time.isNotBlank()) IconText(Ic.clock, recipe.time)
        if (recipe.servings.isNotBlank()) {
            val s = recipe.servings.trim()
            IconText(Ic.users, if (s.firstOrNull()?.isDigit() == true && s.all { it.isDigit() }) "Serves $s" else s)
        }
    }
}

@Composable
private fun IconText(icon: ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        LineIcon(icon, M.ink2, size = 16.dp)
        Text(text, style = Type.modern(13f, FontWeight.Medium, M.ink2), maxLines = 1)
    }
}

/** "From Grandma Jo" in a little gray tag. */
@Composable
fun FromChip(text: String, modifier: Modifier = Modifier) {
    val m = M
    Row(
        modifier.background(m.surface2, RoundedCornerShape(8.dp)).padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        LineIcon(Ic.send, m.ink2, size = 14.dp)
        Text(text, style = Type.modern(12.5f, color = m.ink2), maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

// ---------- Settings-style groups ----------

@Composable
fun GroupTitle(text: String) {
    Text(
        text.uppercase(),
        style = Type.modern(12.5f, FontWeight.Bold, M.ink2).copy(letterSpacing = androidx.compose.ui.unit.TextUnit(0.6f, androidx.compose.ui.unit.TextUnitType.Sp)),
        modifier = Modifier.padding(start = 24.dp, top = 18.dp, bottom = 8.dp),
    )
}

@Composable
fun Group(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.padding(horizontal = 20.dp).fillMaxWidth().mCard(), content = content)
}

/** The tinted square behind a settings icon. */
@Composable
fun IconSquare(icon: ImageVector, hue: Color) {
    val dark = LocalDark.current
    val bg = if (dark) hue.copy(alpha = 0.22f) else hue.copy(alpha = 0.13f)
    Box(Modifier.size(38.dp).background(bg, RoundedCornerShape(11.dp)), contentAlignment = Alignment.Center) {
        LineIcon(icon, if (dark) androidx.compose.ui.graphics.lerp(hue, Color.White, 0.25f) else hue)
    }
}

/** One row in a settings group: icon, title, a short line under it, and something on the right. */
@Composable
fun SettingRow(
    icon: ImageVector,
    hue: Color,
    title: String,
    subtitle: String? = null,
    divider: Boolean = true,
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    Column {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
                .heightIn(min = 62.dp)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconSquare(icon, hue)
            Column(Modifier.weight(1f)) {
                Text(title, style = Type.modern(15.5f, FontWeight.SemiBold))
                if (subtitle != null) Text(subtitle, style = Type.modern(13f, color = M.ink2))
            }
            trailing()
        }
        if (divider) Box(Modifier.fillMaxWidth().height(1.dp).background(M.line))
    }
}

/** "Grandma Jo ›" on the right of a row. */
@Composable
fun RowValue(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = Type.modern(14.5f, FontWeight.Medium, M.ink2), maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 150.dp))
        LineIcon(Ic.chev, M.ink3, size = 18.dp)
    }
}

/** Rounded shape used for photos and tiles. */
val TileShape: Shape = RoundedCornerShape(22.dp)
