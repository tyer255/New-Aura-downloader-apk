package com.auradownloader.app

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/**
 * Motion tokens adapted from the 21ar/open-ui interaction methodology:
 * 1) Trigger  — instant tactile detent locked to pointer down/up.
 * 2) Anchor   — continuous visual identity across state swaps.
 * 3) Settle   — damped, interruptible GPU-only springs (zero idle loops, zero CPU blurs).
 */
object OpenUiSprings {
    val Tactile = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = Spring.StiffnessMedium
    )
    val Snappy = spring<Float>(
        dampingRatio = 0.72f,
        stiffness = Spring.StiffnessMediumLow
    )
    val Gentle = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessLow
    )
}

/**
 * Instant, interruptible spring press detent driven strictly in the GPU graphicsLayer phase.
 * Uses requireUnconsumed = false so inner clickables, ripples, and scroll containers work untouched.
 */
fun Modifier.openUiSpringPress(
    pressedScale: Float = 0.94f,
    enabled: Boolean = true
): Modifier = composed {
    if (!enabled) return@composed this
    var isPressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (isPressed) pressedScale else 1f,
        animationSpec = OpenUiSprings.Tactile,
        label = "open_ui_press_scale"
    )
    this
        .pointerInput(enabled) {
            awaitPointerEventScope {
                while (true) {
                    awaitFirstDown(requireUnconsumed = false)
                    isPressed = true
                    waitForUpOrCancellation()
                    isPressed = false
                }
            }
        }
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
        }
}

/**
 * Single-shot light sweep triggered only when [triggerKey] changes (never loops while idle).
 * Ideal for confirming an auto-detected link paste or platform anchor lock-in.
 */
fun Modifier.openUiTriggerSweep(
    triggerKey: Any?,
    tint: Color
): Modifier = composed {
    val sweep = remember { Animatable(1.5f) }
    var hasMounted by remember { mutableStateOf(false) }

    LaunchedEffect(triggerKey) {
        if (!hasMounted) {
            hasMounted = true
            return@LaunchedEffect
        }
        if (triggerKey != null) {
            sweep.snapTo(-0.45f)
            sweep.animateTo(
                targetValue = 1.45f,
                animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing)
            )
        }
    }

    this.drawWithContent {
        drawContent()
        val p = sweep.value
        if (p > -0.4f && p < 1.4f) {
            val bandWidth = size.width * 0.42f
            val centerX = size.width * p
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(
                        Color.Transparent,
                        tint.copy(alpha = 0.24f),
                        Color.White.copy(alpha = 0.16f),
                        Color.Transparent
                    ),
                    start = Offset(centerX - bandWidth, 0f),
                    end = Offset(centerX + bandWidth, size.height)
                )
            )
        }
    }
}

/**
 * Subtle one-shot spring arrival settle for cards/rows entering composition.
 */
@Composable
fun rememberOpenUiArrivalOffset(triggerKey: Any?): Float {
    val progress = remember(triggerKey) { Animatable(0f) }
    LaunchedEffect(triggerKey) {
        progress.animateTo(
            targetValue = 1f,
            animationSpec = OpenUiSprings.Snappy
        )
    }
    return progress.value
}

/**
 * GPU-only staggered spring arrival for section headers, cards, and bottom-sheet rows.
 * Reads animation progress strictly inside graphicsLayer so entering a screen never triggers
 * per-frame recompositions or layout passes.
 */
fun Modifier.openUiStaggeredArrival(
    index: Int = 0,
    triggerKey: Any? = Unit,
    offsetYDp: Float = 16f,
    staggerMs: Long = 32L,
    initialScale: Float = 0.96f
): Modifier = composed {
    val progress = remember(triggerKey) { Animatable(0f) }
    val offsetYPx = with(LocalDensity.current) { offsetYDp.dp.toPx() }
    val cappedIndex = index.coerceIn(0, 7)

    LaunchedEffect(triggerKey) {
        if (cappedIndex > 0 && staggerMs > 0L) {
            delay(cappedIndex * staggerMs)
        }
        progress.animateTo(
            targetValue = 1f,
            animationSpec = OpenUiSprings.Snappy
        )
    }

    this.graphicsLayer {
        val p = progress.value
        val clampedAlpha = p.coerceIn(0f, 1f)
        val scale = initialScale + (1f - initialScale) * p
        alpha = clampedAlpha
        translationY = (1f - p) * offsetYPx
        scaleX = scale
        scaleY = scale
    }
}
