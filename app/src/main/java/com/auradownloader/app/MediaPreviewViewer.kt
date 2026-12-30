package com.auradownloader.app

import android.content.Context
import android.os.Build
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.decode.ImageDecoderDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache

@Volatile
private var cachedAuraImageLoader: ImageLoader? = null

/**
 * Shared Coil ImageLoader configured with native animated GIF & animated WebP support
 * plus tuned memory/disk caches for instant, stutter-free scrolling and previews.
 * API 28+ uses ImageDecoderDecoder (GIF, animated WebP, HEIF); API 24-27 uses GifDecoder.
 */
fun getAuraImageLoader(context: Context): ImageLoader {
    cachedAuraImageLoader?.let { return it }
    return synchronized(Unit) {
        cachedAuraImageLoader ?: run {
            val appCtx = context.applicationContext
            ImageLoader.Builder(appCtx)
                .components {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        add(ImageDecoderDecoder.Factory())
                    } else {
                        add(GifDecoder.Factory())
                    }
                }
                .memoryCache {
                    MemoryCache.Builder(appCtx)
                        .maxSizePercent(0.25)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(appCtx.cacheDir.resolve("aura_image_cache"))
                        .maxSizeBytes(64L * 1024L * 1024L)
                        .build()
                }
                .respectCacheHeaders(false)
                .crossfade(180)
                .build()
                .also { cachedAuraImageLoader = it }
        }
    }
}

data class PreviewImageItem(
    val url: String,
    val fallbackUrl: String = "",
    val isGif: Boolean = false
)

fun isAnimatedGifMedia(url: String, label: String = ""): Boolean {
    val u = url.lowercase()
    val l = label.lowercase()
    if (l.contains("gif")) return true
    if (u.contains(".gif") || u.contains("format=gif") || u.contains("fm=gif")) return true
    if (u.contains("image/gif") || u.contains("media.giphy.com") || u.contains("media.tenor.com")) return true
    return false
}

fun findPreviewImageCandidate(result: DownloadResult, fallbackThumbnail: String): PreviewImageItem? {
    // Prefer animated GIF URLs first so GIFs animate live in preview
    val gifQuality = result.qualities.firstOrNull { q ->
        q.url.isNotBlank() && isAnimatedGifMedia(q.url, q.label)
    }
    if (gifQuality != null) {
        return PreviewImageItem(
            url = gifQuality.url,
            fallbackUrl = fallbackThumbnail,
            isGif = true
        )
    }

    // Prefer full-res image/photo quality URL over low-res thumbnail
    val imageQuality = result.qualities.firstOrNull { q ->
        val lbl = q.label.lowercase()
        val u = q.url.lowercase()
        q.url.isNotBlank() && (
            lbl.contains("photo") || lbl.contains("image") || lbl.contains("original") ||
                lbl.contains("hd image") || lbl.contains("jpg") || lbl.contains("png") ||
                u.endsWith(".jpg") || u.endsWith(".jpeg") || u.endsWith(".png") || u.endsWith(".webp")
            ) && !lbl.contains("thumbnail") && !lbl.contains("cover")
    }
    if (imageQuality != null) {
        return PreviewImageItem(
            url = imageQuality.url,
            fallbackUrl = fallbackThumbnail,
            isGif = isAnimatedGifMedia(imageQuality.url, imageQuality.label)
        )
    }

    if (fallbackThumbnail.isNotBlank()) {
        return PreviewImageItem(
            url = fallbackThumbnail,
            fallbackUrl = "",
            isGif = isAnimatedGifMedia(fallbackThumbnail, result.mediaType)
        )
    }

    return null
}

/**
 * Clean inline preview card for photos and animated GIFs:
 * - Uncropped Fit rendering (never slices tall portrait photos or wide GIFs)
 * - Live animated GIF playback via Coil GIF/ImageDecoder
 * - Crisp PHOTO / GIF badge + tap/expand button to open fullscreen zoomable viewer
 */
@Composable
fun InlineMediaPreviewCard(
    item: PreviewImageItem,
    isDarkMode: Boolean,
    subTextColor: Color,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(16.dp)
    val backdropColor = if (isDarkMode) Color(0xFF0E0E12) else Color(0xFFF1F5F9)
    val borderColor = if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color(0xFF0F172A).copy(alpha = 0.10f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 190.dp, max = 320.dp)
            .clip(shape)
            .background(backdropColor)
            .border(1.dp, borderColor, shape)
            .clickable(onClick = onExpand)
            .testTag("photo_preview_card"),
        contentAlignment = Alignment.Center
    ) {
        AuraThumbnailImage(
            url = item.url,
            contentDescription = if (item.isGif) "Animated GIF preview" else "Photo preview",
            contentScale = ContentScale.Fit,
            placeholderIcon = Icons.Filled.Image,
            placeholderTint = subTextColor,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 190.dp, max = 320.dp)
        )

        // Subtle top-left media badge (GIF or PHOTO)
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(10.dp)
                .clip(RoundedCornerShape(20.dp))
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (item.isGif) Icons.Rounded.Gif else Icons.Filled.Image,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(if (item.isGif) 16.dp else 13.dp)
            )
            Spacer(modifier = Modifier.width(3.dp))
            Text(
                text = if (item.isGif) "GIF" else "PHOTO",
                color = Color.White,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp
            )
        }

        // Bottom-right expand button (48dp touch target, crisp 32dp visual circle)
        IconButton(
            onClick = onExpand,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .testTag("photo_preview_expand_button")
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.60f))
                    .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "View fullscreen",
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

/**
 * Fullscreen lightbox viewer supporting photos, animated GIFs, carousel swiping,
 * pinch-to-zoom, panning while zoomed, and double-tap zoom.
 */
@Composable
fun FullscreenImageViewerDialog(
    items: List<PreviewImageItem>,
    initialIndex: Int = 0,
    onDismiss: () -> Unit
) {
    if (items.isEmpty()) return
    val safeInitial = initialIndex.coerceIn(0, items.lastIndex)
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { items.size })
    var isCurrentPageZoomed by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .testTag("fullscreen_image_viewer")
        ) {
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = !isCurrentPageZoomed,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                val item = items[page]
                ZoomableMediaPage(
                    item = item,
                    onZoomChanged = { zoomed ->
                        if (page == pagerState.currentPage) {
                            isCurrentPageZoomed = zoomed
                        }
                    }
                )
            }

            // Subtle top scrim for crisp badge/button readability
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = 0.65f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .align(Alignment.TopCenter)
            ) {
                val activeItem = items.getOrNull(pagerState.currentPage)
                Row(
                    modifier = Modifier.align(Alignment.CenterStart),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (items.size > 1) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 11.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "${pagerState.currentPage + 1} / ${items.size}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    if (activeItem?.isGif == true) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(Color.Black.copy(alpha = 0.56f))
                                .border(0.75.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(20.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Gif,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "GIF",
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .testTag("fullscreen_image_close_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close viewer",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Bottom safe-area helper hint
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 14.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Color.Black.copy(alpha = 0.45f))
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text(
                    text = if (isCurrentPageZoomed) "Double-tap to reset zoom" else "Pinch or double-tap to zoom",
                    color = Color.White.copy(alpha = 0.78f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ZoomableMediaPage(
    item: PreviewImageItem,
    onZoomChanged: (Boolean) -> Unit
) {
    var scale by remember(item.url) { mutableFloatStateOf(1f) }
    var offsetX by remember(item.url) { mutableFloatStateOf(0f) }
    var offsetY by remember(item.url) { mutableFloatStateOf(0f) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val animatedScale by animateFloatAsState(
        targetValue = scale,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "viewer_zoom_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { containerSize = it }
            .pointerInput(item.url) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                            onZoomChanged(false)
                        } else {
                            scale = 2.5f
                            onZoomChanged(true)
                        }
                    }
                )
            }
            .pointerInput(item.url) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 4f)
                    scale = newScale
                    val isZoomed = newScale > 1.05f
                    onZoomChanged(isZoomed)
                    if (isZoomed) {
                        val maxX = (containerSize.width * (newScale - 1f)) / 2f
                        val maxY = (containerSize.height * (newScale - 1f)) / 2f
                        offsetX = (offsetX + pan.x).coerceIn(-maxX, maxX)
                        offsetY = (offsetY + pan.y).coerceIn(-maxY, maxY)
                    } else {
                        offsetX = 0f
                        offsetY = 0f
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AuraThumbnailImage(
            url = item.url,
            contentDescription = if (item.isGif) "Animated GIF fullscreen" else "Photo fullscreen",
            contentScale = ContentScale.Fit,
            placeholderIcon = Icons.Filled.Image,
            placeholderTint = Color.White.copy(alpha = 0.5f),
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = animatedScale
                    scaleY = animatedScale
                    translationX = offsetX
                    translationY = offsetY
                }
        )
    }
}
