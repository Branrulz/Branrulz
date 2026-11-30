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

object Palette {
    val Ink = Color(0xFF2B2B3A)
    val InkSoft = Color(0xFF5A5A6E)
    val Rule = Color(0x595090C8)
    val MarginRed = Color(0xB3DC4646)
    val RedText = Color(0xFFD25050)
    val Desk1 = Color(0xFFB98A5E)
    val Desk2 = Color(0xFFA87A4F)
    val TopBar = Color(0xFF3C2614)
    val Cream = Color(0xFFFFF6E0)
    val Yellow = Color(0xFFFFD35C)
    val Danger = Color(0xFFFFB3B3)
    val Paper = Color(0xFFFFFDF6)
    val Scrim = Color(0x991E1208)
    val DogEarDesk = Color(0xFF4A3020)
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

object Type {
    val body = TextStyle(fontFamily = PatrickHand, fontSize = 19.sp, color = Palette.Ink)
    val title = TextStyle(fontFamily = Caveat, fontWeight = FontWeight.Bold, fontSize = 30.sp, color = Palette.Ink)
    val label = TextStyle(fontFamily = Caveat, fontWeight = FontWeight.Bold, fontSize = 23.sp, color = Palette.RedText)
}

@Composable
fun RecipeBoxTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(primary = Palette.Ink, secondary = Palette.Yellow, surface = Palette.Paper),
        content = content,
    )
}

/** The wooden desk everything sits on. */
fun Modifier.woodDesk(): Modifier = this
    .background(Brush.verticalGradient(listOf(Palette.Desk1, Palette.Desk2)))
    .drawBehind {
        val grain = Color(0x09000000)
        var x = 0f
        val step = 9.dp.toPx()
        while (x < size.width) {
            drawRect(grain, topLeft = Offset(x, 0f), size = Size(2.dp.toPx(), size.height))
            x += step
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
