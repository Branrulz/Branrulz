package com.branrulz.recipebox.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.exifinterface.media.ExifInterface
import java.io.ByteArrayOutputStream
import java.io.File

/**
 * Card photos, kept in the app's private storage as two JPEGs each:
 * a full-size one (up to 1600 px) for viewing and backups, and a small one
 * (up to 360 px) for the desk and for sending by tap or sync.
 */
class PhotoStore(context: Context) : PhotoFiles {

    private val dir = File(context.filesDir, "photos").apply { mkdirs() }
    private val cache = LruCache<String, ImageBitmap>(40)

    class PhotoException(message: String) : Exception(message)

    private fun fullFile(id: String) = File(dir, "$id.jpg")
    private fun smallFile(id: String) = File(dir, "${id}_s.jpg")

    override fun has(id: String) = fullFile(id).exists()
    override fun full(id: String): ByteArray? = fullFile(id).takeIf { it.exists() }?.readBytes()
    override fun small(id: String): ByteArray? = smallFile(id).takeIf { it.exists() }?.readBytes() ?: full(id)

    override fun delete(id: String) {
        fullFile(id).delete()
        smallFile(id).delete()
        cache.remove("$id:s")
        cache.remove("$id:f")
    }

    /** Saves a photo that came from another phone, a file or the sync service. */
    override fun save(id: String, bytes: ByteArray): Boolean {
        if (bytes.size > MAX_INCOMING_BYTES) return false
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return false
        write(id, bmp)
        bmp.recycle()
        return true
    }

    /** Copies a photo the person picked or took into the card's photo. Returns its new id. Run off the main thread. */
    fun importFrom(context: Context, uri: Uri): String {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            ?: throw PhotoException("Couldn't open that photo.")
        if (bounds.outWidth <= 0) throw PhotoException("That isn't a photo Recipe Box can read.")
        val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize(bounds.outWidth, bounds.outHeight, FULL_PX) }
        var bmp = resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts) }
            ?: throw PhotoException("Couldn't open that photo.")
        val rotation = runCatching { resolver.openInputStream(uri)?.use { ExifInterface(it).rotationDegrees } ?: 0 }.getOrDefault(0)
        if (rotation != 0) {
            val turned = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, Matrix().apply { postRotate(rotation.toFloat()) }, true)
            if (turned != bmp) bmp.recycle()
            bmp = turned
        }
        val id = Recipe.newId()
        write(id, bmp)
        bmp.recycle()
        return id
    }

    private fun write(id: String, source: Bitmap) {
        val full = scaled(source, FULL_PX)
        fullFile(id).writeBytes(jpeg(full, 85))
        val small = scaled(source, SMALL_PX)
        smallFile(id).writeBytes(jpeg(small, 70))
        if (full != source) full.recycle()
        if (small != source) small.recycle()
        cache.remove("$id:s")
        cache.remove("$id:f")
    }

    /** Loads a photo for the screen; [small] for the desk, full-size for the open card. Run off the main thread. */
    fun load(id: String, small: Boolean): ImageBitmap? {
        val key = "$id:${if (small) "s" else "f"}"
        cache.get(key)?.let { return it }
        val file = if (small && smallFile(id).exists()) smallFile(id) else fullFile(id)
        if (!file.exists()) return null
        val bmp = BitmapFactory.decodeFile(file.path) ?: return null
        return bmp.asImageBitmap().also { cache.put(key, it) }
    }

    companion object {
        const val FULL_PX = 1600
        const val SMALL_PX = 360
        private const val MAX_INCOMING_BYTES = 8 * 1024 * 1024

        private fun sampleSize(w: Int, h: Int, target: Int): Int {
            var s = 1
            while (maxOf(w, h) / (s * 2) >= target) s *= 2
            return s
        }

        private fun scaled(b: Bitmap, maxPx: Int): Bitmap {
            val longest = maxOf(b.width, b.height)
            if (longest <= maxPx) return b
            val f = maxPx.toFloat() / longest
            return Bitmap.createScaledBitmap(b, (b.width * f).toInt().coerceAtLeast(1), (b.height * f).toInt().coerceAtLeast(1), true)
        }

        private fun jpeg(b: Bitmap, quality: Int): ByteArray =
            ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.JPEG, quality, it) }.toByteArray()
    }
}
