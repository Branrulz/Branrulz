package com.branrulz.recipebox

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import app.cash.paparazzi.Snapshot
import app.cash.paparazzi.SnapshotHandler
import com.android.resources.Density
import com.android.resources.ScreenOrientation
import com.branrulz.recipebox.data.Book
import com.branrulz.recipebox.data.BookColor
import com.branrulz.recipebox.data.SampleRecipes
import com.branrulz.recipebox.nfc.NfcStatus
import com.branrulz.recipebox.nfc.ReceiveState
import com.branrulz.recipebox.ui.AppLook
import com.branrulz.recipebox.ui.AppTheme
import com.branrulz.recipebox.ui.CardScreen
import com.branrulz.recipebox.ui.DeskCard
import com.branrulz.recipebox.ui.HomeScreen
import com.branrulz.recipebox.ui.LocalLoadPhotosImmediately
import com.branrulz.recipebox.ui.LocalPhotoLoader
import com.branrulz.recipebox.ui.MainTab
import com.branrulz.recipebox.ui.Palette
import com.branrulz.recipebox.ui.ReceiveSheet
import com.branrulz.recipebox.ui.RecipeBoxTheme
import com.branrulz.recipebox.ui.Type
import com.branrulz.recipebox.ui.woodDesk
import org.junit.Rule
import org.junit.Test
import java.lang.reflect.Proxy
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Renders the Google Play store images at full size into app/build/store-assets/:
 * phone screenshots (1080 × 2400), the 512 × 512 app icon and the 1024 × 500
 * feature graphic. These aren't compared against anything; they're for uploading.
 */
class StoreAssets {

    /**
     * Writes each image as-is (no shrinking) as a PNG. The image classes it uses
     * (java.awt) exist when tests run but not in Android's compile-time library,
     * so they're reached through reflection.
     */
    private fun writeFullSize(dir: File): SnapshotHandler {
        val loader = SnapshotHandler::class.java.classLoader
        fun frameHandler(name: String) = Proxy.newProxyInstance(loader, arrayOf(SnapshotHandler.FrameHandler::class.java)) { _, method, args ->
            if (method.name == "handle") {
                dir.mkdirs()
                val image = args!![0]
                val renderedImage = Class.forName("java.awt.image.RenderedImage")
                Class.forName("javax.imageio.ImageIO")
                    .getMethod("write", renderedImage, String::class.java, File::class.java)
                    .invoke(null, image, "png", File(dir, "$name.png"))
            }
            null
        } as SnapshotHandler.FrameHandler
        return Proxy.newProxyInstance(loader, arrayOf(SnapshotHandler::class.java)) { _, method, args ->
            when (method.name) {
                "newFrameHandler" -> frameHandler((args!![0] as Snapshot).name ?: "image")
                else -> null
            }
        } as SnapshotHandler
    }

    @get:Rule
    val paparazzi = Paparazzi(
        // 1080 × 1920: Google Play wants screenshots no more than twice as tall as they are wide.
        deviceConfig = DeviceConfig.PIXEL_6.copy(screenHeight = 1920),
        snapshotHandler = writeFullSize(File("build/store-assets")),
        useDeviceResolution = true, // full size, not shrunk like comparison screenshots
    )

    private val shelf = listOf(
        Book(id = "sample-book-favorites", name = "Family Favorites", color = BookColor.RED),
        Book(id = "b-grandma", name = "Grandma's Recipes", color = BookColor.GREEN),
        Book(id = "b-holiday", name = "Holiday Baking", color = BookColor.MUSTARD),
        Book(id = "b-weeknight", name = "Weeknight Dinners", color = BookColor.BLUE),
    )
    private val cards = SampleRecipes.all.mapIndexed { i, r ->
        when (r.id) {
            "sample-cookies" -> r.copy(bookIds = listOf("b-holiday", "b-grandma"), passedFrom = listOf("Grandma Jo"))
            "sample-chili" -> r.copy(bookIds = r.bookIds + "b-weeknight")
            else -> if (i == 0) r.copy(photoId = "dish") else r
        }
    }

    private fun shot(name: String, look: AppLook = AppLook(), content: @Composable () -> Unit) =
        paparazzi.snapshot(name) {
            RecipeBoxTheme(look) {
                CompositionLocalProvider(LocalPhotoLoader provides { _, _ -> TestPictures.dish }, LocalLoadPhotosImmediately provides true) { content() }
            }
        }

    @Composable
    private fun home(tab: MainTab = MainTab.HOME, look: AppLook = AppLook()) =
        HomeScreen(cards, onOpen = {}, onNew = {}, onReceive = {}, onExportAll = {}, onImport = {}, books = shelf, initialTab = tab, userName = "Grandma Jo", look = look)

    @Test fun screenshot1_home() = shot("screenshot-1-home") { home() }

    @Test fun screenshot2_card() = shot("screenshot-2-card") {
        CardScreen(cards[0], onClose = {}, onEdit = {}, onDelete = {}, onSend = {}, onExport = {}, bookNames = listOf("Family Favorites"))
    }

    @Test fun screenshot3_trade() = shot("screenshot-3-tap-to-trade") {
        val jpeg = ByteArrayOutputStream().also {
            TestPictures.dish.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.JPEG, 80, it)
        }.toByteArray()
        Box(Modifier.fillMaxSize().woodDesk(), contentAlignment = Alignment.Center) {
            ReceiveSheet(ReceiveState.Got(cards[0].copy(passedFrom = listOf("Grandma Jo")), jpeg), NfcStatus.READY, null, {}, {}, {}, {}, inDialog = false)
        }
    }

    @Test fun screenshot4_books() = shot("screenshot-4-books") { home(MainTab.BOOKS) }

    @Test fun screenshot5_import() = shot("screenshot-5-import") { home(MainTab.IMPORT) }

    @Test fun screenshot6_christmas() {
        val christmas = AppLook(theme = AppTheme.CHRISTMAS)
        shot("screenshot-6-christmas", christmas) { home(look = christmas) }
    }

    // ---------- App icon: 512 × 512 ----------

    @Test fun appIcon() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 512, screenHeight = 512, xdpi = 160, ydpi = 160, density = Density.MEDIUM))
        shot("app-icon-512") {
            Canvas(Modifier.fillMaxSize()) {
                drawRect(Brush.verticalGradient(listOf(Color(0xFF5C3B22), Color(0xFF3C2614))))
                // Wood grain.
                var x = 0f
                while (x < size.width) { drawRect(Color(0x10000000), Offset(x, 0f), Size(5f, size.height)); x += 22f }
                rotate(-7f) {
                    val w = 380f; val h = 270f
                    val l = (size.width - w) / 2; val t = (size.height - h) / 2 + 10f
                    drawRect(Color(0x55000000), Offset(l + 12f, t + 14f), Size(w, h))
                    drawRect(Color(0xFFFFF6C4), Offset(l, t), Size(w, h))
                    drawRect(Color(0xFFDC4646), Offset(l, t + 78f), Size(w, 7f))
                    for (i in 0 until 4) drawRect(Color(0x885090C8), Offset(l, t + 120f + i * 38f), Size(w, 3f))
                    drawRect(Color(0xFF2B2B3A), Offset(l + 40f, t + 36f), Size(190f, 16f))
                    drawRect(Color(0xFF2B2B3A).copy(alpha = 0.55f), Offset(l + 40f, t + 104f), Size(150f, 10f))
                    drawRect(Color(0xFF2B2B3A).copy(alpha = 0.55f), Offset(l + 40f, t + 142f), Size(210f, 10f))
                    // Folded corner.
                    val c = 70f
                    drawPath(Path().apply { moveTo(l + w, t + h - c); lineTo(l + w, t + h); lineTo(l + w - c, t + h); close() }, Color(0xFF3C2614))
                    drawPath(Path().apply { moveTo(l + w - c, t + h - c); lineTo(l + w, t + h - c); lineTo(l + w - c, t + h); close() }, Color(0xFFEADC98))
                    // Tape.
                    drawRect(Color(0xBFFFFFFF), Offset(l + w / 2 - 60f, t - 18f), Size(120f, 34f))
                }
            }
        }
    }

    // ---------- Feature graphic: 1024 × 500 ----------

    @Test fun featureGraphic() {
        paparazzi.unsafeUpdateConfig(deviceConfig = DeviceConfig.PIXEL_6.copy(screenWidth = 1024, screenHeight = 500, xdpi = 160, ydpi = 160, density = Density.MEDIUM, orientation = ScreenOrientation.LANDSCAPE))
        shot("feature-graphic-1024x500") {
            Box(Modifier.fillMaxSize().woodDesk()) {
                Row(Modifier.fillMaxSize().padding(start = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.width(430.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        val shadow = Shadow(Color(0x88000000), Offset(2f, 3f), 6f)
                        Text("Recipe Box", style = Type.title.copy(fontSize = 92.sp, color = Palette.Cream, shadow = shadow))
                        Text("Your recipes on index cards.", style = Type.body.copy(fontSize = 30.sp, color = Palette.Cream, shadow = shadow))
                        Text("Share them with a tap.", style = Type.body.copy(fontSize = 30.sp, color = Palette.Cream, shadow = shadow))
                    }
                    Box(Modifier.size(width = 520.dp, height = 500.dp)) {
                        // The cookie card behind and up to the right, the pancakes (with their photo) in front.
                        DeskCard(cards[2], onClick = {}, modifier = Modifier.width(320.dp).offset(x = 175.dp, y = 22.dp).rotate(6f))
                        DeskCard(cards[0], onClick = {}, modifier = Modifier.width(340.dp).offset(x = 0.dp, y = 215.dp).rotate(-4f))
                    }
                }
            }
        }
    }
}
