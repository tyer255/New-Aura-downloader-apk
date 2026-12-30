package com.auradownloader.app

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

data class PreviewVideoCandidate(
    val url: String,
    val badgeLabel: String
)

fun findPreviewVideoCandidate(result: DownloadResult): PreviewVideoCandidate? {
    if (result.isSpotify || result.mediaType.equals("audio", ignoreCase = true)) return null

    val videoQualities = result.qualities.filter { q ->
        val lbl = q.label.lowercase()
        val u = q.url.lowercase()
        val isNonVideo = lbl.contains("audio") || lbl.contains("mp3") || lbl.contains("m4a") ||
            lbl.contains("thumbnail") || lbl.contains("cover") || lbl.contains("photo") ||
            lbl.contains("image") || lbl.contains("zip") || lbl.contains("jpg") ||
            lbl.contains("png") || lbl.contains("webp") || lbl.contains("lyric") ||
            lbl.contains("gif") ||
            u.contains("spotify-resolve") || u.endsWith(".mp3") || u.endsWith(".m4a") ||
            u.endsWith(".jpg") || u.endsWith(".jpeg") || u.endsWith(".png") || u.endsWith(".webp") ||
            u.contains(".gif")
        !isNonVideo && q.url.isNotBlank()
    }

    // Prefer fast-loading HD/SD direct streams over 4K or SSE resolver endpoints
    val chosen = videoQualities.firstOrNull { !it.url.contains("/api/get-youtube-link") && (it.label.contains("720") || it.label.contains("480")) }
        ?: videoQualities.firstOrNull { !it.url.contains("/api/get-youtube-link") && it.label.contains("360") }
        ?: videoQualities.firstOrNull { !it.url.contains("/api/get-youtube-link") }
        ?: videoQualities.firstOrNull { it.label.contains("720") || it.label.contains("480") }
        ?: videoQualities.firstOrNull()

    if (chosen != null) {
        val badge = when {
            chosen.label.contains("2160") || chosen.label.contains("4K", true) -> "4K"
            chosen.label.contains("1080") -> "1080p"
            chosen.label.contains("720") -> "720p"
            chosen.label.contains("480") -> "480p"
            chosen.label.contains("360") -> "360p"
            chosen.label.contains("HD", true) -> "HD"
            else -> "MP4"
        }
        return PreviewVideoCandidate(url = chosen.url, badgeLabel = badge)
    }

    val carouselVideo = result.carouselItems.firstOrNull { it.type.equals("video", true) && it.url.isNotBlank() }
    if (carouselVideo != null) {
        return PreviewVideoCandidate(url = carouselVideo.url, badgeLabel = "VIDEO")
    }
    return null
}

private fun normalizePreviewVideoUrl(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    return if (trimmed.startsWith("/")) {
        ApiSecurity.getBaseUrl() + trimmed
    } else {
        normalizeMediaUrl(trimmed)
    }
}

private fun buildProxyVideoUrl(rawUrl: String): String {
    val encoded = try {
        URLEncoder.encode(rawUrl, "UTF-8")
    } catch (_: Exception) {
        rawUrl
    }
    return "${ApiSecurity.getProxyUrl()}?url=$encoded&filename=preview.mp4"
}

private suspend fun resolvePreviewPlayableUrl(rawUrl: String): String? = withContext(Dispatchers.IO) {
    val fullUrl = normalizePreviewVideoUrl(rawUrl)
    if (!fullUrl.contains("/api/get-youtube-link")) return@withContext fullUrl
    return@withContext try {
        val sseUrl = if (fullUrl.contains("?")) "$fullUrl&sse=true" else "$fullUrl?sse=true"
        val req = Request.Builder()
            .url(sseUrl)
            .addHeader("User-Agent", BROWSER_USER_AGENT)
            .addHeader("X-Aura-Api-Key", ApiSecurity.API_KEY)
            .get()
            .build()
        okHttpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return@use null
            val source = res.body?.source() ?: return@use null
            while (!source.exhausted()) {
                val line = source.readUtf8Line() ?: break
                val dataStr = if (line.startsWith("data:")) line.substring(5).trim() else line.trim()
                if (dataStr.startsWith("{")) {
                    val json = runCatching { JSONObject(dataStr) }.getOrNull() ?: continue
                    val resolved = json.optString("url", "")
                    if (json.optBoolean("success", true) && resolved.isNotBlank()) {
                        return@use normalizePreviewVideoUrl(resolved)
                    }
                }
            }
            null
        }
    } catch (_: Exception) {
        null
    }
}

private fun formatPreviewDuration(ms: Long): String {
    val totalSec = (ms.coerceAtLeast(0L) / 1000L)
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

/**
 * Sleek thin video timeline scrubber (2.5dp track + crisp circular dot thumb)
 * with generous touch height and lag-free local drag tracking.
 */
@Composable
private fun VideoTimelineScrubber(
    currentPosMs: Long,
    bufferedPosMs: Long,
    durationMs: Long,
    activeColor: Color,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeDuration = durationMs.coerceAtLeast(1L)
    var isScrubbing by remember { mutableStateOf(false) }
    var scrubFraction by remember { mutableFloatStateOf(0f) }

    val displayFraction = if (isScrubbing) {
        scrubFraction
    } else {
        (currentPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)
    }
    val bufferedFraction = (bufferedPosMs.toFloat() / safeDuration.toFloat()).coerceIn(0f, 1f)

    val thumbRadius by animateDpAsState(
        targetValue = if (isScrubbing) 7.dp else 5.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "scrubber_thumb_radius"
    )
    val trackHeight by animateDpAsState(
        targetValue = if (isScrubbing) 3.5.dp else 2.5.dp,
        animationSpec = tween(120),
        label = "scrubber_track_height"
    )

    val trackPadPx = with(androidx.compose.ui.platform.LocalDensity.current) { 7.dp.toPx() }

    fun fractionFromX(x: Float, width: Int): Float {
        val usable = (width.toFloat() - trackPadPx * 2f).coerceAtLeast(1f)
        return ((x - trackPadPx) / usable).coerceIn(0f, 1f)
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("video_preview_scrubber")
            .pointerInput(safeDuration, trackPadPx) {
                detectTapGestures { offset ->
                    val fraction = fractionFromX(offset.x, size.width)
                    val targetMs = (fraction * safeDuration).toLong()
                    onSeekPreview(targetMs)
                    onSeekCommit(targetMs)
                }
            }
            .pointerInput(safeDuration, trackPadPx) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isScrubbing = true
                        val fraction = fractionFromX(offset.x, size.width)
                        scrubFraction = fraction
                        onSeekPreview((fraction * safeDuration).toLong())
                    },
                    onDragEnd = {
                        val targetMs = (scrubFraction * safeDuration).toLong()
                        isScrubbing = false
                        onSeekCommit(targetMs)
                    },
                    onDragCancel = {
                        isScrubbing = false
                    },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        val fraction = fractionFromX(change.position.x, size.width)
                        scrubFraction = fraction
                        onSeekPreview((fraction * safeDuration).toLong())
                    }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(24.dp)
        ) {
            val centerY = size.height / 2f
            val trackPx = trackHeight.toPx()
            val radiusPx = thumbRadius.toPx()
            val usableWidth = (size.width - trackPadPx * 2f).coerceAtLeast(1f)
            val startX = trackPadPx
            val endX = startX + usableWidth
            val corner = CornerRadius(trackPx / 2f, trackPx / 2f)

            // 1) Thin translucent base track
            drawRoundRect(
                color = Color.White.copy(alpha = 0.28f),
                topLeft = Offset(startX, centerY - trackPx / 2f),
                size = Size(usableWidth, trackPx),
                cornerRadius = corner
            )

            // 2) Buffered progress track
            if (bufferedFraction > 0.005f) {
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(startX, centerY - trackPx / 2f),
                    size = Size(usableWidth * bufferedFraction, trackPx),
                    cornerRadius = corner
                )
            }

            // 3) Played active progress track
            val thumbX = (startX + usableWidth * displayFraction).coerceIn(startX, endX)
            if (displayFraction > 0.002f) {
                drawRoundRect(
                    color = activeColor,
                    topLeft = Offset(startX, centerY - trackPx / 2f),
                    size = Size((thumbX - startX).coerceAtLeast(trackPx), trackPx),
                    cornerRadius = corner
                )
            }

            // 4) Soft halo when scrubbing
            if (isScrubbing) {
                drawCircle(
                    color = Color.White.copy(alpha = 0.28f),
                    radius = radiusPx * 1.9f,
                    center = Offset(thumbX, centerY)
                )
            }

            // 5) Crisp circular playhead dot
            drawCircle(
                color = Color.White,
                radius = radiusPx,
                center = Offset(thumbX, centerY)
            )
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun VideoPlayerSurface(
    exoPlayer: ExoPlayer,
    isFullscreen: Boolean,
    isResolving: Boolean,
    isBuffering: Boolean,
    isPlaying: Boolean,
    isMuted: Boolean,
    showControls: Boolean,
    currentPosMs: Long,
    bufferedPosMs: Long,
    durationMs: Long,
    accentColor: Color,
    onToggleControls: () -> Unit,
    onTogglePlayPause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleFullscreen: () -> Unit,
    onClosePreview: () -> Unit,
    onSeekPreview: (Long) -> Unit,
    onSeekCommit: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val activeTrackColor = if (accentColor == Color.Black) Color.White else accentColor

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    player = exoPlayer
                }
            },
            update = { view ->
                if (view.player !== exoPlayer) {
                    view.player = exoPlayer
                }
            },
            onRelease = { view ->
                view.player = null
            },
            modifier = Modifier.fillMaxSize()
        )

        // Tap surface to toggle controls overlay
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onToggleControls
                )
        )

        // Center spinner while resolving or buffering
        if (isResolving || isBuffering) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(52.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = Color.White,
                    strokeWidth = 2.5.dp,
                    modifier = Modifier.size(26.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = showControls || (!isPlaying && !isBuffering && !isResolving),
            enter = fadeIn(tween(180)),
            exit = fadeOut(tween(220)),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0.0f to Color.Black.copy(alpha = 0.46f),
                            0.28f to Color.Transparent,
                            0.62f to Color.Transparent,
                            1.0f to Color.Black.copy(alpha = 0.80f)
                        )
                    )
                    .then(
                        if (isFullscreen) {
                            Modifier
                                .statusBarsPadding()
                                .navigationBarsPadding()
                        } else {
                            Modifier
                        }
                    )
            ) {
                // Close / Exit fullscreen button (48dp touch target, crisp 30dp visual circle)
                IconButton(
                    onClick = if (isFullscreen) onToggleFullscreen else onClosePreview,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .testTag(if (isFullscreen) "video_fullscreen_close_button" else "video_preview_close_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .border(0.75.dp, Color.White.copy(alpha = 0.18f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = if (isFullscreen) "Exit fullscreen" else "Close preview",
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Center Play/Pause toggle (clean 50dp inline / 62dp fullscreen, zero overlap)
                if (!isResolving && !isBuffering) {
                    val playBtnSize = if (isFullscreen) 64.dp else 50.dp
                    IconButton(
                        onClick = onTogglePlayPause,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(playBtnSize)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.56f))
                            .border(1.2.dp, Color.White.copy(alpha = 0.82f), CircleShape)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                            tint = Color.White,
                            modifier = Modifier.size(if (isFullscreen) 34.dp else 26.dp)
                        )
                    }
                }

                if (isFullscreen) {
                    // Fullscreen cinema-style stacked controls (ample screen height)
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        VideoTimelineScrubber(
                            currentPosMs = currentPosMs,
                            bufferedPosMs = bufferedPosMs,
                            durationMs = durationMs,
                            activeColor = activeTrackColor,
                            onSeekPreview = onSeekPreview,
                            onSeekCommit = onSeekCommit
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = formatPreviewDuration(currentPosMs),
                                    color = Color.White,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                                )
                                Text(
                                    text = " / ${formatPreviewDuration(durationMs)}",
                                    color = Color.White.copy(alpha = 0.72f),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                                )
                            }

                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = onToggleMute,
                                    modifier = Modifier.testTag("video_preview_mute_button")
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                        contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                                        tint = Color.White,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onToggleFullscreen,
                                    modifier = Modifier.testTag("video_preview_fullscreen_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FullscreenExit,
                                        contentDescription = "Exit fullscreen",
                                        tint = Color.White,
                                        modifier = Modifier.size(23.dp)
                                    )
                                }
                            }
                        }
                    }
                } else {
                    // Inline compact single-row bottom bar (exact 48dp height — zero overlap with center Play/Pause!)
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .height(48.dp)
                            .padding(start = 10.dp, end = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = formatPreviewDuration(currentPosMs),
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        VideoTimelineScrubber(
                            currentPosMs = currentPosMs,
                            bufferedPosMs = bufferedPosMs,
                            durationMs = durationMs,
                            activeColor = activeTrackColor,
                            onSeekPreview = onSeekPreview,
                            onSeekCommit = onSeekCommit,
                            modifier = Modifier.weight(1f)
                        )

                        Spacer(modifier = Modifier.width(6.dp))

                        Text(
                            text = formatPreviewDuration(durationMs),
                            color = Color.White.copy(alpha = 0.78f),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                        )

                        IconButton(
                            onClick = onToggleMute,
                            modifier = Modifier.testTag("video_preview_mute_button")
                        ) {
                            Icon(
                                imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        IconButton(
                            onClick = onToggleFullscreen,
                            modifier = Modifier.testTag("video_preview_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = "Expand video preview",
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(UnstableApi::class)
@Composable
fun InlineVideoPreviewPlayer(
    videoUrl: String,
    thumbnailUrl: String,
    badgeLabel: String,
    accentColor: Color,
    isDarkMode: Boolean,
    subTextColor: Color,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var isPlayerActive by remember(videoUrl) { mutableStateOf(false) }
    var isFullscreen by remember(videoUrl) { mutableStateOf(false) }
    var isResolving by remember(videoUrl) { mutableStateOf(false) }
    var isBuffering by remember(videoUrl) { mutableStateOf(false) }
    var isPlaying by remember(videoUrl) { mutableStateOf(false) }
    var isMuted by remember(videoUrl) { mutableStateOf(false) }
    var showControls by remember(videoUrl) { mutableStateOf(true) }
    var triedProxyFallback by remember(videoUrl) { mutableStateOf(false) }
    var previewError by remember(videoUrl) { mutableStateOf(false) }
    var activeStreamUrl by remember(videoUrl) { mutableStateOf<String?>(null) }
    var currentPosMs by remember(videoUrl) { mutableLongStateOf(0L) }
    var bufferedPosMs by remember(videoUrl) { mutableLongStateOf(0L) }
    var durationMs by remember(videoUrl) { mutableLongStateOf(0L) }

    val exoPlayer = remember(context, isPlayerActive) {
        if (!isPlayerActive) null
        else {
            val dataSourceFactory = DefaultHttpDataSource.Factory()
                .setUserAgent(BROWSER_USER_AGENT)
                .setAllowCrossProtocolRedirects(true)
                .setDefaultRequestProperties(
                    mapOf("X-Aura-Api-Key" to ApiSecurity.API_KEY)
                )
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(C.USAGE_MEDIA)
                        .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                        .build(),
                    true
                )
                .build()
                .apply {
                    repeatMode = Player.REPEAT_MODE_OFF
                    playWhenReady = true
                }
        }
    }

    DisposableEffect(exoPlayer) {
        if (exoPlayer == null) return@DisposableEffect onDispose {}
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    durationMs = exoPlayer.duration.coerceAtLeast(0L)
                }
                if (playbackState == Player.STATE_ENDED) {
                    isPlaying = false
                    showControls = true
                }
            }

            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlayerError(error: PlaybackException) {
                val failedUrl = activeStreamUrl
                if (!triedProxyFallback && !failedUrl.isNullOrBlank() && !failedUrl.contains("/api/proxy-download")) {
                    triedProxyFallback = true
                    val proxied = buildProxyVideoUrl(failedUrl)
                    activeStreamUrl = proxied
                    exoPlayer.setMediaItem(MediaItem.fromUri(Uri.parse(proxied)))
                    exoPlayer.prepare()
                    exoPlayer.playWhenReady = true
                } else {
                    isFullscreen = false
                    isPlayerActive = false
                    isResolving = false
                    isBuffering = false
                    isPlaying = false
                    previewError = true
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    // Resolve stream URL once user taps Play
    LaunchedEffect(isPlayerActive, videoUrl) {
        if (!isPlayerActive) return@LaunchedEffect
        val player = exoPlayer ?: return@LaunchedEffect
        previewError = false
        triedProxyFallback = false
        isResolving = true
        val resolved = resolvePreviewPlayableUrl(videoUrl)
        isResolving = false
        if (resolved.isNullOrBlank()) {
            isFullscreen = false
            isPlayerActive = false
            previewError = true
            return@LaunchedEffect
        }
        activeStreamUrl = resolved
        player.volume = if (isMuted) 0f else 1f
        player.setMediaItem(MediaItem.fromUri(Uri.parse(resolved)))
        player.prepare()
        player.playWhenReady = true
    }

    LaunchedEffect(exoPlayer, isMuted) {
        exoPlayer?.volume = if (isMuted) 0f else 1f
    }

    // Smooth timeline polling while playing
    LaunchedEffect(exoPlayer, isPlaying) {
        val player = exoPlayer ?: return@LaunchedEffect
        while (isPlaying) {
            val pos = player.currentPosition.coerceAtLeast(0L)
            val buf = player.bufferedPosition.coerceAtLeast(0L)
            val dur = player.duration
            if (pos != currentPosMs) currentPosMs = pos
            if (buf != bufferedPosMs) bufferedPosMs = buf
            if (dur > 0L && dur != durationMs) durationMs = dur
            delay(120L)
        }
    }

    // Auto-hide controls after 3 seconds of active playback
    LaunchedEffect(showControls, isPlaying, isBuffering, isResolving) {
        if (showControls && isPlaying && !isBuffering && !isResolving) {
            delay(3000L)
            showControls = false
        }
    }

    val handlePlayPause: () -> Unit = {
        exoPlayer?.let { player ->
            if (player.playbackState == Player.STATE_ENDED) {
                player.seekTo(0L)
                player.play()
            } else if (player.isPlaying) {
                player.pause()
            } else {
                MusicController.pause()
                player.play()
            }
            showControls = true
        }
    }

    val handleClosePreview: () -> Unit = {
        isFullscreen = false
        isPlayerActive = false
        isResolving = false
        isBuffering = false
        isPlaying = false
    }

    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(shape)
            .background(if (isDarkMode) Color(0xFF0B0F17) else Color(0xFF0F172A))
            .border(1.dp, Color.White.copy(alpha = if (isDarkMode) 0.12f else 0.18f), shape)
    ) {
        if (!isPlayerActive || exoPlayer == null) {
            // Thumbnail Preview State
            if (thumbnailUrl.isNotEmpty()) {
                AuraThumbnailImage(
                    url = thumbnailUrl,
                    contentDescription = "Video preview thumbnail",
                    contentScale = ContentScale.Crop,
                    placeholderIcon = Icons.Filled.Image,
                    placeholderTint = subTextColor,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Black.copy(alpha = 0.25f),
                                Color.Black.copy(alpha = 0.08f),
                                Color.Black.copy(alpha = 0.45f)
                            )
                        )
                    )
                    .clickable {
                        MusicController.pause()
                        previewError = false
                        showControls = true
                        isPlayerActive = true
                    }
            )

            // Top-left video preview pill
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
                    imageVector = Icons.Filled.Videocam,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(13.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "PREVIEW",
                    color = Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                )
            }

            // Top-right quality badge
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(accentColor.copy(alpha = 0.92f))
                    .padding(horizontal = 9.dp, vertical = 4.dp)
            ) {
                Text(
                    text = badgeLabel,
                    color = if (accentColor == Color(0xFFFFFC00)) Color.Black else Color.White,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold
                )
            }

            // Center frosted Play button
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.60f))
                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape)
                    .testTag("video_preview_play_button"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "Play video preview",
                    tint = Color.White,
                    modifier = Modifier.size(32.dp)
                )
            }

            // Bottom-right expand button right from thumbnail preview (hidden on error to prevent overlap)
            if (!previewError) {
                IconButton(
                    onClick = {
                        MusicController.pause()
                        previewError = false
                        showControls = true
                        isPlayerActive = true
                        isFullscreen = true
                    },
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(2.dp)
                        .testTag("video_preview_expand_thumbnail_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.58f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = "Expand video preview",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (previewError) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(10.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.Black.copy(alpha = 0.78f))
                        .padding(horizontal = 12.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = "Preview unavailable • Tap Download below",
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        } else if (!isFullscreen) {
            VideoPlayerSurface(
                exoPlayer = exoPlayer,
                isFullscreen = false,
                isResolving = isResolving,
                isBuffering = isBuffering,
                isPlaying = isPlaying,
                isMuted = isMuted,
                showControls = showControls,
                currentPosMs = currentPosMs,
                bufferedPosMs = bufferedPosMs,
                durationMs = durationMs,
                accentColor = accentColor,
                onToggleControls = { showControls = !showControls },
                onTogglePlayPause = handlePlayPause,
                onToggleMute = {
                    isMuted = !isMuted
                    showControls = true
                },
                onToggleFullscreen = {
                    showControls = true
                    isFullscreen = true
                },
                onClosePreview = handleClosePreview,
                onSeekPreview = { pos ->
                    currentPosMs = pos
                    showControls = true
                },
                onSeekCommit = { pos ->
                    currentPosMs = pos
                    exoPlayer.seekTo(pos)
                    showControls = true
                }
            )
        }
    }

    if (isFullscreen && isPlayerActive && exoPlayer != null) {
        Dialog(
            onDismissRequest = {
                showControls = true
                isFullscreen = false
            },
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            VideoPlayerSurface(
                exoPlayer = exoPlayer,
                isFullscreen = true,
                isResolving = isResolving,
                isBuffering = isBuffering,
                isPlaying = isPlaying,
                isMuted = isMuted,
                showControls = showControls,
                currentPosMs = currentPosMs,
                bufferedPosMs = bufferedPosMs,
                durationMs = durationMs,
                accentColor = accentColor,
                onToggleControls = { showControls = !showControls },
                onTogglePlayPause = handlePlayPause,
                onToggleMute = {
                    isMuted = !isMuted
                    showControls = true
                },
                onToggleFullscreen = {
                    showControls = true
                    isFullscreen = false
                },
                onClosePreview = handleClosePreview,
                onSeekPreview = { pos ->
                    currentPosMs = pos
                    showControls = true
                },
                onSeekCommit = { pos ->
                    currentPosMs = pos
                    exoPlayer.seekTo(pos)
                    showControls = true
                },
                modifier = Modifier.testTag("video_preview_fullscreen_dialog")
            )
        }
    }
}
