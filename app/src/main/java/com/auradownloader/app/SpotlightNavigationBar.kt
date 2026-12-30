package com.auradownloader.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/**
 * VengeanceUI-inspired SpotlightNavbar adapted for Jetpack Compose bottom navigation:
 * - Spring-animated sliding ambience beam + soft downward spotlight cone above the active tab.
 * - Pointer-tracking radial spotlight glow that glides smoothly beneath the user's finger.
 * - Smooth icon/label color & subtle scale transitions for both Dark and Light modes.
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
    val barBg = if (isDarkMode) Color(0xFF0C0A09).copy(alpha = 0.94f) else Color.White.copy(alpha = 0.96f)
    val barBorder = if (isDarkMode) Color.White.copy(alpha = 0.12f) else Color(0xFFE2E8F0)
    val unselectedColor = if (isDarkMode) Color(0xFF888888) else Color(0xFF64748B)

    val animatedIndex by animateFloatAsState(
        targetValue = safeIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = 320f
        ),
        label = "spotlight_active_index"
    )

    var pointerHoverX by remember { mutableFloatStateOf(-1f) }
    var isPointerActive by remember { mutableStateOf(false) }
    val hoverAlpha by animateFloatAsState(
        targetValue = if (isPointerActive) 1f else 0f,
        animationSpec = tween(durationMillis = 200),
        label = "spotlight_hover_alpha"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .background(barBg)
            .navigationBarsPadding()
    ) {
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
                .clip(RoundedCornerShape(0.dp))
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pointerHoverX = down.position.x
                        isPointerActive = true
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                isPointerActive = false
                                break
                            }
                            pointerHoverX = change.position.x
                        }
                    }
                }
        ) {
            // Spotlight beam & pointer-tracking ambience layer
            Canvas(modifier = Modifier.fillMaxSize()) {
                val count = items.size.coerceAtLeast(1)
                val slotWidth = size.width / count
                val beamCenterX = (animatedIndex + 0.5f) * slotWidth

                // 1) Pointer hover radial spotlight glow under user touch
                if (hoverAlpha > 0.01f && pointerHoverX >= 0f) {
                    val hoverRadius = slotWidth * 0.72f
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                spotlightColor.copy(alpha = (if (isDarkMode) 0.16f else 0.08f) * hoverAlpha),
                                Color.Transparent
                            ),
                            center = Offset(pointerHoverX, size.height * 0.45f),
                            radius = hoverRadius
                        ),
                        center = Offset(pointerHoverX, size.height * 0.45f),
                        radius = hoverRadius
                    )
                }

                // 2) Active downward spotlight cone radiating from the top edge
                val topHalfWidth = 22.dp.toPx()
                val bottomHalfWidth = slotWidth * 0.46f
                val beamPath = Path().apply {
                    moveTo(beamCenterX - topHalfWidth, 0f)
                    lineTo(beamCenterX + topHalfWidth, 0f)
                    lineTo(beamCenterX + bottomHalfWidth, size.height)
                    lineTo(beamCenterX - bottomHalfWidth, size.height)
                    close()
                }
                drawPath(
                    path = beamPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = if (isDarkMode) 0.24f else 0.12f),
                            spotlightColor.copy(alpha = if (isDarkMode) 0.07f else 0.03f),
                            Color.Transparent
                        )
                    )
                )

                // 3) Soft radial white halo right beneath the top ambience bar
                val haloRadius = 46.dp.toPx()
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = if (isDarkMode) 0.36f else 0.16f),
                            Color.Transparent
                        ),
                        center = Offset(beamCenterX, 0f),
                        radius = haloRadius
                    ),
                    center = Offset(beamCenterX, 0f),
                    radius = haloRadius
                )

                // 4) Crisp glowing top indicator line
                val pillWidth = 36.dp.toPx()
                val pillHeight = 3.dp.toPx()
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            spotlightColor.copy(alpha = 0.25f),
                            spotlightColor,
                            spotlightColor.copy(alpha = 0.25f)
                        ),
                        startX = beamCenterX - pillWidth / 2f,
                        endX = beamCenterX + pillWidth / 2f
                    ),
                    topLeft = Offset(beamCenterX - pillWidth / 2f, 0f),
                    size = Size(pillWidth, pillHeight),
                    cornerRadius = CornerRadius(pillHeight, pillHeight)
                )
            }

            // Navigation items row
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEachIndexed { index, screen ->
                    val isSelected = index == safeIndex
                    val itemColor by animateColorAsState(
                        targetValue = if (isSelected) accentColor else unselectedColor,
                        animationSpec = tween(durationMillis = 220),
                        label = "nav_color_${screen.route}"
                    )
                    val itemScale by animateFloatAsState(
                        targetValue = if (isSelected) 1.07f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "nav_scale_${screen.route}"
                    )
                    val iconOffsetY by animateFloatAsState(
                        targetValue = if (isSelected) -1.5f else 0f,
                        animationSpec = spring(
                            dampingRatio = 0.72f,
                            stiffness = 320f
                        ),
                        label = "nav_lift_${screen.route}"
                    )

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("nav_tab_${screen.route}")
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(bounded = false, color = accentColor.copy(alpha = 0.25f))
                            ) { onItemSelected(screen) }
                            .padding(top = 6.dp, bottom = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = screen.icon,
                            contentDescription = screen.label,
                            tint = itemColor,
                            modifier = Modifier
                                .size(23.dp)
                                .graphicsLayer {
                                    scaleX = itemScale
                                    scaleY = itemScale
                                    translationY = iconOffsetY.dp.toPx()
                                }
                        )
                        Spacer(modifier = Modifier.height(3.dp))
                        Text(
                            text = screen.label,
                            color = itemColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
