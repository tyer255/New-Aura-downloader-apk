package com.auradownloader.app

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Hardware-accelerated soft dual-shadow (neumorphic) modifier.
 * Avoids CPU BlurMaskFilter and per-frame Paint allocations so buttons and cards
 * remain butter-smooth on low-end and mid-range devices.
 */
fun Modifier.neumorphic(
    isLightMode: Boolean,
    cornerRadius: Dp = 16.dp,
    elevation: Dp = 6.dp,
    lightShadowColorLight: Color = Color.White,
    darkShadowColorLight: Color = Color.Black.copy(alpha = 0.15f),
    lightShadowColorDark: Color = Color.White.copy(alpha = 0.05f),
    darkShadowColorDark: Color = Color.Black.copy(alpha = 0.5f)
): Modifier = this.drawBehind {
    val lightShadow = if (isLightMode) lightShadowColorLight else lightShadowColorDark
    val darkShadow = if (isLightMode) darkShadowColorLight else darkShadowColorDark

    val spread = elevation.toPx() * 0.65f
    val baseOffset = elevation.toPx() * 0.35f
    val radius = cornerRadius.toPx()
    val corner = CornerRadius(radius, radius)

    // Outer soft dark shadow layers (bottom-right)
    drawRoundRect(
        color = darkShadow.copy(alpha = darkShadow.alpha * 0.38f),
        topLeft = Offset(baseOffset - spread * 0.15f, baseOffset - spread * 0.15f),
        size = Size(size.width + spread * 0.9f, size.height + spread * 0.9f),
        cornerRadius = CornerRadius(radius + spread * 0.45f, radius + spread * 0.45f)
    )
    drawRoundRect(
        color = darkShadow.copy(alpha = darkShadow.alpha * 0.58f),
        topLeft = Offset(baseOffset * 0.7f, baseOffset * 0.7f),
        size = Size(size.width + spread * 0.25f, size.height + spread * 0.25f),
        cornerRadius = CornerRadius(radius + spread * 0.15f, radius + spread * 0.15f)
    )

    // Subtle top-left highlight bevel
    drawRoundRect(
        color = lightShadow.copy(alpha = lightShadow.alpha * 0.55f),
        topLeft = Offset(-baseOffset * 0.45f, -baseOffset * 0.45f),
        size = size,
        cornerRadius = corner,
        style = Stroke(width = 1.dp.toPx())
    )
}

