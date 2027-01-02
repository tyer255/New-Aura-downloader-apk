package com.auradownloader.app

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class WelcomeLegalPage { TERMS, PRIVACY }

private data class WelcomeCardSpec(
    val platform: Platform,
    val handle: String,
    val desc: String,
    val ambientColor: Color
)

private val WelcomeCards = listOf(
    WelcomeCardSpec(
        platform = Platform.INSTAGRAM,
        handle = "@Instagram",
        desc = "Reels, Stories & Posts",
        ambientColor = Color(0xFFE1306C)
    ),
    WelcomeCardSpec(
        platform = Platform.TIKTOK,
        handle = "@TikTok",
        desc = "No Watermark HD Video",
        ambientColor = Color(0xFF25F4EE)
    ),
    WelcomeCardSpec(
        platform = Platform.YOUTUBE,
        handle = "@YouTube",
        desc = "4K Video & Shorts",
        ambientColor = Color(0xFFFF0033)
    ),
    WelcomeCardSpec(
        platform = Platform.X,
        handle = "@X",
        desc = "Clips, GIFs & Media",
        ambientColor = Color(0xFF94A3B8)
    ),
    WelcomeCardSpec(
        platform = Platform.FACEBOOK,
        handle = "@Facebook",
        desc = "Watch Reels & Videos",
        ambientColor = Color(0xFF1877F2)
    ),
    WelcomeCardSpec(
        platform = Platform.PINTEREST,
        handle = "@Pinterest",
        desc = "HD Pins & Video Ideas",
        ambientColor = Color(0xFFE60023)
    )
)

private fun modInt(n: Int, m: Int): Int = ((n % m) + m) % m

private fun wrappedOffset(index: Int, ref: Float, total: Int): Float {
    var d = ((index - ref) % total + total) % total
    if (d >= total / 2f) d -= total
    return d
}

private fun lerpFloat(a: Float, b: Float, t: Float): Float = a + (b - a) * t

/**
 * Pure native Jetpack Compose Welcome screen matching the fanned card carousel,
 * ambient glow, copy hierarchy, shiny orange-gleam Get Started CTA, and legal overlay.
 * Zero WebView / Chromium usage — eliminates renderer crashes and enables 60/120fps shutter exit.
 */
@Composable
fun WelcomeScreen(
    onGetStarted: (Platform) -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var legalPage by remember { mutableStateOf<WelcomeLegalPage?>(null) }
    var isExiting by remember { mutableStateOf(false) }

    val total = WelcomeCards.size
    var targetIndex by remember { mutableIntStateOf(0) }
    val carouselPosition = remember { Animatable(0f) }

    val activeCardIndex = modInt(targetIndex, total)
    val activeCard = WelcomeCards[activeCardIndex]
    val ambientColor by animateColorAsState(
        targetValue = activeCard.ambientColor,
        animationSpec = tween(durationMillis = 420),
        label = "welcome_ambient_color"
    )

    val carouselSpring = remember {
        spring<Float>(
            dampingRatio = 0.84f,
            stiffness = 195f
        )
    }

    fun settleTo(newTarget: Int, initialVelocity: Float = 0f) {
        targetIndex = newTarget
        scope.launch {
            carouselPosition.animateTo(
                targetValue = newTarget.toFloat(),
                animationSpec = carouselSpring,
                initialVelocity = initialVelocity
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF0B0B0D), Color(0xFF0D0D10), Color(0xFF070709))
                )
            )
            .testTag("welcome_screen"),
        contentAlignment = Alignment.Center
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 440.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            val isCompactHeight = maxHeight < 700.dp
            val stageHeight: Dp = if (isCompactHeight) 252.dp else 306.dp
            val cardWidth: Dp = if (isCompactHeight) 176.dp else 196.dp
            val cardHeight: Dp = if (isCompactHeight) 224.dp else 248.dp
            val spreadPx = with(density) {
                (maxWidth.value * 0.31f).coerceIn(102f, 122f).dp.toPx()
            }
            val dragSensitivityPx = with(density) {
                (maxWidth.value * 0.48f).coerceIn(155f, 195f).dp.toPx()
            }
            val liftNeg24Px = with(density) { 24.dp.toPx() }
            val liftPos20Px = with(density) { 20.dp.toPx() }
            val liftBasePx = with(density) { 6.dp.toPx() }
            val liftNeg42Px = with(density) { 42.dp.toPx() }
            val liftPos44Px = with(density) { 44.dp.toPx() }

            var smoothedVelocityPx by remember { mutableFloatStateOf(0f) }
            var dragAccumPx by remember { mutableFloatStateOf(0f) }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = if (isCompactHeight) 18.dp else 22.dp,
                        vertical = if (isCompactHeight) 16.dp else 24.dp
                    ),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Region 1: Interactive Fanned Social Media Card Carousel
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(stageHeight)
                        .drawBehind {
                            val radius = size.minDimension * 0.62f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        ambientColor.copy(alpha = 0.14f),
                                        ambientColor.copy(alpha = 0.04f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                                    radius = radius
                                ),
                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                radius = radius
                            )
                        }
                        .pointerInput(dragSensitivityPx) {
                            var lastDragTime = 0L
                            detectHorizontalDragGestures(
                                onDragStart = {
                                    dragAccumPx = 0f
                                    smoothedVelocityPx = 0f
                                    lastDragTime = System.nanoTime()
                                },
                                onHorizontalDrag = { change, dragAmount ->
                                    change.consume()
                                    val now = System.nanoTime()
                                    val elapsedMs = ((now - lastDragTime) / 1_000_000f).coerceAtLeast(1f)
                                    lastDragTime = now
                                    val instVel = dragAmount / elapsedMs
                                    smoothedVelocityPx = smoothedVelocityPx * 0.55f + instVel * 0.45f
                                    dragAccumPx += dragAmount
                                    val desired = targetIndex - dragAccumPx / dragSensitivityPx
                                    scope.launch { carouselPosition.snapTo(desired) }
                                },
                                onDragEnd = {
                                    val nextTarget = when {
                                        dragAccumPx < -40f || smoothedVelocityPx < -0.35f -> targetIndex + 1
                                        dragAccumPx > 40f || smoothedVelocityPx > 0.35f -> targetIndex - 1
                                        else -> targetIndex
                                    }
                                    val flingVel = (-smoothedVelocityPx * 3.2f).coerceIn(-6.5f, 6.5f)
                                    settleTo(nextTarget, flingVel)
                                    dragAccumPx = 0f
                                },
                                onDragCancel = {
                                    settleTo(targetIndex, 0f)
                                    dragAccumPx = 0f
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val pos = carouselPosition.value
                    WelcomeCards.forEachIndexed { idx, spec ->
                        val d = wrappedOffset(idx, pos, total)
                        val absD = abs(d)
                        val sign = if (d < 0f) -1f else 1f

                        val tx: Float
                        val ty: Float
                        val rot: Float
                        val sc: Float
                        val al: Float
                        val z: Float

                        if (absD <= 1f) {
                            tx = d * spreadPx
                            ty = if (d < 0f) lerpFloat(-liftBasePx, -liftNeg24Px, absD) else lerpFloat(-liftBasePx, liftPos20Px, absD)
                            rot = d * 11.5f
                            sc = lerpFloat(1f, 0.86f, absD)
                            al = lerpFloat(1f, 0.62f, absD)
                            z = if (absD < 0.5f) 10f else 5f
                        } else if (absD <= 2f) {
                            val t = absD - 1f
                            tx = sign * lerpFloat(spreadPx, spreadPx * 1.65f, t)
                            ty = if (d < 0f) lerpFloat(-liftNeg24Px, -liftNeg42Px, t) else lerpFloat(liftPos20Px, liftPos44Px, t)
                            rot = sign * lerpFloat(11.5f, 19f, t)
                            sc = lerpFloat(0.86f, 0.72f, t)
                            al = lerpFloat(0.62f, 0f, t)
                            z = 1f
                        } else {
                            tx = sign * spreadPx * 1.65f
                            ty = if (d < 0f) -liftNeg42Px else liftPos44Px
                            rot = sign * 19f
                            sc = 0.72f
                            al = 0f
                            z = 0f
                        }

                        if (al > 0.01f) {
                            WelcomePlatformCard(
                                spec = spec,
                                width = cardWidth,
                                height = cardHeight,
                                isCompact = isCompactHeight,
                                modifier = Modifier
                                    .zIndex(z)
                                    .graphicsLayer {
                                        translationX = tx
                                        translationY = ty
                                        rotationZ = rot
                                        scaleX = sc
                                        scaleY = sc
                                        alpha = al
                                    }
                                    .clickable(
                                        interactionSource = remember { MutableInteractionSource() },
                                        indication = null
                                    ) {
                                        val offsetToCenter = wrappedOffset(idx, targetIndex.toFloat(), total).roundToInt()
                                        if (offsetToCenter != 0) {
                                            settleTo(targetIndex + offsetToCenter)
                                        }
                                    }
                            )
                        }
                    }
                }

                // Region 2: Copy Region (Badge, Headline, Subtitle)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 4.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(Color(0xFFF3DFD3), Color(0xFFDFC2B8))
                                    )
                                )
                                .padding(horizontal = 9.dp, vertical = 3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = null,
                                tint = Color(0xFF161414),
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "4K HD",
                                color = Color(0xFF161414),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.2.sp
                            )
                        }
                        Text(
                            text = "Downloader",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = buildAnnotatedString {
                            append("Save Videos\nWithout Limits")
                            withStyle(SpanStyle(color = Color.White.copy(alpha = 0.48f))) {
                                append(".")
                            }
                        },
                        color = Color.White,
                        fontSize = if (isCompactHeight) 28.sp else 32.sp,
                        lineHeight = if (isCompactHeight) 32.sp else 36.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.9).sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Download videos, reels, and shorts in HD.",
                        color = Color.White.copy(alpha = 0.56f),
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        textAlign = TextAlign.Center
                    )
                }

                // Region 3: Action Region (Feature Card, Shiny CTA Button, Legal Links)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (isCompactHeight) 11.dp else 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(20.dp),
                        color = Color.White.copy(alpha = 0.045f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text(
                                    text = "All Platforms",
                                    color = Color.White,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Fast downloads from ${Platform.entries.size} apps",
                                    color = Color.White.copy(alpha = 0.52f),
                                    fontSize = 12.5.sp
                                )
                            }
                            Text(
                                text = buildAnnotatedString {
                                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.SemiBold)) {
                                        append("100% ")
                                    }
                                    withStyle(SpanStyle(color = Color.White.copy(alpha = 0.48f), fontWeight = FontWeight.Medium)) {
                                        append("/Free")
                                    }
                                },
                                fontSize = 15.sp
                            )
                        }
                    }

                    ShinyGetStartedButton(
                        enabled = !isExiting,
                        onClick = {
                            if (!isExiting) {
                                isExiting = true
                                onGetStarted(activeCard.platform)
                            }
                        }
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { legalPage = WelcomeLegalPage.TERMS }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("welcome_terms_link"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Terms of use",
                                color = Color.White.copy(alpha = 0.48f),
                                fontSize = 12.5.sp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(12.dp)
                                .background(Color.White.copy(alpha = 0.22f))
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { legalPage = WelcomeLegalPage.PRIVACY }
                                .padding(horizontal = 10.dp, vertical = 8.dp)
                                .testTag("welcome_privacy_link"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Privacy policy",
                                color = Color.White.copy(alpha = 0.48f),
                                fontSize = 12.5.sp
                            )
                        }
                    }
                }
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

@Composable
private fun WelcomePlatformCard(
    spec: WelcomeCardSpec,
    width: Dp,
    height: Dp,
    isCompact: Boolean,
    modifier: Modifier = Modifier
) {
    val outerShape = RoundedCornerShape(30.dp)
    val wellShape = RoundedCornerShape(24.dp)
    val wellHeight = if (isCompact) 146.dp else 164.dp
    val iconSize = if (isCompact) 66.dp else 74.dp

    Column(
        modifier = modifier
            .width(width)
            .height(height)
            .clip(outerShape)
            .background(
                Brush.verticalGradient(
                    colorStops = arrayOf(
                        0.0f to Color(0xFA26262C),
                        0.54f to Color(0xFA1C1C20),
                        0.74f to Color(0xEB5C5E68),
                        1.0f to Color(0xE0767882)
                    )
                )
            )
            .border(1.dp, Color.White.copy(alpha = 0.2f), outerShape)
            .padding(6.dp)
    ) {
        // Inner matte-black micro-dot recessed well
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(wellHeight)
                .clip(wellShape)
                .background(Color(0xFF0E0E11))
                .border(1.dp, Color.White.copy(alpha = 0.1f), wellShape)
                .drawBehind {
                    val dotSpacing = 5.dp.toPx()
                    val dotRadius = 0.75.dp.toPx()
                    val dotColor = Color.White.copy(alpha = 0.085f)
                    var y = dotSpacing / 2f
                    while (y < size.height) {
                        var x = dotSpacing / 2f
                        while (x < size.width) {
                            drawCircle(color = dotColor, radius = dotRadius, center = Offset(x, y))
                            x += dotSpacing
                        }
                        y += dotSpacing
                    }
                }
        ) {
            // Top-left download arrow badge concentrically aligned with the 24.dp well
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
                    .size(30.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.07f))
                    .border(1.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(15.dp)
                )
            }

            WelcomeBrandIcon(
                platform = spec.platform,
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(top = 6.dp)
                    .size(iconSize)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = spec.handle,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = spec.desc,
                color = Color.White.copy(alpha = 0.82f),
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Crisp, solid glossy platform tile matching the original Welcome carousel icons
 * (no translucent glass wash or red/pink radial glow behind the logo).
 */
@Composable
private fun WelcomeBrandIcon(
    platform: Platform,
    modifier: Modifier = Modifier
) {
    val tileShape = RoundedCornerShape(percent = 28)
    val tileBrush = remember(platform) {
        when (platform) {
            Platform.INSTAGRAM -> Brush.linearGradient(
                colors = listOf(
                    Color(0xFF4C35DE),
                    Color(0xFF833AB4),
                    Color(0xFFE1306C),
                    Color(0xFFF97316),
                    Color(0xFFFFD55C)
                ),
                start = Offset(Float.POSITIVE_INFINITY, 0f),
                end = Offset(0f, Float.POSITIVE_INFINITY)
            )
            Platform.TIKTOK -> Brush.linearGradient(
                colors = listOf(Color(0xFF272A35), Color(0xFF111218))
            )
            Platform.YOUTUBE -> Brush.linearGradient(
                colors = listOf(Color(0xFFFF304F), Color(0xFFE60023), Color(0xFF8C0015))
            )
            Platform.X -> Brush.linearGradient(
                colors = listOf(Color(0xFF474D5D), Color(0xFF222530), Color(0xFF12141A))
            )
            Platform.FACEBOOK -> Brush.linearGradient(
                colors = listOf(Color(0xFF3B9AFF), Color(0xFF1877F2), Color(0xFF0B46A8))
            )
            Platform.PINTEREST -> Brush.linearGradient(
                colors = listOf(Color(0xFFFF4B4B), Color(0xFFE60023), Color(0xFF7A0715))
            )
            else -> Brush.linearGradient(
                colors = listOf(platform.brandColor, platform.brandColor)
            )
        }
    }
    val rimBrush = remember(platform) {
        if (platform == Platform.TIKTOK) {
            Brush.linearGradient(
                colors = listOf(Color(0xFF25F4EE), Color.White.copy(alpha = 0.4f), Color(0xFFFE2C55))
            )
        } else {
            Brush.linearGradient(
                colors = listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.16f))
            )
        }
    }

    Box(
        modifier = modifier
            .clip(tileShape)
            .background(tileBrush)
            .border(if (platform == Platform.TIKTOK) 1.4.dp else 1.dp, rimBrush, tileShape),
        contentAlignment = Alignment.Center
    ) {
        if (platform != Platform.TIKTOK) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.55f)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = 0.30f), Color.Transparent)
                        )
                    )
            )
        }

        val iconModifier = Modifier
            .fillMaxSize()
            .padding(14.dp)

        if (platform == Platform.TIKTOK) {
            Icon(
                painter = painterResource(id = platform.iconResId),
                contentDescription = null,
                tint = Color(0xFF25F4EE),
                modifier = iconModifier.offset(x = (-1.6).dp, y = (-1.2).dp)
            )
            Icon(
                painter = painterResource(id = platform.iconResId),
                contentDescription = null,
                tint = Color(0xFFFE2C55),
                modifier = iconModifier.offset(x = 1.6.dp, y = 1.2.dp)
            )
        }

        Icon(
            painter = painterResource(id = platform.iconResId),
            contentDescription = platform.displayName,
            tint = Color.White,
            modifier = iconModifier
        )
    }
}

@Composable
private fun ShinyGetStartedButton(
    enabled: Boolean,
    onClick: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "welcome_cta_gleam")
    val phase by transition.animateFloat(
        initialValue = -0.35f,
        targetValue = 1.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "welcome_cta_phase"
    )
    val shape = RoundedCornerShape(32.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .openUiSpringPress(pressedScale = 0.96f, enabled = enabled)
            .clip(shape)
            .background(Color.Black)
            .drawWithContent {
                drawContent()
                val strokeWidth = 1.5.dp.toPx()
                val corner = 32.dp.toPx()
                val sweepX = size.width * phase
                val band = size.width * 0.36f
                // Base subtle hairline border
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.14f),
                    topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                    size = Size(size.width - strokeWidth, size.height - strokeWidth),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = strokeWidth)
                )
                // Moving orange-to-white gleam border matching welcome.html shiny button
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFFF5F00),
                            Color(0xFFFF9253),
                            Color.White.copy(alpha = 0.9f),
                            Color(0xFFFF5F00),
                            Color.Transparent
                        ),
                        start = Offset(sweepX - band, 0f),
                        end = Offset(sweepX + band, size.height)
                    ),
                    topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f),
                    size = Size(size.width - strokeWidth, size.height - strokeWidth),
                    cornerRadius = CornerRadius(corner, corner),
                    style = Stroke(width = strokeWidth * 1.15f)
                )
                // Soft inner ambient gleam along the lower rim
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0xFFFF5F00).copy(alpha = 0.16f)
                        ),
                        startY = size.height * 0.45f,
                        endY = size.height
                    ),
                    cornerRadius = CornerRadius(corner, corner)
                )
            }
            .clickable(enabled = enabled, onClick = onClick)
            .testTag("welcome_get_started_button"),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Get Started",
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                letterSpacing = (-0.2).sp
            ),
            color = Color.White
        )
    }
}
