package com.auradownloader.app

import android.net.Uri
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import java.net.URLEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.Request
import org.json.JSONObject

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
            u.contains("spotify-resolve") || u.endsWith(".mp3") || u.endsWith(".m4a") ||
            u.endsWith(".jpg") || u.endsWith(".jpeg") || u.endsWith(".png") || u.endsWith(".webp")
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
    return String.format("%d:%02d", mins, secs)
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
    var isResolving by remember(videoUrl) { mutableStateOf(false) }
    var isBuffering by remember(videoUrl) { mutableStateOf(false) }
    var isPlaying by remember(videoUrl) { mutableStateOf(false) }
    var isMuted by remember(videoUrl) { mutableStateOf(false) }
    var showControls by remember(videoUrl) { mutableStateOf(true) }
    var triedProxyFallback by remember(videoUrl) { mutableStateOf(false) }
    var previewError by remember(videoUrl) { mutableStateOf(false) }
    var activeStreamUrl by remember(videoUrl) { mutableStateOf<String?>(null) }
    var currentPosMs by remember(videoUrl) { mutableLongStateOf(0L) }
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

    // Update seekbar position while playing
    LaunchedEffect(exoPlayer, isPlaying) {
        val player = exoPlayer ?: return@LaunchedEffect
        while (isPlaying) {
            currentPosMs = player.currentPosition.coerceAtLeast(0L)
            val d = player.duration
            if (d > 0L) durationMs = d
            delay(250L)
        }
    }

    // Auto-hide controls after 3 seconds of active playback
    LaunchedEffect(showControls, isPlaying, isBuffering, isResolving) {
        if (showControls && isPlaying && !isBuffering && !isResolving) {
            delay(3000L)
            showControls = false
        }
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
        } else {
            // Active Inline ExoPlayer State
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        layoutParams = ViewGroup.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.MATCH_PARENT
                        )
                        useController = false
                        resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                        player = exoPlayer
                    }
                },
                update = { view ->
                    if (view.player !== exoPlayer) {
                        view.player = exoPlayer
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Tap surface to toggle controls overlay
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null
                    ) { showControls = !showControls }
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
                                colors = listOf(
                                    Color.Black.copy(alpha = 0.45f),
                                    Color.Transparent,
                                    Color.Black.copy(alpha = 0.72f)
                                )
                            )
                        )
                ) {
                    // Close preview button (48dp touch target)
                    IconButton(
                        onClick = {
                            isPlayerActive = false
                            isResolving = false
                            isBuffering = false
                            isPlaying = false
                        },
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Close preview",
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Center Play/Pause toggle
                    if (!isResolving && !isBuffering) {
                        IconButton(
                            onClick = {
                                if (exoPlayer.playbackState == Player.STATE_ENDED) {
                                    exoPlayer.seekTo(0L)
                                    exoPlayer.play()
                                } else if (exoPlayer.isPlaying) {
                                    exoPlayer.pause()
                                } else {
                                    MusicController.pause()
                                    exoPlayer.play()
                                }
                                showControls = true
                            },
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(56.dp)
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.55f))
                                .border(1.2.dp, Color.White.copy(alpha = 0.8f), CircleShape)
                        ) {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause preview" else "Play preview",
                                tint = Color.White,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }

                    // Bottom seekbar & mute controls
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 2.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatPreviewDuration(currentPosMs),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            val sliderMax = durationMs.coerceAtLeast(1L).toFloat()
                            Slider(
                                value = currentPosMs.toFloat().coerceIn(0f, sliderMax),
                                onValueChange = { pos ->
                                    currentPosMs = pos.toLong()
                                    exoPlayer.seekTo(pos.toLong())
                                    showControls = true
                                },
                                valueRange = 0f..sliderMax,
                                colors = SliderDefaults.colors(
                                    thumbColor = Color.White,
                                    activeTrackColor = accentColor,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.30f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(28.dp)
                                    .padding(horizontal = 6.dp)
                            )
                            Text(
                                text = formatPreviewDuration(durationMs),
                                color = Color.White.copy(alpha = 0.85f),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                            IconButton(
                                onClick = {
                                    isMuted = !isMuted
                                    showControls = true
                                }
                            ) {
                                Icon(
                                    imageVector = if (isMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                    contentDescription = if (isMuted) "Unmute preview" else "Mute preview",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
