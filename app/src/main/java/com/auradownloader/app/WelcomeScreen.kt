package com.auradownloader.app

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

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
        // Opaque welcome backdrop needs no alpha channel — RGB_565 halves bitmap memory.
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.RGB_565)
        val canvas = Canvas(bmp)
        view.draw(canvas)
        bmp.asImageBitmap()
    } catch (_: Throwable) {
        null
    }
}

private fun safelyDestroyWebView(webView: WebView) {
    try {
        webView.stopLoading()
        webView.removeJavascriptInterface("AuraWelcome")
        webView.loadUrl("about:blank")
        webView.onPause()
        (webView.parent as? ViewGroup)?.removeView(webView)
        webView.clearHistory()
        webView.removeAllViews()
        webView.destroy()
    } catch (_: Throwable) {
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun WelcomeScreen(
    onGetStarted: (Platform) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var legalPage by remember { mutableStateOf<WelcomeLegalPage?>(null) }
    var exitSnapshot by remember { mutableStateOf<ImageBitmap?>(null) }
    var isExiting by remember { mutableStateOf(false) }
    var renderProcessFailed by remember { mutableStateOf(false) }
    val destroyedFlag = remember { booleanArrayOf(false) }

    val webView = remember(context) {
        WebView(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(android.graphics.Color.parseColor("#070709"))
            // Keep default layer type: WebView already uses its own GPU compositor,
            // and forcing LAYER_TYPE_HARDWARE doubles VRAM and can trigger renderer kills.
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

                override fun onRenderProcessGone(
                    view: WebView?,
                    detail: RenderProcessGoneDetail?
                ): Boolean {
                    if (view != null && !destroyedFlag[0]) {
                        destroyedFlag[0] = true
                        safelyDestroyWebView(view)
                    }
                    renderProcessFailed = true
                    return true
                }
            }

            addJavascriptInterface(
                AuraWelcomeBridge(
                    onGetStarted = { platformId ->
                        if (!isExiting) {
                            isExiting = true
                            if (!destroyedFlag[0] && !renderProcessFailed) {
                                // Snapshot the WebView into a bitmap so the upward slide exit
                                // runs smoothly without live WebView surface lag.
                                exitSnapshot = captureWebViewSnapshot(this)
                            }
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

    DisposableEffect(lifecycleOwner, webView) {
        val observer = LifecycleEventObserver { _, event ->
            if (destroyedFlag[0] || renderProcessFailed) return@LifecycleEventObserver
            when (event) {
                Lifecycle.Event.ON_PAUSE -> webView.onPause()
                Lifecycle.Event.ON_RESUME -> if (!isExiting) webView.onResume()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            if (!destroyedFlag[0]) {
                destroyedFlag[0] = true
                safelyDestroyWebView(webView)
            }
        }
    }

    // Also guard WebView renderer priority on Android 8+ so it isn't aggressively killed while visible.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !destroyedFlag[0] && !renderProcessFailed) {
        DisposableEffect(webView) {
            try {
                webView.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true)
            } catch (_: Throwable) {
            }
            onDispose { }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070709))
            .testTag("welcome_screen")
    ) {
        val snapshot = exitSnapshot
        when {
            snapshot != null -> {
                Image(
                    bitmap = snapshot,
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                )
            }
            renderProcessFailed -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 32.dp)
                        .statusBarsPadding()
                        .navigationBarsPadding(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Aura Downloader",
                        color = Color.White,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        ),
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Save videos, photos, GIFs, and audio from 30+ platforms in original quality.",
                        color = Color.White.copy(alpha = 0.7f),
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(28.dp))
                    Button(
                        onClick = {
                            if (!isExiting) {
                                isExiting = true
                                onGetStarted(Platform.YOUTUBE)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color(0xFF0F172A)
                        ),
                        modifier = Modifier
                            .widthIn(max = 320.dp)
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("welcome_fallback_get_started_button")
                    ) {
                        Text(
                            text = "Get Started",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
            else -> {
                AndroidView(
                    factory = { webView },
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                )
            }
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
