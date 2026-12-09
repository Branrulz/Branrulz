package com.branrulz.recipebox.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextGeometricTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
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

/** The app's look, chosen in Settings (or in the welcome tour): theme, lettering, text size and dark mode. */
data class AppLook(
    val theme: AppTheme = AppTheme.CLASSIC,
    val font: CardFont = CardFont.HANDWRITTEN,
    val size: TextSize = TextSize.NORMAL,
    /** Only themes with a dark version (Modern) use this. */
    val dark: DarkMode = DarkMode.SYSTEM,
    /** The Breakfast / Lunch / Dinner… tabs under search on Home. */
    val showMeals: Boolean = true,
) {
    /** Switches theme, and the lettering to match it: clean letters for Modern, handwriting for the paper themes. */
    fun withTheme(t: AppTheme): AppLook = copy(
        theme = t,
        font = when {
            t.modern -> CardFont.MODERN
            font == CardFont.MODERN -> CardFont.HANDWRITTEN
            else -> font
        },
    )
}

enum class AppTheme(val key: String, val label: String, val colors: ThemeColors, val darkColors: ThemeColors? = null) {
    MODERN(
        "modern", "Modern",
        ThemeColors(
            desk1 = Color(0xFFF7F5F1), desk2 = Color(0xFFF7F5F1), topBar = Color(0xFFF7F5F1),
            onBar = Color(0xFF1E1C19), accent = Color(0xFFE8603C), dogEarDesk = Color(0xFFF7F5F1),
            pattern = DeskPattern.NONE, tape = TapeStyle.NONE, titleMark = "", modern = true,
        ),
        darkColors = ThemeColors(
            desk1 = Color(0xFF141312), desk2 = Color(0xFF141312), topBar = Color(0xFF141312),
            onBar = Color(0xFFF4F1EC), accent = Color(0xFFF07450), dogEarDesk = Color(0xFF141312),
            pattern = DeskPattern.NONE, tape = TapeStyle.NONE, titleMark = "", modern = true,
        ),
    ),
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

    val modern: Boolean get() = colors.modern

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: CLASSIC
    }
}

/** Light or dark, for themes that have both. */
enum class DarkMode(val key: String, val label: String) {
    SYSTEM("system", "Match phone"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?) = entries.firstOrNull { it.key == key } ?: SYSTEM
    }
}

enum class DeskPattern { NONE, WOOD_GRAIN, SNOW, CONFETTI }

enum class TapeStyle { NONE, PLAIN, CANDY_CANE, GOLD_FOIL }

data class ThemeColors(
    val desk1: Color,
    val desk2: Color,
    /** Top bar and bottom tabs. */
    val topBar: Color,
    /** Writing on the top bar and desk. */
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
    /** Flat, clean screens instead of index cards on a desk. */
    val modern: Boolean = false,
)

enum class CardFont(val key: String, val label: String) {
    HANDWRITTEN("handwritten", "Handwritten"),
    TYPEWRITER("typewriter", "Typewriter"),
    EASY("easy", "Easy to read"),
    MODERN("modern", "Modern");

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

/** Whether the screen is showing a dark version of the theme (worked out from the look and the phone's setting). */
val LocalDark = staticCompositionLocalOf { false }

/** True when [look] shows dark, given whether the phone itself is in dark mode. */
fun AppLook.showsDark(phoneDark: Boolean): Boolean = theme.darkColors != null && when (dark) {
    DarkMode.SYSTEM -> phoneDark
    DarkMode.LIGHT -> false
    DarkMode.DARK -> true
}

/** The current theme's colors, dark or light. */
val themeColors: ThemeColors
    @Composable get() {
        val t = LocalLook.current.theme
        return if (LocalDark.current) t.darkColors ?: t.colors else t.colors
    }

/** True for the Modern theme: flat screens, rounded cards and line icons. */
val isModern: Boolean @Composable get() = LocalLook.current.theme.modern

/** The Modern theme's colors. */
data class ModernColors(
    val bg: Color, val surface: Color, val surface2: Color,
    val ink: Color, val ink2: Color, val ink3: Color, val line: Color,
    val accent: Color, val accentStrong: Color, val accentSoft: Color, val onAccent: Color,
    val danger: Color, val dangerSoft: Color,
)

val ModernLight = ModernColors(
    bg = Color(0xFFF7F5F1), surface = Color(0xFFFFFFFF), surface2 = Color(0xFFF1EEE8),
    ink = Color(0xFF1E1C19), ink2 = Color(0xFF6E6A63), ink3 = Color(0xFFA29D95), line = Color(0xFFECE8E1),
    accent = Color(0xFFE8603C), accentStrong = Color(0xFFC94B2A), accentSoft = Color(0xFFFDEBE5), onAccent = Color(0xFFFFFFFF),
    danger = Color(0xFFD64545), dangerSoft = Color(0xFFFCE8E8),
)

val ModernDark = ModernColors(
    bg = Color(0xFF141312), surface = Color(0xFF1F1D1B), surface2 = Color(0xFF282623),
    ink = Color(0xFFF4F1EC), ink2 = Color(0xFFA8A39B), ink3 = Color(0xFF77726B), line = Color(0xFF2E2B28),
    accent = Color(0xFFF07450), accentStrong = Color(0xFFFF8E6C), accentSoft = Color(0xFF3A2620), onAccent = Color(0xFF1A0F0B),
    danger = Color(0xFFEF6B6B), dangerSoft = Color(0xFF3A2222),
)

/** Modern colors for the current light or dark mode. */
val M: ModernColors @Composable get() = if (LocalDark.current) ModernDark else ModernLight

object Palette {
    val MarginRed = Color(0xB3DC4646)
    val Scrim = Color(0x991E1208)

    // Writing and paper: dark ink on cream index cards, or the Modern theme's colors.
    val Ink: Color @Composable get() = if (isModern) M.ink else Color(0xFF2B2B3A)
    val InkSoft: Color @Composable get() = if (isModern) M.ink2 else Color(0xFF5A5A6E)
    val Rule: Color @Composable get() = if (isModern) M.line else Color(0x595090C8)
    val RedText: Color @Composable get() = if (isModern) M.danger else Color(0xFFD25050)
    val Danger: Color @Composable get() = if (isModern) M.dangerSoft else Color(0xFFFFB3B3)
    val Paper: Color @Composable get() = if (isModern) M.surface else Color(0xFFFFFDF6)

    // These follow the theme chosen in Settings.
    val Desk1: Color @Composable get() = themeColors.desk1
    val Desk2: Color @Composable get() = themeColors.desk2
    val TopBar: Color @Composable get() = themeColors.topBar
    val Cream: Color @Composable get() = themeColors.onBar
    val Yellow: Color @Composable get() = themeColors.accent
    val DogEarDesk: Color @Composable get() = themeColors.dogEarDesk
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

/** A card's color as a small accent in the Modern theme (the paper colors are too pale there). */
fun CardColor.accent(): Color = when (this) {
    CardColor.WHITE -> Color(0xFFA29D95)
    CardColor.YELLOW -> Color(0xFFE9B52B)
    CardColor.PINK -> Color(0xFFE2577A)
    CardColor.BLUE -> Color(0xFF4C8FD1)
    CardColor.GREEN -> Color(0xFF3E9C6B)
}

val Caveat = FontFamily(Font(R.font.caveat_bold, FontWeight.Bold))
val PatrickHand = FontFamily(Font(R.font.patrick_hand, FontWeight.Normal))
val SpecialElite = FontFamily(Font(R.font.special_elite, FontWeight.Normal))
val Atkinson = FontFamily(Font(R.font.atkinson_regular, FontWeight.Normal), Font(R.font.atkinson_bold, FontWeight.Bold))
val Inter = FontFamily(
    Font(R.font.inter_400, FontWeight.Normal),
    Font(R.font.inter_600, FontWeight.SemiBold),
    Font(R.font.inter_700, FontWeight.Bold),
    Font(R.font.inter_800, FontWeight.ExtraBold),
)

/** Text styles for the lettering chosen in Settings. */
object Type {
    val body: TextStyle @Composable get() = when (LocalLook.current.font) {
        CardFont.HANDWRITTEN -> TextStyle(fontFamily = PatrickHand, fontSize = 19.sp, color = Palette.Ink)
        CardFont.TYPEWRITER -> TextStyle(fontFamily = SpecialElite, fontSize = 17.sp, color = Palette.Ink)
        CardFont.EASY -> TextStyle(fontFamily = Atkinson, fontSize = 17.sp, color = Palette.Ink)
        CardFont.MODERN -> TextStyle(fontFamily = Inter, fontSize = 16.sp, color = Palette.Ink)
    }
    val title: TextStyle @Composable get() = when (LocalLook.current.font) {
        CardFont.HANDWRITTEN -> TextStyle(fontFamily = Caveat, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Palette.Ink)
        CardFont.TYPEWRITER -> TextStyle(fontFamily = SpecialElite, fontSize = 30.sp, color = Palette.Ink, textGeometricTransform = TextGeometricTransform(scaleX = 0.8f))
        CardFont.EASY -> TextStyle(fontFamily = Atkinson, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Palette.Ink, textGeometricTransform = TextGeometricTransform(scaleX = 0.82f))
        CardFont.MODERN -> TextStyle(fontFamily = Inter, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, color = Palette.Ink, letterSpacing = (-0.5).sp)
    }
    val label: TextStyle @Composable get() =
        if (LocalLook.current.font == CardFont.MODERN) TextStyle(fontFamily = Inter, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = if (isModern) M.accentStrong else Color(0xFFD25050))
        else title.copy(fontSize = 23.sp, color = Palette.RedText)

    /** The Modern theme's plain text, always in Inter. */
    @Composable
    fun modern(size: Float, weight: FontWeight = FontWeight.Normal, color: Color = M.ink) =
        TextStyle(fontFamily = Inter, fontWeight = weight, fontSize = size.sp, color = color, letterSpacing = if (size >= 22) (-0.5).sp else 0.sp)
}

/**
 * The app's theme. [look] sets the colors, lettering and text size; the text
 * size scales every sp (including the ruled lines), so cards stay neat.
 */
@Composable
fun RecipeBoxTheme(look: AppLook = AppLook(), content: @Composable () -> Unit) {
    val density = LocalDensity.current
    val dark = look.showsDark(isSystemInDarkTheme())
    CompositionLocalProvider(
        LocalLook provides look,
        LocalDark provides dark,
        LocalDensity provides Density(density.density, density.fontScale * look.size.scale),
    ) {
        val m = M
        val scheme = when {
            look.theme.modern && dark -> darkColorScheme(
                primary = m.accent, onPrimary = m.onAccent, secondary = m.accent, background = m.bg, onBackground = m.ink,
                surface = m.surface, onSurface = m.ink, onSurfaceVariant = m.ink2, surfaceContainerHigh = m.surface,
                surfaceContainer = m.surface, outline = m.line,
            )
            look.theme.modern -> lightColorScheme(
                primary = m.accent, onPrimary = m.onAccent, secondary = m.accent, background = m.bg, onBackground = m.ink,
                surface = m.surface, onSurface = m.ink, onSurfaceVariant = m.ink2, surfaceContainerHigh = m.surface,
                surfaceContainer = m.surface, outline = m.line,
            )
            else -> lightColorScheme(primary = Palette.Ink, secondary = Palette.Yellow, surface = Palette.Paper)
        }
        MaterialTheme(colorScheme = scheme, content = content)
    }
}

/** The desk everything sits on: wood grain, snow, confetti, or the Modern theme's plain background. */
@Composable
fun Modifier.woodDesk(): Modifier {
    val c = themeColors
    if (c.pattern == DeskPattern.NONE) return background(c.desk1)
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
                DeskPattern.NONE -> Unit
            }
        }
}

/** The shadow under a sheet of paper: square for index cards, soft and rounded for Modern. */
@Composable
fun Modifier.paperShadow(elevation: Dp = 10.dp): Modifier =
    if (isModern) {
        val shape = RoundedCornerShape(22.dp)
        shadow(3.dp, shape, ambientColor = Color(0x22000000), spotColor = Color(0x22000000)).clip(shape)
    } else {
        shadow(elevation, RectangleShape)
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
fun Modifier.tape(): Modifier = when (themeColors.tape) {
    TapeStyle.NONE -> this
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
 * A chunky button with a hard ink shadow, like it was drawn with a marker. In
 * the Modern theme it's a flat rounded button instead: the theme's accent color
 * gives a filled main button, red a delete button, anything else an outlined one.
 */
@Composable
fun InkButton(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Palette.Paper,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    if (isModern) {
        val kind = when (color) {
            Palette.Yellow -> ButtonKind.PRIMARY
            Palette.Danger -> ButtonKind.DANGER
            else -> ButtonKind.SECONDARY
        }
        MButton(text, kind = kind, enabled = enabled, onClick = onClick, modifier = modifier)
        return
    }
    val shape = RoundedCornerShape(7.dp)
    val ink = Palette.Ink
    Box(
        modifier = modifier
            .padding(end = 3.dp, bottom = 3.dp)
            .drawBehind {
                drawRoundRect(
                    ink,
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
