package com.branrulz.recipebox

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap

/** Pictures drawn in code for screenshot tests and store images (no real photos in the repo). */
object TestPictures {
    /** A stand-in food photo for screenshots: a plate of something golden on a wooden table. */
    val dish: ImageBitmap by lazy {
        val bmp = Bitmap.createBitmap(600, 600, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFF8B5A2B.toInt())
        p.color = 0xFF7A4E25.toInt()
        for (y in 0 until 600 step 46) c.drawRect(0f, y.toFloat(), 600f, y + 6f, p)
        p.color = 0xFFF4F1EA.toInt(); c.drawCircle(300f, 300f, 230f, p)
        p.color = 0xFFE4E0D6.toInt(); c.drawCircle(300f, 300f, 175f, p)
        p.color = 0xFFE0A94A.toInt(); c.drawCircle(280f, 290f, 120f, p)
        p.color = 0xFFD8962F.toInt(); c.drawCircle(320f, 320f, 110f, p)
        p.color = 0xFFF3E3A8.toInt(); c.drawRoundRect(RectF(270f, 250f, 340f, 300f), 12f, 12f, p)
        p.color = 0xFF6B3A1C.toInt(); c.drawCircle(250f, 340f, 14f, p); c.drawCircle(350f, 270f, 12f, p)
        bmp.asImageBitmap()
    }

}
