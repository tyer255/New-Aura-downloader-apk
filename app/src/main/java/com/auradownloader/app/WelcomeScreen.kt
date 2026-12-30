package com.auradownloader.app

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.viewinterop.AndroidView

private const val WELCOME_ASSET_URL = "file:///android_asset/welcome.html"

private enum class WelcomeLegalPage { TERMS, PRIVACY }

private class AuraWelcomeBridge(
    private val onGetStarted: (String) -> Unit,
    private val onOpenTerms: () -> Unit,
    private val onOpenPrivacy: () -> Unit
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    @JavascriptInterface
    fun getStarted(platformId: String?) {
        mainHandler.post { onGetStarted(platformId.orEmpty()) }
    }

    @JavascriptInterface
    fun openTerms() {
        mainHandler.post { onOpenTerms() }
    }

    @JavascriptInterface
    fun openPrivacy() {
        mainHandler.post { onOpenPrivacy() }
    }
}

private fun mapWelcomePlatform(platformId: String): Platform = when (platformId.lowercase()) {
    "instagram" -> Platform.INSTAGRAM
    "tiktok" -> Platform.TIKTOK
    "youtube" -> Platform.YOUTUBE
    "x" -> Platform.X
    "facebook" -> Platform.FACEBOOK
    "pinterest" -> Platform.PINTEREST
    else -> Platform.YOUTUBE
}

private fun captureWebViewSnapshot(view: WebView): ImageBitmap? {
    val w = view.width
    val h = view.height
    if (w <= 0 || h <= 0) return null
    return try {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        view.draw(canvas)
        bmp.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WelcomeScreen(
    onGetStarted: (Platform) -> Unit
) {
    val context = LocalContext.current
    var legalPage by remember { mutableStateOf<WelcomeLegalPage?>(null) }
    var exitSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var isExiting by remember { mutableStateOf(false) }

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.parseColor("#070709"))
            setLayerType(View.LAYER_TYPE_HARDWARE, null)
            isVerticalScrollBarEnabled = false
            isHorizontalScrollBarEnabled = false
            overScrollMode = WebView.OVER_SCROLL_NEVER

            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = false
                allowFileAccess = false
                allowContentAccess = false
                builtInZoomControls = false
                displayZoomControls = false
                setSupportZoom(false)
                useWideViewPort = true
                loadWithOverviewMode = true
                cacheMode = WebSettings.LOAD_NO_CACHE
            }

            webViewClient = object : WebViewClient() {
                override fun shouldOverrideUrlLoading(
                    view: WebView?,
                    request: WebResourceRequest?
                ): Boolean {
                    val url = request?.url?.toString().orEmpty()
                    return !url.startsWith(WELCOME_ASSET_URL)
                }
            }

            addJavascriptInterface(
                AuraWelcomeBridge(
                    onGetStarted = { platformId ->
                        if (!isExiting) {
                            isExiting = true
                            // Snapshot the WebView into a pure GPU bitmap so the upward slide exit
                            // runs at locked 60/120fps without live WebView surface lag.
                            exitSnapshot = captureWebViewSnapshot(this)
                            onPause()
                            onGetStarted(mapWelcomePlatform(platformId))
                        }
                    },
                    onOpenTerms = { legalPage = WelcomeLegalPage.TERMS },
                    onOpenPrivacy = { legalPage = WelcomeLegalPage.PRIVACY }
                ),
                "AuraWelcome"
            )

            loadUrl(WELCOME_ASSET_URL)
        }
    }

    DisposableEffect(webView) {
        onDispose {
            webView.removeJavascriptInterface("AuraWelcome")
            webView.stopLoading()
            webView.destroy()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070709))
            .testTag("welcome_screen")
    ) {
        val snapshot = exitSnapshot
        if (snapshot != null) {
            Image(
                bitmap = snapshot,
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            )
        } else {
            AndroidView(
                factory = { webView },
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            )
        }

        AnimatedVisibility(
            visible = legalPage != null,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(180))
        ) {
            BackHandler(enabled = legalPage != null) { legalPage = null }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color(0xFF1A1A1F), Color(0xFF0B0B0D), Color(0xFF000000))
                        )
                    )
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                when (legalPage) {
                    WelcomeLegalPage.TERMS -> TermsScreen(
                        isDarkMode = true,
                        onBack = { legalPage = null }
                    )
                    WelcomeLegalPage.PRIVACY -> PrivacyPolicyScreen(
                        isDarkMode = true,
                        onBack = { legalPage = null }
                    )
                    null -> Unit
                }
            }
        }
    }
}
