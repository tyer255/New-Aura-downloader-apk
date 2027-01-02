package com.auradownloader.app

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class DownloadKeyPhase {
    IDLE,
    DOWNLOADING,
    DONE
}

private val DownloadKeyEase = CubicBezierEasing(0.32f, 0.72f, 0f, 1f)
private val EmeraldDoneBg = Color(0xFF059669)
private val ZipIdleBg = Color(0xFF1DB954)

/**
 * Tactile 3D download key inspired by @bidyut10/download-button.
 * Raised key sinks while pressed/downloading and settles into an emerald 3D key when done.
 * Icons crossfade in place (arrow -> spinner -> check) and labels stack cleanly without layout shift.
 */
@Composable
fun DownloadKeyButton(
    phase: DownloadKeyPhase,
    idleLabel: String,
    isDarkMode: Boolean,
    modifier: Modifier = Modifier,
    downloadingLabel: String = "Downloading...",
    doneLabel: String = "Downloaded",
    fileSize: String? = null,
    progressPercent: Int? = null,
    isZip: Boolean = false,
    trailingIcon: ImageVector? = null,
    trailingIconTint: Color = Color.Unspecified,
    compact: Boolean = false,
    cornerRadius: Dp = 12.dp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val isIdle = phase == DownloadKeyPhase.IDLE
    val isDownloading = phase == DownloadKeyPhase.DOWNLOADING
    val isDone = phase == DownloadKeyPhase.DONE
    val isDepressed = isDownloading || (isIdle && isPressed)

    val targetBg = when {
        isDone -> EmeraldDoneBg
        isDownloading -> if (isDarkMode) Color(0xFF171A21) else Color(0xFFF3F4F6)
        isZip -> if (isPressed) Color(0xFF16A34A) else ZipIdleBg
        isPressed -> if (isDarkMode) Color(0xFF1B1F27) else Color(0xFFF3F4F6)
        else -> if (isDarkMode) Color(0xFF232833) else Color(0xFFFAFAFA)
    }

    val targetFg = when {
        isDone -> Color.White
        isDownloading -> if (isDarkMode) Color(0xFFA1A1AA) else Color(0xFF737373)
        isZip -> Color.White
        isPressed -> if (isDarkMode) Color.White else Color(0xFF171717)
        else -> if (isDarkMode) Color(0xFFF1F5F9) else Color(0xFF3F3F46)
    }

    val targetSubFg = when {
        isDone -> Color.White.copy(alpha = 0.85f)
        isDownloading -> if (isDarkMode) Color(0xFF9CA3AF) else Color(0xFF737373)
        isZip -> Color.White.copy(alpha = 0.88f)
        else -> if (isDarkMode) Color(0xFF94A3B8) else Color(0xFF71717A)
    }

    val targetBorder = when {
        isDone -> Color.White.copy(alpha = 0.14f)
        isZip -> Color.White.copy(alpha = 0.16f)
        isDepressed -> if (isDarkMode) Color.White.copy(alpha = 0.05f) else Color.Black.copy(alpha = 0.06f)
        else -> if (isDarkMode) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.07f)
    }

    val containerColor by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(durationMillis = 300, easing = DownloadKeyEase),
        label = "download_key_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = targetFg,
        animationSpec = tween(durationMillis = 300, easing = DownloadKeyEase),
        label = "download_key_fg"
    )
    val subColor by animateColorAsState(
        targetValue = targetSubFg,
        animationSpec = tween(durationMillis = 300, easing = DownloadKeyEase),
        label = "download_key_sub"
    )
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(durationMillis = 300, easing = DownloadKeyEase),
        label = "download_key_border"
    )

    val outerElevation by animateDpAsState(
        targetValue = when {
            isDone -> 7.dp
            isDepressed -> 0.5.dp
            else -> 3.dp
        },
        animationSpec = tween(durationMillis = 280, easing = DownloadKeyEase),
        label = "download_key_elevation"
    )

    val sinkOffset by animateDpAsState(
        targetValue = if (isDepressed) 1.dp else 0.dp,
        animationSpec = tween(durationMillis = 220, easing = DownloadKeyEase),
        label = "download_key_sink"
    )

    // Smooth icon crossfades (300ms ease-out) in a fixed slot so nothing shifts.
    val arrowAlpha by animateFloatAsState(
        targetValue = if (isIdle) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = DownloadKeyEase),
        label = "icon_arrow_alpha"
    )
    val spinnerAlpha by animateFloatAsState(
        targetValue = if (isDownloading) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = DownloadKeyEase),
        label = "icon_spinner_alpha"
    )
    val checkAlpha by animateFloatAsState(
        targetValue = if (isDone) 1f else 0f,
        animationSpec = tween(durationMillis = 300, easing = DownloadKeyEase),
        label = "icon_check_alpha"
    )

    // Stacked label crossfades: outgoing fades out in 200ms, incoming waits 200ms then fades in over 300ms.
    val idleLabelAlpha by animateFloatAsState(
        targetValue = if (isIdle) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isIdle) 300 else 200,
            delayMillis = if (isIdle) 200 else 0,
            easing = DownloadKeyEase
        ),
        label = "label_idle_alpha"
    )
    val downloadingLabelAlpha by animateFloatAsState(
        targetValue = if (isDownloading) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isDownloading) 300 else 200,
            delayMillis = if (isDownloading) 200 else 0,
            easing = DownloadKeyEase
        ),
        label = "label_downloading_alpha"
    )
    val doneLabelAlpha by animateFloatAsState(
        targetValue = if (isDone) 1f else 0f,
        animationSpec = tween(
            durationMillis = if (isDone) 300 else 200,
            delayMillis = if (isDone) 200 else 0,
            easing = DownloadKeyEase
        ),
        label = "label_done_alpha"
    )

    val progressFraction by animateFloatAsState(
        targetValue = if (isDownloading && progressPercent != null) {
            (progressPercent.coerceIn(0, 100)) / 100f
        } else {
            0f
        },
        animationSpec = tween(durationMillis = 260, easing = DownloadKeyEase),
        label = "download_key_progress"
    )

    // Continuous spin only used visually when downloading.
    val spinTransition = rememberInfiniteTransition(label = "download_key_spin")
    val spinAngle by spinTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "download_key_spin_angle"
    )

    val shape = RoundedCornerShape(cornerRadius)
    val heightModifier = if (compact) {
        Modifier.minimumInteractiveComponentSize().height(38.dp)
    } else {
        Modifier.height(48.dp)
    }

    val topSheenAlpha = when {
        isDone -> 0.22f
        isDepressed -> 0f
        isZip -> 0.26f
        isDarkMode -> 0.09f
        else -> 0.65f
    }
    val topInsetShadowAlpha = when {
        isDepressed -> if (isDarkMode) 0.42f else 0.12f
        else -> 0f
    }
    val bottomDepthAlpha = when {
        isDone -> 0.34f
        isDepressed -> if (isDarkMode) 0.16f else 0.05f
        isZip -> 0.22f
        isDarkMode -> 0.32f
        else -> 0.09f
    }

    Box(
        modifier = modifier
            .graphicsLayer {
                translationY = sinkOffset.toPx()
            }
            .shadow(
                elevation = outerElevation,
                shape = shape,
                clip = false,
                ambientColor = if (isDone) Color.Black.copy(alpha = 0.28f) else Color.Black.copy(alpha = if (isDarkMode) 0.45f else 0.16f),
                spotColor = if (isDone) Color(0xFF047857).copy(alpha = 0.42f) else Color.Black.copy(alpha = if (isDarkMode) 0.55f else 0.20f)
            )
            .clip(shape)
            .background(containerColor, shape)
            .drawWithContent {
                drawContent()

                val r = cornerRadius.toPx()
                val h = size.height
                val w = size.width

                // Top specular sheen (raised or emerald done key)
                if (topSheenAlpha > 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.White.copy(alpha = topSheenAlpha), Color.Transparent),
                            startY = 0f,
                            endY = (h * 0.24f).coerceAtLeast(10f)
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w, (h * 0.24f).coerceAtLeast(10f))
                    )
                }

                // Top recessed inset shadow while pressed or downloading
                if (topInsetShadowAlpha > 0f) {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Black.copy(alpha = topInsetShadowAlpha), Color.Transparent),
                            startY = 0f,
                            endY = (h * 0.28f).coerceAtLeast(12f)
                        ),
                        topLeft = Offset.Zero,
                        size = Size(w, (h * 0.28f).coerceAtLeast(12f))
                    )
                }

                // Bottom inner key depth shadow
                if (bottomDepthAlpha > 0f) {
                    val depthH = (h * 0.26f).coerceAtLeast(10f)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = bottomDepthAlpha)),
                            startY = h - depthH,
                            endY = h
                        ),
                        topLeft = Offset(0f, h - depthH),
                        size = Size(w, depthH)
                    )
                }

                // Hairline progress bar along bottom edge during active DownloadManager progress
                if (isDownloading && progressFraction > 0.005f) {
                    val trackH = 2.5.dp.toPx()
                    drawRoundRect(
                        color = EmeraldDoneBg.copy(alpha = if (isDarkMode) 0.78f else 0.70f),
                        topLeft = Offset(0f, h - trackH),
                        size = Size(w * progressFraction, trackH),
                        cornerRadius = CornerRadius(r, r)
                    )
                }
            }
            .border(width = 1.dp, color = borderColor, shape = shape)
            .then(heightModifier)
            .clickable(
                enabled = true,
                role = Role.Button,
                interactionSource = interactionSource,
                indication = ripple(
                    color = if (isDone || isZip) Color.White.copy(alpha = 0.22f)
                    else if (isDarkMode) Color.White.copy(alpha = 0.14f)
                    else Color.Black.copy(alpha = 0.08f)
                ),
                onClick = {
                    if (phase == DownloadKeyPhase.IDLE) {
                        onClick()
                    }
                }
            )
            .semantics {
                liveRegion = LiveRegionMode.Polite
                stateDescription = when (phase) {
                    DownloadKeyPhase.IDLE -> idleLabel
                    DownloadKeyPhase.DOWNLOADING -> downloadingLabel
                    DownloadKeyPhase.DONE -> doneLabel
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 10.dp else 14.dp),
            horizontalArrangement = if (compact) Arrangement.Center else Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = if (compact) Modifier else Modifier.weight(1f)
            ) {
                // Fixed icon slot: arrow -> spinner -> check crossfade in place.
                Box(
                    modifier = Modifier.size(if (compact) 16.dp else 18.dp),
                    contentAlignment = Alignment.Center
                ) {
                    // ArrowDownToLine (idle)
                    Canvas(
                        modifier = Modifier
                            .size(if (compact) 14.dp else 15.dp)
                            .graphicsLayer { alpha = arrowAlpha }
                    ) {
                        val sw = 1.9.dp.toPx()
                        val w = size.width
                        val h = size.height
                        val cx = w / 2f
                        // Vertical stem
                        drawLine(
                            color = contentColor,
                            start = Offset(cx, h * 0.14f),
                            end = Offset(cx, h * 0.64f),
                            strokeWidth = sw,
                            cap = StrokeCap.Round
                        )
                        // Chevron
                        val chevron = Path().apply {
                            moveTo(w * 0.28f, h * 0.44f)
                            lineTo(cx, h * 0.68f)
                            lineTo(w * 0.72f, h * 0.44f)
                        }
                        drawPath(
                            path = chevron,
                            color = contentColor,
                            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                        // Baseline tray
                        drawLine(
                            color = contentColor,
                            start = Offset(w * 0.20f, h * 0.86f),
                            end = Offset(w * 0.80f, h * 0.86f),
                            strokeWidth = sw,
                            cap = StrokeCap.Round
                        )
                    }

                    // Loader2 spinner (downloading)
                    Canvas(
                        modifier = Modifier
                            .size(if (compact) 14.dp else 15.dp)
                            .graphicsLayer {
                                alpha = spinnerAlpha
                                rotationZ = spinAngle
                            }
                    ) {
                        val sw = 1.9.dp.toPx()
                        val inset = sw / 2f
                        drawArc(
                            color = contentColor,
                            startAngle = -90f,
                            sweepAngle = 270f,
                            useCenter = false,
                            topLeft = Offset(inset, inset),
                            size = Size(size.width - sw, size.height - sw),
                            style = Stroke(width = sw, cap = StrokeCap.Round)
                        )
                    }

                    // Check mark (done)
                    Canvas(
                        modifier = Modifier
                            .size(if (compact) 14.dp else 15.dp)
                            .graphicsLayer { alpha = checkAlpha }
                    ) {
                        val sw = 2.4.dp.toPx()
                        val w = size.width
                        val h = size.height
                        val check = Path().apply {
                            moveTo(w * 0.16f, h * 0.52f)
                            lineTo(w * 0.40f, h * 0.76f)
                            lineTo(w * 0.84f, h * 0.26f)
                        }
                        drawPath(
                            path = check,
                            color = contentColor,
                            style = Stroke(width = sw, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(if (compact) 6.dp else 10.dp))

                // Stacked labels in one cell — outgoing fades out before incoming fades in.
                Box(contentAlignment = Alignment.CenterStart) {
                    val labelStyle = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelLarge
                    val labelWeight = if (compact) FontWeight.SemiBold else FontWeight.SemiBold

                    Text(
                        text = idleLabel,
                        color = contentColor,
                        style = labelStyle,
                        fontWeight = labelWeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer { alpha = idleLabelAlpha }
                    )
                    Text(
                        text = downloadingLabel,
                        color = contentColor,
                        style = labelStyle,
                        fontWeight = labelWeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer { alpha = downloadingLabelAlpha }
                    )
                    Text(
                        text = doneLabel,
                        color = contentColor,
                        style = labelStyle,
                        fontWeight = labelWeight,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.graphicsLayer { alpha = doneLabelAlpha }
                    )
                }
            }

            if (!compact) {
                Spacer(modifier = Modifier.width(8.dp))
                Box(contentAlignment = Alignment.CenterEnd) {
                    // Idle trailing metadata (size + subtle format icon)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.graphicsLayer { alpha = idleLabelAlpha }
                    ) {
                        if (!fileSize.isNullOrBlank()) {
                            Text(
                                text = fileSize,
                                color = subColor,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.5.sp
                            )
                            if (trailingIcon != null) {
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                        }
                        if (trailingIcon != null) {
                            Icon(
                                imageVector = trailingIcon,
                                contentDescription = null,
                                tint = if (trailingIconTint == Color.Unspecified) subColor else trailingIconTint,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Downloading trailing percentage
                    if (progressPercent != null && progressPercent > 0) {
                        Text(
                            text = "${progressPercent.coerceIn(0, 100)}%",
                            color = subColor,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.graphicsLayer { alpha = downloadingLabelAlpha }
                        )
                    }
                }
            }
        }
    }
}
