package com.branrulz.recipebox.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.branrulz.recipebox.data.PhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Where screens load card photos from. Null in previews; screenshot tests can supply a loader. */
val LocalPhotoLoader = compositionLocalOf<((String, Boolean) -> ImageBitmap?)?> { null }

/** Screenshot tests draw in one go, so they load photos straight away instead of in the background. */
val LocalLoadPhotosImmediately = compositionLocalOf { false }

fun PhotoStore.loader(): (String, Boolean) -> ImageBitmap? = { id, small -> load(id, small) }

/** A card photo, loaded in the background. Shows plain paper until it's ready. */
@Composable
fun CardPhoto(
    photoId: String,
    small: Boolean,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholder: Color = Color(0xFFE9E2CD),
) {
    val loader = LocalPhotoLoader.current
    // Previews and screenshot tests draw in one go, so load right away there; the app loads in the background.
    val immediate = if (LocalInspectionMode.current || LocalLoadPhotosImmediately.current) loader?.invoke(photoId, small) else null
    var image by remember(photoId, small, loader) { mutableStateOf(immediate) }
    LaunchedEffect(photoId, small, loader) {
        if (image == null && loader != null) image = withContext(Dispatchers.IO) { loader(photoId, small) }
    }
    Box(modifier.background(if (image == null) placeholder else Color.Transparent)) {
        image?.let { Image(it, contentDescription = "Recipe photo", contentScale = contentScale, modifier = Modifier.fillMaxSize()) }
    }
}

/** The photo in a white Polaroid frame, slightly tilted, with a strip of tape. */
@Composable
fun Polaroid(photoId: String, small: Boolean, modifier: Modifier = Modifier, tilt: Float = 3f, border: Dp = 6.dp) =
    PolaroidFrame(modifier, tilt, border) { CardPhoto(photoId, small, Modifier.fillMaxSize()) }

/** A photo that isn't saved yet (e.g. one that just arrived by tap). */
@Composable
fun Polaroid(image: ImageBitmap, modifier: Modifier = Modifier, tilt: Float = 3f, border: Dp = 6.dp) =
    PolaroidFrame(modifier, tilt, border) {
        Image(image, contentDescription = "Recipe photo", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    }

@Composable
private fun PolaroidFrame(modifier: Modifier, tilt: Float, border: Dp, photo: @Composable () -> Unit) {
    Box(modifier.rotate(tilt)) {
        Box(
            Modifier
                .fillMaxSize()
                .shadow(5.dp, RectangleShape)
                .background(Color(0xFFFDFCF8))
                .padding(start = border, end = border, top = border, bottom = border * 3),
        ) { photo() }
        // A strip of tape holding it on.
        Box(
            Modifier
                .align(Alignment.TopCenter)
                .offset(y = (-8).dp)
                .rotate(-tilt - 2f)
                .size(width = 64.dp, height = 18.dp)
                .background(Color(0x99FFFFFF)),
        )
    }
}

/** The photo filling the screen. Tap anywhere to close. */
@Composable
fun PhotoViewer(photoId: String, onClose: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onClose,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xF0000000))
                .clickable(onClick = onClose),
        ) {
            CardPhoto(photoId, small = false, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Fit, placeholder = Color.Transparent)
        }
    }
}
