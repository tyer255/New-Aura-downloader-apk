package com.auradownloader.app

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalViewConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import kotlin.math.abs

// Smooth VengeanceUI exponential-out glide: fast start, silky long deceleration, zero harsh snap.
private val SpotlightGlideEasing = CubicBezierEasing(0.16f, 1f, 0.3f, 1f)
private const val SPOTLIGHT_GLIDE_DURATION_MS = 460
private const val SPOTLIGHT_DRAG_FADE_MS = 220

/**
 * VengeanceUI-inspired SpotlightNavbar adapted for Jetpack Compose bottom navigation:
 * - Zero tap-flash: no instant radial spotlight burst or unbounded ripple on tap.
 * - Silky 460ms cubic-bezier sliding white beam (dark slate in Light Mode) driven purely
 *   in the draw phase so screen transitions never stutter or teleport the light.
 * - Continuous proximity illumination so icons & labels light up smoothly as the beam glides over them.
 * - Subtle pointer-tracking glow only when dragging horizontally across the bar.
 */
@Composable
fun SpotlightNavigationBar(
    items: List<Screen>,
    selectedIndex: Int,
    isDarkMode: Boolean,
    onItemSelected: (Screen) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeIndex = selectedIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
    val spotlightColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val accentColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val barBg = if (isDarkMode) Color(0xFF0C0A09).copy(alpha = 0.96f) else Color.White.copy(alpha = 0.96f)
    val barBorder = if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color(0xFFE2E8F0)
    val unselectedColor = if (isDarkMode) Color(0xFF7A7A80) else Color(0xFF64748B)

    val scope = rememberCoroutineScope()
    val viewConfig = LocalViewConfiguration.current

    // Optimistic active tab so the beam begins gliding immediately on tap without waiting for NavHost.
    var visualIndex by remember { mutableIntStateOf(safeIndex) }
    val beamProgress = remember { Animatable(safeIndex.toFloat()) }

    // Drag-only ambient glow (never flashes instantaneously on a simple tap).
    var dragX by remember { mutableFloatStateOf(-1f) }
    val dragGlowAlpha = remember { Animatable(0f) }

    fun animateBeamTo(targetIndex: Int) {
        val clamped = targetIndex.coerceIn(0, (items.size - 1).coerceAtLeast(0))
        visualIndex = clamped
        val distance = abs(beamProgress.value - clamped.toFloat()).coerceAtLeast(1f)
        // Slightly longer glide when jumping across multiple tabs (e.g. Home -> Settings).
        val duration = (SPOTLIGHT_GLIDE_DURATION_MS + ((distance - 1f) * 80f)).toInt().coerceIn(420, 620)
        scope.launch {
            beamProgress.animateTo(
                targetValue = clamped.toFloat(),
                animationSpec = tween(
                    durationMillis = duration,
                    easing = SpotlightGlideEasing
                )
            )
        }
    }

    val beamPath = remember { Path() }

    // Keep synced when route changes externally (Back press, selecting a platform, etc.).
    LaunchedEffect(safeIndex) {
        if (safeIndex != visualIndex) {
            animateBeamTo(safeIndex)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .navigationBarsPadding()
    ) {
        // Subtle top hairline divider
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(barBorder)
                .align(Alignment.TopCenter)
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clipToBounds()
                .pointerInput(viewConfig.touchSlop) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        var isDragging = false

                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (isDragging) {
                                    scope.launch {
                                        dragGlowAlpha.animateTo(0f, tween(SPOTLIGHT_DRAG_FADE_MS))
                                    }
                                }
                                break
                            }

                            val deltaX = abs(change.position.x - startX)
                            if (!isDragging && deltaX > viewConfig.touchSlop) {
                                isDragging = true
                                dragX = change.position.x
                                scope.launch {
                                    dragGlowAlpha.animateTo(1f, tween(160))
                                }
                            } else if (isDragging) {
                                dragX = change.position.x
                            }
                        }
                    }
                }
        ) {
            // Sliding ambience beam & cone layer (drawn strictly in draw phase — zero recomposition jitter).
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = items.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val beamCenterX = (beamProgress.value + 0.5f) * slotWidth

                // 1) Optional subtle drag-tracking spotlight (only visible during sideways drag).
                val currentDragAlpha = dragGlowAlpha.value
                if (currentDragAlpha > 0.01f && dragX >= 0f) {
                    val dragRadius = slotWidth * 0.6f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                spotlightColor.copy(alpha = (if (isDarkMode) 0.12f else 0.06f) * currentDragAlpha),
                                Color.Transparent
                            ),
                            center = Offset(dragX, size.height * 0.3f),
                            radius = dragRadius
                        ),
                        center = Offset(dragX, size.height * 0.3f),
                        radius = dragRadius
                    )
                }

                // 2) Single smooth diffused downward spotlight cone (reuses Path — zero GC churn)
                val topHalfWidth = 22.dp.toPx()
                val bottomHalfWidth = slotWidth * 0.48f
                beamPath.rewind()
                beamPath.moveTo(beamCenterX - topHalfWidth, 0f)
                beamPath.lineTo(beamCenterX + topHalfWidth, 0f)
                beamPath.lineTo(beamCenterX + bottomHalfWidth, size.height)
                beamPath.lineTo(beamCenterX - bottomHalfWidth, size.height)
                beamPath.close()
                drawPath(
                    path = beamPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = if (isDarkMode) 0.24f else 0.11f),
                            spotlightColor.copy(alpha = if (isDarkMode) 0.08f else 0.035f),
                            Color.Transparent
                        )
                    )
                )

                // 3) Soft radial halo right beneath the glowing top indicator line
                val haloRadius = 44.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = if (isDarkMode) 0.28f else 0.13f),
                            Color.Transparent
                        ),
                        center = Offset(beamCenterX, 0f),
                        radius = haloRadius
                    ),
                    center = Offset(beamCenterX, 0f),
                    radius = haloRadius
                )

                // 5) Crisp glowing top ambience bar sliding smoothly with the cone
                val pillWidth = 40.dp.toPx()
                val pillHeight = 2.75.dp.toPx()
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = 0.08f),
                            spotlightColor.copy(alpha = 0.92f),
                            spotlightColor,
                            spotlightColor.copy(alpha = 0.92f),
                            spotlightColor.copy(alpha = 0.08f)
                        ),
                        startX = beamCenterX - pillWidth / 2f,
                        endX = beamCenterX + pillWidth / 2f
                    ),
                    topLeft = Offset(beamCenterX - pillWidth / 2f, 0f),
                    size = Size(pillWidth, pillHeight),
                    cornerRadius = CornerRadius(pillHeight, pillHeight)
                )
            }

            // Navigation items row illuminated strictly in GPU layer phase — zero recompositions while gliding.
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, screen ->
                    val interactionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("nav_tab_${screen.route}")
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null
                            ) {
                                animateBeamTo(index)
                                onItemSelected(screen)
                            }
                            .padding(top = 6.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        // Shared GPU-only proximity transform container
                        Box(
                            modifier = Modifier.graphicsLayer {
                                val proximity = (1f - abs(beamProgress.value - index)).coerceIn(0f, 1f)
                                val eased = proximity * proximity * (3f - 2f * proximity)
                                val s = 1f + (0.07f * eased)
                                scaleX = s
                                scaleY = s
                                translationY = (-1.5f * eased).dp.toPx()
                            },
                            contentAlignment = Alignment.Center
                        ) {
                            // Unselected base layer (fades slightly as active layer lights up)
                            Column(
                                modifier = Modifier.graphicsLayer {
                                    val proximity = (1f - abs(beamProgress.value - index)).coerceIn(0f, 1f)
                                    val eased = proximity * proximity * (3f - 2f * proximity)
                                    alpha = 1f - (0.35f * eased)
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = screen.icon,
                                    contentDescription = screen.label,
                                    tint = unselectedColor,
                                    modifier = Modifier.size(23.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = screen.label,
                                    color = unselectedColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1
                                )
                            }
                            // Active illuminated overlay (crossfades strictly in GPU layer phase)
                            Column(
                                modifier = Modifier.graphicsLayer {
                                    val proximity = (1f - abs(beamProgress.value - index)).coerceIn(0f, 1f)
                                    alpha = proximity * proximity * (3f - 2f * proximity)
                                },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = screen.icon,
                                    contentDescription = null,
                                    tint = accentColor,
                                    modifier = Modifier.size(23.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = screen.label,
                                    color = accentColor,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
