package com.branrulz.recipebox.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.layout
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.branrulz.recipebox.data.CardColor
import com.branrulz.recipebox.data.Recipe

/** Spacing between the ruled lines. Every line of text is exactly this tall. */
val LocalLine = compositionLocalOf { 30.sp }

/** Makes a text style sit exactly on the ruled lines. */
@Composable
fun TextStyle.onLines(): TextStyle = copy(
    lineHeight = LocalLine.current,
    lineHeightStyle = LineHeightStyle(alignment = LineHeightStyle.Alignment.Bottom, trim = LineHeightStyle.Trim.None),
    platformStyle = PlatformTextStyle(includeFontPadding = false),
)

@Composable
fun lineDp(): Dp = with(LocalDensity.current) { LocalLine.current.toDp() }

/**
 * Index-card paper: a red line under a two-line header, then blue ruled lines.
 * Put it on the thing that scrolls so the lines move with the writing.
 */
@Composable
fun Modifier.ruledPaper(color: CardColor): Modifier {
    val linePx = with(LocalDensity.current) { LocalLine.current.toPx() }
    // The Modern theme has plain sheets: no ruled lines, no colored paper.
    if (isModern) return background(Palette.Paper)
    val ruleColor = Palette.Rule
    return this
        .background(color.paper())
        .drawBehind {
            val rule = 1.dp.toPx()
            var y = linePx * 3 - rule
            while (y < size.height) {
                drawRect(ruleColor, topLeft = Offset(0f, y), size = Size(size.width, rule))
                y += linePx
            }
            drawRect(Palette.MarginRed, topLeft = Offset(0f, linePx * 2 - 1.dp.toPx()), size = Size(size.width, 2.dp.toPx()))
        }
}

/** Rounds a block's height up to whole ruled lines, so writing after it stays on the lines. */
@Composable
fun Modifier.snapToLines(): Modifier {
    val linePx = with(LocalDensity.current) { LocalLine.current.toPx() }
    return layout { measurable, constraints ->
        val p = measurable.measure(constraints.copy(minHeight = 0))
        val lines = kotlin.math.ceil(p.height / linePx).toInt().coerceAtLeast(1)
        val h = (lines * linePx).toInt()
        layout(p.width, h) { p.place(0, (h - p.height) / 2) }
    }
}

/** Content laid out on ruled paper with the standard margins. */
@Composable
fun RuledColumn(
    color: CardColor,
    modifier: Modifier = Modifier,
    bottomLines: Int = 1,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .ruledPaper(color)
            .padding(start = 20.dp, end = 20.dp, bottom = lineDp() * bottomLines),
        content = content,
    )
}

@Composable
fun CardTitle(recipe: Recipe, suffix: String = "", titleSize: TextUnit = 30.sp) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(lineDp() * 2)
            .padding(bottom = 6.dp),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            recipe.title + suffix,
            style = Type.title.copy(fontSize = titleSize, lineHeight = titleSize * 1.05f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (recipe.category.isNotBlank()) CategoryTag(recipe.category)
    }
}

@Composable
fun CategoryTag(text: String) {
    Text(
        text,
        style = Type.body.copy(fontSize = 15.sp, color = Palette.InkSoft),
        maxLines = 1,
        modifier = Modifier
            .padding(bottom = 2.dp)
            .background(Color(0x12000000), RoundedCornerShape(10.dp))
            .padding(horizontal = 8.dp, vertical = 1.dp),
    )
}

@Composable
fun LineText(text: String, style: TextStyle = Type.body, modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE) {
    Text(text, style = style.onLines(), modifier = modifier, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
fun ListLine(marker: String, text: String, markerWidth: Dp = 26.dp, style: TextStyle = Type.body) {
    Row {
        // The handwriting font's bullet is tiny, so draw bullets in the plain font.
        val markerStyle = if (marker == "•") style.copy(fontFamily = FontFamily.Default, fontWeight = FontWeight.Bold) else style
        Text(marker, style = markerStyle.onLines(), modifier = Modifier.width(markerWidth))
        LineText(text, style = style, modifier = Modifier.weight(1f))
    }
}

/** A recipe card as it sits on the desk: tilted, taped, showing the first few ingredients. */
@Composable
fun DeskCard(recipe: Recipe, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val tilt = remember(recipe.id) { tiltFor(recipe.id) }
    val paper = recipe.color.paper()
    Box(modifier = modifier.padding(top = 10.dp).rotate(tilt)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                // Taller with bigger text, so a card shows about as much as at normal size.
                .aspectRatio(5f / (3.4f * LocalLook.current.size.scale))
                .shadow(6.dp, RectangleShape)
                .clipToBounds()
                .semantics { contentDescription = "Open ${recipe.title}" }
                .clickable(role = Role.Button, onClick = onClick)
                .drawWithContent {
                    drawContent()
                    // Fade the last line out so cut-off text looks intentional.
                    val fade = 30.dp.toPx()
                    drawRect(
                        Brush.verticalGradient(listOf(paper.copy(alpha = 0f), paper), startY = size.height - fade, endY = size.height),
                        topLeft = Offset(0f, size.height - fade),
                    )
                },
        ) {
            CompositionLocalProvider(LocalLine provides 28.sp) {
                RuledColumn(recipe.color, Modifier.fillMaxWidth()) {
                    CardTitle(recipe, titleSize = 28.sp)
                    if (recipe.metaLine.isNotEmpty()) LineText(recipe.metaLine, Type.body.copy(color = Palette.InkSoft), maxLines = 1)
                    if (recipe.ingredients.isEmpty()) LineText("No ingredients yet", Type.body.copy(color = Palette.InkSoft))
                    recipe.ingredients.take(8).forEach { ListLine("•", it) }
                }
            }
        }
        // A small Polaroid clipped to the corner.
        recipe.photoId?.let { pid ->
            Polaroid(
                pid,
                small = true,
                tilt = 6f,
                border = 4.dp,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .offset(x = (-14).dp, y = (-12).dp)
                    .size(width = 84.dp, height = 96.dp),
            )
        }
        // A strip of tape holding the card down.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-10).dp)
                .rotate(-2f)
                .size(90.dp, 22.dp)
                .tape(),
        )
    }
}

/** Small, stable tilt per card so the desk looks hand-placed. */
fun tiltFor(id: String): Float = (Math.floorMod(id.hashCode(), 50) / 10f) - 2.5f

/** The folded corner at the bottom right of an open card. Tap it to flip. */
@Composable
fun DogEar(label: String, color: CardColor, onClick: () -> Unit, modifier: Modifier = Modifier, size: Dp = 60.dp) {
    Row(
        modifier = modifier
            .semantics { contentDescription = "Flip card: $label" }
            .clickable(role = Role.Button, onClick = onClick),
        verticalAlignment = Alignment.Bottom,
    ) {
        Text(label, style = Type.label.copy(fontSize = 24.sp), modifier = Modifier.padding(end = 6.dp, bottom = 8.dp))
        val fold = color.fold()
        val deskColor = Palette.DogEarDesk
        Canvas(Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            // Lower-right half: the desk showing where the corner folded away.
            drawPath(Path().apply { moveTo(w, 0f); lineTo(w, h); lineTo(0f, h); close() }, deskColor)
            // Upper-left half: the underside of the paper, folded up.
            drawPath(
                Path().apply { moveTo(0f, 0f); lineTo(w, 0f); lineTo(0f, h); close() },
                Brush.linearGradient(listOf(fold, fold, Color.Black.copy(alpha = 0.18f).compositeOver(fold)), start = Offset(0f, 0f), end = Offset(w, h)),
            )
        }
    }
}

private fun Color.compositeOver(background: Color): Color {
    val a = alpha
    return Color(
        red = red * a + background.red * (1 - a),
        green = green * a + background.green * (1 - a),
        blue = blue * a + background.blue * (1 - a),
        alpha = 1f,
    )
}
