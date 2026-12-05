package com.branrulz.recipebox.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.branrulz.recipebox.R
import com.branrulz.recipebox.data.Provenance
import com.branrulz.recipebox.data.Release

// ---------- Theme previews ----------

/** A tiny picture of a theme: the desk with an index card, or Modern's clean list. */
@Composable
fun MiniTheme(theme: AppTheme, dark: Boolean, modifier: Modifier = Modifier) {
    if (theme.modern) {
        val m = if (dark) ModernDark else ModernLight
        Column(modifier.background(m.bg).padding(8.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.fillMaxWidth(0.55f).height(7.dp).background(m.ink, RoundedCornerShape(3.dp)))
            listOf(Color(0xFFE9972B), Color(0xFF3E9C6B)).forEach { c ->
                Row(Modifier.fillMaxWidth().height(17.dp).background(m.surface, RoundedCornerShape(5.dp)).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.width(2.dp).fillMaxHeight().background(c, RoundedCornerShape(1.dp)))
                    Box(Modifier.padding(start = 4.dp).weight(1f).height(4.dp).background(m.ink3, RoundedCornerShape(2.dp)))
                    Box(Modifier.padding(start = 4.dp).size(11.dp).background(m.surface2, RoundedCornerShape(3.dp)))
                }
            }
            Spacer(Modifier.weight(1f))
            Box(Modifier.align(Alignment.End).size(width = 26.dp, height = 9.dp).background(m.accent, RoundedCornerShape(4.dp)))
        }
    } else {
        CompositionLocalProvider(LocalLook provides LocalLook.current.copy(theme = theme), LocalDark provides false) {
            Column(modifier.woodDesk()) {
                Box(Modifier.fillMaxWidth().height(14.dp).background(theme.colors.topBar))
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxWidth(0.62f).fillMaxHeight(0.62f).background(Color(0xFFFFFDF6))) {
                        Box(Modifier.align(Alignment.TopCenter).offset(y = (-3).dp).size(width = 24.dp, height = 7.dp).tape())
                        Box(Modifier.padding(top = 11.dp).fillMaxWidth().height(1.dp).background(Palette.MarginRed))
                        Box(Modifier.padding(top = 19.dp).fillMaxWidth().height(1.dp).background(Color(0x595090C8)))
                        Box(Modifier.padding(top = 26.dp).fillMaxWidth().height(1.dp).background(Color(0x595090C8)))
                    }
                }
            }
        }
    }
}

/** A theme to pick: its tiny picture, with its name underneath. */
@Composable
fun ThemePreview(theme: AppTheme, dark: Boolean, label: String, selected: Boolean, width: Dp = 96.dp, onClick: () -> Unit) {
    val modern = isModern
    val ring = if (modern) M.accent else Palette.Yellow
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier
            .width(width)
            .semantics { this.selected = selected; contentDescription = "$label theme" }
            .clickable(role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        MiniTheme(
            theme, dark,
            Modifier
                .fillMaxWidth()
                .height(width * 0.78f)
                .border(if (selected) 3.dp else 1.dp, if (selected) ring else Color(0x33000000), shape)
                .padding(if (selected) 3.dp else 1.dp)
                .clip(RoundedCornerShape(11.dp)),
        )
        val style = if (modern) Type.modern(13f, androidx.compose.ui.text.font.FontWeight.SemiBold, if (selected) M.accentStrong else M.ink)
        else Type.body.copy(fontSize = 16.sp)
        Text((if (selected && !modern) "✓ " else "") + label, style = style, maxLines = 1, modifier = Modifier.padding(top = 5.dp))
    }
}

// ---------- The welcome tour ----------

private enum class TourPage { WELCOME, FEATURES, STYLE, NAME }

/** The styles offered in the tour. Modern comes in light and dark. */
private data class StyleChoice(val label: String, val theme: AppTheme, val dark: DarkMode)

private val styleChoices = listOf(
    StyleChoice("Modern", AppTheme.MODERN, DarkMode.LIGHT),
    StyleChoice("Modern dark", AppTheme.MODERN, DarkMode.DARK),
    StyleChoice("Classic", AppTheme.CLASSIC, DarkMode.SYSTEM),
    StyleChoice("Christmas", AppTheme.CHRISTMAS, DarkMode.SYSTEM),
    StyleChoice("New Year's", AppTheme.NEW_YEARS, DarkMode.SYSTEM),
)

/**
 * A short welcome for new people: what the app does, then pick a style (it
 * changes as you tap, so you see it straight away), then your name. "Skip" on
 * every page jumps straight in with whatever's picked so far.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WelcomeTour(
    look: AppLook,
    onLookChange: (AppLook) -> Unit,
    name: String,
    onDone: (name: String) -> Unit,
    /** Which step to open on (0 = the welcome); for screenshot tests. */
    startAt: Int = 0,
) {
    var page by rememberSaveable { mutableStateOf(TourPage.entries[startAt]) }
    var typedName by rememberSaveable { mutableStateOf(name) }
    val last = page == TourPage.NAME
    fun next() { if (last) onDone(typedName) else page = TourPage.entries[page.ordinal + 1] }

    BackHandler(enabled = page != TourPage.WELCOME) { page = TourPage.entries[page.ordinal - 1] }

    Column(Modifier.fillMaxSize().woodDesk().statusBarsPadding().navigationBarsPadding().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Step ${page.ordinal + 1} of ${TourPage.entries.size}", style = tourSmall().copy(color = Palette.Cream.copy(alpha = 0.75f)), modifier = Modifier.padding(start = 8.dp).weight(1f))
            Text(
                "Skip",
                style = tourSmall().copy(color = Palette.Cream),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .semantics { contentDescription = "Skip the welcome tour" }
                    .clickable(role = Role.Button) { onDone(typedName) }
                    .padding(horizontal = 14.dp, vertical = 10.dp),
            )
        }

        // The page sits in the middle of the space; long pages scroll.
        Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
        Column(
            Modifier
                .padding(horizontal = 18.dp)
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .paperShadow()
                .background(Palette.Paper)
                .verticalScroll(rememberScrollState())
                .padding(22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            when (page) {
                TourPage.WELCOME -> {
                    Image(
                        painterResource(R.drawable.welcome_box),
                        contentDescription = null,
                        modifier = Modifier.padding(top = 8.dp).size(150.dp).clip(RoundedCornerShape(34.dp)).align(Alignment.CenterHorizontally),
                    )
                    Text("Welcome to Recipe Box", style = tourTitle().copy(textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
                    Text(
                        "Keep your family's recipes on cards you can search, sort into cookbooks, and share with a tap.",
                        style = tourBody().copy(textAlign = TextAlign.Center),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Text("It takes about a minute. You can skip at any time.", style = tourSmall().copy(color = Palette.InkSoft, textAlign = TextAlign.Center), modifier = Modifier.fillMaxWidth())
                }
                TourPage.FEATURES -> {
                    Text("What you can do", style = tourTitle())
                    Feature("📷", Ic.camera, Color(0xFFE8603C), "Scan any recipe", "Snap a cookbook page or open a PDF, and it becomes a card for you to check.")
                    Feature("📚", Ic.book, Color(0xFF3E9C6B), "Cookbooks", "Group cards into books, like \"Grandma's Recipes\" or \"Holiday Baking\".")
                    Feature("📲", Ic.tap, Color(0xFF4C6FD1), "Share with a tap", "Touch the backs of two phones to pass a card along. It remembers who it came from.")
                    Feature("🔒", Ic.heart, Color(0xFFE2577A), "Yours alone", "Everything stays on your phone. No sign-up, no ads.")
                }
                TourPage.STYLE -> {
                    Text("Pick your style", style = tourTitle())
                    Text("Tap one to try it. You can change it any time in Settings.", style = tourBody().copy(color = Palette.InkSoft))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        styleChoices.forEach { s ->
                            val on = look.theme == s.theme && (!s.theme.modern || (s.dark == DarkMode.DARK) == LocalDark.current)
                            ThemePreview(s.theme, dark = s.dark == DarkMode.DARK, label = s.label, selected = on, width = 92.dp) {
                                onLookChange(look.withTheme(s.theme).copy(dark = if (s.theme.modern) s.dark else look.dark))
                            }
                        }
                    }
                    Text("Lettering", style = tourHeading(), modifier = Modifier.padding(top = 6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CardFont.entries.forEach { f ->
                            // Each choice is written in its own lettering.
                            CompositionLocalProvider(LocalLook provides look.copy(font = f)) {
                                val style = if (f == CardFont.MODERN) Type.modern(15f, androidx.compose.ui.text.font.FontWeight.SemiBold, Palette.Ink) else Type.title.copy(fontSize = 21.sp)
                                TourChoice(f.label, look.font == f, style) { onLookChange(look.copy(font = f)) }
                            }
                        }
                    }
                    Text("Text size", style = tourHeading(), modifier = Modifier.padding(top = 6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextSize.entries.forEach { z ->
                            TourChoice(z.label, look.size == z, tourBody().copy(fontSize = 15.sp * z.scale)) { onLookChange(look.copy(size = z)) }
                        }
                    }
                }
                TourPage.NAME -> {
                    Text("What's your name?", style = tourTitle())
                    Text(
                        "Cards you send will say \"From ${Provenance.cleanName(typedName).ifEmpty { "you" }}\", so recipes keep their story as they're passed around. You can leave this blank.",
                        style = tourBody().copy(color = Palette.InkSoft),
                    )
                    OutlinedTextField(
                        value = typedName,
                        onValueChange = { if (it.length <= Provenance.MAX_NAME) typedName = it },
                        singleLine = true,
                        placeholder = { Text("e.g. Grandma Jo", style = tourBody().copy(color = Palette.InkSoft)) },
                        textStyle = tourBody(),
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Palette.Yellow, cursorColor = Palette.Ink, unfocusedBorderColor = Palette.InkSoft.copy(alpha = 0.5f)),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
        }

        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            // Dots showing how far along you are.
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                TourPage.entries.forEach { p ->
                    val on = p == page
                    Box(Modifier.size(width = if (on) 22.dp else 8.dp, height = 8.dp).background(if (on) Palette.Yellow else Palette.Cream.copy(alpha = 0.4f), CircleShape))
                }
            }
            if (page != TourPage.WELCOME) InkButton("Back", onClick = { page = TourPage.entries[page.ordinal - 1] })
            InkButton(
                when (page) {
                    TourPage.WELCOME -> "Let's go"
                    TourPage.NAME -> "Start cooking"
                    else -> "Next"
                },
                color = Palette.Yellow,
                onClick = ::next,
            )
        }
    }
}

@Composable
private fun Feature(emoji: String, icon: ImageVector, hue: Color, title: String, text: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top) {
        if (isModern) IconSquare(icon, hue) else Text(emoji, fontSize = 28.sp)
        Column(Modifier.weight(1f)) {
            Text(title, style = tourHeading())
            Text(text, style = tourBody().copy(color = Palette.InkSoft))
        }
    }
}

/** One choice in the tour, shown in its own style. */
@Composable
private fun TourChoice(label: String, selected: Boolean, style: TextStyle, onClick: () -> Unit) {
    val modern = isModern
    val shape = RoundedCornerShape(if (modern) 12.dp else 8.dp)
    val bg = when {
        modern && selected -> M.accentSoft
        modern -> M.surface
        selected -> Palette.Yellow
        else -> Palette.Paper
    }
    val edge = when {
        modern && selected -> M.accent
        modern -> M.line
        selected -> Palette.Ink
        else -> Palette.InkSoft.copy(alpha = 0.5f)
    }
    Box(
        Modifier
            .semantics { this.selected = selected }
            .background(bg, shape)
            .border(if (modern) 1.5.dp else 2.dp, edge, shape)
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 14.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) { Text(label, style = style) }
}

@Composable
private fun tourTitle(): TextStyle = if (isModern) Type.modern(26f, androidx.compose.ui.text.font.FontWeight.ExtraBold) else Type.title.copy(fontSize = 34.sp)

@Composable
private fun tourHeading(): TextStyle = if (isModern) Type.modern(17f, androidx.compose.ui.text.font.FontWeight.Bold) else Type.title.copy(fontSize = 25.sp)

@Composable
private fun tourBody(): TextStyle = if (isModern) Type.modern(15.5f, color = M.ink) else Type.body.copy(fontSize = 19.sp)

@Composable
private fun tourSmall(): TextStyle = if (isModern) Type.modern(14f, androidx.compose.ui.text.font.FontWeight.SemiBold, M.ink) else Type.body.copy(fontSize = 17.sp)

// ---------- What's new ----------

/**
 * The note shown once after an update (and from Settings): what changed in each
 * new version. [onTryModern] adds a button to switch to the Modern theme.
 */
@Composable
fun WhatsNewDialog(releases: List<Release>, onDismiss: () -> Unit, onTryModern: (() -> Unit)? = null) {
    Dialog(onDismissRequest = onDismiss) { WhatsNewCard(releases, onDismiss, onTryModern) }
}

/** The What's new note itself (drawn in place for screenshot tests). */
@Composable
fun WhatsNewCard(releases: List<Release>, onDismiss: () -> Unit, onTryModern: (() -> Unit)? = null) {
    run {
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .paperShadow()
                .background(Palette.Paper)
                .padding(22.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                if (isModern) IconSquare(Ic.gift, M.accent) else Text("🎁", fontSize = 30.sp)
                Text("What's new", style = tourTitle())
            }
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                releases.forEach { r ->
                    Text("Version ${r.name}", style = if (isModern) Type.modern(14f, androidx.compose.ui.text.font.FontWeight.Bold, M.accentStrong) else Type.label, modifier = Modifier.padding(top = 6.dp))
                    r.notes.forEach { note ->
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("•", style = tourBody().copy(fontFamily = androidx.compose.ui.text.font.FontFamily.Default))
                            Text(note, style = tourBody(), modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
            @OptIn(ExperimentalLayoutApi::class)
            FlowRow(
                Modifier.fillMaxWidth().padding(top = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onTryModern != null) InkButton("Try Modern", onClick = onTryModern)
                InkButton("Got it", color = Palette.Yellow, onClick = onDismiss)
            }
        }
    }
}
