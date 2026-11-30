package com.branrulz.recipebox.scan

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.branrulz.recipebox.data.Recipe
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads the text in a recipe photo or PDF and turns it into a card draft.
 *
 * Uses Google's ML Kit text recognition, which runs on the phone: nothing is
 * uploaded. Play Services downloads the reading model once (usually at
 * install); after that it works offline.
 */
object RecipeScanner {

    class ScanException(message: String) : Exception(message)

    private const val MAX_PDF_PAGES = 4

    suspend fun scan(context: Context, uri: Uri): Recipe {
        val text = readText(context, uri)
        if (text.isBlank()) throw ScanException("Couldn't find any writing in that ${if (isPdf(context, uri)) "PDF" else "picture"}. Try a clearer, closer photo in good light.")
        return RecipeParser.parse(text)
    }

    private fun isPdf(context: Context, uri: Uri): Boolean =
        context.contentResolver.getType(uri) == "application/pdf" || uri.toString().lowercase().endsWith(".pdf")

    private suspend fun readText(context: Context, uri: Uri): String {
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            return if (isPdf(context, uri)) {
                val pages = renderPdf(context, uri)
                val text = StringBuilder()
                for (page in pages) {
                    try {
                        text.append(recognize(recognizer, InputImage.fromBitmap(page, 0))).append('\n')
                    } finally {
                        page.recycle()
                    }
                }
                text.toString()
            } else {
                // fromFilePath also turns sideways phone photos the right way up.
                val image = try {
                    withContext(Dispatchers.IO) { InputImage.fromFilePath(context, uri) }
                } catch (e: Exception) {
                    throw ScanException("Couldn't open that picture.")
                }
                recognize(recognizer, image)
            }
        } finally {
            recognizer.close()
        }
    }

    private suspend fun recognize(recognizer: com.google.mlkit.vision.text.TextRecognizer, image: InputImage): String =
        recognizer.process(image).await().text

    /** Draws the first few PDF pages as pictures so the text can be read from them. */
    private suspend fun renderPdf(context: Context, uri: Uri): List<Bitmap> = withContext(Dispatchers.IO) {
        val fd = try {
            context.contentResolver.openFileDescriptor(uri, "r")
        } catch (e: Exception) {
            null
        } ?: throw ScanException("Couldn't open that PDF.")
        fd.use {
            val renderer = try {
                PdfRenderer(it)
            } catch (e: Exception) {
                throw ScanException("Couldn't open that PDF. It may be password-protected.")
            }
            renderer.use { r ->
                (0 until minOf(r.pageCount, MAX_PDF_PAGES)).map { i ->
                    r.openPage(i).use { page ->
                        // About 1700 px wide: sharp enough for small print, small enough to be quick.
                        val scale = 1700f / page.width
                        val bmp = Bitmap.createBitmap((page.width * scale).toInt(), (page.height * scale).toInt(), Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bmp
                    }
                }
            }
        }
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { cont.resume(it) }
        addOnFailureListener {
            val stillDownloading = it.message?.contains("download", ignoreCase = true) == true
            cont.resumeWithException(
                ScanException(
                    if (stillDownloading) "The text reader is still being set up. Connect to the internet for a minute, then try again."
                    else "The text reader had a problem: ${it.message ?: "unknown error"}",
                ),
            )
        }
        addOnCanceledListener { cont.cancel() }
    }
}
