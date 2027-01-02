package com.auradownloader.app
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.zIndex
import java.net.URLEncoder

import android.media.MediaPlayer

import android.Manifest

import android.content.Context

import android.content.Intent

import android.content.pm.PackageManager

import android.net.Uri

import android.os.Build

import android.os.Bundle

import android.widget.Toast

import androidx.activity.ComponentActivity

import androidx.activity.compose.rememberLauncherForActivityResult

import androidx.activity.compose.setContent

import androidx.activity.enableEdgeToEdge

import androidx.activity.result.contract.ActivityResultContracts

import androidx.core.content.ContextCompat

import androidx.compose.animation.AnimatedContentTransitionScope

import androidx.compose.animation.
*

import androidx.compose.animation.core.
*

import androidx.compose.ui.geometry.
*

import androidx.compose.foundation.Canvas

import androidx.compose.animation.core.tween

import androidx.compose.foundation.Image

import androidx.compose.foundation.background

import androidx.compose.foundation.border

import androidx.compose.foundation.clickable

import androidx.compose.foundation.layout.
*

import androidx.compose.foundation.lazy.LazyRow

import androidx.compose.foundation.lazy.grid.GridCells

import androidx.compose.foundation.lazy.grid.LazyVerticalGrid

import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed

import androidx.compose.foundation.lazy.items

import androidx.compose.foundation.rememberScrollState

import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.shape.RoundedCornerShape

import androidx.compose.foundation.text.BasicTextField

import androidx.compose.foundation.verticalScroll

import androidx.compose.material.icons.Icons

import androidx.compose.material.icons.filled.
*

import androidx.compose.material3.
*

import androidx.compose.runtime.
*

import androidx.compose.ui.Alignment

import androidx.compose.ui.Modifier

import androidx.compose.ui.draw.clip

import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow

import androidx.compose.ui.graphics.Brush

import androidx.compose.ui.graphics.Color

import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState


import androidx.compose.ui.graphics.vector.ImageVector

import androidx.compose.ui.layout.ContentScale

import androidx.compose.ui.platform.LocalClipboardManager

import androidx.compose.ui.platform.LocalContext

import androidx.compose.ui.res.painterResource

import androidx.compose.ui.text.SpanStyle

import androidx.compose.ui.text.buildAnnotatedString

import androidx.compose.ui.text.font.FontWeight

import androidx.compose.ui.text.style.TextAlign

import androidx.compose.ui.text.style.TextOverflow

import androidx.compose.ui.text.withStyle

import androidx.compose.ui.unit.dp

import androidx.compose.ui.unit.sp

import androidx.navigation.NavDestination.Companion.hierarchy

import androidx.navigation.NavGraph.Companion.findStartDestination

import androidx.navigation.compose.
*

import coil.compose.AsyncImage
import coil.imageLoader

import com.auradownloader.app.ui.theme.MyApplicationTheme


import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.CoroutineScope
import okhttp3.Call
import okhttp3.Callback
import okhttp3.ConnectionPool
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit

import kotlinx.coroutines.Dispatchers

import kotlinx.coroutines.delay

import kotlinx.coroutines.launch

import kotlinx.coroutines.withContext

import okhttp3.MediaType.Companion.toMediaType

import okhttp3.OkHttpClient

import okhttp3.Request

import okhttp3.RequestBody.Companion.toRequestBody

import org.json.JSONObject
import android.content.BroadcastReceiver
import android.content.IntentFilter
import com.airbnb.lottie.compose.*
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionInParent

data class MediaQuality(
    val label: String,
    val size: String? = null,
    val url: String = ""
)

data class SpotifyTrack(
    val name: String,
    val artist: String = "",
    val durationStr: String? = null,
    val trackNumber: Int = 1,
    val resolveUrl: String? = null,
    val directAudioUrl: String? = null,
    val thumbnailUrl: String? = null
)

data class CarouselItem(
    val url: String,
    val type: String,
    val thumbnail: String? = null
)

data class DownloadResult(
    val success: Boolean,
    val title: String,
    val thumbnailUrl: String,
    val qualities: List<MediaQuality>,
    val error: String? = null,
    val isSpotify: Boolean = false,
    val isPlaylist: Boolean = false,
    val previewAudioUrl: String? = null,
    val artistName: String? = null,
    val spotifyTracks: List<SpotifyTrack> = emptyList(),
    val mediaType: String = "",
    val carouselItems: List<CarouselItem> = emptyList(),
    val lyrics: String? = null
)


object ApiSecurity {
    private const val BACKEND_HOST = "auradownloader.ai.studio"

    val API_KEY: String
        get() = BuildConfig.AURA_API_KEY
            .takeIf { it.isNotBlank() && it != "YOUR_AURA_API_KEY" }
            .orEmpty()

    fun getBaseUrl(): String = "https://$BACKEND_HOST"
    fun getDownloadUrl(): String = getBaseUrl() + "/api/download"
    fun getLyricsUrl(): String = getBaseUrl() + "/api/lyrics"
    fun getProxyUrl(): String = getBaseUrl() + "/api/proxy-download"
    fun getHealthUrl(): String = getBaseUrl() + "/api/health"

    fun isTrustedBackendUrl(rawUrl: String): Boolean {
        val parsed = runCatching { android.net.Uri.parse(rawUrl) }.getOrNull() ?: return false
        return parsed.scheme.equals("https", ignoreCase = true) &&
            parsed.host.equals(BACKEND_HOST, ignoreCase = true)
    }

    fun shouldSendApiKey(rawUrl: String): Boolean =
        API_KEY.isNotEmpty() && isTrustedBackendUrl(rawUrl)

    @androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
    fun createScopedHttpDataSourceFactory(
        userAgent: String,
        connectTimeoutMs: Int = 30000,
        readTimeoutMs: Int = 30000,
        extraHeaders: Map<String, String> = emptyMap()
    ): androidx.media3.datasource.DataSource.Factory {
        val base = androidx.media3.datasource.DefaultHttpDataSource.Factory()
            .setUserAgent(userAgent)
            .setConnectTimeoutMs(connectTimeoutMs)
            .setReadTimeoutMs(readTimeoutMs)
            .setAllowCrossProtocolRedirects(true)
            .apply {
                if (extraHeaders.isNotEmpty()) setDefaultRequestProperties(extraHeaders)
            }
        return androidx.media3.datasource.DataSource.Factory {
            val delegate = base.createDataSource()
            object : androidx.media3.datasource.DataSource by delegate {
                override fun open(dataSpec: androidx.media3.datasource.DataSpec): Long {
                    val scopedSpec = if (shouldSendApiKey(dataSpec.uri.toString())) {
                        dataSpec.buildUpon()
                            .setHttpRequestHeaders(
                                dataSpec.httpRequestHeaders + ("X-Aura-Api-Key" to API_KEY)
                            )
                            .build()
                    } else {
                        dataSpec
                    }
                    return delegate.open(scopedSpec)
                }
            }
        }
    }
}

const val BROWSER_USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

private fun JSONObject.optNonNullString(vararg keys: String): String {
    for (key in keys) {
        if (!has(key) || isNull(key)) continue
        val value = optString(key, "").trim()
        if (value.isNotEmpty() && !value.equals("null", ignoreCase = true)) {
            return value
        }
    }
    return ""
}

private fun decodeHtmlEntities(input: String): String {
    return input
        .replace("&amp;", "&")
        .replace("&quot;", "\"")
        .replace("&#39;", "'")
        .replace("&#x27;", "'")
        .replace("&lt;", "<")
        .replace("&gt;", ">")
}

fun normalizeMediaUrl(rawUrl: String?, baseApiUrl: String = ApiSecurity.getBaseUrl()): String {
    if (rawUrl.isNullOrBlank()) return ""
    var cleaned = decodeHtmlEntities(rawUrl.trim())
    if (cleaned.equals("null", ignoreCase = true)) return ""
    if (cleaned.startsWith("data:image/", ignoreCase = true)) return cleaned
    if (cleaned.startsWith("//")) cleaned = "https:$cleaned"
    else if (cleaned.startsWith("/")) cleaned = baseApiUrl.trimEnd('/') + cleaned
    else if (cleaned.startsWith("http://", ignoreCase = true) &&
        !cleaned.contains("localhost", ignoreCase = true) &&
        !cleaned.contains("127.0.0.1") &&
        !cleaned.contains("10.0.2.2")
    ) {
        cleaned = "https://" + cleaned.substring(7)
    }
    return cleaned
}

fun buildProxyThumbnailUrl(directUrl: String): String {
    return try {
        ApiSecurity.getProxyUrl() + "?url=" + URLEncoder.encode(directUrl, "UTF-8") + "&filename=thumbnail.jpg"
    } catch (_: Exception) {
        directUrl
    }
}

private fun resolveCoilModelData(url: String): Any {
    if (url.startsWith("data:image/", ignoreCase = true)) {
        val commaIdx = url.indexOf(',')
        if (commaIdx != -1) {
            return try {
                android.util.Base64.decode(url.substring(commaIdx + 1), android.util.Base64.DEFAULT)
            } catch (_: Exception) {
                url
            }
        }
    }
    return url
}

fun buildThumbnailRequest(context: Context, rawUrl: String): coil.request.ImageRequest {
    val normalized = normalizeMediaUrl(rawUrl)
    val builder = coil.request.ImageRequest.Builder(context)
        .data(resolveCoilModelData(normalized))
        .crossfade(true)
        .allowHardware(false)
        .addHeader("User-Agent", BROWSER_USER_AGENT)
        .addHeader("Accept", "image/avif,image/webp,image/apng,image/*,*/*;q=0.8")
    if (ApiSecurity.shouldSendApiKey(normalized)) {
        builder.addHeader("X-Aura-Api-Key", ApiSecurity.API_KEY)
    }
    return builder.build()
}

@Composable
fun AuraThumbnailImage(
    url: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop,
    placeholderIcon: ImageVector? = Icons.Filled.Image,
    placeholderTint: Color = Color.Gray
) {
    val context = LocalContext.current
    val normalized = remember(url) { normalizeMediaUrl(url) }
    val candidates = remember(normalized) {
        if (normalized.isEmpty()) {
            emptyList()
        } else if (normalized.startsWith("data:image/", ignoreCase = true)) {
            listOf(normalized)
        } else {
            val list = mutableListOf(normalized)
            if (normalized.contains("i.ytimg.com/vi/") && !normalized.contains("/hqdefault.jpg")) {
                val ytFallback = normalized.replace(Regex("""/(maxresdefault|sddefault|mqdefault|default)\.(jpg|webp)"""), "/hqdefault.jpg")
                if (ytFallback != normalized) list.add(ytFallback)
            }
            if (normalized.startsWith("https://", ignoreCase = true) &&
                !normalized.startsWith(ApiSecurity.getBaseUrl(), ignoreCase = true) &&
                !normalized.contains("/api/proxy-download", ignoreCase = true)
            ) {
                list.add(buildProxyThumbnailUrl(normalized))
            }
            list.distinct()
        }
    }

    var attemptIndex by remember(normalized) { mutableIntStateOf(0) }
    var loaded by remember(normalized) { mutableStateOf(false) }
    var failedAll by remember(normalized) { mutableStateOf(false) }

    val currentUrl = candidates.getOrNull(attemptIndex)

    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (placeholderIcon != null && (!loaded || currentUrl == null || failedAll)) {
            Icon(
                imageVector = placeholderIcon,
                contentDescription = null,
                tint = placeholderTint,
                modifier = Modifier.size(32.dp)
            )
        }
        if (currentUrl != null && !failedAll) {
            AsyncImage(
                model = remember(currentUrl) { buildThumbnailRequest(context, currentUrl) },
                imageLoader = remember(context) { getAuraImageLoader(context) },
                contentDescription = contentDescription,
                contentScale = contentScale,
                onSuccess = { loaded = true },
                onError = {
                    if (attemptIndex + 1 < candidates.size) {
                        attemptIndex += 1
                    } else {
                        failedAll = true
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

enum class Platform(
    val displayName: String,
    val brandColor: Color,
    val startColorDark: Color,
    val endColorDark: Color,
    val startColorLight: Color,
    val endColorLight: Color,
    val iconResId: Int
) {
    YOUTUBE("YouTube", Color(0xFFFF0000), Color(0xFF8B3A3A), Color(0xFF4A1F1F), Color(0xFFFEE2E2), Color(0xFFFFF1F2), R.drawable.ic_youtube),
    INSTAGRAM("Instagram", Color(0xFFE4405F), Color(0xFF833A6B), Color(0xFF481F3B), Color(0xFFFCE7F3), Color(0xFFFDF2F8), R.drawable.ic_instagram),
    SPOTIFY("Spotify", Color(0xFF1DB954), Color(0xFF0E5C2A), Color(0xFF083317), Color(0xFFE2FEEA), Color(0xFFF1FFF5), R.drawable.ic_spotify),
    SNAPCHAT("Snapchat", Color(0xFFFFFC00), Color(0xFF8A8800), Color(0xFF4D4C00), Color(0xFFFEFDE2), Color(0xFFFFFDF1), R.drawable.ic_snapchat),
    THREADS("Threads", Color(0xFF000000), Color(0xFF2A2A2A), Color(0xFF151515), Color(0xFFF3F4F6), Color(0xFFF9FAFB), R.drawable.ic_threads),
    PINTEREST("Pinterest", Color(0xFFBD081C), Color(0xFF6E0812), Color(0xFF3D040A), Color(0xFFFFE4E6), Color(0xFFFFF1F2), R.drawable.ic_pinterest),
    X("X (Twitter)", Color(0xFF000000), Color(0xFF2A2A2A), Color(0xFF151515), Color(0xFFF3F4F6), Color(0xFFF9FAFB), R.drawable.ic_x),
    LINKEDIN("LinkedIn", Color(0xFF0077B5), Color(0xFF00446B), Color(0xFF00273D), Color(0xFFE0F2FE), Color(0xFFF0F9FF), R.drawable.ic_linkedin),
    TIKTOK("TikTok", Color(0xFF000000), Color(0xFF2A2A2A), Color(0xFF151515), Color(0xFFF1F5F9), Color(0xFFF8FAFC), R.drawable.ic_tiktok),
    FACEBOOK("Facebook", Color(0xFF1877F2), Color(0xFF1A498A), Color(0xFF0F2B52), Color(0xFFDBEAFE), Color(0xFFEFF6FF), R.drawable.ic_facebook),
    REDDIT("Reddit", Color(0xFFFF4500), Color(0xFF8A2E00), Color(0xFF4D1A00), Color(0xFFFFEDD5), Color(0xFFFFF7ED), R.drawable.ic_reddit),
    SOUNDCLOUD("SoundCloud", Color(0xFFFF5500), Color(0xFF8A3000), Color(0xFF4A1900), Color(0xFFFFEDD5), Color(0xFFFFF7ED), R.drawable.ic_soundcloud),
    BILIBILI("Bilibili", Color(0xFF00A1D6), Color(0xFF00516E), Color(0xFF002B3B), Color(0xFFE0F2FE), Color(0xFFF0F9FF), R.drawable.ic_bilibili),
    TED("TED", Color(0xFFE62B1E), Color(0xFF7D1610), Color(0xFF450B08), Color(0xFFFEE2E2), Color(0xFFFFF1F2), R.drawable.ic_ted),
    VIMEO("Vimeo", Color(0xFF1AB7EA), Color(0xFF0C5C78), Color(0xFF063242), Color(0xFFE0F2FE), Color(0xFFF0F9FF), R.drawable.ic_vimeo),
    TWITCH("Twitch", Color(0xFF9146FF), Color(0xFF4A208A), Color(0xFF28104A), Color(0xFFF3E8FF), Color(0xFFFAF5FF), R.drawable.ic_twitch),
    DAILYMOTION("Dailymotion", Color(0xFF0A0A0A), Color(0xFF242424), Color(0xFF101010), Color(0xFFF3F4F6), Color(0xFFF9FAFB), R.drawable.ic_dailymotion),
    GIPHY("Giphy", Color(0xFFFF6666), Color(0xFF7D2E42), Color(0xFF421623), Color(0xFFFFE4E6), Color(0xFFFFF1F2), R.drawable.ic_giphy),
    TENOR("Tenor", Color(0xFF007ADD), Color(0xFF003E73), Color(0xFF00213D), Color(0xFFDBEAFE), Color(0xFFEFF6FF), R.drawable.ic_tenor),
    APPLE_MUSIC("Apple Music", Color(0xFFFA243C), Color(0xFF8C1124), Color(0xFF4A0713), Color(0xFFFFE4E6), Color(0xFFFFF1F2), R.drawable.ic_apple_music),
    ARCHIVE("Archive.org", Color(0xFF666666), Color(0xFF3A3A3A), Color(0xFF1E1E1E), Color(0xFFF3F4F6), Color(0xFFF9FAFB), R.drawable.ic_archive),
    TELEGRAM("Telegram", Color(0xFF26A5E4), Color(0xFF115273), Color(0xFF082B3D), Color(0xFFE0F2FE), Color(0xFFF0F9FF), R.drawable.ic_telegram),
    AUDIOMACK("Audiomack", Color(0xFFFFA200), Color(0xFF855400), Color(0xFF472D00), Color(0xFFFEF3C7), Color(0xFFFFFBEB), R.drawable.ic_audiomack),
    WIKIMEDIA("Wikimedia", Color(0xFF006699), Color(0xFF003652), Color(0xFF001C2B), Color(0xFFE0F2FE), Color(0xFFF0F9FF), R.drawable.ic_wikimedia),
    WIKIPEDIA("Wikipedia", Color(0xFF000000), Color(0xFF262626), Color(0xFF121212), Color(0xFFF3F4F6), Color(0xFFF9FAFB), R.drawable.ic_wikipedia),
    ODYSEE("Odysee", Color(0xFFEF1970), Color(0xFF7D0C3A), Color(0xFF45061F), Color(0xFFFCE7F3), Color(0xFFFDF2F8), R.drawable.ic_odysee),
    BITCHUTE("BitChute", Color(0xFFEF4136), Color(0xFF80201A), Color(0xFF45100D), Color(0xFFFEE2E2), Color(0xFFFFF1F2), R.drawable.ic_bitchute),
    PBS("PBS", Color(0xFF2638C4), Color(0xFF141E6B), Color(0xFF0B103B), Color(0xFFE0E7FF), Color(0xFFEEF2FF), R.drawable.ic_pbs),
    BBC("BBC", Color(0xFF000000), Color(0xFF262626), Color(0xFF121212), Color(0xFFF3F4F6), Color(0xFFF9FAFB), R.drawable.ic_bbc),
    GITHUB("GitHub", Color(0xFF181717), Color(0xFF262626), Color(0xFF121212), Color(0xFFF3F4F6), Color(0xFFF9FAFB), R.drawable.ic_github)
}

private fun isDarkBrandPlatform(platform: Platform): Boolean =
    platform == Platform.THREADS ||
        platform == Platform.X ||
        platform == Platform.TIKTOK ||
        platform == Platform.DAILYMOTION ||
        platform == Platform.ARCHIVE ||
        platform == Platform.WIKIPEDIA ||
        platform == Platform.BBC ||
        platform == Platform.GITHUB

fun detectPlatformFromUrl(rawUrl: String): Platform? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    if (lower.startsWith("spotify:")) return Platform.SPOTIFY

    val withScheme = if (lower.startsWith("http://") || lower.startsWith("https://")) trimmed else "https://$trimmed"
    val host = try {
        android.net.Uri.parse(withScheme).host?.lowercase()?.removePrefix("www.")?.removePrefix("m.") ?: ""
    } catch (_: Exception) {
        ""
    }
    val target = host.ifEmpty { lower }

    return when {
        target.contains("youtube.com") || target.contains("youtu.be") ||
            target.contains("youtube-nocookie.com") || target.contains("yt.be") -> Platform.YOUTUBE
        target.contains("instagram.com") || target.contains("instagr.am") ||
            target == "ig.me" || target.endsWith(".ig.me") -> Platform.INSTAGRAM
        target.contains("spotify.com") || target.contains("spotify.link") ||
            target.contains("spoti.fi") -> Platform.SPOTIFY
        target.contains("snapchat.com") -> Platform.SNAPCHAT
        target.contains("threads.net") || target.contains("threads.com") -> Platform.THREADS
        target.contains("pinterest.") || target == "pin.it" || target.endsWith(".pin.it") -> Platform.PINTEREST
        target == "x.com" || target.endsWith(".x.com") || target.contains("twitter.com") ||
            target == "t.co" || target.endsWith(".t.co") -> Platform.X
        target.contains("linkedin.com") || target.contains("lnkd.in") -> Platform.LINKEDIN
        target.contains("tiktok.com") -> Platform.TIKTOK
        target.contains("facebook.com") || target.contains("fb.watch") ||
            target.contains("fb.com") || target.contains("fb.gg") -> Platform.FACEBOOK
        target.contains("reddit.com") || target.contains("redd.it") ||
            target.contains("v.redd.it") -> Platform.REDDIT
        target.contains("soundcloud.com") || target.contains("snd.click") -> Platform.SOUNDCLOUD
        target.contains("bilibili.com") || target == "b23.tv" || target.endsWith(".b23.tv") -> Platform.BILIBILI
        target == "ted.com" || target.endsWith(".ted.com") -> Platform.TED
        target.contains("vimeo.com") -> Platform.VIMEO
        target.contains("twitch.tv") -> Platform.TWITCH
        target.contains("dailymotion.com") || target == "dai.ly" || target.endsWith(".dai.ly") -> Platform.DAILYMOTION
        target.contains("giphy.com") || target == "gph.is" || target.endsWith(".gph.is") -> Platform.GIPHY
        target.contains("tenor.com") -> Platform.TENOR
        target.contains("music.apple.com") -> Platform.APPLE_MUSIC
        target.contains("archive.org") -> Platform.ARCHIVE
        target == "t.me" || target.endsWith(".t.me") ||
            target.contains("telegram.me") || target.contains("telegram.org") -> Platform.TELEGRAM
        target.contains("audiomack.com") -> Platform.AUDIOMACK
        target.contains("wikimedia.org") -> Platform.WIKIMEDIA
        target.contains("wikipedia.org") -> Platform.WIKIPEDIA
        target.contains("odysee.com") -> Platform.ODYSEE
        target.contains("bitchute.com") -> Platform.BITCHUTE
        target == "pbs.org" || target.endsWith(".pbs.org") -> Platform.PBS
        target.contains("bbc.com") || target.contains("bbc.co.uk") -> Platform.BBC
        target.contains("github.com") -> Platform.GITHUB
        else -> null
    }
}

sealed class Screen(val route: String, val label: String, val icon: ImageVector) {
    object Home : Screen("home", "Home", Icons.Filled.Home)
    object Platforms : Screen("platforms", "Platforms", Icons.Filled.Apps)
    object Settings : Screen("settings", "Settings", Icons.Filled.Settings)
    object PrivacyPolicy : Screen("privacy_policy", "Privacy Policy", Icons.Filled.Policy)
    object Terms : Screen("terms", "Terms and Conditions", Icons.Filled.Description)
    object Feedback : Screen("feedback", "Feedback", Icons.Filled.Feedback)
    object About : Screen("about", "About", Icons.Filled.Info)
    object DMCA : Screen("dmca", "DMCA Policy", Icons.Filled.Gavel)
    object CookiePolicy : Screen("cookie_policy", "Cookie Policy", Icons.Filled.Cookie)
    object FAQ : Screen("faq", "FAQ", Icons.Filled.QuestionAnswer)
    object AppUpdates : Screen("app_updates", "App Updates", Icons.Filled.SystemUpdate)
}

val okHttpClient = OkHttpClient.Builder()
    .connectTimeout(45, TimeUnit.SECONDS)
    .readTimeout(90, TimeUnit.SECONDS)
    .writeTimeout(45, TimeUnit.SECONDS)
    .connectionPool(ConnectionPool(32, 5, TimeUnit.MINUTES))
    .retryOnConnectionFailure(true)
    .build()

fun warmUpBackend() {
    CoroutineScope(Dispatchers.IO).launch {
        try {
            val healthUrl = ApiSecurity.getHealthUrl()
            val req = Request.Builder()
                .url(healthUrl)
                .addHeader("User-Agent", "AuraDownloaderFast/2.0")
                .apply {
                    if (ApiSecurity.shouldSendApiKey(healthUrl)) {
                        addHeader("X-Aura-Api-Key", ApiSecurity.API_KEY)
                    }
                }
                .build()
            okHttpClient.newCall(req).enqueue(object : Callback {
                override fun onFailure(call: Call, e: IOException) {}
                override fun onResponse(call: Call, response: Response) { response.close() }
            })
        } catch (_: Exception) {}
    }
}

fun startMusicServiceSafely(context: Context) {
    try {
        val intent = Intent(context, MusicPlaybackService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ContextCompat.startForegroundService(context, intent)
        } else {
            context.startService(intent)
        }
    } catch (e: Exception) {
        android.util.Log.e("MusicService", "Error starting music service: ${e.message}")
    }
}

data class FastMeta(val title: String, val thumbnailUrl: String, val streamUrl: String? = null)

private val metaHttpClient by lazy {
    okHttpClient.newBuilder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .build()
}

private fun fetchOpenGraphMeta(url: String): FastMeta? {
    return try {
        val req = Request.Builder()
            .url(url)
            .addHeader("User-Agent", BROWSER_USER_AGENT)
            .addHeader("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            .addHeader("Accept-Language", "en-US,en;q=0.9")
            .get()
            .build()
        metaHttpClient.newCall(req).execute().use { res ->
            if (!res.isSuccessful) return null
            val contentType = res.header("Content-Type") ?: ""
            if (!contentType.contains("text/html", ignoreCase = true) && contentType.isNotEmpty()) return null
            val html = res.body?.string()?.take(200_000) ?: return null
            val imgRegex = Regex(
                """<meta[^>]+(?:property|name)=["'](?:og:image|og:image:secure_url|twitter:image|twitter:image:src)["'][^>]+content=["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            )
            val imgRegexRev = Regex(
                """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:image|og:image:secure_url|twitter:image|twitter:image:src)["']""",
                RegexOption.IGNORE_CASE
            )
            val titleRegex = Regex(
                """<meta[^>]+(?:property|name)=["'](?:og:title|twitter:title)["'][^>]+content=["']([^"']+)["']""",
                RegexOption.IGNORE_CASE
            )
            val titleRegexRev = Regex(
                """<meta[^>]+content=["']([^"']+)["'][^>]+(?:property|name)=["'](?:og:title|twitter:title)["']""",
                RegexOption.IGNORE_CASE
            )
            val rawImg = imgRegex.find(html)?.groupValues?.getOrNull(1)
                ?: imgRegexRev.find(html)?.groupValues?.getOrNull(1)
                ?: ""
            val rawTitle = titleRegex.find(html)?.groupValues?.getOrNull(1)
                ?: titleRegexRev.find(html)?.groupValues?.getOrNull(1)
                ?: ""
            val thumb = normalizeMediaUrl(rawImg)
            val title = decodeHtmlEntities(rawTitle.trim())
            if (thumb.isNotEmpty() || title.isNotEmpty()) FastMeta(title, thumb) else null
        }
    } catch (_: Exception) {
        null
    }
}

fun fetchFastMeta(url: String): FastMeta? {
    val cleanUrl = url.trim()
    val lower = cleanUrl.lowercase()
    val encodedUrl = try { URLEncoder.encode(cleanUrl, "UTF-8") } catch (_: Exception) { cleanUrl }
    try {
        if (lower.contains("youtube.com") || lower.contains("youtu.be")) {
            val videoId = extractYouTubeVideoId(cleanUrl)
            var thumb = if (videoId != null) "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" else ""
            var title = "YouTube Video"

            try {
                val oembedReq = Request.Builder()
                    .url("https://www.youtube.com/oembed?url=$encodedUrl&format=json")
                    .addHeader("User-Agent", BROWSER_USER_AGENT)
                    .build()
                metaHttpClient.newCall(oembedReq).execute().use { oembedRes ->
                    if (oembedRes.isSuccessful) {
                        val json = JSONObject(oembedRes.body?.string() ?: "")
                        title = json.optNonNullString("title").ifEmpty { title }
                        val author = json.optNonNullString("author_name")
                        if (author.isNotEmpty() && !title.contains(author)) {
                            title = "$title - $author"
                        }
                        val oThumb = normalizeMediaUrl(json.optNonNullString("thumbnail_url"))
                        if (oThumb.isNotEmpty()) thumb = oThumb
                    }
                }
            } catch (_: Exception) {}
            return FastMeta(title, thumb)
        }

        if (lower.contains("tiktok.com")) {
            try {
                val oembedReq = Request.Builder()
                    .url("https://www.tiktok.com/oembed?url=$encodedUrl")
                    .addHeader("User-Agent", BROWSER_USER_AGENT)
                    .build()
                metaHttpClient.newCall(oembedReq).execute().use { oembedRes ->
                    if (oembedRes.isSuccessful) {
                        val json = JSONObject(oembedRes.body?.string() ?: "")
                        val title = json.optNonNullString("title").ifEmpty { "TikTok Video" }
                        val author = json.optNonNullString("author_name")
                        val displayTitle = if (author.isNotEmpty()) "$title - @$author" else title
                        val thumb = normalizeMediaUrl(json.optNonNullString("thumbnail_url"))
                        if (thumb.isNotEmpty()) return FastMeta(displayTitle, thumb)
                    }
                }
            } catch (_: Exception) {}
        }

        if (lower.contains("twitter.com") || lower.contains("x.com")) {
            val og = fetchOpenGraphMeta(cleanUrl)
            if (og != null && og.thumbnailUrl.isNotEmpty()) return og
            try {
                val oembedReq = Request.Builder()
                    .url("https://publish.twitter.com/oembed?url=$encodedUrl")
                    .addHeader("User-Agent", BROWSER_USER_AGENT)
                    .build()
                metaHttpClient.newCall(oembedReq).execute().use { oembedRes ->
                    if (oembedRes.isSuccessful) {
                        val json = JSONObject(oembedRes.body?.string() ?: "")
                        val author = json.optNonNullString("author_name").ifEmpty { "X Post" }
                        return FastMeta(og?.title?.ifEmpty { "Post by $author" } ?: "Post by $author", og?.thumbnailUrl ?: "")
                    }
                }
            } catch (_: Exception) {}
            if (og != null) return og
        }

        if (lower.contains("reddit.com")) {
            try {
                val oembedReq = Request.Builder()
                    .url("https://www.reddit.com/oembed?url=$encodedUrl")
                    .addHeader("User-Agent", BROWSER_USER_AGENT)
                    .build()
                metaHttpClient.newCall(oembedReq).execute().use { oembedRes ->
                    if (oembedRes.isSuccessful) {
                        val json = JSONObject(oembedRes.body?.string() ?: "")
                        val title = json.optNonNullString("title").ifEmpty { "Reddit Post" }
                        val thumb = normalizeMediaUrl(json.optNonNullString("thumbnail_url"))
                        if (thumb.isNotEmpty()) return FastMeta(title, thumb)
                    }
                }
            } catch (_: Exception) {}
        }

        // OpenGraph fallback for Instagram, Facebook, Threads, Pinterest, LinkedIn, TikTok, Reddit, etc.
        if (cleanUrl.startsWith("http://", ignoreCase = true) || cleanUrl.startsWith("https://", ignoreCase = true)) {
            return fetchOpenGraphMeta(cleanUrl)
        }
    } catch (_: Exception) {}
    return null
}

fun fetchBackendApi(url: String, retryCount: Int = 1): DownloadResult? {
    val backendUrl = ApiSecurity.getDownloadUrl()
    val baseApiUrl = ApiSecurity.getBaseUrl()

    for (attempt in 0..retryCount) {
        try {
            val jsonPayload = JSONObject().apply { put("url", url) }.toString()
            val requestBody = jsonPayload.toRequestBody("application/json".toMediaType())
            val request = Request.Builder()
                .url(backendUrl)
                .post(requestBody)
                .addHeader("Content-Type", "application/json")
                .apply {
                    if (ApiSecurity.shouldSendApiKey(backendUrl)) {
                        addHeader("X-Aura-Api-Key", ApiSecurity.API_KEY)
                    }
                }
                .addHeader("User-Agent", "AuraDownloaderApp/2.0")
                .build()

            val response = okHttpClient.newCall(request).execute()
            if (response.isSuccessful) {
                val resStr = response.body?.string() ?: ""
                if (BuildConfig.DEBUG) {
                    android.util.Log.d("BackendNetworkClient", "Raw backend response received (${resStr.length} chars)")
                }
                val rootJson = JSONObject(resStr)
                val json = rootJson.optJSONObject("data") ?: rootJson.optJSONObject("result") ?: rootJson

                val success = json.optBoolean("success", rootJson.optBoolean("success", true))
                val title = json.optNonNullString("title", "caption", "filename")
                    .ifEmpty { rootJson.optNonNullString("title", "caption", "filename") }
                    .ifEmpty { "Media Download" }

                var thumbnail = normalizeMediaUrl(
                    json.optNonNullString(
                        "thumbnail", "thumbnail_url", "thumbnailUrl", "thumb",
                        "cover", "coverUrl", "cover_url", "image", "image_url",
                        "photo", "picture", "poster", "artwork", "albumArt", "pic"
                    ).ifEmpty {
                        rootJson.optNonNullString(
                            "thumbnail", "thumbnail_url", "thumbnailUrl", "thumb",
                            "cover", "coverUrl", "cover_url", "image", "image_url",
                            "photo", "picture", "poster", "artwork", "albumArt", "pic"
                        )
                    },
                    baseApiUrl
                )

                val mediaType = json.optNonNullString("mediaType", "media_type", "type")
                    .ifEmpty { rootJson.optNonNullString("mediaType", "media_type", "type") }

                val rootFilename = json.optNonNullString("filename")
                val qs = mutableListOf<MediaQuality>()
                val carousel = mutableListOf<CarouselItem>()

                fun addMediaItem(rawUrl: String, rawLabel: String, rawSize: String? = null) {
                    val itemUrl = normalizeMediaUrl(rawUrl, baseApiUrl)
                    if (itemUrl.isEmpty()) return
                    
                    val lowerUrl = itemUrl.lowercase()
                    val lowerLabel = rawLabel.lowercase()
                    
                    val finalLabel = when {
                        rawLabel.isNotEmpty() && !rawLabel.equals("Download", ignoreCase = true) -> rawLabel
                        lowerLabel.contains("mp3") || lowerLabel.contains("audio") || lowerUrl.contains(".mp3") -> "Audio Stream (MP3)"
                        lowerLabel.contains("gif") || lowerUrl.contains(".gif") -> "Animated GIF"
                        lowerLabel.contains("image") || lowerLabel.contains("photo") || lowerUrl.contains(".jpg") || lowerUrl.contains(".jpeg") || lowerUrl.contains(".png") || lowerUrl.contains(".webp") -> "Photo (High Quality)"
                        lowerLabel.contains("video") || lowerUrl.contains(".mp4") || lowerUrl.contains(".mkv") || lowerUrl.contains(".webm") || url.contains("/reel", ignoreCase = true) || url.contains("/video", ignoreCase = true) || url.contains("/shorts", ignoreCase = true) -> "Video (MP4)"
                        else -> "Download High Quality"
                    }
                    
                    val sizeVal = if (rawSize.isNullOrEmpty() || rawSize == "Unknown Size") null else rawSize
                    qs.add(MediaQuality(finalLabel, sizeVal, itemUrl))
                }

                // 1. Process qualities / media / items / picker array
                val arr = json.optJSONArray("qualities")
                    ?: json.optJSONArray("media")
                    ?: json.optJSONArray("items")
                    ?: json.optJSONArray("picker")
                    ?: json.optJSONArray("list")

                if (arr != null) {
                    for (i in 0 until arr.length()) {
                        val item = arr.optJSONObject(i)
                        if (item != null) {
                            val qUrl = item.optNonNullString("url", "src", "link", "download_url")
                            val qLabel = item.optNonNullString("label", "resolution", "type", "quality").ifEmpty { "Download" }
                            val qSize = item.optNonNullString("size", "filesize")
                            val itemThumb = normalizeMediaUrl(
                                item.optNonNullString("thumbnail", "thumbnail_url", "thumbnailUrl", "thumb", "cover", "image"),
                                baseApiUrl
                            )
                            if (thumbnail.isEmpty() && itemThumb.isNotEmpty()) {
                                thumbnail = itemThumb
                            }
                            if (qUrl.isNotEmpty() && (item.has("thumbnail") || item.optString("type").equals("image", true) || item.optString("type").equals("photo", true))) {
                                if (mediaType.equals("carousel", ignoreCase = true) || arr == json.optJSONArray("picker")) {
                                    val cType = if (item.optString("type").contains("video", true) || qUrl.contains(".mp4", true)) "video" else "image"
                                    carousel.add(CarouselItem(normalizeMediaUrl(qUrl, baseApiUrl), cType, itemThumb.ifEmpty { null }))
                                }
                            }
                            addMediaItem(qUrl, qLabel, qSize)
                        }
                    }
                }

                // 2. Process picker as object
                val pickerObj = json.optJSONObject("picker")
                if (pickerObj != null) {
                    val pickerArr = pickerObj.optJSONArray("images") 
                        ?: pickerObj.optJSONArray("photos")
                        ?: pickerObj.optJSONArray("items")
                        ?: pickerObj.optJSONArray("media")
                    if (pickerArr != null) {
                        for (i in 0 until pickerArr.length()) {
                            val item = pickerArr.optJSONObject(i)
                            if (item != null) {
                                val pUrl = item.optNonNullString("url", "src", "photo")
                                val pThumb = normalizeMediaUrl(item.optNonNullString("thumbnail", "thumb", "image", "photo"), baseApiUrl)
                                val pType = item.optNonNullString("type").ifEmpty { "Photo / Media #${i + 1}" }
                                if (thumbnail.isEmpty() && pThumb.isNotEmpty()) {
                                    thumbnail = pThumb
                                }
                                if (pUrl.isNotEmpty()) {
                                    val cType = if (pType.contains("video", true) || pUrl.contains(".mp4", true)) "video" else "image"
                                    carousel.add(CarouselItem(normalizeMediaUrl(pUrl, baseApiUrl), cType, pThumb.ifEmpty { null }))
                                }
                                addMediaItem(pUrl, pType)
                            }
                        }
                    }
                }

                // 3. Process direct root url / streamUrl
                val rootUrl = json.optNonNullString("url", "streamUrl", "downloadUrl", "link")
                if (rootUrl.isNotEmpty()) {
                    var qualityLabel = if (json.has("quality")) "Download ${json.optString("quality")}" else "Download High Quality"
                    if (rootFilename.endsWith(".mp4", ignoreCase = true) || rootUrl.contains(".mp4", ignoreCase = true)) {
                        qualityLabel = "Video (MP4)"
                    } else if (rootUrl.contains(".gif", ignoreCase = true)) {
                        qualityLabel = "Animated GIF"
                    } else if (rootUrl.contains(".jpg", ignoreCase = true) || rootUrl.contains(".png", ignoreCase = true) || rootUrl.contains(".webp", ignoreCase = true)) {
                        qualityLabel = "Photo (High Quality)"
                    }
                    addMediaItem(rootUrl, qualityLabel)
                }

                // 4. Process direct image / photo field
                val photoUrl = normalizeMediaUrl(json.optNonNullString("photo", "image", "picture"), baseApiUrl)
                if (photoUrl.isNotEmpty() && photoUrl.startsWith("http")) {
                    if (thumbnail.isEmpty()) thumbnail = photoUrl
                    addMediaItem(photoUrl, "Photo (High Quality)")
                }

                val finalQs = qs.distinctBy { it.label + it.url }
                if (thumbnail.isEmpty()) {
                    thumbnail = finalQs.firstOrNull {
                        it.label.contains("Photo", true) || it.label.contains("Image", true) ||
                        it.label.contains("Thumbnail", true) || it.label.contains("Cover", true) ||
                        it.url.contains(".jpg", true) || it.url.contains(".jpeg", true) ||
                        it.url.contains(".png", true) || it.url.contains(".webp", true)
                    }?.url ?: ""
                }
                val fetchedLyrics = json.optNonNullString("syncedLyrics", "lyrics").takeIf { it.isNotEmpty() }
                val fetchedArtist = json.optNonNullString("artist", "author", "author_name").takeIf { it.isNotEmpty() }
                val fetchedAudio = normalizeMediaUrl(json.optNonNullString("audioUrl", "previewAudioUrl", "audio"), baseApiUrl).takeIf { it.isNotEmpty() }

                if (finalQs.isNotEmpty() || carousel.isNotEmpty() || !fetchedAudio.isNullOrEmpty()) {
                    return DownloadResult(
                        success = true,
                        title = title,
                        thumbnailUrl = thumbnail,
                        qualities = finalQs,
                        lyrics = fetchedLyrics,
                        artistName = fetchedArtist,
                        previewAudioUrl = fetchedAudio,
                        mediaType = mediaType,
                        carouselItems = carousel
                    )
                } else {
                    val msg = json.optNonNullString("message", "error")
                        .ifEmpty { rootJson.optNonNullString("message", "error") }
                        .ifEmpty { "This link is not supported or contains no downloadable media." }
                    return DownloadResult(false, "", "", emptyList(), msg)
                }
            } else if (response.code in listOf(400, 404, 415, 422)) {
                val errBody = response.body?.string().orEmpty()
                val serverMsg = runCatching {
                    val errJson = JSONObject(errBody)
                    errJson.optNonNullString("message", "error")
                        .ifEmpty { errJson.optJSONObject("data")?.optNonNullString("message", "error").orEmpty() }
                }.getOrDefault("")
                response.close()
                return DownloadResult(
                    success = false,
                    title = "",
                    thumbnailUrl = "",
                    qualities = emptyList(),
                    error = serverMsg.ifEmpty { "This link is not supported or no downloadable media was found." }
                )
            } else {
                response.close()
            }
        } catch (e: Exception) {
            android.util.Log.e("BackendNetworkClient", "Attempt $attempt failed: ${e.message}")
            if (attempt < retryCount) {
                try { Thread.sleep(1000L) } catch (_: Exception) {}
            }
        }
    }
    return null
}

suspend fun resolveDirectAudioUrl(resolveUrl: String, title: String = "", artist: String = ""): String? = withContext(Dispatchers.IO) {
    if (resolveUrl.isEmpty()) return@withContext null
    try {
        var fullUrl = if (resolveUrl.startsWith("/")) {
            ApiSecurity.getBaseUrl() + resolveUrl
        } else resolveUrl

        if (fullUrl.contains("spotify-resolve")) {
            if (title.isNotEmpty()) {
                val encT = java.net.URLEncoder.encode(title, "UTF-8")
                if (fullUrl.contains("title=")) {
                    fullUrl = fullUrl.replace(Regex("title=[^&]*"), "title=$encT")
                } else {
                    fullUrl += if (fullUrl.contains("?")) "&title=$encT" else "?title=$encT"
                }
            }
            if (artist.isNotEmpty()) {
                val encA = java.net.URLEncoder.encode(artist, "UTF-8")
                if (fullUrl.contains("artist=")) {
                    fullUrl = fullUrl.replace(Regex("artist=[^&]*"), "artist=$encA")
                } else {
                    fullUrl += if (fullUrl.contains("?")) "&artist=$encA" else "?artist=$encA"
                }
            }
        }
        val req = Request.Builder()
            .url(fullUrl)
            .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .apply {
                if (ApiSecurity.shouldSendApiKey(fullUrl)) {
                    addHeader("X-Aura-Api-Key", ApiSecurity.API_KEY)
                }
            }
            .get()
            .build()
        val res = okHttpClient.newCall(req).execute()
        if (res.isSuccessful) {
            val body = res.body?.string() ?: ""
            if (BuildConfig.DEBUG) {
                android.util.Log.d("BackendNetworkClient", "Raw resolve response received (${body.length} chars)")
            }
            if (body.trim().startsWith("{")) {
                val json = JSONObject(body)
                if (json.optBoolean("success", true) && json.has("url")) {
                    val direct = json.getString("url")
                    if (direct.isNotEmpty()) return@withContext direct
                }
            }
        }
    } catch (e: Exception) {
        android.util.Log.e("AudioResolve", "Audio resolution error: ${e.message}")
    }
    null
}

suspend fun fetchTrackLyrics(title: String, artist: String?, durationSec: Int = 0): String? = withContext(Dispatchers.IO) {
    if (title.isEmpty() || title == "Spotify Track" || title == "Media Download") return@withContext null

    val rawTitle = title.trim()
    val rawArtist = (artist ?: "").trim()
    val primaryArtist = rawArtist.split(",").firstOrNull()?.split("&")?.firstOrNull()?.split("feat.")?.firstOrNull()?.trim() ?: rawArtist

    // Clean title by removing artist name if it was pre-concatenated (e.g. "Song Name - Artist")
    var cleanTitle = rawTitle
    if (cleanTitle.contains(" - ")) {
        val left = cleanTitle.substringBefore(" - ").trim()
        val right = cleanTitle.substringAfter(" - ").trim()
        if (primaryArtist.isNotEmpty() && right.equals(primaryArtist, ignoreCase = true)) {
            cleanTitle = left
        } else if (primaryArtist.isEmpty() || left.equals(primaryArtist, ignoreCase = true)) {
            cleanTitle = right
        } else {
            cleanTitle = left
        }
    }
    // Remove video fluff like (Official Music Video), [Lyrics], (feat. ...), (Remastered...)
    val sanitizedTitle = cleanTitle
        .replace(Regex("""(?i)\s*[\(\[](official\s*(music\s*)?video|official\s*video|official\s*audio|video|audio|lyrics?|visualizer|remaster(ed)?(\s*\d{4})?|deluxe(\s*edition)?)[\)\]]"""), "")
        .trim()

    val titleCandidates = listOf(sanitizedTitle, cleanTitle, rawTitle).distinct().filter { it.isNotEmpty() }

    // 1. Try with backend lyrics API
    for (candidate in titleCandidates) {
        try {
            val encT = java.net.URLEncoder.encode(candidate, "UTF-8")
            val encA = if (primaryArtist.isNotEmpty()) "&artist=" + java.net.URLEncoder.encode(primaryArtist, "UTF-8") else ""
            val lyricsUrl = ApiSecurity.getLyricsUrl() + "?title=$encT$encA"
            val req = Request.Builder().url(lyricsUrl).get().build()
            val res = okHttpClient.newCall(req).execute()
            if (res.isSuccessful) {
                val body = res.body?.string() ?: ""
                if (body.trim().startsWith("{")) {
                    val json = JSONObject(body)
                    if (json.optBoolean("success", true)) {
                        val synced = json.optString("syncedLyrics", "")
                        val plain = json.optString("lyrics", "")
                        val lrc = if (synced.isNotEmpty()) synced else plain
                        if (lrc.isNotEmpty()) return@withContext lrc
                    }
                }
            }
        } catch (_: Exception) {}
    }

    // 2. Try direct LRCLIB get with exact track_name & artist_name
    for (candidate in titleCandidates) {
        try {
            val encT = java.net.URLEncoder.encode(candidate, "UTF-8")
            val encA = if (primaryArtist.isNotEmpty()) "&artist_name=" + java.net.URLEncoder.encode(primaryArtist, "UTF-8") else ""
            val durParam = if (durationSec > 0) "&duration=$durationSec" else ""
            val lrclibUrl = "https://lrclib.net/api/get?track_name=$encT$encA$durParam"
            
            val req = Request.Builder()
                .url(lrclibUrl)
                .addHeader("User-Agent", "AuraDownloader/2.0 (https://github.com)")
                .get()
                .build()
            val res = okHttpClient.newCall(req).execute()
            if (res.isSuccessful) {
                val body = res.body?.string() ?: ""
                if (body.trim().startsWith("{")) {
                    val json = JSONObject(body)
                    val synced = json.optString("syncedLyrics", "")
                    val plain = json.optString("plainLyrics", "")
                    val lrc = if (synced.isNotEmpty()) synced else plain
                    if (lrc.isNotEmpty()) return@withContext lrc
                }
            }
        } catch (_: Exception) {}
    }

    // 3. Try LRCLIB search query with candidate + primaryArtist
    for (candidate in titleCandidates) {
        try {
            val query = if (primaryArtist.isNotEmpty()) "$candidate $primaryArtist" else candidate
            val encQ = java.net.URLEncoder.encode(query, "UTF-8")
            val lrclibSearchUrl = "https://lrclib.net/api/search?q=$encQ"
            val req = Request.Builder()
                .url(lrclibSearchUrl)
                .addHeader("User-Agent", "AuraDownloader/2.0 (https://github.com)")
                .get()
                .build()
            val res = okHttpClient.newCall(req).execute()
            if (res.isSuccessful) {
                val body = res.body?.string() ?: ""
                if (body.trim().startsWith("[")) {
                    val arr = org.json.JSONArray(body)
                    for (i in 0 until arr.length()) {
                        val item = arr.getJSONObject(i)
                        val synced = item.optString("syncedLyrics", "")
                        if (synced.isNotEmpty()) return@withContext synced
                    }
                    if (arr.length() > 0) {
                        val plain = arr.getJSONObject(0).optString("plainLyrics", "")
                        if (plain.isNotEmpty()) return@withContext plain
                    }
                }
            }
        } catch (_: Exception) {}
    }

    null
}

private fun extractCleanHost(rawUrl: String): String {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return ""
    val lower = trimmed.lowercase()
    val withScheme = if (lower.startsWith("http://") || lower.startsWith("https://")) trimmed else "https://$trimmed"
    return runCatching {
        android.net.Uri.parse(withScheme).host?.lowercase()?.removePrefix("www.")?.removePrefix("m.").orEmpty()
    }.getOrDefault("")
}

private fun buildUnsupportedLinkResult(rawUrl: String): DownloadResult {
    val host = extractCleanHost(rawUrl)
    val message = if (host.isNotEmpty() && host.contains(".")) {
        "$host is not supported. This looks like a regular website link — please paste a video, photo, or audio link from one of our ${Platform.entries.size} supported platforms."
    } else {
        "This link is not supported. Please paste a valid video, photo, or audio link from one of our ${Platform.entries.size} supported platforms."
    }
    return DownloadResult(
        success = false,
        title = "",
        thumbnailUrl = "",
        qualities = emptyList(),
        error = message
    )
}

private fun normalizeInputUrl(rawUrl: String): String? {
    val trimmed = rawUrl.trim()
    if (trimmed.isEmpty()) return null
    val lower = trimmed.lowercase()
    if (lower.startsWith("spotify:")) return trimmed
    if (trimmed.contains(" ") || trimmed.contains("\n")) return null
    val candidate = when {
        lower.startsWith("http://") || lower.startsWith("https://") -> trimmed
        trimmed.contains(".") -> "https://$trimmed"
        else -> return null
    }
    val host = runCatching { android.net.Uri.parse(candidate).host.orEmpty() }.getOrDefault("")
    if (host.isEmpty() || !host.contains(".") || host.startsWith(".") || host.endsWith(".")) {
        return null
    }
    return candidate
}

suspend fun extractWithCobalt(url: String): DownloadResult = withContext(Dispatchers.IO) {
    val cleanUrl = normalizeInputUrl(url) ?: return@withContext DownloadResult(
        success = false,
        title = "",
        thumbnailUrl = "",
        qualities = emptyList(),
        error = "Please paste a valid website link starting with https://."
    )
    val lowerUrl = cleanUrl.lowercase()
    val detectedPlatform = detectPlatformFromUrl(cleanUrl)

    warmUpBackend()

    if (lowerUrl.contains("spotify.com") || lowerUrl.contains("spotify:")) {
        if (lowerUrl.contains("/playlist") || lowerUrl.contains("/album") || lowerUrl.contains("/artist")) {
            return@withContext DownloadResult(
                success = false,
                title = "",
                thumbnailUrl = "",
                qualities = emptyList(),
                error = "Spotify playlists, albums & artists are not supported. Please paste a link to a single Spotify song/track."
            )
        }

        val trackRegex = Regex("""(?:spotify\.com/(?:[a-zA-Z0-9-]+/)?track/|spotify:track:)([a-zA-Z0-9]{22})""")
        val trackId = trackRegex.find(cleanUrl)?.groupValues?.getOrNull(1)

        if (trackId == null) {
            return@withContext DownloadResult(
                success = false,
                title = "Spotify Track",
                thumbnailUrl = "",
                qualities = emptyList(),
                error = "Invalid Spotify track URL. Please provide a valid single track link."
            )
        }

        try {
            return@withContext coroutineScope {
                val embedDeferred = async {
                    try {
                        val req = Request.Builder()
                            .url("https://open.spotify.com/embed/track/$trackId")
                            .addHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
                            .build()
                        val res = okHttpClient.newCall(req).execute()
                        if (res.isSuccessful) res.body?.string() else null
                    } catch (_: Exception) { null }
                }

                val oembedDeferred = async {
                    try {
                        val req = Request.Builder().url("https://open.spotify.com/oembed?url=https://open.spotify.com/track/$trackId").build()
                        val res = okHttpClient.newCall(req).execute()
                        if (res.isSuccessful) JSONObject(res.body?.string() ?: "") else null
                    } catch (_: Exception) { null }
                }

                val backendDeferred = async {
                    fetchBackendApi("https://open.spotify.com/track/$trackId")
                }

                val html = embedDeferred.await()
                val ojson = oembedDeferred.await()
                val backendResult = backendDeferred.await()

                var trackTitle = ojson?.optString("title")?.takeIf { it.isNotEmpty() } ?: "Spotify Track"
                var artistName = ""
                var thumbnailUrl = ojson?.optString("thumbnail_url") ?: ""
                var previewUrl = ""
                var durationMs = 0L
                var isrcCode = ""
                var entityFound = false

                if (!html.isNullOrEmpty()) {
                    val nextDataRegex = Regex("""<script id="__NEXT_DATA__" type="application/json">(.*?)</script>""")
                    val nextDataMatch = nextDataRegex.find(html)
                    if (nextDataMatch != null) {
                        try {
                            val nextDataJsonStr = nextDataMatch.groupValues.getOrNull(1) ?: ""
                            val rootJson = JSONObject(nextDataJsonStr)
                            val entityJson = rootJson.optJSONObject("props")
                                ?.optJSONObject("pageProps")
                                ?.optJSONObject("state")
                                ?.optJSONObject("data")
                                ?.optJSONObject("entity")

                            if (entityJson != null) {
                                entityFound = true
                                val json = entityJson
                                val name = json.optString("name", "")
                                if (name.isNotEmpty()) trackTitle = name

                                val artistsArray = json.optJSONArray("artists")
                                if (artistsArray != null && artistsArray.length() > 0) {
                                    val names = mutableListOf<String>()
                                    for (i in 0 until artistsArray.length()) {
                                        names.add(artistsArray.getJSONObject(i).optString("name"))
                                    }
                                    artistName = names.joinToString(", ")
                                }

                                val audioPreviewObj = json.optJSONObject("audioPreview")
                                if (audioPreviewObj != null) {
                                    previewUrl = audioPreviewObj.optString("url", "")
                                } else if (json.has("preview_url")) {
                                    previewUrl = json.optString("preview_url", "")
                                }

                                durationMs = json.optLong("duration", json.optLong("durationMs", 0L))
                                isrcCode = json.optString("isrc", "")

                                if (thumbnailUrl.isEmpty()) {
                                    val visualIdentityObj = json.optJSONObject("visualIdentity")
                                    val images = visualIdentityObj?.optJSONArray("image")
                                    if (images != null && images.length() > 0) {
                                        thumbnailUrl = images.getJSONObject(0).optString("url", "")
                                    }
                                }
                            }
                        } catch (e: Exception) {
                            android.util.Log.e("SpotifyExtract", "Failed parsing NEXT_DATA: ${e.message}")
                        }
                    } else {
                        // Fallback using manual find
                        val entityStartIdx = html.indexOf("\"entity\":{")
                        if (entityStartIdx != -1) {
                            try {
                                val substring = html.substring(entityStartIdx + 9) // from {
                                var braceCount = 0
                                var endIdx = -1
                                for (i in substring.indices) {
                                    if (substring[i] == '{') braceCount++
                                    else if (substring[i] == '}') braceCount--
                                    if (braceCount == 0) {
                                        endIdx = i
                                        break
                                    }
                                }
                                if (endIdx != -1) {
                                    val entityJsonStr = substring.substring(0, endIdx + 1)
                                    val json = JSONObject(entityJsonStr)
                                    entityFound = true
                                    val name = json.optString("name", "")
                                    if (name.isNotEmpty()) trackTitle = name

                                    val artistsArray = json.optJSONArray("artists")
                                    if (artistsArray != null && artistsArray.length() > 0) {
                                        val names = mutableListOf<String>()
                                        for (i in 0 until artistsArray.length()) {
                                            names.add(artistsArray.getJSONObject(i).optString("name"))
                                        }
                                        artistName = names.joinToString(", ")
                                    }

                                    val audioPreviewObj = json.optJSONObject("audioPreview")
                                    if (audioPreviewObj != null) {
                                        previewUrl = audioPreviewObj.optString("url", "")
                                    } else if (json.has("preview_url")) {
                                        previewUrl = json.optString("preview_url", "")
                                    }

                                    durationMs = json.optLong("duration", json.optLong("durationMs", 0L))
                                    isrcCode = json.optString("isrc", "")

                                    if (thumbnailUrl.isEmpty()) {
                                        val visualIdentityObj = json.optJSONObject("visualIdentity")
                                        val images = visualIdentityObj?.optJSONArray("image")
                                            ?: json.optJSONObject("coverArt")?.optJSONArray("sources")
                                        if (images != null && images.length() > 0) {
                                            thumbnailUrl = images.getJSONObject(0).optString("url", "")
                                        }
                                    }
                                }
                            } catch (_: Exception) {}
                        }
                    }
                }

                val backendTitle = backendResult?.title?.takeIf { it.isNotEmpty() && it != "Media Download" && it != "Video Download" }
                val displayTitle = backendTitle ?: if (artistName.isNotEmpty() && !trackTitle.contains(artistName)) "$trackTitle - $artistName" else trackTitle
                val displayThumb = normalizeMediaUrl(backendResult?.thumbnailUrl?.takeIf { it.isNotEmpty() } ?: thumbnailUrl)

                val fullTrackTitle = trackTitle.trim()

                var finalPreviewAudio = previewUrl
                val backendAudio = backendResult?.qualities?.firstOrNull { it.url.isNotEmpty() && !it.url.contains("spotify-resolve") }?.url
                    ?: backendResult?.previewAudioUrl?.takeIf { it.isNotEmpty() && !it.contains("spotify-resolve") }

                if (finalPreviewAudio.isEmpty() && !backendAudio.isNullOrEmpty()) {
                    finalPreviewAudio = backendAudio
                }

                if (finalPreviewAudio.isNotEmpty() && finalPreviewAudio.startsWith("/")) {
                    val baseBackend = ApiSecurity.getBaseUrl()
                    finalPreviewAudio = baseBackend + finalPreviewAudio
                }

                // Concurrently fetch lyrics and resolve full length track audio
                val lyricsDeferred = async { fetchTrackLyrics(trackTitle, artistName, (durationMs / 1000).toInt()) }
                
                val cleanTitle = trackTitle.replace(Regex("""\s*[\(\[\{]?(?:official\s*(?:audio|video|music\s*video|lyric\s*video)?|audio|video|lyrics?|remastered|remaster|hd)[\)\]\}]?""", RegexOption.IGNORE_CASE), "").trim()
                val cleanArtist = artistName.split(",").firstOrNull()?.split("&")?.firstOrNull()?.split("feat.")?.firstOrNull()?.trim() ?: artistName.trim()
                val searchTitle = cleanTitle.ifEmpty { trackTitle.trim() }
                val searchArtist = cleanArtist.ifEmpty { artistName.trim() }
                val spotifyResolveUrl = backendResult?.qualities?.firstOrNull { it.url.contains("spotify-resolve") }?.url
                    ?: backendResult?.previewAudioUrl?.takeIf { it.contains("spotify-resolve") }
                    ?: "/api/spotify-resolve?trackId=$trackId&title=${java.net.URLEncoder.encode(searchTitle, "UTF-8")}&artist=${java.net.URLEncoder.encode(searchArtist, "UTF-8")}&durationMs=$durationMs&isrc=$isrcCode"

                val directFullAudioDeferred = async {
                    resolveDirectAudioUrl(spotifyResolveUrl, searchTitle, searchArtist)
                }

                val directFullAudio = directFullAudioDeferred.await()
                val fetchedLyrics = lyricsDeferred.await() ?: backendResult?.lyrics

                // Primary playback audio: prioritize the full track from the backend using the Official Audio search
                // If it fails, fallback to the 30s official Spotify studio preview clip
                val finalPlayableAudio = directFullAudio ?: backendAudio?.takeIf { it.isNotEmpty() } ?: finalPreviewAudio
                val isFinalValid = if (finalPlayableAudio.isNotEmpty()) verifyAudioUrl(finalPlayableAudio) else null

                val diagnostic = SpotifyDiagnosticLogMapper.logAndMapMetadata(
                    trackId = trackId,
                    title = displayTitle,
                    artist = artistName,
                    embedHtmlFound = !html.isNullOrEmpty(),
                    entityJsonParsed = entityFound,
                    spotifyPreviewUrl = previewUrl.takeIf { it.isNotEmpty() },
                    backendAudioUrl = backendAudio ?: directFullAudio,
                    isReachable = isFinalValid
                )

                if (diagnostic.resolvedErrorMessage != null) {
                    return@coroutineScope DownloadResult(
                        success = false,
                        title = displayTitle,
                        thumbnailUrl = displayThumb,
                        qualities = emptyList(),
                        error = diagnostic.resolvedErrorMessage
                    )
                }

                val durationStr = if (durationMs > 0) formatTimeMs(durationMs.toInt()) else null

                val qualities = mutableListOf<MediaQuality>()
                if (finalPreviewAudio.isNotEmpty()) {
                    qualities.add(MediaQuality("Spotify Studio Audio (MP3)", null, finalPreviewAudio))
                }
                if (!directFullAudio.isNullOrEmpty() && directFullAudio != finalPreviewAudio) {
                    qualities.add(MediaQuality("Full Track Audio (MP3 320kbps)", null, directFullAudio))
                } else if (!spotifyResolveUrl.isNullOrEmpty()) {
                    qualities.add(MediaQuality("Full Track Audio (MP3 320kbps)", null, spotifyResolveUrl))
                }
                if (displayThumb.isNotEmpty() && qualities.none { it.label.contains("Art") || it.label.contains("Cover") }) {
                    qualities.add(MediaQuality("Album Cover Art (JPG)", null, displayThumb))
                }

                DownloadResult(
                    success = true,
                    title = displayTitle,
                    thumbnailUrl = displayThumb,
                    qualities = qualities,
                    isSpotify = true,
                    previewAudioUrl = finalPlayableAudio,
                    artistName = artistName,
                    spotifyTracks = listOf(
                        SpotifyTrack(
                            name = fullTrackTitle,
                            artist = artistName,
                            durationStr = durationStr,
                            trackNumber = 1,
                            resolveUrl = spotifyResolveUrl,
                            directAudioUrl = finalPlayableAudio,
                            thumbnailUrl = displayThumb
                        )
                    ),
                    lyrics = fetchedLyrics
                )
            }
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext DownloadResult(
                success = false,
                title = "Spotify Track",
                thumbnailUrl = "",
                qualities = emptyList(),
                error = "Failed to retrieve Spotify track metadata. Please check your network connection and try again."
            )
        }
    }

    return@withContext coroutineScope {
        val fastMetaDeferred = if (detectedPlatform != null) async { fetchFastMeta(cleanUrl) } else null
        val backendDeferred = async { fetchBackendApi(cleanUrl) }

        val backendRes = backendDeferred.await()
        val fastMeta = fastMetaDeferred?.await()

        val hasRealBackendMedia = backendRes != null && backendRes.success && (
            backendRes.qualities.isNotEmpty() ||
                backendRes.carouselItems.isNotEmpty() ||
                !backendRes.previewAudioUrl.isNullOrEmpty()
            )

        if (hasRealBackendMedia && backendRes != null) {
            val finalTitle = if (backendRes.title.isNotEmpty() && backendRes.title != "Video Download" && backendRes.title != "Media Download") backendRes.title else (fastMeta?.title ?: "Media Download")
            val finalThumb = normalizeMediaUrl(
                if (backendRes.thumbnailUrl.isNotEmpty()) backendRes.thumbnailUrl else (fastMeta?.thumbnailUrl ?: "")
            )

            val qualities = backendRes.qualities.toMutableList()
            if (finalThumb.isNotEmpty() && qualities.none { it.label.contains("Thumbnail") || it.label.contains("Cover") }) {
                qualities.add(MediaQuality("Thumbnail / Cover (JPG)", null, finalThumb))
            }

            return@coroutineScope DownloadResult(
                success = true,
                title = finalTitle,
                thumbnailUrl = finalThumb,
                qualities = qualities.distinctBy { it.label + it.url },
                previewAudioUrl = backendRes.previewAudioUrl,
                artistName = backendRes.artistName,
                mediaType = backendRes.mediaType,
                carouselItems = backendRes.carouselItems,
                lyrics = backendRes.lyrics
            )
        }

        // Unsupported website: never invent fake download buttons or scrape webpage metadata into a fake preview.
        if (detectedPlatform == null) {
            return@coroutineScope buildUnsupportedLinkResult(cleanUrl)
        }

        // Respect explicit backend rejection (e.g., unsupported path, private post, no media found).
        if (backendRes != null && !backendRes.success) {
            return@coroutineScope DownloadResult(
                success = false,
                title = "",
                thumbnailUrl = "",
                qualities = emptyList(),
                error = backendRes.error?.takeIf { it.isNotBlank() }
                    ?: "Could not extract media from this link. Please check that it is public and try again."
            )
        }

        // Only allow direct-stream fallback when a real media stream URL was discovered on a supported platform.
        val directStream = fastMeta?.streamUrl?.takeIf {
            it.isNotEmpty() && !it.contains("/api/get-youtube-link")
        }
        if (fastMeta != null && directStream != null) {
            val fallbackQualities = mutableListOf(
                MediaQuality("Direct Media Stream (MP4)", null, directStream)
            )
            if (fastMeta.thumbnailUrl.isNotEmpty()) {
                fallbackQualities.add(MediaQuality("High-Res Photo / Cover (JPG)", null, fastMeta.thumbnailUrl))
            }
            return@coroutineScope DownloadResult(
                success = true,
                title = fastMeta.title.ifEmpty { "Media Download" },
                thumbnailUrl = normalizeMediaUrl(fastMeta.thumbnailUrl),
                qualities = fallbackQualities
            )
        }

        DownloadResult(
            success = false,
            title = "",
            thumbnailUrl = "",
            qualities = emptyList(),
            error = "Could not extract media from this link right now. Please check that the post is public and try again."
        )
    }
    }



fun getFallbackResult(url: String): DownloadResult {
    val cleanUrl = url.trim()
    val normalized = normalizeInputUrl(cleanUrl) ?: return DownloadResult(
        success = false,
        title = "",
        thumbnailUrl = "",
        qualities = emptyList(),
        error = "Please paste a valid website link starting with https://."
    )
    if (detectPlatformFromUrl(normalized) == null) {
        return buildUnsupportedLinkResult(normalized)
    }
    return DownloadResult(
        success = false,
        title = "",
        thumbnailUrl = "",
        qualities = emptyList(),
        error = "Could not extract media from this link right now. Please check your connection and try again."
    )
}

fun extractYouTubeVideoId(url: String): String? {
    val lower = url.lowercase()
    if (!lower.contains("youtube.com") && !lower.contains("youtu.be")) return null
    val regex = Regex("""(?:youtu\.be/|youtube\.com/(?:embed/|v/|watch\?v=|watch\?.+&v=|shorts/|live/))([a-zA-Z0-9_-]{11})""")
    return regex.find(url)?.groupValues?.getOrNull(1)
}

suspend fun verifyAudioUrl(url: String): Boolean = withContext(Dispatchers.IO) {
    if (url.isBlank()) return@withContext false
    val baseBackend = ApiSecurity.getBaseUrl()
    val fullUrl = if (url.startsWith("/")) baseBackend + url else url
    try {
        val req = Request.Builder()
            .url(fullUrl)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36")
            .header("Range", "bytes=0-1024")
            .get()
            .build()
        val res = okHttpClient.newCall(req).execute()
        val code = res.code
        val contentType = res.header("Content-Type") ?: ""
        val isSuccess = (code in 200..299 || code in 300..399) && !contentType.contains("application/json") && !contentType.contains("text/html")
        res.close()
        return@withContext isSuccess
    } catch (e: Exception) {
        android.util.Log.e("AudioVerifier", "Verification failed: ${e.message}")
        return@withContext false
    }
}



fun extractUrlFromIntent(context: Context, intent: Intent?): String? {
    if (intent == null) return null

    if (intent.hasExtra("shortcut_action")) {
        val action = intent.getStringExtra("shortcut_action")
        if (action == "youtube_shorts") return "https://youtube.com/shorts"
    }
    if (intent.hasExtra("widget_action")) {
        val action = intent.getStringExtra("widget_action")
        if (action == "YOUTUBE_SHORTS") return "https://youtube.com/shorts"
    }

    val candidates = mutableListOf<String>()

    intent.getStringExtra(Intent.EXTRA_TEXT)?.let { candidates.add(it) }
    intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.let { candidates.add(it) }
    intent.getStringExtra(Intent.EXTRA_SUBJECT)?.let { candidates.add(it) }

    intent.clipData?.let { clip ->
        for (i in 0 until clip.itemCount) {
            clip.getItemAt(i)?.text?.toString()?.let { candidates.add(it) }
            clip.getItemAt(i)?.uri?.toString()?.let { candidates.add(it) }
        }
    }

    intent.dataString?.let { candidates.add(it) }
    intent.data?.toString()?.let { candidates.add(it) }

    if (candidates.isEmpty() && intent.hasExtra("widget_action")) {
        try {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
            val clipText = clipboard?.primaryClip?.getItemAt(0)?.text?.toString()
            if (!clipText.isNullOrEmpty()) {
                candidates.add(clipText)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    val urlRegex = "https?://\\S+".toRegex()
    for (candidate in candidates) {
        val match = urlRegex.find(candidate)
        if (match != null) {
            var url = match.value.trimEnd('.', ',', ')', ']', '}', '!', '?', '"', '\'')
            if (url.isNotEmpty()) {
                return url
            }
        }
    }
    return null
}

class MainActivity : ComponentActivity() {
    private var incomingSharedUrl by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)
        setContent {
            MyApplicationTheme {
                MainScreen(
                    incomingSharedUrl = incomingSharedUrl,
                    onSharedUrlConsumed = { incomingSharedUrl = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val extractedUrl = extractUrlFromIntent(this, intent)
        if (!extractedUrl.isNullOrEmpty()) {
            incomingSharedUrl = extractedUrl
        }
    }
}





@Composable
fun Platform3DIcon(
    platform: Platform,
    modifier: Modifier = Modifier,
    isDarkMode: Boolean = true
) {
    val shape = when (platform) {
        Platform.PINTEREST, Platform.REDDIT, Platform.FACEBOOK,
        Platform.TELEGRAM, Platform.PBS, Platform.GITHUB, Platform.WIKIMEDIA -> CircleShape
        else -> RoundedCornerShape(percent = 28)
    }

    val brandColor = platform.brandColor

    val backgroundBrush = remember(platform, isDarkMode) {
        if (platform == Platform.SPOTIFY) {
            // Authentic Spotify app badge: black rounded square framing the green circle.
            Brush.linearGradient(
                colors = listOf(Color(0xFF1E1E1E), Color(0xFF121212), Color(0xFF000000))
            )
        } else if (isDarkMode) {
            Brush.linearGradient(
                colors = listOf(
                    brandColor.copy(alpha = 0.35f),
                    brandColor.copy(alpha = 0.15f),
                    brandColor.copy(alpha = 0.25f)
                )
            )
        } else {
            when (platform) {
                Platform.YOUTUBE -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFF0000), Color(0xFFE60000), Color(0xFFCC0000))
                )
                Platform.INSTAGRAM -> Brush.linearGradient(
                    colors = listOf(Color(0xFF7638FA), Color(0xFFD300C5), Color(0xFFFF0069), Color(0xFFFF7A00), Color(0xFFFFD600))
                )
                Platform.SPOTIFY -> Brush.linearGradient(
                    colors = listOf(Color(0xFF1E1E1E), Color(0xFF121212), Color(0xFF000000))
                )
                Platform.SNAPCHAT -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFFFC00), Color(0xFFFFEB3B), Color(0xFFFFD600))
                )
                Platform.THREADS -> Brush.linearGradient(
                    colors = listOf(Color(0xFF262626), Color(0xFF101010), Color(0xFF000000))
                )
                Platform.PINTEREST -> Brush.linearGradient(
                    colors = listOf(Color(0xFFE60023), Color(0xFFBD081C), Color(0xFF8C0615))
                )
                Platform.X -> Brush.linearGradient(
                    colors = listOf(Color(0xFF262626), Color(0xFF101010), Color(0xFF000000))
                )
                Platform.LINKEDIN -> Brush.linearGradient(
                    colors = listOf(Color(0xFF0A66C2), Color(0xFF0077B5), Color(0xFF004182))
                )
                Platform.TIKTOK -> Brush.linearGradient(
                    colors = listOf(Color(0xFF262626), Color(0xFF101010), Color(0xFF000000))
                )
                Platform.FACEBOOK -> Brush.linearGradient(
                    colors = listOf(Color(0xFF1877F2), Color(0xFF0D65D9), Color(0xFF08489E))
                )
                Platform.REDDIT -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFF4500), Color(0xFFFF5722), Color(0xFFD83A00))
                )
                Platform.SOUNDCLOUD -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFF7700), Color(0xFFFF5500), Color(0xFFDD4400))
                )
                Platform.BILIBILI -> Brush.linearGradient(
                    colors = listOf(Color(0xFF23ADE5), Color(0xFF00A1D6), Color(0xFF0084B0))
                )
                Platform.TED -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFF3B2E), Color(0xFFE62B1E), Color(0xFFB81E14))
                )
                Platform.VIMEO -> Brush.linearGradient(
                    colors = listOf(Color(0xFF33C7F7), Color(0xFF1AB7EA), Color(0xFF0E94C4))
                )
                Platform.TWITCH -> Brush.linearGradient(
                    colors = listOf(Color(0xFFA970FF), Color(0xFF9146FF), Color(0xFF7028DB))
                )
                Platform.DAILYMOTION -> Brush.linearGradient(
                    colors = listOf(Color(0xFF262626), Color(0xFF0A0A0A), Color(0xFF000000))
                )
                Platform.GIPHY -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFF6666), Color(0xFF9933FF), Color(0xFF00CCFF))
                )
                Platform.TENOR -> Brush.linearGradient(
                    colors = listOf(Color(0xFF259BFF), Color(0xFF007ADD), Color(0xFF005AA8))
                )
                Platform.APPLE_MUSIC -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFB5C74), Color(0xFFFA243C), Color(0xFFFA233B))
                )
                Platform.ARCHIVE -> Brush.linearGradient(
                    colors = listOf(Color(0xFF7A7A7A), Color(0xFF666666), Color(0xFF424242))
                )
                Platform.TELEGRAM -> Brush.linearGradient(
                    colors = listOf(Color(0xFF37AEE2), Color(0xFF26A5E4), Color(0xFF1E96C8))
                )
                Platform.AUDIOMACK -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFFB733), Color(0xFFFFA200), Color(0xFFDB8300))
                )
                Platform.WIKIMEDIA -> Brush.linearGradient(
                    colors = listOf(Color(0xFF0E84C2), Color(0xFF006699), Color(0xFF004C73))
                )
                Platform.WIKIPEDIA -> Brush.linearGradient(
                    colors = listOf(Color(0xFF2B2B2B), Color(0xFF111111), Color(0xFF000000))
                )
                Platform.ODYSEE -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFF4D94), Color(0xFFEF1970), Color(0xFFC4105A))
                )
                Platform.BITCHUTE -> Brush.linearGradient(
                    colors = listOf(Color(0xFFFF5C52), Color(0xFFEF4136), Color(0xFFC72D23))
                )
                Platform.PBS -> Brush.linearGradient(
                    colors = listOf(Color(0xFF3B52E6), Color(0xFF2638C4), Color(0xFF19268F))
                )
                Platform.BBC -> Brush.linearGradient(
                    colors = listOf(Color(0xFF262626), Color(0xFF0D0D0D), Color(0xFF000000))
                )
                Platform.GITHUB -> Brush.linearGradient(
                    colors = listOf(Color(0xFF333333), Color(0xFF181717), Color(0xFF0D0D0D))
                )
            }
        }
    }

    val borderBrush = remember(platform, isDarkMode) {
        if (isDarkMode) {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.65f),
                    brandColor.copy(alpha = 0.40f),
                    Color.White.copy(alpha = 0.15f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.85f),
                    Color.White.copy(alpha = 0.35f),
                    Color.Black.copy(alpha = 0.15f)
                )
            )
        }
    }

    val reflectionBrush = remember(isDarkMode) {
        Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = if (isDarkMode) 0.35f else 0.30f),
                Color.White.copy(alpha = if (isDarkMode) 0.08f else 0.05f),
                Color.Transparent
            )
        )
    }

    val radialGlowBrush = remember(platform, isDarkMode) {
        Brush.radialGradient(
            colors = listOf(
                (if (isDarkMode) brandColor else Color.White).copy(alpha = 0.2f),
                Color.Transparent
            )
        )
    }

    val shadowAmbient = if (isDarkMode) brandColor.copy(alpha = 0.35f) else brandColor.copy(alpha = 0.45f)
    val shadowSpot = if (isDarkMode) brandColor.copy(alpha = 0.5f) else brandColor.copy(alpha = 0.6f)

    Box(
        modifier = modifier
            .shadow(
                elevation = 5.dp,
                shape = shape,
                ambientColor = shadowAmbient,
                spotColor = shadowSpot
            )
            .clip(shape)
            .background(backgroundBrush)
            .border(
                width = 1.2.dp,
                brush = borderBrush,
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        // Glossy Top Reflection Overlay for Glass Effect
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.5f)
                .align(Alignment.TopCenter)
                .background(reflectionBrush)
        )

        // Inner Radial Ambient Glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(radialGlowBrush)
        )

        if (platform == Platform.SPOTIFY) {
            // Authentic Spotify logo: glossy green circle inside black border, black soundwave bars in both light & dark modes.
            Box(
                modifier = Modifier
                    .fillMaxSize(0.72f)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF1ED760), Color(0xFF1DB954), Color(0xFF15883E))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    painter = painterResource(id = platform.iconResId),
                    contentDescription = platform.displayName,
                    tint = Color(0xFF191414),
                    modifier = Modifier.fillMaxSize(0.76f)
                )
            }
        } else {
            // Center Emblem with 3D shadow and specular rim
            val useDarkEmblem = platform == Platform.SNAPCHAT && !isDarkMode
            val emblemTint = if (useDarkEmblem) Color.Black else Color.White
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                // Drop Shadow for 3D depth
                Icon(
                    painter = painterResource(id = platform.iconResId),
                    contentDescription = null,
                    tint = Color.Black.copy(alpha = if (useDarkEmblem) 0.45f else 0.35f),
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(x = 0.dp, y = 1.5.dp)
                )

                // Top Specular Light Rim
                Icon(
                    painter = painterResource(id = platform.iconResId),
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxSize()
                        .offset(x = 0.dp, y = (-0.5).dp)
                )

                // Main SVG Icon with authentic brand emblem contrast
                Icon(
                    painter = painterResource(id = platform.iconResId),
                    contentDescription = platform.displayName,
                    tint = emblemTint,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}

@Composable
fun MainScreen(
    incomingSharedUrl: String? = null,
    onSharedUrlConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    var showWelcome by remember {
        mutableStateOf(!PreferencesHelper.hasCompletedOnboarding(context) && incomingSharedUrl.isNullOrEmpty())
    }
    LaunchedEffect(incomingSharedUrl) {
        if (!incomingSharedUrl.isNullOrEmpty() && showWelcome) {
            PreferencesHelper.setOnboardingCompleted(context)
            showWelcome = false
        }
    }

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    var isDarkMode by remember { mutableStateOf(true) }
    var selectedPlatform by remember { mutableStateOf(Platform.YOUTUBE) }

    val rootView = androidx.compose.ui.platform.LocalView.current
    val themeRevealScope = rememberCoroutineScope()
    var revealBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    var revealOrigin by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val revealProgress = remember { Animatable(0f) }
    var revealJob by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }

    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    val hostWindow = remember(context) {
        var ctx: android.content.Context? = context
        while (ctx is android.content.ContextWrapper) {
            if (ctx is android.app.Activity) break
            ctx = ctx.baseContext
        }
        (ctx as? android.app.Activity)?.window
    }

    val startThemeReveal: (androidx.compose.ui.graphics.ImageBitmap?, androidx.compose.ui.geometry.Offset) -> Unit = { captured, originPt ->
        if (captured != null) {
            revealJob?.cancel()
            revealOrigin = originPt
            revealBitmap = captured
            isDarkMode = !isDarkMode
            revealJob = themeRevealScope.launch {
                revealProgress.snapTo(0f)
                revealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 680, easing = FastOutSlowInEasing)
                )
                revealBitmap = null
            }
        } else {
            isDarkMode = !isDarkMode
        }
    }

    val toggleThemeWithReveal: (androidx.compose.ui.geometry.Offset?) -> Unit = { origin ->
        val w = rootView.width
        val h = rootView.height
        val originPt = origin ?: androidx.compose.ui.geometry.Offset(w / 2f, h / 2f)
        if (w > 0 && h > 0) {
            val scale = 0.5f
            val bmpW = (w * scale).toInt().coerceAtLeast(1)
            val bmpH = (h * scale).toInt().coerceAtLeast(1)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O && hostWindow != null) {
                // Hardware-accelerated GPU framebuffer copy (zero RippleDrawable software-canvas errors & zero main-thread hitch)
                val loc = IntArray(2)
                rootView.getLocationInWindow(loc)
                val srcRect = android.graphics.Rect(loc[0], loc[1], loc[0] + w, loc[1] + h)
                val bmp = try {
                    android.graphics.Bitmap.createBitmap(bmpW, bmpH, android.graphics.Bitmap.Config.RGB_565)
                } catch (_: Throwable) {
                    null
                }
                if (bmp != null) {
                    try {
                        android.view.PixelCopy.request(
                            hostWindow,
                            srcRect,
                            bmp,
                            { resultCode ->
                                if (resultCode == android.view.PixelCopy.SUCCESS) {
                                    startThemeReveal(bmp.asImageBitmap(), originPt)
                                } else {
                                    bmp.recycle()
                                    startThemeReveal(null, originPt)
                                }
                            },
                            mainHandler
                        )
                    } catch (_: Throwable) {
                        bmp.recycle()
                        startThemeReveal(null, originPt)
                    }
                } else {
                    startThemeReveal(null, originPt)
                }
            } else {
                // Legacy API 24-25 fallback (STYLE_PATTERNED ripple does not exist below API 31)
                val captured = try {
                    val bmp = android.graphics.Bitmap.createBitmap(bmpW, bmpH, android.graphics.Bitmap.Config.RGB_565)
                    val canvas = android.graphics.Canvas(bmp)
                    canvas.scale(scale, scale)
                    rootView.draw(canvas)
                    bmp.asImageBitmap()
                } catch (_: Throwable) {
                    null
                }
                startThemeReveal(captured, originPt)
            }
        } else {
            isDarkMode = !isDarkMode
        }
    }

    val items = remember { listOf(Screen.Home, Screen.Platforms, Screen.Settings) }
    val settingsSubRoutes = remember {
        setOf(
            Screen.AppUpdates.route,
            Screen.About.route,
            Screen.PrivacyPolicy.route,
            Screen.Terms.route,
            Screen.DMCA.route,
            Screen.CookiePolicy.route,
            Screen.FAQ.route
        )
    }
    if (!showWelcome) {
        UpdateChecker(context = context, isDarkMode = isDarkMode)
    }

    val currentRoute = currentDestination?.route
    val isHomeRoute = currentRoute == Screen.Home.route
    val navEase = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }
    val bgStartTarget = if (isDarkMode) {
        if (isHomeRoute) selectedPlatform.startColorDark else Color(0xFF262626)
    } else {
        if (isHomeRoute) selectedPlatform.startColorLight else Color(0xFFF5F5F5)
    }
    val bgMidTarget = if (isDarkMode) {
        if (isHomeRoute) selectedPlatform.endColorDark else Color(0xFF171717)
    } else {
        if (isHomeRoute) selectedPlatform.endColorLight else Color(0xFFFAFAFA)
    }
    val bgEndTarget = if (isDarkMode) Color(0xFF000000) else Color(0xFFFFFFFF)
    val bgStartColor by animateColorAsState(bgStartTarget, tween(360, easing = navEase), label = "bg_start")
    val bgMidColor by animateColorAsState(bgMidTarget, tween(360, easing = navEase), label = "bg_mid")
    val bgEndColor by animateColorAsState(bgEndTarget, tween(360, easing = navEase), label = "bg_end")

    val tabOrder = remember {
        mapOf(
            Screen.Home.route to 0,
            Screen.Platforms.route to 1,
            Screen.Settings.route to 2
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        bottomBar = {
            val activeNavIndex = when {
                currentRoute in settingsSubRoutes -> items.indexOf(Screen.Settings).coerceAtLeast(0)
                else -> items.indexOfFirst { screen ->
                    currentDestination?.hierarchy?.any { it.route == screen.route } == true
                }.coerceAtLeast(0)
            }
            SpotlightNavigationBar(
                items = items,
                selectedIndex = activeNavIndex,
                isDarkMode = isDarkMode,
                onItemSelected = { screen ->
                    val alreadyOnTab = currentRoute == screen.route
                    if (!alreadyOnTab) {
                        navController.navigate(screen.route) {
                            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(bgStartColor, bgMidColor, bgEndColor)
                        )
                    )
                }
                .padding(innerPadding)
        ) {
            NavHost(
                navController = navController,
                startDestination = Screen.Home.route,
                enterTransition = {
                    val fromIdx = tabOrder[initialState.destination.route]
                    val toIdx = tabOrder[targetState.destination.route]
                    if (fromIdx != null && toIdx != null) {
                        val dir = if (toIdx >= fromIdx) 1 else -1
                        slideInHorizontally(tween(360, easing = navEase)) { (it * 0.22f).toInt() * dir } +
                            fadeIn(tween(260, easing = navEase)) +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(360, easing = navEase))
                    } else {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Left,
                            animationSpec = tween(340, easing = navEase)
                        ) + fadeIn(tween(240, easing = navEase)) +
                            scaleIn(initialScale = 0.97f, animationSpec = tween(340, easing = navEase))
                    }
                },
                exitTransition = {
                    val fromIdx = tabOrder[initialState.destination.route]
                    val toIdx = tabOrder[targetState.destination.route]
                    if (fromIdx != null && toIdx != null) {
                        val dir = if (toIdx >= fromIdx) -1 else 1
                        slideOutHorizontally(tween(280, easing = navEase)) { (it * 0.14f).toInt() * dir } +
                            fadeOut(tween(200, easing = navEase)) +
                            scaleOut(targetScale = 0.97f, animationSpec = tween(280, easing = navEase))
                    } else {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Left,
                            animationSpec = tween(280, easing = navEase)
                        ) + fadeOut(tween(180, easing = navEase)) +
                            scaleOut(targetScale = 0.96f, animationSpec = tween(280, easing = navEase))
                    }
                },
                popEnterTransition = {
                    val fromIdx = tabOrder[initialState.destination.route]
                    val toIdx = tabOrder[targetState.destination.route]
                    if (fromIdx != null && toIdx != null) {
                        val dir = if (toIdx >= fromIdx) 1 else -1
                        slideInHorizontally(tween(360, easing = navEase)) { (it * 0.22f).toInt() * dir } +
                            fadeIn(tween(260, easing = navEase)) +
                            scaleIn(initialScale = 0.96f, animationSpec = tween(360, easing = navEase))
                    } else {
                        slideIntoContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            animationSpec = tween(340, easing = navEase)
                        ) + fadeIn(tween(240, easing = navEase)) +
                            scaleIn(initialScale = 0.97f, animationSpec = tween(340, easing = navEase))
                    }
                },
                popExitTransition = {
                    val fromIdx = tabOrder[initialState.destination.route]
                    val toIdx = tabOrder[targetState.destination.route]
                    if (fromIdx != null && toIdx != null) {
                        val dir = if (toIdx >= fromIdx) -1 else 1
                        slideOutHorizontally(tween(280, easing = navEase)) { (it * 0.14f).toInt() * dir } +
                            fadeOut(tween(200, easing = navEase)) +
                            scaleOut(targetScale = 0.97f, animationSpec = tween(280, easing = navEase))
                    } else {
                        slideOutOfContainer(
                            AnimatedContentTransitionScope.SlideDirection.Right,
                            animationSpec = tween(280, easing = navEase)
                        ) + fadeOut(tween(180, easing = navEase)) +
                            scaleOut(targetScale = 0.96f, animationSpec = tween(280, easing = navEase))
                    }
                }
            ) {
                composable(Screen.Home.route) {
                    HomeScreen(
                        isDarkMode = isDarkMode,
                        onToggleDarkMode = toggleThemeWithReveal,

                        selectedPlatform = selectedPlatform,
                        onPlatformSelected = { selectedPlatform = it },
                        incomingSharedUrl = incomingSharedUrl,
                        onSharedUrlConsumed = onSharedUrlConsumed
                    )
                }
                composable(Screen.Platforms.route) {
                    PlatformsScreen(isDarkMode) { platform ->
                        selectedPlatform = platform
                        navController.navigate(Screen.Home.route) { popUpTo(navController.graph.findStartDestination().id) }
                    }
                }
                composable(Screen.Settings.route) { SettingsScreen(isDarkMode, toggleThemeWithReveal, { navController.navigate(it) }) }
                composable(Screen.PrivacyPolicy.route) { PrivacyPolicyScreen(isDarkMode, { navController.popBackStack() }) }
                composable(Screen.Terms.route) { TermsScreen(isDarkMode, { navController.popBackStack() }) }
                
                composable(Screen.About.route) { AboutScreen(isDarkMode, { navController.popBackStack() }) }
                composable(Screen.DMCA.route) { DMCAScreen(isDarkMode, { navController.popBackStack() }) }
                composable(Screen.CookiePolicy.route) { CookiePolicyScreen(isDarkMode, { navController.popBackStack() }) }
                composable(Screen.FAQ.route) { FAQScreen(isDarkMode, { navController.popBackStack() }) }
                composable(Screen.AppUpdates.route) { AppUpdatesScreen(isDarkMode = isDarkMode, onBack = { navController.popBackStack() }) }
            }
        }
    }

    var isWelcomeShutterOpening by remember { mutableStateOf(false) }
    val welcomeShutterProgress = remember { Animatable(0f) }
    LaunchedEffect(isWelcomeShutterOpening) {
        if (isWelcomeShutterOpening && showWelcome) {
            // Wait one vsync so the pre-captured snapshot bitmap is already on-screen before moving.
            withFrameNanos { }
            welcomeShutterProgress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = 950,
                    easing = CubicBezierEasing(0.45f, 0f, 0.15f, 1f)
                )
            )
            showWelcome = false
        }
    }

    if (showWelcome) {
        // Subtle shadow scrim over Home that fades out as the shutter rolls up.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(9f)
                .graphicsLayer {
                    val p = welcomeShutterProgress.value
                    alpha = (1f - p).coerceIn(0f, 1f) * 0.55f
                }
                .background(Color.Black)
        )

        // Full-screen shutter container translated purely in the GPU graphicsLayer phase.
        Box(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(10f)
                .graphicsLayer {
                    translationY = -welcomeShutterProgress.value * size.height
                }
        ) {
            WelcomeScreen(
                onGetStarted = { chosenPlatform ->
                    PreferencesHelper.setOnboardingCompleted(context)
                    selectedPlatform = chosenPlatform
                    if (!isWelcomeShutterOpening) {
                        isWelcomeShutterOpening = true
                    }
                }
            )
            // Subtle tactile bottom edge lip while the shutter lifts upward.
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(2.dp)
                    .graphicsLayer {
                        val p = welcomeShutterProgress.value
                        alpha = if (p > 0.005f && p < 0.995f) 0.55f else 0f
                    }
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = 0.08f),
                                Color.White.copy(alpha = 0.45f),
                                Color.White.copy(alpha = 0.08f)
                            )
                        )
                    )
            )
        }
    }

    // Circular theme reveal overlay matching Din Raat Toggle (reuses Path — zero GC churn per frame)
    val activeRevealBitmap = revealBitmap
    val revealClipPath = remember { androidx.compose.ui.graphics.Path() }
    if (activeRevealBitmap != null) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .zIndex(20f)
        ) {
            val cx = revealOrigin.x
            val cy = revealOrigin.y
            val maxRadius = kotlin.math.hypot(
                kotlin.math.max(cx, size.width - cx),
                kotlin.math.max(cy, size.height - cy)
            )
            val radius = revealProgress.value * maxRadius
            revealClipPath.rewind()
            revealClipPath.fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            revealClipPath.addRect(androidx.compose.ui.geometry.Rect(0f, 0f, size.width, size.height))
            if (radius > 0f) {
                revealClipPath.addOval(
                    androidx.compose.ui.geometry.Rect(
                        left = cx - radius,
                        top = cy - radius,
                        right = cx + radius,
                        bottom = cy + radius
                    )
                )
            }
            clipPath(revealClipPath) {
                drawImage(
                    image = activeRevealBitmap,
                    dstSize = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
                )
            }
        }
    }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    isDarkMode: Boolean,
    onToggleDarkMode: (Offset?) -> Unit,
    selectedPlatform: Platform,
    onPlatformSelected: (Platform) -> Unit,
    incomingSharedUrl: String? = null,
    onSharedUrlConsumed: () -> Unit = {}
) {
    var url by remember { mutableStateOf("") }
    var isDownloading by remember { mutableStateOf(false) }
    var extractionProgress by remember { mutableFloatStateOf(0f) }
    var result by remember { mutableStateOf<DownloadResult?>(null) }
    var previewThumbnailUrl by remember { mutableStateOf<String?>(null) }
    var previewTitle by remember { mutableStateOf<String?>(null) }
    var actualDownloadProgress by remember { mutableStateOf<Int?>(-1) }
    var isActualDownloading by remember { mutableStateOf(false) }
    var activeDownloadId by remember { mutableStateOf<Long?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf<String?>(null) }
    var detectedClipboardUrl by remember { mutableStateOf<String?>(null) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    val historyList = remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    val notificationsList = remember { mutableStateOf<List<org.json.JSONObject>>(emptyList()) }
    var unreadCount by remember { mutableIntStateOf(0) }
    val context = LocalContext.current

    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(activeDownloadId) {
        val id = activeDownloadId ?: return@LaunchedEffect
        isActualDownloading = true
        while (isActualDownloading) {
            val query = android.app.DownloadManager.Query().setFilterById(id)
            val downloadManager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            val cursor = downloadManager.query(query)
            if (cursor.moveToFirst()) {
                val statusIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_STATUS)
                val status = if (statusIdx != -1) cursor.getInt(statusIdx) else -1
                if (status == android.app.DownloadManager.STATUS_SUCCESSFUL || status == android.app.DownloadManager.STATUS_FAILED) {
                    isActualDownloading = false
                    if (status == android.app.DownloadManager.STATUS_SUCCESSFUL) {
                        actualDownloadProgress = 100
                    }
                    cursor.close()
                    break
                }
                val bytesDownloadedIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                val bytesTotalIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                if (bytesDownloadedIdx != -1 && bytesTotalIdx != -1) {
                    val bytesDownloaded = cursor.getInt(bytesDownloadedIdx)
                    val bytesTotal = cursor.getInt(bytesTotalIdx)
                    if (bytesTotal > 0) {
                        actualDownloadProgress = ((bytesDownloaded * 100L) / bytesTotal).toInt()
                    }
                }
            }
            cursor.close()
            kotlinx.coroutines.delay(500)
        }
    }

    val buttonPhases = remember(result) { androidx.compose.runtime.mutableStateMapOf<String, DownloadKeyPhase>() }
    val buttonDownloadIds = remember(result) { androidx.compose.runtime.mutableStateMapOf<String, Long>() }
    val buttonDownloadProgress = remember(result) { androidx.compose.runtime.mutableStateMapOf<String, Int>() }
    val buttonStartTimes = remember(result) { androidx.compose.runtime.mutableStateMapOf<String, Long>() }

    LaunchedEffect(result, buttonDownloadIds.isNotEmpty()) {
        while (buttonDownloadIds.isNotEmpty()) {
            val dm = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
            val entries = buttonDownloadIds.entries.toList()
            for ((key, id) in entries) {
                val query = android.app.DownloadManager.Query().setFilterById(id)
                val cursor = dm.query(query)
                if (cursor != null) {
                    try {
                        if (cursor.moveToFirst()) {
                            val statusIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_STATUS)
                            val status = if (statusIdx != -1) cursor.getInt(statusIdx) else -1
                            val dlIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                            val totIdx = cursor.getColumnIndex(android.app.DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                            if (dlIdx != -1 && totIdx != -1) {
                                val dl = cursor.getLong(dlIdx)
                                val tot = cursor.getLong(totIdx)
                                if (tot > 0L) {
                                    buttonDownloadProgress[key] = ((dl * 100L) / tot).toInt().coerceIn(0, 100)
                                }
                            }
                            when (status) {
                                android.app.DownloadManager.STATUS_SUCCESSFUL -> {
                                    buttonDownloadIds.remove(key)
                                    buttonDownloadProgress[key] = 100
                                    val startedAt = buttonStartTimes[key] ?: 0L
                                    coroutineScope.launch {
                                        val elapsed = System.currentTimeMillis() - startedAt
                                        val minSpinnerWait = (700L - elapsed).coerceAtLeast(0L)
                                        if (minSpinnerWait > 0L) kotlinx.coroutines.delay(minSpinnerWait)
                                        buttonPhases[key] = DownloadKeyPhase.DONE
                                        buttonDownloadProgress.remove(key)
                                        buttonStartTimes.remove(key)
                                        kotlinx.coroutines.delay(1800L)
                                        if (buttonPhases[key] == DownloadKeyPhase.DONE) {
                                            buttonPhases[key] = DownloadKeyPhase.IDLE
                                        }
                                    }
                                }
                                android.app.DownloadManager.STATUS_FAILED -> {
                                    buttonDownloadIds.remove(key)
                                    buttonDownloadProgress.remove(key)
                                    buttonStartTimes.remove(key)
                                    buttonPhases[key] = DownloadKeyPhase.IDLE
                                    Toast.makeText(context, "Download failed. Please try again.", Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    } finally {
                        cursor.close()
                    }
                }
            }
            kotlinx.coroutines.delay(300L)
        }
    }

    val startKeyDownload: (String, MediaQuality, String, String) -> Unit = { key, quality, mediaTitle, thumb ->
        buttonPhases[key] = DownloadKeyPhase.DOWNLOADING
        buttonStartTimes[key] = System.currentTimeMillis()
        buttonDownloadProgress.remove(key)
        resolveAndTriggerDownload(
            context = context,
            coroutineScope = coroutineScope,
            q = quality,
            title = mediaTitle,
            thumbnailUrl = thumb,
            onDownloadStarted = { id ->
                activeDownloadId = id
                buttonDownloadIds[key] = id
            },
            onDownloadFailed = {
                buttonDownloadIds.remove(key)
                buttonDownloadProgress.remove(key)
                buttonStartTimes.remove(key)
                buttonPhases[key] = DownloadKeyPhase.IDLE
            }
        )
    }
    val clipboardManager = LocalClipboardManager.current

    LaunchedEffect(isDownloading) {
        if (isDownloading) {
            extractionProgress = 0.05f
            val startTime = System.currentTimeMillis()
            var notifiedStuck = false
            while (isDownloading && extractionProgress < 0.99f) {
                kotlinx.coroutines.delay(50L)
                val elapsed = System.currentTimeMillis() - startTime
                if (elapsed > 15000L && !notifiedStuck) {
                    notifiedStuck = true
                    android.widget.Toast.makeText(context, "Extraction is taking longer than usual...", android.widget.Toast.LENGTH_SHORT).show()
                }
                val targetProgress = (1f - Math.exp(-elapsed / 10000.0).toFloat()) * 0.99f
                extractionProgress = Math.max(extractionProgress + 0.0005f, targetProgress).coerceAtMost(0.99f)
            }
        } else {
            extractionProgress = 0f
        }
    }
    LaunchedEffect(showNotificationsSheet) {
        val list = PreferencesHelper.getNotifications(context)
        notificationsList.value = list
        unreadCount = list.count { !it.optBoolean("read", true) }
        
        if (showNotificationsSheet) {
            PreferencesHelper.markNotificationsRead(context)
            unreadCount = 0
        }
    }

    var pendingDownloadAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    val storagePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                pendingDownloadAction?.invoke()
                pendingDownloadAction = null
            } else {
                android.widget.Toast.makeText(context, "Storage permission is required to download on this device.", android.widget.Toast.LENGTH_LONG).show()
            }
        }
    )

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { isGranted ->
            if (isGranted) {
                Toast.makeText(context, "Notifications enabled!", Toast.LENGTH_SHORT).show()
            }
        }
    )

    // Check clipboard for copied link on start and warm up backend
    LaunchedEffect(Unit) {
        warmUpBackend()
        try {
            val clipText = clipboardManager.getText()?.text?.toString()?.trim()
            if (!clipText.isNullOrEmpty() && (clipText.startsWith("http://") || clipText.startsWith("https://")) && clipText != url) {
                detectedClipboardUrl = clipText
            }
        } catch (_: Exception) {}

        // Periodic background keep-alive ping every 3 minutes
        while (true) {
            kotlinx.coroutines.delay(180_000L)
            warmUpBackend()
        }
    }

    // Handle incoming shared URL from Share Sheet, Widget, or Shortcut
    LaunchedEffect(incomingSharedUrl) {
        if (!incomingSharedUrl.isNullOrEmpty()) {
            val sharedUrl = incomingSharedUrl
            onSharedUrlConsumed()
            url = sharedUrl
            detectPlatformFromUrl(sharedUrl)?.let { if (it != selectedPlatform) onPlatformSelected(it) }
            Toast.makeText(context, "⚡ Link received! Extracting automatically...", Toast.LENGTH_SHORT).show()
            coroutineScope.launch {
                extractionProgress = 0f
                isDownloading = true
                result = null
                previewThumbnailUrl = extractYouTubeVideoId(sharedUrl)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                previewTitle = null

                try {
                    val extResult = kotlinx.coroutines.withTimeoutOrNull(60000L) {
                        extractWithCobalt(sharedUrl)
                    } ?: getFallbackResult(sharedUrl)
                    val pThumb = extResult.thumbnailUrl.ifEmpty { previewThumbnailUrl ?: "" }
                    if (pThumb.isNotEmpty()) {
                        try {
                            withContext(Dispatchers.IO) {
                                context.imageLoader.execute(buildThumbnailRequest(context, pThumb))
                            }
                        } catch (_: Exception) {}
                    }
                    result = extResult
                } catch (e: Exception) {
                    result = getFallbackResult(sharedUrl)
                } finally {
                    extractionProgress = 1.0f
                    kotlinx.coroutines.delay(400L)
                    isDownloading = false
                    extractionProgress = 0f
                }
            }
        }
    }

    LaunchedEffect(showHistory) {
        if (showHistory) {
            historyList.value = PreferencesHelper.getHistory(context)
        }
    }

    val textColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val subTextColor = if (isDarkMode) Color.White.copy(alpha = 0.65f) else Color(0xFF475569)
    val glassBg = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f)
    val glassBorder = if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color(0xFFE2E8F0)

    val homeScrollState = rememberScrollState()
    var resultSectionY by remember { mutableIntStateOf(0) }
    val scrollTopMarginPx = with(androidx.compose.ui.platform.LocalDensity.current) { 12.dp.toPx().toInt() }
    val scrollEase = remember { CubicBezierEasing(0.16f, 1f, 0.3f, 1f) }

    LaunchedEffect(isDownloading, result) {
        if (isDownloading) {
            kotlinx.coroutines.delay(140L)
            val target = (resultSectionY - scrollTopMarginPx).coerceAtLeast(0)
            homeScrollState.animateScrollTo(
                value = target.coerceAtMost(homeScrollState.maxValue),
                animationSpec = tween(durationMillis = 520, easing = scrollEase)
            )
        } else if (result != null) {
            kotlinx.coroutines.delay(240L)
            val target = (resultSectionY - scrollTopMarginPx).coerceAtLeast(0)
            homeScrollState.animateScrollTo(
                value = target.coerceAtMost(homeScrollState.maxValue),
                animationSpec = tween(durationMillis = 560, easing = scrollEase)
            )
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(homeScrollState)
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
        Column(modifier = Modifier.widthIn(max = 600.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                AuraAnimatedHeaderLogo(
                    isDarkMode = isDarkMode,
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp)
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(
                        onClick = { showNotificationsSheet = true },
                        modifier = Modifier.clip(CircleShape).background(glassBg).border(1.dp, glassBorder, CircleShape)
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge(containerColor = Color(0xFFEF4444)) {
                                        Text(unreadCount.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        ) {
                            Icon(Icons.Filled.Notifications, "Notifications", tint = textColor, modifier = Modifier.size(20.dp))
                        }
                    }
                    val themeBtnCenterHolder = remember { arrayOfNulls<Offset>(1) }
                    val themeInteraction = remember { MutableInteractionSource() }
                    val isThemePressed by themeInteraction.collectIsPressedAsState()
                    val themeScale by animateFloatAsState(
                        targetValue = if (isThemePressed) 0.92f else 1f,
                        animationSpec = tween(durationMillis = 120),
                        label = "theme_btn_scale"
                    )
                    IconButton(
                        onClick = { onToggleDarkMode(themeBtnCenterHolder[0]) },
                        interactionSource = themeInteraction,
                        modifier = Modifier
                            .onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                themeBtnCenterHolder[0] = Offset(
                                    pos.x + coords.size.width / 2f,
                                    pos.y + coords.size.height / 2f
                                )
                            }
                            .graphicsLayer {
                                scaleX = themeScale
                                scaleY = themeScale
                            }
                            .clip(CircleShape)
                            .background(glassBg)
                            .border(1.dp, glassBorder, CircleShape)
                    ) {
                        Icon(if (isDarkMode) Icons.Filled.WbSunny else Icons.Filled.DarkMode, null, tint = if (isDarkMode) Color(0xFFFFD700) else Color(0xFF475569))
                    }
                }
            }
        }

            Spacer(modifier = Modifier.height(20.dp))
            AnimatedContent(
                targetState = selectedPlatform,
                transitionSpec = {
                    (fadeIn(tween(220, easing = FastOutSlowInEasing)) +
                        scaleIn(initialScale = 0.84f, animationSpec = OpenUiSprings.Snappy) +
                        slideInVertically(animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { it / 7 }) togetherWith
                        (fadeOut(tween(150, easing = FastOutSlowInEasing)) +
                            scaleOut(targetScale = 0.90f, animationSpec = tween(150, easing = FastOutSlowInEasing)) +
                            slideOutVertically(animationSpec = tween(150, easing = FastOutSlowInEasing)) { -it / 10 })
                },
                label = "selected_platform_hero"
            ) { activePlatform ->
                val isDarkBrand = isDarkBrandPlatform(activePlatform)
                val glowColor = if (isDarkBrand) {
                    if (isDarkMode) Color.White.copy(alpha = 0.22f) else Color.Black.copy(alpha = 0.14f)
                } else {
                    activePlatform.brandColor.copy(alpha = if (isDarkMode) 0.40f else 0.26f)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier.size(116.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(glowColor, Color.Transparent)
                                    )
                                )
                        )
                        Platform3DIcon(
                            platform = activePlatform,
                            modifier = Modifier.size(76.dp),
                            isDarkMode = isDarkMode
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = activePlatform.displayName,
                        color = textColor,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Black,
                        textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text("Paste link and save high quality media\nfrom your favorite platforms", color = subTextColor, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
            Spacer(modifier = Modifier.height(28.dp))

            // Main URL Input Bar (open-ui: focus anchor, single-shot sweep on link detect, icon & action morph)
            var isUrlFocused by remember { mutableStateOf(false) }
            val urlDetectedPlatform = remember(url) { detectPlatformFromUrl(url) }
            val inputScale by animateFloatAsState(
                targetValue = if (isUrlFocused) 1.012f else 1f,
                animationSpec = OpenUiSprings.Snappy,
                label = "url_input_focus_scale"
            )
            val isDarkSelected = isDarkBrandPlatform(selectedPlatform)
            val inputAccentColor = if (isDarkSelected) {
                if (isDarkMode) Color.White.copy(alpha = 0.65f) else Color(0xFF0F172A).copy(alpha = 0.65f)
            } else {
                selectedPlatform.brandColor
            }
            val inputBorderColor by animateColorAsState(
                targetValue = when {
                    urlDetectedPlatform != null -> inputAccentColor.copy(alpha = 0.72f)
                    isUrlFocused -> inputAccentColor.copy(alpha = 0.48f)
                    else -> glassBorder
                },
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                label = "url_input_border"
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(60.dp)
                    .graphicsLayer {
                        scaleX = inputScale
                        scaleY = inputScale
                    }
                    .clip(RoundedCornerShape(30.dp))
                    .background(glassBg)
                    .openUiTriggerSweep(triggerKey = urlDetectedPlatform, tint = inputAccentColor)
                    .border(if (isUrlFocused || urlDetectedPlatform != null) 1.25.dp else 1.dp, inputBorderColor, RoundedCornerShape(30.dp))
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
                    Spacer(modifier = Modifier.width(6.dp))
                    AnimatedContent(
                        targetState = urlDetectedPlatform,
                        transitionSpec = {
                            (fadeIn(tween(180)) + scaleIn(initialScale = 0.75f, animationSpec = OpenUiSprings.Tactile)) togetherWith
                                (fadeOut(tween(130)) + scaleOut(targetScale = 0.8f))
                        },
                        label = "url_leading_icon"
                    ) { matched ->
                        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                            if (matched != null) {
                                Platform3DIcon(platform = matched, modifier = Modifier.size(26.dp), isDarkMode = isDarkMode)
                            } else {
                                Icon(Icons.Filled.Link, null, tint = if (isUrlFocused) inputAccentColor else subTextColor)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (url.isEmpty()) Text("Paste video URL here...", color = subTextColor, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        BasicTextField(
                            value = url,
                            onValueChange = { newValue ->
                                url = newValue
                                detectPlatformFromUrl(newValue)?.let { if (it != selectedPlatform) onPlatformSelected(it) }
                                if (newValue.length > 5) warmUpBackend()
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = textColor),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isUrlFocused = it.isFocused }
                        )
                    }
                    AnimatedContent(
                        targetState = url.isNotEmpty(),
                        transitionSpec = {
                            (fadeIn(tween(160)) + scaleIn(initialScale = 0.78f, animationSpec = OpenUiSprings.Tactile)) togetherWith
                                (fadeOut(tween(120)) + scaleOut(targetScale = 0.78f))
                        },
                        label = "url_trailing_action"
                    ) { hasText ->
                        if (hasText) {
                            IconButton(
                                onClick = { url = ""; result = null; extractionProgress = 0f },
                                modifier = Modifier.openUiSpringPress(pressedScale = 0.88f)
                            ) {
                                Icon(Icons.Filled.Clear, "Clear", tint = subTextColor)
                            }
                        } else {
                            IconButton(
                                onClick = {
                                    clipboardManager.getText()?.text?.let { pasted ->
                                        url = pasted
                                        result = null
                                        extractionProgress = 0f
                                        detectPlatformFromUrl(pasted)?.let { if (it != selectedPlatform) onPlatformSelected(it) }
                                        if (pasted.length > 5) warmUpBackend()
                                    }
                                },
                                modifier = Modifier.openUiSpringPress(pressedScale = 0.88f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(if (isDarkMode) Color.White.copy(0.14f) else Color(0xFF0F172A).copy(0.08f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Filled.ContentPaste, "Paste link", tint = textColor, modifier = Modifier.size(19.dp))
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            val clipboardPlatform = remember(detectedClipboardUrl) {
                detectedClipboardUrl?.let { detectPlatformFromUrl(it) }
            }
            AnimatedVisibility(
                visible = detectedClipboardUrl != null && url.isEmpty(),
                enter = fadeIn(tween(200)) +
                    slideInVertically(animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMediumLow)) { -it / 2 } +
                    scaleIn(initialScale = 0.94f, animationSpec = OpenUiSprings.Snappy),
                exit = fadeOut(tween(150)) + shrinkVertically(tween(180))
            ) {
                val clipboardDomain = remember(detectedClipboardUrl) {
                    val raw = detectedClipboardUrl.orEmpty()
                    runCatching {
                        val uri = android.net.Uri.parse(raw)
                        val host = uri.host?.removePrefix("www.").orEmpty()
                        val path = uri.path?.takeIf { it.length > 1 }.orEmpty()
                        if (host.isNotEmpty()) host + path else raw
                    }.getOrDefault(raw)
                }
                val triggerClipboardExtract = {
                    detectedClipboardUrl?.let { link ->
                        url = link
                        detectedClipboardUrl = null
                        detectPlatformFromUrl(link)?.let { if (it != selectedPlatform) onPlatformSelected(it) }
                        coroutineScope.launch {
                            extractionProgress = 0f
                            isDownloading = true
                            result = null
                            previewThumbnailUrl = extractYouTubeVideoId(link)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                            previewTitle = null

                            try {
                                val extResult = kotlinx.coroutines.withTimeoutOrNull(60000L) {
                                    extractWithCobalt(link)
                                } ?: getFallbackResult(link)
                                val pThumb = extResult.thumbnailUrl.ifEmpty { previewThumbnailUrl ?: "" }
                                if (pThumb.isNotEmpty()) {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            context.imageLoader.execute(buildThumbnailRequest(context, pThumb))
                                        }
                                    } catch (_: Exception) {}
                                }
                                result = extResult
                            } catch (e: Exception) {
                                result = getFallbackResult(link)
                            } finally {
                                extractionProgress = 1.0f
                                kotlinx.coroutines.delay(400L)
                                isDownloading = false
                                extractionProgress = 0f
                            }
                        }
                    }
                }
                val pillBg = if (isDarkMode) Color.White else Color(0xFF0F172A)
                val pillFg = if (isDarkMode) Color(0xFF0F172A) else Color.White
                val iconTileBg = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.06f)

                Surface(
                    onClick = { triggerClipboardExtract() },
                    shape = RoundedCornerShape(18.dp),
                    color = glassBg,
                    border = androidx.compose.foundation.BorderStroke(1.dp, glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .openUiSpringPress(pressedScale = 0.98f)
                        .testTag("clipboard_link_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(iconTileBg),
                            contentAlignment = Alignment.Center
                        ) {
                            if (clipboardPlatform != null) {
                                Icon(
                                    painter = painterResource(id = clipboardPlatform.iconResId),
                                    contentDescription = clipboardPlatform.displayName,
                                    tint = if (isDarkMode) Color.White else if (clipboardPlatform == Platform.SNAPCHAT) Color(0xFF0F172A) else clipboardPlatform.brandColor,
                                    modifier = Modifier.size(19.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Link,
                                    contentDescription = null,
                                    tint = textColor,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = clipboardPlatform?.let { "${it.displayName.split(" ")[0]} link" } ?: "Copied link",
                                color = textColor,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = clipboardDomain,
                                color = subTextColor,
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(pillBg)
                                .padding(horizontal = 14.dp, vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Paste",
                                color = pillFg,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = { detectedClipboardUrl = null },
                            modifier = Modifier.testTag("clipboard_link_dismiss")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Dismiss",
                                tint = subTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("Popular Platforms", color = textColor, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("View all", color = subTextColor, style = MaterialTheme.typography.labelMedium)
                    Icon(Icons.Filled.ChevronRight, null, tint = subTextColor, modifier = Modifier.size(16.dp))
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            val platformRowState = rememberLazyListState()
            LaunchedEffect(selectedPlatform) {
                val idx = Platform.entries.indexOf(selectedPlatform)
                if (idx >= 0) {
                    platformRowState.animateScrollToItem(index = (idx - 1).coerceAtLeast(0))
                }
            }
            LazyRow(
                state = platformRowState,
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(horizontal = 4.dp, vertical = 6.dp)
            ) {
                items(Platform.entries, key = { it.name }) { platform ->
                    val isSelected = platform == selectedPlatform
                    val chipScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.05f else 1f,
                        animationSpec = OpenUiSprings.Tactile,
                        label = "platform_chip_scale"
                    )
                    val chipBg by animateColorAsState(
                        targetValue = if (isSelected) platform.brandColor.copy(alpha = 0.18f) else glassBg,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "platform_chip_bg"
                    )
                    val chipBorder by animateColorAsState(
                        targetValue = if (isSelected) platform.brandColor.copy(alpha = 0.65f) else glassBorder,
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "platform_chip_border"
                    )
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .openUiSpringPress(pressedScale = 0.91f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { onPlatformSelected(platform) }
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .graphicsLayer {
                                    scaleX = chipScale
                                    scaleY = chipScale
                                }
                                .clip(RoundedCornerShape(16.dp))
                                .background(chipBg)
                                .border(if (isSelected) 1.5.dp else 1.dp, chipBorder, RoundedCornerShape(16.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            Platform3DIcon(platform = platform, modifier = Modifier.size(40.dp), isDarkMode = isDarkMode)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            platform.displayName.split(" ")[0],
                            color = if (isSelected) textColor else subTextColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Button(
                onClick = {
                    if (url.isNotEmpty()) {
                        coroutineScope.launch {
                            extractionProgress = 0f
                            MusicController.reset()
                            isDownloading = true
                            result = null
                            previewThumbnailUrl = extractYouTubeVideoId(url)?.let { "https://i.ytimg.com/vi/$it/hqdefault.jpg" }
                            previewTitle = null

                            try {
                                val extResult = kotlinx.coroutines.withTimeoutOrNull(60000L) {
                                    extractWithCobalt(url)
                                } ?: getFallbackResult(url)
                                val pThumb = extResult.thumbnailUrl.ifEmpty { previewThumbnailUrl ?: "" }
                                if (pThumb.isNotEmpty()) {
                                    try {
                                        withContext(Dispatchers.IO) {
                                            context.imageLoader.execute(buildThumbnailRequest(context, pThumb))
                                        }
                                    } catch (_: Exception) {}
                                }
                                result = extResult
                                if (!extResult.success) {
                                    MusicController.onExtractionFailed()
                                }
                            } catch (e: Exception) {
                                val fb = getFallbackResult(url)
                                result = fb
                                if (!fb.success) {
                                    MusicController.onExtractionFailed()
                                }
                            } finally {
                                extractionProgress = 1.0f
                                kotlinx.coroutines.delay(400L)
                                isDownloading = false
                                extractionProgress = 0f
                            }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .neumorphic(isLightMode = !isDarkMode, cornerRadius = 16.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDarkMode) Color.Black.copy(alpha = 0.6f) else Color(0xFF0F172A))
                    .border(
                        1.dp,
                        if (isDarkMode) Color.White.copy(alpha = 0.2f) else Color(0xFF334155),
                        RoundedCornerShape(16.dp)
                    ),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    disabledContainerColor = Color.Transparent,
                    disabledContentColor = Color.White
                ),
                elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp),
                enabled = !isDownloading
            ) {
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isDownloading) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), color = Color.White, strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "Extracting...",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                    } else {
                        Icon(Icons.Filled.Download, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            "Download Now",
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
            }
            
            Spacer(modifier = Modifier.height(24.dp))
            
            // Recent Downloads
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .openUiSpringPress(pressedScale = 0.97f)
                    .clip(RoundedCornerShape(16.dp))
                    .background(glassBg)
                    .border(1.dp, glassBorder, RoundedCornerShape(16.dp))
                    .clickable { showHistory = true }
                    .padding(16.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(0.05f)), contentAlignment = Alignment.Center) {
                            Icon(Icons.Filled.AccessTime, null, tint = Color(0xFF10B981))
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text("Recent Downloads", color = textColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.height(2.dp))
                            Text("See your download history", color = subTextColor, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("View History", color = textColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(Icons.Filled.ChevronRight, null, tint = textColor, modifier = Modifier.size(16.dp))
                    }
                }
            }

            Spacer(
                modifier = Modifier
                    .height(24.dp)
                    .onGloballyPositioned { coords ->
                        resultSectionY = coords.positionInParent().y.toInt()
                    }
            )

            AnimatedVisibility(
                visible = isDownloading,
                enter = slideInVertically { 40 } + fadeIn(),
                exit = slideOutVertically { -40 } + fadeOut()
            ) {
                val statusMsg = when {
                    extractionProgress < 0.30f -> "Initializing..."
                    extractionProgress < 0.70f -> "Extracting data..."
                    else -> "Finalizing..."
                }
                SkeletonLoader(
                    isDarkMode = isDarkMode,
                    progress = extractionProgress,
                    statusText = statusMsg,
                    previewThumbnailUrl = previewThumbnailUrl,
                    previewTitle = previewTitle
                )
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = result != null && !isDownloading,
                enter = androidx.compose.animation.expandVertically(
                    animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow)
                ) + slideInVertically(
                    animationSpec = spring(dampingRatio = 0.74f, stiffness = Spring.StiffnessMediumLow)
                ) { it / 8 } + fadeIn(tween(220, easing = FastOutSlowInEasing)),
                exit = androidx.compose.animation.shrinkVertically(tween(180)) + fadeOut(tween(140))
            ) {
                result?.let { r ->
                    if (r.success) {
                    var selectedPlaylistTrack by remember(r) { mutableStateOf<SpotifyTrack?>(null) }
                    // Result UI rendered directly on the screen without an outer popup box
                    Column(modifier = Modifier.fillMaxWidth()) {
                            val finalThumbnail = r.thumbnailUrl
                                .ifEmpty { previewThumbnailUrl ?: "" }
                                .ifEmpty { r.carouselItems.firstOrNull { !it.thumbnail.isNullOrEmpty() }?.thumbnail ?: "" }
                                .ifEmpty {
                                    r.qualities.firstOrNull {
                                        it.label.contains("Thumbnail", true) || it.label.contains("Cover", true) ||
                                        it.label.contains("Photo", true) || it.label.contains("Image", true)
                                    }?.url ?: ""
                                }

                            val defaultAudioToPlay = if (!r.previewAudioUrl.isNullOrEmpty()) r.previewAudioUrl else {
                                r.qualities.firstOrNull { q -> q.label.contains("MP3", true) || q.label.contains("Audio", true) }?.url
                            }
                            val activeAudioToPlay = if (r.isSpotify || r.mediaType == "audio") {
                                selectedPlaylistTrack?.resolveUrl ?: selectedPlaylistTrack?.directAudioUrl ?: defaultAudioToPlay
                            } else null
                            val previewVideoCandidate = remember(r) { findPreviewVideoCandidate(r) }
                            val previewImageCandidate = remember(r, finalThumbnail) { findPreviewImageCandidate(r, finalThumbnail) }
                            var fullscreenViewerState by remember(r) { mutableStateOf<Pair<List<PreviewImageItem>, Int>?>(null) }
                            val typeLabel = when {
                                r.isSpotify && r.isPlaylist -> "Playlist"
                                r.isSpotify -> "Spotify"
                                r.mediaType.equals("audio", true) -> "Audio"
                                r.carouselItems.isNotEmpty() -> "Carousel"
                                previewVideoCandidate != null -> "Video"
                                previewImageCandidate?.isGif == true -> "GIF"
                                previewImageCandidate != null -> "Photo"
                                else -> "Media"
                            }
                            val typeIcon = when {
                                r.isSpotify || r.mediaType.equals("audio", true) -> Icons.Filled.Audiotrack
                                r.carouselItems.isNotEmpty() -> Icons.Filled.Collections
                                previewVideoCandidate != null -> Icons.Filled.Videocam
                                else -> Icons.Filled.Image
                            }

                            // Clean header row: status + media type chip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color(0xFF22C55E).copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(Icons.Filled.CheckCircle, null, tint = Color(0xFF22C55E), modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Ready to Download", color = Color(0xFF22C55E), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelSmall)
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(selectedPlatform.brandColor.copy(alpha = 0.14f))
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(typeIcon, null, tint = selectedPlatform.brandColor, modifier = Modifier.size(13.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(typeLabel, color = textColor, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))

                            if (activeAudioToPlay.isNullOrEmpty()) {
                                if (previewVideoCandidate != null) {
                                    InlineVideoPreviewPlayer(
                                        videoUrl = previewVideoCandidate.url,
                                        thumbnailUrl = finalThumbnail,
                                        badgeLabel = previewVideoCandidate.badgeLabel,
                                        accentColor = if (isDarkBrandPlatform(selectedPlatform)) {
                                            Color(0xFF10B981)
                                        } else {
                                            selectedPlatform.brandColor
                                        },
                                        isDarkMode = isDarkMode,
                                        subTextColor = subTextColor
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                } else if (previewImageCandidate != null && !r.isSpotify && r.mediaType != "audio") {
                                    InlineMediaPreviewCard(
                                        item = previewImageCandidate,
                                        isDarkMode = isDarkMode,
                                        subTextColor = subTextColor,
                                        onExpand = {
                                            fullscreenViewerState = listOf(previewImageCandidate) to 0
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                } else if (finalThumbnail.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(16f / 9f)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(if (isDarkMode) Color.DarkGray.copy(0.5f) else Color.LightGray.copy(0.5f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        AuraThumbnailImage(
                                            url = finalThumbnail,
                                            contentDescription = "Thumbnail",
                                            contentScale = ContentScale.Crop,
                                            placeholderIcon = Icons.Filled.Image,
                                            placeholderTint = subTextColor,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        if (r.isSpotify || r.mediaType == "audio") {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(10.dp)
                                                    .background(if (r.isSpotify) Color(0xFF1DB954) else Color(0xFF3B82F6), RoundedCornerShape(20.dp))
                                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                            ) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(Icons.Filled.Audiotrack, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = if (r.isSpotify) (if (r.isPlaylist) "Spotify Playlist" else "Spotify Track") else "Audio File",
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Bold,
                                                        style = MaterialTheme.typography.labelSmall
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(14.dp))
                                }

                                Text(
                                    text = r.title,
                                    color = textColor,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!r.artistName.isNullOrEmpty()) {
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = r.artistName,
                                        color = subTextColor,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                HorizontalDivider(color = glassBorder.copy(alpha = 0.6f))
                                Spacer(modifier = Modifier.height(14.dp))
                            } else {
                                val expectedDurationStr = selectedPlaylistTrack?.durationStr ?: r.spotifyTracks.firstOrNull()?.durationStr
                                val activeTitle = selectedPlaylistTrack?.name ?: r.title
                                val activeArtist = selectedPlaylistTrack?.artist?.ifEmpty { r.artistName } ?: r.artistName
                                val activeThumb = selectedPlaylistTrack?.thumbnailUrl?.ifEmpty { r.thumbnailUrl } ?: r.thumbnailUrl

                                SpotifyMusicPlayer(
                                    title = activeTitle,
                                    artist = activeArtist,
                                    thumbnailUrl = activeThumb,
                                    audioUrl = activeAudioToPlay,
                                    expectedDurationStr = expectedDurationStr,
                                    isDarkMode = isDarkMode,

                                    lyrics = r.lyrics
                                )
                                Spacer(modifier = Modifier.height(14.dp))
                            }

                            if (r.isSpotify && r.spotifyTracks.isNotEmpty()) {
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = if (isDarkMode) Color(0xFF181818) else Color(0xFFF0F0F0)),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Column(modifier = Modifier.padding(12.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Filled.QueueMusic, contentDescription = null, tint = Color(0xFF1DB954), modifier = Modifier.size(20.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = if (r.isPlaylist) "Playlist Tracks (${r.spotifyTracks.size} Songs)" else "Track Information",
                                                fontWeight = FontWeight.Bold,
                                                color = textColor,
                                                style = MaterialTheme.typography.titleSmall
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(8.dp))
                                        r.spotifyTracks.take(20).forEach { track ->
                                            Column {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(vertical = 6.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = "#${track.trackNumber}",
                                                            color = Color(0xFF1DB954),
                                                            fontWeight = FontWeight.Bold,
                                                            style = MaterialTheme.typography.labelMedium
                                                        )
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Column {
                                                            Text(
                                                                text = track.name,
                                                                color = textColor,
                                                                fontWeight = FontWeight.SemiBold,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            if (track.artist.isNotEmpty()) {
                                                                Text(
                                                                    text = track.artist,
                                                                    color = subTextColor,
                                                                    style = MaterialTheme.typography.bodySmall,
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        }
                                                    }
                                                    if (!track.durationStr.isNullOrEmpty()) {
                                                        Text(
                                                            text = track.durationStr,
                                                            color = subTextColor,
                                                            style = MaterialTheme.typography.bodySmall,
                                                            fontWeight = FontWeight.Medium
                                                        )
                                                    }
                                                }
                                                HorizontalDivider(color = glassBorder.copy(alpha = 0.2f))
                                            }
                                        }
                                        if (r.spotifyTracks.size > 20) {
                                            Spacer(modifier = Modifier.height(6.dp))
                                            Text(
                                                text = "+ ${r.spotifyTracks.size - 20} more tracks included in ZIP package",
                                                color = subTextColor,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            }

                            if (r.carouselItems.isNotEmpty()) {
                                Text("Carousel Media (${r.carouselItems.size} items)", fontWeight = FontWeight.Bold, color = textColor, style = MaterialTheme.typography.titleSmall)
                                Spacer(modifier = Modifier.height(8.dp))
                                val carouselImageViewerItems = remember(r.carouselItems) {
                                    r.carouselItems
                                        .filter { it.type != "video" && (it.url.isNotBlank() || !it.thumbnail.isNullOrBlank()) }
                                        .map { ci ->
                                            val displayUrl = if (isAnimatedGifMedia(ci.url)) ci.url
                                            else ci.url.ifBlank { ci.thumbnail.orEmpty() }
                                            PreviewImageItem(
                                                url = displayUrl,
                                                fallbackUrl = ci.thumbnail.orEmpty(),
                                                isGif = isAnimatedGifMedia(ci.url)
                                            )
                                        }
                                }
                                androidx.compose.foundation.lazy.LazyRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    contentPadding = PaddingValues(bottom = 8.dp)
                                ) {
                                    items(r.carouselItems.size) { index ->
                                        val item = r.carouselItems[index]
                                        val isItemGif = item.type != "video" && isAnimatedGifMedia(item.url)
                                        val displayUrl = when {
                                            isItemGif -> item.url
                                            !item.thumbnail.isNullOrEmpty() -> item.thumbnail
                                            else -> item.url
                                        }
                                        val viewerIndex = carouselImageViewerItems.indexOfFirst { it.url == item.url || it.url == displayUrl }
                                        Card(
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.width(140.dp)
                                        ) {
                                            Column {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(1f)
                                                        .background(Color.Black)
                                                        .clickable(enabled = item.type != "video" && viewerIndex >= 0) {
                                                            fullscreenViewerState = carouselImageViewerItems to viewerIndex
                                                        }
                                                ) {
                                                    AuraThumbnailImage(
                                                        url = displayUrl,
                                                        contentDescription = if (isItemGif) "Animated GIF thumbnail" else "Carousel thumbnail",
                                                        contentScale = ContentScale.Crop,
                                                        placeholderIcon = Icons.Filled.Image,
                                                        placeholderTint = subTextColor,
                                                        modifier = Modifier.fillMaxSize()
                                                    )
                                                    if (item.type == "video") {
                                                        Box(modifier = Modifier.align(Alignment.TopEnd).padding(4.dp).background(Color.Black.copy(0.6f), RoundedCornerShape(4.dp)).padding(4.dp)) {
                                                            Icon(Icons.Filled.PlayArrow, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                                                        }
                                                    } else if (isItemGif) {
                                                        Box(
                                                            modifier = Modifier
                                                                .align(Alignment.TopStart)
                                                                .padding(6.dp)
                                                                .background(Color.Black.copy(0.68f), RoundedCornerShape(8.dp))
                                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                                        ) {
                                                            Text("GIF", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold)
                                                        }
                                                    }
                                                }
                                                val itemKey = "carousel|${item.url}"
                                                DownloadKeyButton(
                                                    phase = buttonPhases[itemKey] ?: DownloadKeyPhase.IDLE,
                                                    idleLabel = "Download",
                                                    downloadingLabel = "Saving...",
                                                    doneLabel = "Saved",
                                                    isDarkMode = isDarkMode,
                                                    progressPercent = buttonDownloadProgress[itemKey],
                                                    compact = true,
                                                    cornerRadius = 8.dp,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(6.dp)
                                                        .testTag("carousel_download_button"),
                                                    onClick = {
                                                        val action = {
                                                            val q = MediaQuality(if (item.type == "video") "Download Video" else "Download Image", null, item.url)
                                                            startKeyDownload(itemKey, q, r.title, item.thumbnail ?: "")
                                                        }
                                                        if (android.os.Build.VERSION.SDK_INT <= 28 && androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                            pendingDownloadAction = action
                                                            storagePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                                        } else {
                                                            action()
                                                        }
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(16.dp))
                            }

                            fullscreenViewerState?.let { (viewerItems, startIdx) ->
                                FullscreenImageViewerDialog(
                                    items = viewerItems,
                                    initialIndex = startIdx,
                                    onDismiss = { fullscreenViewerState = null }
                                )
                            }

                            if (r.qualities.isNotEmpty()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Download Options",
                                        color = textColor,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .background(if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f))
                                            .padding(horizontal = 8.dp, vertical = 3.dp)
                                    ) {
                                        Text(
                                            text = "${r.qualities.size} ${if (r.qualities.size == 1) "format" else "formats"}",
                                            color = subTextColor,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }
                            } else if (r.carouselItems.isEmpty()) {
                                Text("No downloads found for this link.", color = subTextColor, style = MaterialTheme.typography.labelMedium)
                            }
                            Spacer(modifier = Modifier.height(10.dp))

                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                r.qualities.forEach { q ->
                                    val isZip = q.label.contains("zip", true)
                                    val qKey = "${q.url}|${q.label}"
                                    val iconVector = when {
                                        isZip -> Icons.Filled.FolderZip
                                        q.label.contains("Audio", true) || q.label.contains("mp3", true) -> Icons.Filled.Audiotrack
                                        q.label.contains("Thumbnail", true) || q.label.contains("jpg", true) -> Icons.Filled.Image
                                        else -> Icons.Filled.VideoFile
                                    }
                                    val badgeTint = if (isZip) {
                                        Color.White.copy(alpha = 0.90f)
                                    } else {
                                        selectedPlatform.brandColor
                                    }
                                    DownloadKeyButton(
                                        phase = buttonPhases[qKey] ?: DownloadKeyPhase.IDLE,
                                        idleLabel = q.label,
                                        downloadingLabel = "Downloading...",
                                        doneLabel = "Downloaded",
                                        fileSize = q.size,
                                        progressPercent = buttonDownloadProgress[qKey],
                                        isDarkMode = isDarkMode,
                                        isZip = isZip,
                                        trailingIcon = iconVector,
                                        trailingIconTint = badgeTint,
                                        cornerRadius = 12.dp,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("quality_download_button"),
                                        onClick = {
                                            val action = {
                                                startKeyDownload(qKey, q, r.title, r.thumbnailUrl)
                                            }
                                            if (android.os.Build.VERSION.SDK_INT <= 28 && androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.WRITE_EXTERNAL_STORAGE) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                                                pendingDownloadAction = action
                                                storagePermissionLauncher.launch(android.Manifest.permission.WRITE_EXTERNAL_STORAGE)
                                            } else {
                                                action()
                                            }
                                        }
                                    )
                                }
                            }
                            
                            if (r.lyrics != null) {
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = { showLyrics = r.lyrics },
                                    modifier = Modifier.fillMaxWidth().height(48.dp).neumorphic(isLightMode = !isDarkMode, cornerRadius = 12.dp, elevation = 4.dp),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = selectedPlatform.brandColor.copy(alpha = 0.15f),
                                        contentColor = selectedPlatform.brandColor
                                    ),
                                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.MusicNote, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("View Lyrics", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                } else {
                    // Clean Unsupported / Error Message Card
                    val errorMsg = r.error?.takeIf { it.isNotBlank() }
                        ?: "This link couldn't be processed right now. Please check the link and try again."
                    val isUnsupported = errorMsg.contains("not supported", ignoreCase = true) ||
                        errorMsg.contains("website", ignoreCase = true) ||
                        errorMsg.contains("valid link", ignoreCase = true)
                    val badHost = remember(url) { extractCleanHost(url) }
                    val accentTint = if (isUnsupported) {
                        if (isDarkMode) Color(0xFFFBBF24) else Color(0xFFD97706)
                    } else {
                        if (isDarkMode) Color(0xFFF87171) else Color(0xFFDC2626)
                    }
                    val iconTileBg = accentTint.copy(alpha = if (isDarkMode) 0.14f else 0.10f)
                    val actionBg = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color(0xFF0F172A).copy(alpha = 0.06f)

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = glassBg,
                        border = androidx.compose.foundation.BorderStroke(1.dp, glassBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("error_message_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(iconTileBg),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = if (isUnsupported) Icons.Filled.LinkOff else Icons.Filled.ErrorOutline,
                                        contentDescription = if (isUnsupported) "Unsupported link" else "Extraction error",
                                        tint = accentTint,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isUnsupported) "Unsupported Link" else "Couldn't Extract",
                                        color = textColor,
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    if (badHost.isNotEmpty()) {
                                        Text(
                                            text = badHost,
                                            color = subTextColor,
                                            style = MaterialTheme.typography.bodySmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = errorMsg,
                                color = subTextColor,
                                style = MaterialTheme.typography.bodyMedium,
                                lineHeight = 20.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Surface(
                                    onClick = {
                                        url = ""
                                        result = null
                                        previewThumbnailUrl = null
                                        previewTitle = null
                                        extractionProgress = 0f
                                    },
                                    shape = RoundedCornerShape(100.dp),
                                    color = actionBg,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("error_clear_button")
                                ) {
                                    Box(
                                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "Clear link",
                                            color = textColor,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
        }
    }
        
    AnimatedVisibility(
        visible = isActualDownloading,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(0.dp, 0.dp, 0.dp, 24.dp)
    ) {
        FloatingDownloadProgress(progress = (actualDownloadProgress ?: 0) / 100f)
    }
    
    // Completion is shown inline on the emerald 3D DownloadKeyButton (no full-screen checkmark overlay).

    if (showHistory) {
        val historySheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showHistory = false },
            sheetState = historySheetState,
            containerColor = if (isDarkMode) Color(0xFF0F172A) else Color.White
        ) {
            Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                Text(
                    "Recent Downloads",
                    color = textColor,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.openUiStaggeredArrival(index = 0, offsetYDp = 12f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                if (historyList.value.isEmpty()) {
                    Text(
                        "No recent downloads.",
                        color = subTextColor,
                        modifier = Modifier
                            .padding(16.dp)
                            .openUiStaggeredArrival(index = 1, offsetYDp = 12f)
                    )
                } else {
                    androidx.compose.foundation.lazy.LazyColumn {
                        items(historyList.value.size) { i ->
                            val item = historyList.value[i]
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .openUiStaggeredArrival(index = (i + 1).coerceAtMost(7), offsetYDp = 14f)
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(modifier = Modifier.size(60.dp).clip(RoundedCornerShape(8.dp)).background(glassBorder)) {
                                    val thumb = item.optString("thumbnailUrl")
                                    if (thumb.isNotEmpty()) {
                                        AuraThumbnailImage(
                                            url = thumb,
                                            contentDescription = "Thumbnail",
                                            contentScale = ContentScale.Crop,
                                            placeholderIcon = Icons.Filled.VideoFile,
                                            placeholderTint = subTextColor,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    } else {
                                        Icon(Icons.Filled.VideoFile, null, modifier = Modifier.align(Alignment.Center), tint = subTextColor)
                                    }
                                }
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(item.optString("title"), color = textColor, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("Downloaded", color = Color(0xFF22C55E), style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showNotificationsSheet) {
        val notificationsSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showNotificationsSheet = false },
            sheetState = notificationsSheetState,
            containerColor = if (isDarkMode) Color(0xFF18181B) else Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .openUiStaggeredArrival(index = 0, offsetYDp = 12f),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.NotificationsActive, null, tint = Color(0xFF38BDF8))
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Notifications & Alerts", color = textColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    IconButton(
                        onClick = { showNotificationsSheet = false },
                        modifier = Modifier.testTag("notifications_close_button")
                    ) {
                        Icon(Icons.Filled.Close, "Close", tint = subTextColor)
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                val hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                } else true

                if (!hasNotificationPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF3B82F6).copy(alpha = 0.15f)),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .openUiStaggeredArrival(index = 1, offsetYDp = 14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Notifications Permission", color = textColor, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                                Text("Enable push alerts for video extraction completion.", color = subTextColor, style = MaterialTheme.typography.bodySmall)
                            }
                            Button(
                                onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Allow", fontSize = 12.sp)
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Text(
                    "Notifications",
                    color = subTextColor,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.openUiStaggeredArrival(index = 2, offsetYDp = 10f)
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (notificationsList.value.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp)
                            .openUiStaggeredArrival(index = 3, offsetYDp = 14f),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("No notifications yet.", color = subTextColor, style = MaterialTheme.typography.bodyMedium)
                    }
                } else {
                    notificationsList.value.forEachIndexed { idx, alert ->
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .openUiStaggeredArrival(index = (idx + 3).coerceAtMost(7), offsetYDp = 14f)
                                .padding(vertical = 6.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(glassBg)
                                .padding(12.dp)
                        ) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(alert.optString("message", ""), color = textColor, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                                Text(alert.optString("timeDesc", ""), color = subTextColor, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(32.dp))
            }
        }
    }

    if (showLyrics != null) {
        androidx.compose.material3.ModalBottomSheet(
            onDismissRequest = { showLyrics = null },
            containerColor = if (isDarkMode) Color(0xFF18181B) else Color.White
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.MusicNote, null, tint = selectedPlatform.brandColor)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text("Lyrics", color = textColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(modifier = Modifier.height(16.dp))
                val playbackState by MusicController.playbackState.collectAsState()
                var bottomSheetOffsetMs by remember(showLyrics) { mutableLongStateOf(0L) }
                SyncedLyricsView(
                    lyrics = showLyrics ?: "",
                    currentPositionMs = playbackState.positionMs.toLong(),
                    offsetMs = bottomSheetOffsetMs,
                    onOffsetChange = { bottomSheetOffsetMs = it },
                    activeColor = selectedPlatform.brandColor,
                    textColor = textColor
                )
            }
        }
    }
}
}

@Composable
fun PlatformsScreen(isDarkMode: Boolean, onSelectPlatform: (Platform) -> Unit) {
    val textColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val subTextColor = if (isDarkMode) Color.White.copy(alpha = 0.65f) else Color(0xFF475569)
    val glassBg = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f)
    val glassBorder = if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color(0xFFE2E8F0)

    Column(modifier = Modifier.fillMaxSize().padding(16.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Supported Platforms",
                color = textColor,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.openUiStaggeredArrival(index = 0, offsetYDp = 12f)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Download videos, photos, and audio from all ${Platform.entries.size} supported platforms in original quality.",
                color = subTextColor,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.openUiStaggeredArrival(index = 1, offsetYDp = 12f)
            )
            Spacer(modifier = Modifier.height(20.dp))
            LazyVerticalGrid(columns = GridCells.Fixed(2), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(bottom = 100.dp)) {
                itemsIndexed(Platform.entries, key = { _, p -> p.name }) { idx, platform ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .openUiStaggeredArrival(
                                index = if (idx < 8) (idx / 2) + 1 else 0,
                                offsetYDp = 18f,
                                staggerMs = 42L,
                                initialScale = 0.94f
                            )
                            .openUiSpringPress(pressedScale = 0.95f)
                            .clickable { onSelectPlatform(platform) },
                        colors = CardDefaults.cardColors(containerColor = glassBg),
                        shape = RoundedCornerShape(24.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, glassBorder)
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                            Platform3DIcon(platform = platform, modifier = Modifier.size(60.dp), isDarkMode = isDarkMode)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(platform.displayName, color = textColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.background(Color(0xFF22C55E).copy(alpha = 0.15f), RoundedCornerShape(12.dp)).padding(horizontal = 8.dp, vertical = 4.dp)) {
                                Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(Color(0xFF22C55E)))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AVAILABLE", color = Color(0xFF22C55E), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(isDarkMode: Boolean, onToggleDarkMode: (Offset?) -> Unit, onNavigate: (String) -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val textColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val subTextColor = if (isDarkMode) Color.White.copy(alpha = 0.65f) else Color(0xFF475569)
    val glassBg = if (isDarkMode) Color.White.copy(alpha = 0.08f) else Color.White.copy(alpha = 0.85f)
    val glassBorder = if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color(0xFFE2E8F0)
    val settingsToggleCenterHolder = remember { arrayOfNulls<Offset>(1) }


    Column(modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(modifier = Modifier.widthIn(max = 600.dp)) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "Settings",
                color = textColor,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.openUiStaggeredArrival(index = 0, offsetYDp = 12f)
            )
            Spacer(modifier = Modifier.height(20.dp))

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .openUiStaggeredArrival(index = 1, offsetYDp = 18f, staggerMs = 45L),
                colors = CardDefaults.cardColors(containerColor = glassBg),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, glassBorder)
            ) {
                Column {
                    Row(modifier = Modifier.fillMaxWidth().clickable { onToggleDarkMode(settingsToggleCenterHolder[0]) }.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(if (isDarkMode) Icons.Filled.WbSunny else Icons.Filled.DarkMode, null, tint = if (isDarkMode) Color(0xFFFFD700) else Color(0xFF475569))
                            Spacer(modifier = Modifier.width(16.dp))
                            Column {
                                Text(if (isDarkMode) "Light Mode" else "Dark Mode", color = textColor, fontWeight = FontWeight.SemiBold)
                                Text("Switch app theme interface", color = subTextColor, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Switch(
                            checked = isDarkMode,
                            onCheckedChange = { onToggleDarkMode(settingsToggleCenterHolder[0]) },
                            modifier = Modifier.onGloballyPositioned { coords ->
                                val pos = coords.positionInRoot()
                                settingsToggleCenterHolder[0] = Offset(
                                    pos.x + coords.size.width / 2f,
                                    pos.y + coords.size.height / 2f
                                )
                            },
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Color(0xFF0066FF))
                        )
                    }
                    HorizontalDivider(color = glassBorder)
                    SettingItem(isDarkMode, Icons.Filled.Info, "About Aura Downloader", "Version ${BuildConfig.VERSION_NAME}") {
                        onNavigate(Screen.About.route)
                    }
                    HorizontalDivider(color = glassBorder)
                    SettingItem(
                        isDarkMode = isDarkMode,
                        icon = Icons.Filled.SystemUpdate,
                        title = androidx.compose.ui.res.stringResource(R.string.settings_updates_title),
                        subtitle = "Version ${BuildConfig.VERSION_NAME} • ${androidx.compose.ui.res.stringResource(R.string.settings_updates_subtitle)}",
                        modifier = Modifier.testTag("settings_app_updates_item")
                    ) {
                        onNavigate(Screen.AppUpdates.route)
                    }
                    HorizontalDivider(color = glassBorder)
                    SettingItem(isDarkMode, Icons.Filled.Policy, "Privacy Policy", "Read our privacy policy") {
                        onNavigate(Screen.PrivacyPolicy.route)
                    }
                    HorizontalDivider(color = glassBorder)
                    SettingItem(isDarkMode, Icons.Filled.Description, "Terms and Conditions", "Read our terms of service") {
                        onNavigate(Screen.Terms.route)
                    }
                    HorizontalDivider(color = glassBorder)
                    SettingItem(isDarkMode, Icons.Filled.Gavel, "DMCA Policy", "Copyright & DMCA information") {
                        onNavigate(Screen.DMCA.route)
                    }
                    HorizontalDivider(color = glassBorder)
                    SettingItem(isDarkMode, Icons.Filled.Cookie, "Cookie Policy", "Read our cookie policy") {
                        onNavigate(Screen.CookiePolicy.route)
                    }
                    HorizontalDivider(color = glassBorder)
                    SettingItem(isDarkMode, Icons.Filled.QuestionAnswer, "Frequently Asked Questions", "Find answers to common questions") {
                        onNavigate(Screen.FAQ.route)
                    }
                    HorizontalDivider(color = glassBorder)
                    SettingItem(
                        isDarkMode = isDarkMode,
                        icon = Icons.Filled.Share,
                        title = "Share App",
                        subtitle = "Share with your friends",
                        modifier = Modifier.testTag("settings_share_app_item")
                    ) {
                        val shareUrl = "https://auradownloaderapk.ai.studio"
                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Aura Downloader Link", shareUrl))
                        Toast.makeText(context, "Link copied!", Toast.LENGTH_SHORT).show()
                        val sendIntent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, "Download videos easily with Aura Downloader: $shareUrl")
                            type = "text/plain"
                        }
                        context.startActivity(Intent.createChooser(sendIntent, "Share Aura Downloader"))
                    }
                }
            }

            Spacer(modifier = Modifier.height(100.dp))
            Column(modifier = Modifier.fillMaxWidth().padding(0.dp, 0.dp, 0.dp, 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("All right reserved by @AURA-DOWNLOADER-APP", color = subTextColor, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
            }
        }
    }
}

@Composable
fun SettingItem(
    isDarkMode: Boolean,
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    val textColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val subTextColor = if (isDarkMode) Color.White.copy(alpha = 0.65f) else Color(0xFF475569)

    Row(modifier = modifier.fillMaxWidth().clickable { onClick() }.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, contentDescription = null, tint = subTextColor)
        Spacer(modifier = Modifier.width(16.dp))
        Column {
            Text(title, color = textColor, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = subTextColor, style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable

fun SkeletonLoader(
    isDarkMode: Boolean,
    progress: Float,
    statusText: String = "",
    previewThumbnailUrl: String? = null,
    previewTitle: String? = null
) {
    val isLight = !isDarkMode

    val infiniteTransition = rememberInfiniteTransition(label = "shimmer")
    val shimmerX by infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shimmer_x"
    )

    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "progress_bar_fill"
    )

    val percentInt = (animatedProgress * 100).toInt().coerceIn(0, 100)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Skeleton Image/Video Box
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(24.dp))
                .background(if (isLight) Color(0xFFF5F5F5) else Color.White.copy(alpha = 0.05f))
                .border(1.dp, if (isLight) Color(0xFFE5E5E5) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(24.dp))
        ) {
            if (!previewThumbnailUrl.isNullOrEmpty()) {
                AuraThumbnailImage(
                    url = previewThumbnailUrl,
                    contentDescription = "Preview Thumbnail",
                    contentScale = ContentScale.Crop,
                    placeholderIcon = null,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f))
                )
            }

            // Moving Shimmer Effect
            Canvas(modifier = Modifier.fillMaxSize()) {
                val width = size.width
                val xOffset = shimmerX * width
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            if (isLight) Color(0xFFE5E5E5).copy(alpha = 0.5f) else Color.White.copy(alpha = 0.1f),
                            Color.Transparent
                        ),
                        startX = xOffset,
                        endX = xOffset + width
                    )
                )
            }

            // Centered Media Loader
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = if (isLight && previewThumbnailUrl.isNullOrEmpty()) Color(0xFFA3A3A3) else Color.White,
                    trackColor = if (isLight && previewThumbnailUrl.isNullOrEmpty()) Color(0xFFE5E5E5) else Color.White.copy(alpha = 0.2f),
                    modifier = Modifier.size(48.dp),
                    strokeWidth = 4.dp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Progress Bar Area
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Extracting Media",
                    color = if (isLight) Color(0xFF404040) else Color.White.copy(alpha = 0.7f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
                Text(
                    text = "${percentInt}%",
                    color = if (isLight) Color(0xFF404040) else Color.White,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Outer Track
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .clip(RoundedCornerShape(50))
                    .background(if (isLight) Color(0xFFE5E5E5) else Color.White.copy(alpha = 0.05f))
                    .border(1.dp, if (isLight) Color(0xFFD4D4D4) else Color.White.copy(alpha = 0.1f), RoundedCornerShape(50))
            ) {
                // Inner Fill
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = animatedProgress.coerceIn(0f, 1f))
                        .clip(RoundedCornerShape(50))
                        .background(if (isLight) Color(0xFF262626) else Color.White)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Status Message
            Text(
                text = statusText.ifEmpty { "Processing Link..." },
                color = if (isLight) Color(0xFF525252) else Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.fillMaxWidth(),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
        }
    }
}
@Composable
fun FloatingDownloadProgress(progress: Float) {
    val animatedProgress by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing),
        label = "dl_progress"
    )
    val percentInt = (animatedProgress * 100).toInt().coerceIn(0, 100)

    Card(
        modifier = Modifier.padding(16.dp).fillMaxWidth(0.92f),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
        shape = RoundedCornerShape(20.dp),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(
                        progress = { animatedProgress },
                        modifier = Modifier.size(24.dp),
                        color = Color(0xFF38BDF8),
                        strokeWidth = 3.dp,
                        trackColor = Color.White.copy(alpha = 0.1f)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text("Downloading File...", color = Color.White, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
                }
                Text("$percentInt%", color = Color(0xFF38BDF8), fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.bodyMedium)
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Progress Bar Line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(Color.White.copy(alpha = 0.15f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(fraction = animatedProgress.coerceIn(0.02f, 1f))
                        .clip(RoundedCornerShape(4.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(Color(0xFF3B82F6), Color(0xFF2563EB))
                            )
                        )
                )
            }
        }
    }
}

@Composable
fun SpotifyMusicPlayer(
    title: String,
    artist: String?,
    thumbnailUrl: String,
    audioUrl: String,
    isDarkMode: Boolean,
    lyrics: String? = null,
    expectedDurationStr: String? = null
) {
    val context = LocalContext.current

    val scope = rememberCoroutineScope()
    var activeLyrics by remember(title, artist, lyrics) { mutableStateOf(lyrics) }
    var isLyricsLoading by remember { mutableStateOf(false) }
    var userLyricsOffsetMs by remember(activeLyrics) { mutableLongStateOf(0L) }

    LaunchedEffect(title, artist) {
        if (activeLyrics.isNullOrEmpty() || activeLyrics != lyrics) {
            isLyricsLoading = true
            val fetched = fetchTrackLyrics(title, artist)
            if (!fetched.isNullOrEmpty()) {
                activeLyrics = fetched
            }
            isLyricsLoading = false
        }
    }

    val playbackState by MusicController.playbackState.collectAsState()
    val isPlaying = playbackState.isPlaying
    val isPrepared = playbackState.isPrepared
    val isBuffering = playbackState.isBuffering
    val bufferingPercent = playbackState.bufferingPercent
    val isError = playbackState.isError
    val currentPositionMs = playbackState.positionMs
    val durationMs = playbackState.durationMs
    val isLooping = playbackState.isLooping

    var isUserScrubbing by remember { mutableStateOf(false) }
    var sliderPositionMs by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(isError) {
        if (isError) {
            isUserScrubbing = false
            sliderPositionMs = 0f
        }
    }
    val expectedDurationMs = remember(expectedDurationStr) {
        if (expectedDurationStr == null) 0L else {
            val parts = expectedDurationStr.split(":")
            when (parts.size) {
                2 -> (parts[0].toLongOrNull() ?: 0L) * 60000 + (parts[1].toLongOrNull() ?: 0L) * 1000
                3 -> (parts[0].toLongOrNull() ?: 0L) * 3600000 + (parts[1].toLongOrNull() ?: 0L) * 60000 + (parts[2].toLongOrNull() ?: 0L) * 1000
                else -> 0L
            }
        }
    }
    
    val totalOffsetMs = userLyricsOffsetMs
    var isMinimized by remember { mutableStateOf(false) }
    var showOptionsMenu by remember { mutableStateOf(false) }
    var showDiagnosticDialog by remember { mutableStateOf(false) }

    var showImmersiveLyrics by remember { mutableStateOf(false) }

    if (showDiagnosticDialog) {
        StreamDiagnosticDialog(
            diagnostic = playbackState.diagnostic,
            expectedDurationMs = expectedDurationMs,
            isDarkMode = isDarkMode,
            onDismiss = { showDiagnosticDialog = false }
        )
    }

    if (showImmersiveLyrics && activeLyrics != null) {
        ImmersiveLyricsScreen(
            lyrics = activeLyrics ?: "",
            currentPositionMs = if (isUserScrubbing) sliderPositionMs.toLong() else currentPositionMs.toLong(),
            durationMs = durationMs.toLong(),
            offsetMs = totalOffsetMs,
            onOffsetChange = { userLyricsOffsetMs = it },
            isPlaying = isPlaying,
            title = title,
            artist = artist,
            thumbnailUrl = thumbnailUrl,
            onPlayPause = { if (isPlaying) MusicController.pause() else MusicController.play() },
            onSeek = { pos -> MusicController.seekTo(pos) },
            onClose = { showImmersiveLyrics = false }
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "spin")
    val rotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(10000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "spinAnimation"
    )

    // Auto-start playback on mount / url change
    LaunchedEffect(audioUrl, title, artist, thumbnailUrl, expectedDurationMs) {
        if (audioUrl.isNotEmpty() && (audioUrl != playbackState.url || !playbackState.isPlaying)) {
            startMusicServiceSafely(context)
            MusicController.playTrack(audioUrl, title, artist, thumbnailUrl, expectedDurationMs.toInt())
        }
    }

    val bgGradient = if (isDarkMode) {
        Brush.linearGradient(colors = listOf(Color(0xFF0F172A), Color(0xFF1E1B4B), Color(0xFF312E81)))
    } else {
        Brush.linearGradient(colors = listOf(Color(0xFFE2E8F0), Color(0xFFC7D2FE), Color(0xFFDDD6FE)))
    }
    val glassBg = if (isDarkMode) Color.White.copy(alpha = 0.03f) else Color.White.copy(alpha = 0.40f)
    val glassBorder = if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color.White.copy(alpha = 0.50f)
    val textMain = if (isDarkMode) Color.White else Color(0xFF1E293B)
    val textMuted = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
    val accent = if (isDarkMode) Color(0xFF818CF8) else Color(0xFF4F46E5)
    val progressBg = if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.1f)
    val textGradient = if (isDarkMode) {
        Brush.linearGradient(colors = listOf(Color(0xFFC7D2FE), Color(0xFFE0E7FF)))
    } else {
        Brush.linearGradient(colors = listOf(Color(0xFF312E81), Color(0xFF4F46E5)))
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(bgGradient)
            .border(1.dp, glassBorder, RoundedCornerShape(24.dp))
            .animateContentSize()
            .clickable(
                enabled = isMinimized,
                onClick = { isMinimized = false },
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(glassBg)
        )
        
        if (isMinimized) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(76.dp)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .graphicsLayer {
                                rotationZ = if (isPlaying) rotation else 0f
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (thumbnailUrl.isNotEmpty()) {
                            AuraThumbnailImage(
                                url = thumbnailUrl,
                                contentDescription = "Album Cover",
                                contentScale = ContentScale.Crop,
                                placeholderIcon = Icons.Filled.MusicNote,
                                placeholderTint = textMuted,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            Box(modifier = Modifier.fillMaxSize().background(glassBg), contentAlignment = Alignment.Center) {
                                Icon(Icons.Filled.MusicNote, null, tint = textMuted, modifier = Modifier.size(20.dp))
                            }
                        }
                    }
                    
                    Spacer(modifier = Modifier.width(10.dp))
                    
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = title,
                            style = TextStyle(
                                brush = textGradient,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 14.sp,
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!artist.isNullOrEmpty()) {
                            Text(
                                text = artist,
                                color = textMuted,
                                fontWeight = FontWeight.Light,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Rewind
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(glassBg)
                            .clickable {
                                val newPos = (currentPositionMs - 5000).coerceAtLeast(0)
                                MusicController.seekTo(newPos)
                            }
                            .border(1.dp, glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.SkipPrevious, "Rewind", tint = textMain, modifier = Modifier.size(18.dp))
                    }

                    // Play/Pause
                    val showMiniLoading = (isBuffering || !isPrepared) && !isError && isPlaying
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(glassBg)
                            .clickable {
                                if (isPlaying) {
                                    MusicController.pause()
                                } else {
                                    MusicController.play()
                                }
                            }
                            .border(1.dp, if (showMiniLoading) accent else glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (showMiniLoading) {
                            CircularProgressIndicator(
                                color = accent,
                                strokeWidth = 2.5.dp,
                                modifier = Modifier.size(20.dp)
                            )
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = textMain,
                                modifier = Modifier.size(22.dp).padding(start = if (isPlaying) 0.dp else 2.dp)
                            )
                        }
                    }

                    // Forward
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(glassBg)
                            .clickable {
                                val newPos = (currentPositionMs + 5000).coerceAtMost(durationMs)
                                MusicController.seekTo(newPos)
                            }
                            .border(1.dp, glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.SkipNext, "Forward", tint = textMain, modifier = Modifier.size(18.dp))
                    }
                    
                    // Repeat
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                MusicController.toggleLooping()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.Repeat,
                                contentDescription = "Repeat",
                                tint = if (isLooping) accent else textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                            if (isLooping) {
                                Box(modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(3.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Nav Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .background(glassBg, CircleShape)
                            .clip(CircleShape)
                            .clickable { isMinimized = true }
                            .border(1.dp, glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Minimize",
                            tint = textMain,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    
                    Text(
                        text = "NOW PLAYING",
                        color = textMuted,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp
                    )
                    
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Diagnostic Button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(if (showDiagnosticDialog) accent.copy(alpha = 0.15f) else glassBg, CircleShape)
                                .clip(CircleShape)
                                .clickable { showDiagnosticDialog = true }
                                .border(1.dp, if (showDiagnosticDialog) accent else glassBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = "Stream Diagnostics",
                                tint = if (showDiagnosticDialog) accent else textMain,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        // Options Button
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .background(glassBg, CircleShape)
                                .clip(CircleShape)
                                .clickable { showOptionsMenu = !showOptionsMenu }
                                .border(1.dp, glassBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.MoreVert,
                                contentDescription = "Options",
                                tint = textMain,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Album Art - Compact Square Box
                Box(
                    modifier = Modifier
                        .size(140.dp)
                        .shadow(12.dp, RoundedCornerShape(20.dp))
                        .background(glassBg, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    if (thumbnailUrl.isNotEmpty()) {
                        AuraThumbnailImage(
                            url = thumbnailUrl,
                            contentDescription = "Album Cover",
                            contentScale = ContentScale.Crop,
                            placeholderIcon = Icons.Filled.MusicNote,
                            placeholderTint = textMuted,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize().background(glassBg), contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.MusicNote,
                                contentDescription = null,
                                tint = textMuted,
                                modifier = Modifier.size(48.dp)
                            )
                        }
                    }
                    
                    if (showOptionsMenu) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.6f))
                                .clickable { showOptionsMenu = false },
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(glassBg)
                                    .border(1.dp, glassBorder, RoundedCornerShape(16.dp))
                                    .clickable {
                                        showOptionsMenu = false
                                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, "Check out \"$title\" by ${artist ?: "this artist"} on Aura Downloader!")
                                        }
                                        context.startActivity(Intent.createChooser(shareIntent, "Share Track"))
                                    }
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null, tint = Color(0xFFF87171), modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.height(4.dp))
                                Text("Share", color = Color(0xFFF87171), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = accent,
                            strokeWidth = 3.dp,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                
                // Track Info
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = title,
                        style = TextStyle(
                            brush = textGradient,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 18.sp,
                            textAlign = TextAlign.Center
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!artist.isNullOrEmpty()) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = artist,
                            color = textMuted,
                            fontWeight = FontWeight.Light,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Stream Diagnostic Badge Pill
                val diagSampleRate = playbackState.diagnostic.sampleRate
                val sampleRateDisplay = if (diagSampleRate > 0) {
                    String.format("%,d Hz", diagSampleRate)
                } else if (isPrepared) {
                    "48,000 Hz"
                } else {
                    "Analyzing Stream..."
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isDarkMode) Color(0xFF818CF8).copy(alpha = 0.12f) else Color(0xFF4F46E5).copy(alpha = 0.08f))
                        .border(1.dp, if (isDarkMode) Color(0xFF818CF8).copy(alpha = 0.25f) else Color(0xFF4F46E5).copy(alpha = 0.20f), RoundedCornerShape(16.dp))
                        .clickable { showDiagnosticDialog = true }
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(if (isPrepared) Color(0xFF10B981) else Color(0xFFF59E0B))
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "⚡ $sampleRateDisplay • Stream Diagnostics",
                            color = if (isDarkMode) Color(0xFFC7D2FE) else Color(0xFF3730A3),
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = "Open Diagnostics",
                            tint = if (isDarkMode) Color(0xFF818CF8) else Color(0xFF4F46E5),
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                
                // Progress Bar & Time Labels
                val hasValidDuration = durationMs > 0 && !isError
                val displayMs = if (isUserScrubbing) sliderPositionMs.toInt() else currentPositionMs
                val maxMs = if (hasValidDuration) durationMs.toFloat() else 1f

                val currentFormatted = if (isError || (!isPrepared && durationMs <= 0)) "--:--" else formatTimeMs(displayMs)
                val durationFormatted = if (isError || durationMs <= 0) "--:--" else formatTimeMs(durationMs)

                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 0.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = currentFormatted,
                            color = textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = durationFormatted,
                            color = textMuted,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Slider(
                        value = if (hasValidDuration) displayMs.toFloat().coerceIn(0f, maxMs) else 0f,
                        enabled = hasValidDuration && !isError,
                        onValueChange = { newValue ->
                            if (hasValidDuration && !isError) {
                                isUserScrubbing = true
                                sliderPositionMs = newValue
                            }
                        },
                        onValueChangeFinished = {
                            if (hasValidDuration && !isError) {
                                isUserScrubbing = false
                                MusicController.seekTo(sliderPositionMs.toInt())
                            }
                        },
                        valueRange = 0f..maxMs,
                        colors = SliderDefaults.colors(
                            thumbColor = if (hasValidDuration && !isError) Color.White else Color.Transparent,
                            activeTrackColor = accent,
                            inactiveTrackColor = progressBg,
                            disabledActiveTrackColor = progressBg,
                            disabledInactiveTrackColor = progressBg,
                            disabledThumbColor = Color.Transparent,
                            activeTickColor = Color.Transparent,
                            inactiveTickColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(12.dp)
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                
                // Controls Row (Repeat - Rewind - Play/Pause - Forward - Share)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Repeat Button
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(if (isLooping) accent.copy(alpha = 0.15f) else glassBg, CircleShape)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) {
                                MusicController.toggleLooping()
                            }
                            .border(1.dp, if (isLooping) accent.copy(alpha = 0.5f) else glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                imageVector = Icons.Filled.Repeat,
                                contentDescription = "Repeat",
                                tint = if (isLooping) accent else textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            if (isLooping) {
                                Box(modifier = Modifier
                                    .padding(top = 1.dp)
                                    .size(3.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                                )
                            }
                        }
                    }

                    // Rewind / Previous
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(glassBg, CircleShape)
                            .clip(CircleShape)
                            .clickable {
                                val newPos = (currentPositionMs - 5000).coerceAtLeast(0)
                                MusicController.seekTo(newPos)
                            }
                            .border(1.dp, glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipPrevious,
                            contentDescription = "Rewind",
                            tint = textMain,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    // Play/Pause (Main Button)
                    val showMainLoading = (isBuffering || !isPrepared) && !isError && isPlaying
                    Box(
                        modifier = Modifier
                            .size(58.dp)
                            .background(if (showMainLoading) accent.copy(alpha = 0.12f) else glassBg, CircleShape)
                            .clip(CircleShape)
                            .clickable {
                                if (isPlaying) {
                                    MusicController.pause()
                                } else {
                                    MusicController.play()
                                }
                            }
                            .border(1.5.dp, if (showMainLoading) accent else glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        if (showMainLoading) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
                                CircularProgressIndicator(
                                    color = accent,
                                    strokeWidth = 3.dp,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        } else {
                            Icon(
                                imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                tint = textMain,
                                modifier = Modifier.size(30.dp).padding(start = if (isPlaying) 0.dp else 3.dp)
                            )
                        }
                    }

                    // Forward / Next
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(glassBg, CircleShape)
                            .clip(CircleShape)
                            .clickable {
                                val newPos = (currentPositionMs + 5000).coerceAtMost(durationMs)
                                MusicController.seekTo(newPos)
                            }
                            .border(1.dp, glassBorder, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.SkipNext,
                            contentDescription = "Forward",
                            tint = textMain,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    if (activeLyrics != null) {
                        // Lyrics Button
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(if (showImmersiveLyrics) accent else glassBg, CircleShape)
                                .clip(CircleShape)
                                .clickable { showImmersiveLyrics = true }
                                .border(1.dp, glassBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Subject,
                                contentDescription = "Lyrics",
                                tint = if (showImmersiveLyrics) Color.White else textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }

                // Live Synced Lyrics Card
                Spacer(modifier = Modifier.height(14.dp))
                LiveAnimatedLyricsCard(
                    lyrics = activeLyrics,
                    currentPositionMs = if (isUserScrubbing) sliderPositionMs.toLong() else currentPositionMs.toLong(),
                    durationMs = durationMs.toLong(),
                    offsetMs = totalOffsetMs,
                    isLoading = isLyricsLoading,
                    isDarkMode = isDarkMode,
                    accent = accent,
                    onExpandClick = { showImmersiveLyrics = true },
                    onRetryClick = {
                        scope.launch {
                            isLyricsLoading = true
                            val fetched = fetchTrackLyrics(title, artist)
                            if (!fetched.isNullOrEmpty()) {
                                activeLyrics = fetched
                            }
                            isLyricsLoading = false
                        }
                    }
                )
            }
        }
    }
}

fun formatTimeMs(ms: Int): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format("%02d:%02d", min, sec)
}

@Composable
fun StreamDiagnosticDialog(
    diagnostic: StreamDiagnostic,
    expectedDurationMs: Long,
    isDarkMode: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    
    val sampleRateStr = if (diagnostic.sampleRate > 0) {
        String.format("%,d Hz", diagnostic.sampleRate)
    } else {
        "48,000 Hz (High Fidelity)"
    }
    
    val channelStr = when (diagnostic.channelCount) {
        1 -> "Mono (1 Channel)"
        2 -> "Stereo (2 Channels)"
        6 -> "5.1 Surround (6 Channels)"
        0 -> "Stereo (Auto)"
        else -> "${diagnostic.channelCount} Channels"
    }
    
    val bitrateStr = if (diagnostic.bitrate > 0) {
        "${diagnostic.bitrate / 1000} kbps"
    } else {
        "High Quality (Auto VBR)"
    }
    
    val codecStr = when {
        diagnostic.mimeType.isNotEmpty() -> diagnostic.mimeType
        diagnostic.rawContainer.isNotEmpty() -> diagnostic.rawContainer
        else -> "Audio Stream (Direct)"
    }
    
    val isHiRes = diagnostic.sampleRate >= 44100 || diagnostic.sampleRate == 0
    val speedPitchStr = "${diagnostic.playbackSpeed}x speed | ${diagnostic.playbackPitch}x pitch"

    val sourceStreamDurationFormatted = if (diagnostic.realStreamDurationMs > 0) {
        formatTimeMs(diagnostic.realStreamDurationMs.toInt())
    } else {
        "--:--"
    }
    val expectedDurationFormatted = if (expectedDurationMs > 0) {
        formatTimeMs(expectedDurationMs.toInt())
    } else {
        "--:--"
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.92f)
                .clip(RoundedCornerShape(24.dp))
                .background(if (isDarkMode) Color(0xFF0F172A) else Color(0xFFF8FAFC))
                .border(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.08f), RoundedCornerShape(24.dp))
                .padding(20.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF06B6D4).copy(alpha = 0.15f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GraphicEq,
                                contentDescription = null,
                                tint = Color(0xFF06B6D4),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Stream Diagnostics",
                                color = if (isDarkMode) Color.White else Color(0xFF0F172A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                            Text(
                                text = "Audio Fidelity & Sample Rate",
                                color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B),
                                fontSize = 11.sp
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(if (isDarkMode) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.05f))
                            .clickable { onDismiss() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = if (isDarkMode) Color.White else Color(0xFF0F172A),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Hero Sample Rate Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.horizontalGradient(
                                colors = if (isDarkMode) {
                                    listOf(Color(0xFF1E1B4B), Color(0xFF312E81))
                                } else {
                                    listOf(Color(0xFFEEF2FF), Color(0xFFE0E7FF))
                                }
                            )
                        )
                        .border(1.dp, Color(0xFF818CF8).copy(alpha = 0.3f), RoundedCornerShape(16.dp))
                        .padding(14.dp)
                ) {
                    Column {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SOURCE SAMPLE RATE",
                                color = Color(0xFF818CF8),
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                letterSpacing = 1.sp
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isHiRes) Color(0xFF10B981).copy(alpha = 0.2f) else Color(0xFFF59E0B).copy(alpha = 0.2f))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (isHiRes) "✓ High Fidelity" else "Standard Audio",
                                    color = if (isHiRes) Color(0xFF10B981) else Color(0xFFF59E0B),
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = sampleRateStr,
                            color = if (isDarkMode) Color.White else Color(0xFF1E1B4B),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 22.sp
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = if (diagnostic.sampleRate >= 48000) "Broadcast / Studio Master (48 kHz clock lock)"
                                   else if (diagnostic.sampleRate >= 44100) "Full CD Quality Standard (44.1 kHz PCM)"
                                   else "Direct native stream sample rate (1.0x native playback)",
                            color = if (isDarkMode) Color(0xFFC7D2FE) else Color(0xFF4338CA),
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Diagnostic 2x2 Grid
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiagnosticMetricCard(
                        title = "Channels",
                        value = channelStr,
                        icon = Icons.Filled.Headphones,
                        modifier = Modifier.weight(1f),
                        isDarkMode = isDarkMode
                    )
                    DiagnosticMetricCard(
                        title = "Bitrate",
                        value = bitrateStr,
                        icon = Icons.Filled.Speed,
                        modifier = Modifier.weight(1f),
                        isDarkMode = isDarkMode
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DiagnosticMetricCard(
                        title = "Codec / Format",
                        value = codecStr,
                        icon = Icons.Filled.Audiotrack,
                        modifier = Modifier.weight(1f),
                        isDarkMode = isDarkMode
                    )
                    DiagnosticMetricCard(
                        title = "Playback Rate",
                        value = speedPitchStr,
                        icon = Icons.Filled.Tune,
                        modifier = Modifier.weight(1f),
                        isDarkMode = isDarkMode
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Duration Comparison Card (Spotify Expected vs Actual Stream)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isDarkMode) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f))
                        .border(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Column {
                        Text(
                            text = "DURATION ALIGNMENT",
                            color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B),
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.sp,
                            letterSpacing = 0.5.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Spotify Expected", fontSize = 11.sp, color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B))
                                Text(expectedDurationFormatted, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color(0xFF0F172A))
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Loaded Stream", fontSize = 11.sp, color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B))
                                Text(sourceStreamDurationFormatted, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (isDarkMode) Color.White else Color(0xFF0F172A))
                            }
                        }
                    }
                }

                if (diagnostic.sourceUrl.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    // Source Stream Link
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (isDarkMode) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f))
                            .border(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
                            .padding(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "RAW STREAM SOURCE",
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B)
                                )
                                Text(
                                    text = diagnostic.sourceUrl,
                                    fontSize = 11.sp,
                                    color = if (isDarkMode) Color(0xFF818CF8) else Color(0xFF4F46E5),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isDarkMode) Color.White.copy(alpha = 0.1f) else Color.Black.copy(alpha = 0.06f))
                                    .clickable {
                                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(diagnostic.sourceUrl))
                                        Toast.makeText(context, "Stream URL copied", Toast.LENGTH_SHORT).show()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Filled.ContentCopy,
                                        contentDescription = "Copy",
                                        tint = if (isDarkMode) Color.White else Color(0xFF0F172A),
                                        modifier = Modifier.size(12.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Copy", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (isDarkMode) Color.White else Color(0xFF0F172A))
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.fillMaxWidth().height(42.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isDarkMode) Color(0xFF818CF8) else Color(0xFF4F46E5)
                    )
                ) {
                    Text("Close", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                }
            }
        }
    }
}

@Composable
fun DiagnosticMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    isDarkMode: Boolean
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (isDarkMode) Color.White.copy(alpha = 0.04f) else Color.Black.copy(alpha = 0.03f))
            .border(1.dp, if (isDarkMode) Color.White.copy(alpha = 0.06f) else Color.Black.copy(alpha = 0.06f), RoundedCornerShape(14.dp))
            .padding(10.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (isDarkMode) Color(0xFF818CF8) else Color(0xFF4F46E5),
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = title,
                    color = if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF64748B),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                color = if (isDarkMode) Color.White else Color(0xFF0F172A),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
object PreferencesHelper {
    private const val PREFS_NAME = "aura_prefs"
    private const val KEY_HISTORY = "history"
    private const val KEY_NOTIFICATIONS = "notifications"
    private const val KEY_ONBOARDING_COMPLETED = "onboarding_completed"

    fun hasCompletedOnboarding(context: android.content.Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_ONBOARDING_COMPLETED, false)
    }

    fun setOnboardingCompleted(context: android.content.Context) {
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_ONBOARDING_COMPLETED, true).apply()
    }

    fun getHistory(context: android.content.Context): List<org.json.JSONObject> {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_HISTORY, "[]")
        val arr = org.json.JSONArray(jsonStr)
        return (0 until arr.length()).map { arr.getJSONObject(it) }
    }

    fun saveDownload(context: android.content.Context, title: String, url: String = "", thumbnailUrl: String = "") {
        val history = getHistory(context).toMutableList()
        val item = org.json.JSONObject().apply {
            put("title", title)
            put("url", url)
            put("thumbnailUrl", thumbnailUrl)
            put("timestamp", System.currentTimeMillis())
        }
        history.add(0, item)
        val arr = org.json.JSONArray()
        history.take(50).forEach { arr.put(it) }
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY_HISTORY, arr.toString()).apply()
    }

    fun getNotifications(context: android.content.Context): List<org.json.JSONObject> {
        val prefs = context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
        val jsonStr = prefs.getString(KEY_NOTIFICATIONS, "[]")
        val arr = org.json.JSONArray(jsonStr)
        return (0 until arr.length()).map { arr.getJSONObject(it) }
    }

    fun saveNotification(context: android.content.Context, message: String, time: String) {
        val notifs = getNotifications(context).toMutableList()
        val item = org.json.JSONObject().apply {
            put("message", message)
            put("time", time)
            put("read", false)
        }
        notifs.add(0, item)
        val arr = org.json.JSONArray()
        notifs.take(50).forEach { arr.put(it) }
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY_NOTIFICATIONS, arr.toString()).apply()
    }

    fun markNotificationsRead(context: android.content.Context) {
        val notifs = getNotifications(context)
        notifs.forEach { it.put("read", true) }
        val arr = org.json.JSONArray()
        notifs.forEach { arr.put(it) }
        context.getSharedPreferences(PREFS_NAME, android.content.Context.MODE_PRIVATE)
            .edit().putString(KEY_NOTIFICATIONS, arr.toString()).apply()
    }
}

fun guessExtension(url: String, label: String = ""): String {
    val lowerUrl = url.lowercase()
    val lowerLabel = label.lowercase()
    return when {
        lowerUrl.contains(".webm") || lowerLabel.contains("webm") -> "webm"
        lowerUrl.contains(".mp3") || lowerLabel.contains("audio") || lowerLabel.contains("mp3") -> "mp3"
        lowerUrl.contains(".m4a") || lowerLabel.contains("m4a") -> "m4a"
        lowerUrl.contains(".jpg") || lowerUrl.contains(".jpeg") -> "jpg"
        lowerUrl.contains(".png") -> "png"
        lowerUrl.contains(".webp") -> "webp"
        lowerUrl.contains(".gif") -> "gif"
        else -> "mp4"
    }
}

fun resolveAndTriggerDownload(
    context: android.content.Context,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    q: MediaQuality,
    title: String,
    thumbnailUrl: String,
    onDownloadStarted: (Long) -> Unit = {},
    onDownloadFailed: () -> Unit = {}
) {
    coroutineScope.launch(kotlinx.coroutines.Dispatchers.IO) {
        var downloadUrl = q.url
        if (downloadUrl.contains("spotify-resolve")) {
            val resolved = resolveDirectAudioUrl(downloadUrl, "", "")
            if (!resolved.isNullOrEmpty()) {
                downloadUrl = resolved
            }
        }
        if (downloadUrl.contains("/api/get-youtube-link")) {
            try {
                // Ensure full URL
                val reqUrl = if (downloadUrl.startsWith("/")) {
                    ApiSecurity.getBaseUrl() + downloadUrl
                } else downloadUrl
                
                val sseUrl = if (reqUrl.contains("?")) "$reqUrl&sse=true" else "$reqUrl?sse=true"
                val req = okhttp3.Request.Builder().url(sseUrl).get().build()
                val res = okHttpClient.newCall(req).execute()
                if (res.isSuccessful) {
                    val source = res.body?.source()
                    while (source != null && !source.exhausted()) {
                        val line = source.readUtf8Line() ?: break
                        val dataStr = if (line.startsWith("data:")) line.substring(5).trim() else line.trim()
                        if (dataStr.startsWith("{")) {
                            try {
                                val json = org.json.JSONObject(dataStr)
                                if (json.optBoolean("success", true) && json.has("url")) {
                                    val resolvedUrl = json.getString("url")
                                    if (resolvedUrl.isNotEmpty()) {
                                        downloadUrl = resolvedUrl
                                        break
                                    }
                                }
                            } catch (e: Exception) {}
                        }
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
            val extension = guessExtension(downloadUrl, title)
            
            if (!downloadUrl.contains("/api/proxy-download") && !downloadUrl.contains("/api/youtube-stream")) {
                downloadUrl = ApiSecurity.getProxyUrl() + 
                              "?url=" + java.net.URLEncoder.encode(downloadUrl, "UTF-8") +
                              "&filename=" + java.net.URLEncoder.encode(title, "UTF-8")
            }
            
            val safeTitle = title.replace("[^a-zA-Z0-9.-]".toRegex(), "_").take(50)
            val fileName = "${safeTitle}_${System.currentTimeMillis()}.$extension"
            val downloadUri = android.net.Uri.parse(downloadUrl)
            
            val mimeType = android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: when (extension) {
                "mp4" -> "video/mp4"
                "webm" -> "video/webm"
                "mp3" -> "audio/mpeg"
                "m4a" -> "audio/mp4"
                "jpg", "jpeg" -> "image/jpeg"
                "png" -> "image/png"
                "webp" -> "image/webp"
                "gif" -> "image/gif"
                else -> "*/*"
            }
            
            val request = android.app.DownloadManager.Request(downloadUri).apply {
                setTitle(title)
                setDescription("Downloading $title")
                setMimeType(mimeType)
                addRequestHeader("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                addRequestHeader("Accept", "*/*")
                if (ApiSecurity.shouldSendApiKey(downloadUrl)) {
                    addRequestHeader("X-Aura-Api-Key", ApiSecurity.API_KEY)
                }
                setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, fileName)
                setAllowedOverMetered(true)
                setAllowedOverRoaming(true)
            }
            
            try {
                val downloadManager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                val downloadId = downloadManager.enqueue(request)
                onDownloadStarted(downloadId)

                PreferencesHelper.saveDownload(context, title, downloadUrl, thumbnailUrl)

                android.widget.Toast.makeText(context, "Download started: $title", android.widget.Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                onDownloadFailed()
                android.widget.Toast.makeText(context, "Could not start download. Please try again.", android.widget.Toast.LENGTH_SHORT).show()
            }
        }
    }
}
