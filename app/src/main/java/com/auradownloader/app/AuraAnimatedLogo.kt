package com.auradownloader.app

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

private data class WordmarkGlyph(
    val offsetX: Float,
    val path: Path
)

private const val GLYPH_SCALE = 0.08988f
private const val WORDMARK_ORIGIN_X = 312f
private const val WORDMARK_ORIGIN_Y = 230.6f
private const val WORDMARK_WIDTH = 817f
private const val ICON_SIZE_UNIT = 200f
private const val ICON_TOP_UNIT = 100f
private const val ICON_GAP_UNIT = 44f
private const val ICON_CORNER_RADIUS_UNIT = 44f
private const val TOTAL_LOCKUP_UNITS = ICON_SIZE_UNIT + ICON_GAP_UNIT + WORDMARK_WIDTH // 1061f

private val RevealEasing = CubicBezierEasing(0.65f, 0f, 0.35f, 1f)

/**
 * Exact vector glyph paths from the supplied AURA Downloader animated brand SVG.
 * Parsed once into Compose [Path] objects so animation frames incur zero allocations.
 */
private fun buildWordmarkGlyphs(): List<WordmarkGlyph> {
    val raw = listOf(
        // AURA (bold)
        0.0f to "M499 124H237L195 0H16L270 702H468L722 0H541ZM455 256 368 513 282 256Z",
        66.2f to "M230 702V282Q230 219 261.0 185.0Q292 151 352 151Q412 151 444.0 185.0Q476 219 476 282V702H647V283Q647 189 607.0 124.0Q567 59 499.5 26.0Q432 -7 349 -7Q266 -7 200.5 25.5Q135 58 97.0 123.5Q59 189 59 283V702Z",
        129.6f to "M420 0 274 265H233V0H62V702H349Q432 702 490.5 673.0Q549 644 578.0 593.5Q607 543 607 481Q607 411 567.5 356.0Q528 301 451 278L613 0ZM233 386H339Q386 386 409.5 409.0Q433 432 433 474Q433 514 409.5 537.0Q386 560 339 560H233Z",
        188.2f to "M499 124H237L195 0H16L270 702H468L722 0H541ZM455 256 368 513 282 256Z",
        // Downloader (regular)
        273.5f to "M671 345Q671 239 625.5 161.0Q580 83 496.5 41.5Q413 0 302 0H75V695H302Q413 695 496.5 652.5Q580 610 625.5 530.5Q671 451 671 345ZM554 345Q554 466 489.0 534.0Q424 602 302 602H189V93H302Q424 93 489.0 159.0Q554 225 554 345Z",
        337.2f to "M38 276Q38 360 75.0 425.0Q112 490 176.0 525.0Q240 560 319 560Q398 560 462.0 525.0Q526 490 563.0 425.0Q600 360 600 276Q600 192 562.0 127.0Q524 62 458.5 26.5Q393 -9 314 -9Q236 -9 173.0 26.5Q110 62 74.0 126.5Q38 191 38 276ZM483 276Q483 336 460.0 377.5Q437 419 399.0 440.0Q361 461 317 461Q273 461 235.5 440.0Q198 419 176.0 377.5Q154 336 154 276Q154 187 199.5 138.5Q245 90 314 90Q358 90 396.5 111.0Q435 132 459.0 174.0Q483 216 483 276Z",
        394.6f to "M815 551 644 0H524L413 407L302 0H182L10 551H126L241 108L358 551H477L589 110L703 551Z",
        468.7f to "M579 325V0H466V308Q466 382 429.0 421.5Q392 461 328 461Q264 461 226.5 421.5Q189 382 189 308V0H75V551H189V488Q217 522 260.5 541.0Q304 560 353 560Q418 560 469.5 533.0Q521 506 550.0 453.0Q579 400 579 325Z",
        527.1f to "M189 740V0H75V740Z",
        550.8f to "M38 276Q38 360 75.0 425.0Q112 490 176.0 525.0Q240 560 319 560Q398 560 462.0 525.0Q526 490 563.0 425.0Q600 360 600 276Q600 192 562.0 127.0Q524 62 458.5 26.5Q393 -9 314 -9Q236 -9 173.0 26.5Q110 62 74.0 126.5Q38 191 38 276ZM483 276Q483 336 460.0 377.5Q437 419 399.0 440.0Q361 461 317 461Q273 461 235.5 440.0Q198 419 176.0 377.5Q154 336 154 276Q154 187 199.5 138.5Q245 90 314 90Q358 90 396.5 111.0Q435 132 459.0 174.0Q483 216 483 276Z",
        608.1f to "M297 560Q362 560 410.5 534.5Q459 509 488 471V551H603V0H488V82Q459 43 409.0 17.0Q359 -9 295 -9Q224 -9 165.0 27.5Q106 64 71.5 129.5Q37 195 37 278Q37 361 71.5 425.0Q106 489 165.5 524.5Q225 560 297 560ZM321 461Q277 461 239.0 439.5Q201 418 177.5 376.5Q154 335 154 278Q154 221 177.5 178.0Q201 135 239.5 112.5Q278 90 321 90Q365 90 403.0 112.0Q441 134 464.5 176.5Q488 219 488 276Q488 333 464.5 375.0Q441 417 403.0 439.0Q365 461 321 461Z",
        669.1f to "M298 560Q352 560 404.5 536.5Q457 513 488 474V740H603V0H488V83Q460 43 410.5 17.0Q361 -9 297 -9Q225 -9 165.5 27.5Q106 64 71.5 129.5Q37 195 37 278Q37 361 71.5 425.0Q106 489 165.5 524.5Q225 560 298 560ZM321 461Q277 461 239.0 439.5Q201 418 177.5 376.5Q154 335 154 278Q154 221 177.5 178.0Q201 135 239.5 112.5Q278 90 321 90Q365 90 403.0 112.0Q441 134 464.5 176.5Q488 219 488 276Q488 333 464.5 375.0Q441 417 403.0 439.0Q365 461 321 461Z",
        730.0f to "M576 233H155Q160 167 204.0 127.0Q248 87 312 87Q404 87 442 164H565Q540 88 474.5 39.5Q409 -9 312 -9Q233 -9 170.5 26.5Q108 62 72.5 126.5Q37 191 37 276Q37 361 71.5 425.5Q106 490 168.5 525.0Q231 560 312 560Q390 560 451.0 526.0Q512 492 546.0 430.5Q580 369 580 289Q580 258 576 233ZM461 325Q460 388 416.0 426.0Q372 464 307 464Q248 464 206.0 426.5Q164 389 156 325Z",
        785.5f to "M354 560V442H325Q258 442 223.5 408.0Q189 374 189 290V0H75V551H189V471Q214 513 255.5 536.5Q297 560 354 560Z"
    )
    return raw.map { (dx, d) -> WordmarkGlyph(dx, PathParser().parsePathString(d).toPath()) }
}

private fun buildWavePath(): Path = Path().apply {
    // Source viewBox="0 0 100 50" shifted by y=50: M0,50 L0,20 Q25,40 50,20 T100,30 L100,50 Z
    // T reflection of (25, 40) across (50, 20) is (75, 0)
    moveTo(0f, 100f)
    lineTo(0f, 70f)
    quadraticTo(25f, 90f, 50f, 70f)
    quadraticTo(75f, 50f, 100f, 80f)
    lineTo(100f, 100f)
    close()
}

private fun buildChevronAPath(): Path = Path().apply {
    moveTo(28f, 65f)
    lineTo(46f, 22f)
    quadraticTo(50f, 14f, 54f, 22f)
    lineTo(72f, 65f)
}

private fun buildArrowPath(): Path = Path().apply {
    moveTo(50f, 38f)
    lineTo(50f, 58f)
    moveTo(42f, 50f)
    lineTo(50f, 58f)
    lineTo(58f, 50f)
}

private fun buildTrayPath(): Path = Path().apply {
    moveTo(36f, 68f)
    lineTo(36f, 72f)
    quadraticTo(36f, 78f, 42f, 78f)
    lineTo(58f, 78f)
    quadraticTo(64f, 78f, 64f, 72f)
    lineTo(64f, 68f)
}

@Composable
fun AuraAnimatedHeaderLogo(
    isDarkMode: Boolean,
    modifier: Modifier = Modifier
) {
    // Single 8-second looping progress matching the exact SVG keyframes:
    // 0.00-0.05 closed hold -> 0.05-0.175 reveal -> 0.175-0.80 open hold -> 0.80-0.925 hide -> 0.925-1.00 closed hold
    val infiniteTransition = rememberInfiniteTransition(label = "aura_brand_reveal")
    val revealProgress = infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = keyframes {
                durationMillis = 8000
                0f at 0 using LinearEasing
                0f at 400 using RevealEasing
                1f at 1400 using LinearEasing
                1f at 6400 using RevealEasing
                0f at 7400 using LinearEasing
                0f at 8000
            },
            repeatMode = RepeatMode.Restart
        ),
        label = "aura_brand_progress"
    )

    val glyphs = remember { buildWordmarkGlyphs() }
    val wavePath = remember { buildWavePath() }
    val chevronAPath = remember { buildChevronAPath() }
    val arrowPath = remember { buildArrowPath() }
    val trayPath = remember { buildTrayPath() }
    val iconClipPath = remember { Path() }

    val waveBrush = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFF0066FF), Color(0xFF9900FF)),
            start = Offset(0f, 75f),
            end = Offset(100f, 75f)
        )
    }

    val chevronBrush = remember {
        Brush.linearGradient(
            colors = listOf(Color(0xFF00E5FF), Color(0xFF0044FF)),
            start = Offset(50f, 14f),
            end = Offset(50f, 65f)
        )
    }

    val wordmarkColor = if (isDarkMode) Color.White else Color(0xFF0F172A)
    val iconBgColor = Color(0xFF05070A)
    val iconBorderColor = if (isDarkMode) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.10f)
    val arrowColor = Color.White
    val trayColor = Color(0xFF00CCFF)

    Canvas(
        modifier = modifier
            .widthIn(max = 236.dp)
            .fillMaxWidth()
            .height(42.dp)
            .semantics { contentDescription = "Aura Downloader" }
    ) {
        // Read animated value exclusively in draw phase -> zero recomposition overhead
        val progress = revealProgress.value
        val unitScale = minOf(size.width / TOTAL_LOCKUP_UNITS, size.height / (ICON_SIZE_UNIT + 20f))
        val iconPx = ICON_SIZE_UNIT * unitScale
        val gapPx = ICON_GAP_UNIT * unitScale
        val wordmarkWidthPx = WORDMARK_WIDTH * unitScale
        val lockupWidthPx = TOTAL_LOCKUP_UNITS * unitScale
        val iconTopPx = (size.height - iconPx) / 2f

        // Keep the logo icon fixed at the top-left; animate only the wordmark emerging from its right edge
        val iconLeftPx = 0f
        val clipLeftPx = iconPx + (gapPx * 0.25f)
        val wordmarkOpenX = (ICON_SIZE_UNIT + ICON_GAP_UNIT) * unitScale
        val wordmarkRightAtClosed = iconPx - (12f * unitScale)
        val wordmarkHiddenOffsetPx = wordmarkRightAtClosed - (wordmarkOpenX + wordmarkWidthPx)
        val wordmarkSlidePx = wordmarkHiddenOffsetPx * (1f - progress)

        // 1. Wordmark ("AURA Downloader") emerging cleanly from behind the icon's right edge
        clipRect(
            left = clipLeftPx,
            top = 0f,
            right = size.width,
            bottom = size.height
        ) {
            val wordmarkBaseX = wordmarkOpenX + wordmarkSlidePx
            val wordmarkBaselineY = iconTopPx + (WORDMARK_ORIGIN_Y - ICON_TOP_UNIT) * unitScale
            withTransform({
                translate(left = wordmarkBaseX, top = wordmarkBaselineY)
                scale(scaleX = unitScale, scaleY = unitScale, pivot = Offset.Zero)
            }) {
                glyphs.forEach { glyph ->
                    withTransform({
                        translate(left = glyph.offsetX, top = 0f)
                        scale(scaleX = GLYPH_SCALE, scaleY = -GLYPH_SCALE, pivot = Offset.Zero)
                    }) {
                        drawPath(path = glyph.path, color = wordmarkColor)
                    }
                }
            }
        }

        // 2. Rounded app icon tile sliding in lockstep with the clip mask
        val cornerPx = ICON_CORNER_RADIUS_UNIT * unitScale
        iconClipPath.rewind()
        iconClipPath.addRoundRect(
            RoundRect(
                rect = Rect(Offset(iconLeftPx, iconTopPx), Size(iconPx, iconPx)),
                cornerRadius = CornerRadius(cornerPx, cornerPx)
            )
        )

        clipPath(iconClipPath) {
            val iconInnerScale = iconPx / 100f
            withTransform({
                translate(left = iconLeftPx, top = iconTopPx)
                scale(scaleX = iconInnerScale, scaleY = iconInnerScale, pivot = Offset.Zero)
            }) {
                drawRect(color = iconBgColor, size = Size(100f, 100f))
                drawPath(path = wavePath, brush = waveBrush)
                drawPath(
                    path = chevronAPath,
                    brush = chevronBrush,
                    style = Stroke(width = 14f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = arrowPath,
                    color = arrowColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = trayPath,
                    color = trayColor,
                    style = Stroke(width = 6f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }
        }

        // Crisp subtle rim around the rounded icon badge (adapted for Light & Dark modes)
        drawRoundRect(
            color = iconBorderColor,
            topLeft = Offset(iconLeftPx, iconTopPx),
            size = Size(iconPx, iconPx),
            cornerRadius = CornerRadius(cornerPx, cornerPx),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
