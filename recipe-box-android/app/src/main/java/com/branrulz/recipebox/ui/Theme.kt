package com.branrulz.recipebox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.branrulz.recipebox.R
import com.branrulz.recipebox.data.CardColor

/** The app's look, chosen in Settings: color theme, lettering and text size. */
data class AppLook(
    val theme: AppTheme = AppTheme.CLASSIC,
    val font: CardFont = CardFont.HANDWRITTEN,
    val size: TextSize = TextSize.NORMAL,
)

enum class AppTheme(val key: String, val label: String, val colors: ThemeColors) {
    CLASSIC(
        "classic", "Classic",
        ThemeColors(
            desk1 = Color(0xFFB98A5E), desk2 = Color(0xFFA87A4F), topBar = Color(0xFF3C2614),
            onBar = Color(0xFFFFF6E0), accent = Color(0xFFFFD35C), dogEarDesk = Color(0xFF4A3020),
            pattern = DeskPattern.WOOD_GRAIN, tape = TapeStyle.PLAIN, titleMark = "",
        ),
    ),
    CHRISTMAS(
        "christmas", "Christmas",
        ThemeColors(
            desk1 = Color(0xFF235E3E), desk2 = Color(0xFF17452D), topBar = Color(0xFF8E1B24),
            onBar = Color(0xFFFFF4E6), accent = Color(0xFFF0C24B), dogEarDesk = Color(0xFF17452D),
            pattern = DeskPattern.SNOW, tape = TapeStyle.CANDY_CANE, titleMark = "🎄 ",
        ),
    ),
    NEW_YEARS(
        "newyears", "New Year's",
        ThemeColors(
            desk1 = Color(0xFF1B2450), desk2 = Color(0xFF0C1230), topBar = Color(0xFF0A0F26),
            onBar = Color(0xFFFFF3D6), accent = Color(0xFFE8C66A), dogEarDesk = Color(0xFF0C1230),
            pattern = DeskPattern.CONFETTI, tape = TapeStyle.GOLD_FOIL, titleMark = "🎆 ",
        ),
    );

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

enum class DeskPattern { WOOD_GRAIN, SNOW, CONFETTI }

enum class TapeStyle { PLAIN, CANDY_CANE, GOLD_FOIL }

data class ThemeColors(
    val desk1: Color,
    val desk2: Color,
    /** Top bar and bottom tabs. */
    val topBar: Color,
    /** Light writing on the top bar and desk. */
    val onBar: Color,
    /** Main buttons and the open tab. */
    val accent: Color,
    /** Seen through the folded corner of a card. */
    val dogEarDesk: Color,
    val pattern: DeskPattern,
    /** The tape holding cards and photos down. */
    val tape: TapeStyle,
    /** A little mark before "Recipe Box" in the top bar. */
    val titleMark: String,
)

enum class CardFont(val key: String, val label: String) {
    HANDWRITTEN("handwritten", "Handwritten"),
    TYPEWRITER("typewriter", "Typewriter"),
    EASY("easy", "Easy to read");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: HANDWRITTEN
    }
}

enum class TextSize(val key: String, val label: String, val scale: Float) {
    NORMAL("normal", "Normal", 1f),
    LARGE("large", "Large", 1.15f),
    EXTRA_LARGE("xlarge", "Extra large", 1.3f);

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: NORMAL
    }
}

val LocalLook = staticCompositionLocalOf { AppLook() }

object Palette {
    val Ink = Color(0xFF2B2B3A)
    val InkSoft = Color(0xFF5A5A6E)
    val Rule = Color(0x595090C8)
    val MarginRed = Color(0xB3DC4646)
    val RedText = Color(0xFFD25050)
    val Danger = Color(0xFFFFB3B3)
    val Paper = Color(0xFFFFFDF6)
    val Scrim = Color(0x991E1208)

    // These follow the theme chosen in Settings.
    val Desk1: Color @Composable get() = LocalLook.current.theme.colors.desk1
    val Desk2: Color @Composable get() = LocalLook.current.theme.colors.desk2
    val TopBar: Color @Composable get() = LocalLook.current.theme.colors.topBar
    val Cream: Color @Composable get() = LocalLook.current.theme.colors.onBar
    val Yellow: Color @Composable get() = LocalLook.current.theme.colors.accent
    val DogEarDesk: Color @Composable get() = LocalLook.current.theme.colors.dogEarDesk
}

fun CardColor.paper(): Color = when (this) {
    CardColor.WHITE -> Color(0xFFFFFDF6)
    CardColor.YELLOW -> Color(0xFFFFF6C4)
    CardColor.PINK -> Color(0xFFFFE1E6)
    CardColor.BLUE -> Color(0xFFE2F0FF)
    CardColor.GREEN -> Color(0xFFE4F6DC)
}

/** Colour of the paper's underside, shown on the folded corner. */
fun CardColor.fold(): Color = when (this) {
    CardColor.WHITE -> Color(0xFFE9E2CD)
    CardColor.YELLOW -> Color(0xFFEADC98)
    CardColor.PINK -> Color(0xFFEFC2CA)
    CardColor.BLUE -> Color(0xFFC3D9F0)
    CardColor.GREEN -> Color(0xFFC6E2B9)
}

val Caveat = FontFamily(Font(R.font.caveat_bold, FontWeight.Bold))
val PatrickHand = FontFamily(Font(R.font.patrick_hand, FontWeight.Normal))
val SpecialElite = FontFamily(Font(R.font.special_elite, FontWeight.Normal))
val Atkinson = FontFamily(Font(R.font.atkinson_regular, FontWeight.Normal), Font(R.font.atkinson_bold, FontWeight.Bold))

/** Text styles for the lettering chosen in Settings. */
object Type {
    val body: TextStyle @Composable get() = when (LocalLook.current.font) {
        CardFont.HANDWRITTEN -> TextStyle(fontFamily = PatrickHand, fontSize = 19.sp, color = Palette.Ink)
        CardFont.TYPEWRITER -> TextStyle(fontFamily = SpecialElite, fontSize = 17.sp, color = Palette.Ink)
        CardFont.EASY -> TextStyle(fontFamily = Atkinson, fontSize = 17.sp, color = Palette.Ink)
    }
    val title: TextStyle @Composable get() = when (LocalLook.current.font) {
        CardFont.HANDWRITTEN -> TextStyle(fontFamily = Caveat, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Palette.Ink)
        CardFont.TYPEWRITER -> TextStyle(fontFamily = SpecialElite, fontSize = 30.sp, color = Palette.Ink, textGeometricTransform = TextGeometricTransform(scaleX = 0.8f))
        CardFont.EASY -> TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Palette.Ink, textGeometricTransform = TextGeometricTransform(scaleX = 0.82f))
    }
    val label: TextStyle @Composable get() = title.copy(fontSize = 23.sp, color = Palette.RedText)
}

/**
 * The app's theme. [look] sets the colors, lettering and text size; the text
 * size scales every sp (including the ruled lines), so cards stay neat.
 */
@Composable
fun RecipeBoxTheme(look: AppLook = AppLook(), content: @Composable () -> Unit) {
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalLook provides look,
        LocalDensity provides Density(density.density, density.fontScale * look.size.scale),
    ) {
        MaterialTheme(
            colorScheme = lightColorScheme(primary = Palette.Ink, secondary = Palette.Yellow, surface = Palette.Paper),
            content = content,
        )
    }
}

/** The desk everything sits on: wood grain, or snow on green for Christmas. */
@Composable
fun Modifier.woodDesk(): Modifier {
    val c = LocalLook.current.theme.colors
    return this
        .background(Brush.verticalGradient(listOf(c.desk1, c.desk2)))
        .drawBehind {
            when (c.pattern) {
                DeskPattern.WOOD_GRAIN -> {
                    val grain = Color(0x09000000)
                    var x = 0f
                    val step = 9.dp.toPx()
                    while (x < size.width) {
                        drawRect(grain, topLeft = Offset(x, 0f), size = Size(2.dp.toPx(), size.height))
                        x += step
                    }
                }
                DeskPattern.SNOW -> drawSnow()
                DeskPattern.CONFETTI -> drawConfetti()
            }
        }
}

/** Snowflakes scattered over the desk; the same pattern every time, so it doesn't flicker. */
private fun DrawScope.drawSnow() {
    val cell = 46.dp.toPx()
    val cols = (size.width / cell).toInt() + 1
    val rows = (size.height / cell).toInt() + 1
    for (r in 0 until rows) for (col in 0 until cols) {
        val h = (r * 73856093) xor (col * 19349663)
        val jx = ((h ushr 3) and 0xFF) / 255f
        val jy = ((h ushr 11) and 0xFF) / 255f
        val big = (h and 7) == 0
        val center = Offset((col + jx) * cell, (r + jy) * cell)
        val radius = if (big) 3.2.dp.toPx() else 1.6.dp.toPx() + ((h ushr 19) and 3) * 0.3f.dp.toPx()
        drawCircle(Color.White.copy(alpha = if (big) 0.55f else 0.35f), radius, center)
        if (big) {
            // A little six-pointed flake.
            val arm = 6.dp.toPx()
            for (i in 0 until 3) {
                val a = Math.toRadians(i * 60.0)
                val dx = (kotlin.math.cos(a) * arm).toFloat()
                val dy = (kotlin.math.sin(a) * arm).toFloat()
                drawLine(Color.White.copy(alpha = 0.45f), Offset(center.x - dx, center.y - dy), Offset(center.x + dx, center.y + dy), strokeWidth = 1.2.dp.toPx())
            }
        }
    }
}

/** A strip of tape: plain, candy-cane striped for Christmas, or shiny gold for New Year's. */
@Composable
fun Modifier.tape(): Modifier = when (LocalLook.current.theme.colors.tape) {
    TapeStyle.PLAIN -> background(Color(0x8CFFFFFF))
    TapeStyle.GOLD_FOIL -> background(
        Brush.linearGradient(
            listOf(Color(0xE6B8892E), Color(0xF2F6E3A1), Color(0xE6C9A04A), Color(0xF2FFF1C2), Color(0xE6B8892E)),
        ),
    )
    TapeStyle.CANDY_CANE -> background(Color(0xE6FFFFFF)).drawBehind {
        val stripe = 7.dp.toPx()
        var x = -size.height
        while (x < size.width) {
            val path = androidx.compose.ui.graphics.Path().apply {
                moveTo(x, size.height); lineTo(x + stripe, size.height); lineTo(x + stripe + size.height, 0f); lineTo(x + size.height, 0f); close()
            }
            drawPath(path, Color(0xFFC8102E).copy(alpha = 0.85f))
            x += stripe * 2
        }
    }
}

/** Gold and silver confetti with a few twinkling stars; the same pattern every time. */
private fun DrawScope.drawConfetti() {
    val gold = listOf(Color(0xFFE8C66A), Color(0xFFF6E3A1), Color(0xFFC9A04A))
    val silver = Color(0xFFDCE3F0)
    val cell = 40.dp.toPx()
    val cols = (size.width / cell).toInt() + 1
    val rows = (size.height / cell).toInt() + 1
    for (r in 0 until rows) for (col in 0 until cols) {
        val h = (r * 73856093) xor (col * 19349663) xor 0x5bd1e995
        val jx = ((h ushr 3) and 0xFF) / 255f
        val jy = ((h ushr 11) and 0xFF) / 255f
        val c = Offset((col + jx) * cell, (r + jy) * cell)
        val kind = (h ushr 19) and 15
        val colour = if (kind % 4 == 0) silver else gold[kind % 3]
        when {
            kind < 6 -> drawCircle(colour.copy(alpha = 0.55f), radius = (1.4f + (kind % 3)).dp.toPx(), center = c)
            kind < 11 -> {
                // A little paper rectangle, tumbling at an angle.
                val angle = ((h ushr 23) and 0xFF) / 255f * 180f
                val w = 7.dp.toPx(); val ht = 3.dp.toPx()
                rotate(angle, c) { drawRect(colour.copy(alpha = 0.6f), Offset(c.x - w / 2, c.y - ht / 2), Size(w, ht)) }
            }
            kind < 13 -> {
                // A twinkle: a small four-pointed star.
                val arm = 5.dp.toPx()
                drawLine(Color(0xFFFFF6D8).copy(alpha = 0.75f), Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), strokeWidth = 1.2.dp.toPx())
                drawLine(Color(0xFFFFF6D8).copy(alpha = 0.75f), Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), strokeWidth = 1.2.dp.toPx())
                drawCircle(Color(0xFFFFF6D8).copy(alpha = 0.9f), radius = 1.3.dp.toPx(), center = c)
            }
            else -> Unit // some empty space so it doesn't look crowded
        }
    }
}

/**
 * A chunky button with a hard ink shadow, like it was drawn with a marker.
 */
@Composable
fun InkButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Palette.Paper,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(7.dp)
    Box(
        modifier = modifier
            .padding(end = 3.dp, bottom = 3.dp)
            .drawBehind {
                drawRoundRect(
                    Palette.Ink,
                    topLeft = Offset(3.dp.toPx(), 3.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(7.dp.toPx()),
                )
            }
            .background(if (enabled) color else color.copy(alpha = 0.5f), shape)
            .border(2.dp, Palette.Ink, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = Type.body.copy(fontSize = 18.sp))
    }
}
