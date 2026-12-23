package com.drivepulse.app.ui.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.drivepulse.app.domain.SafetyRating
import com.drivepulse.app.ui.theme.AmberWarning
import com.drivepulse.app.ui.theme.CoralSoft
import com.drivepulse.app.ui.theme.DustyRosePlum
import com.drivepulse.app.ui.theme.GlowRoseMuted
import com.drivepulse.app.ui.theme.GlowVioletMid
import com.drivepulse.app.ui.theme.HairlineBorder
import com.drivepulse.app.ui.theme.IndigoSurface
import com.drivepulse.app.ui.theme.LavenderAccent
import com.drivepulse.app.ui.theme.OrchidSoft
import com.drivepulse.app.ui.theme.PulseSignatureBrush
import com.drivepulse.app.ui.theme.TextMuted
import com.drivepulse.app.ui.theme.TextPrimary
import com.drivepulse.app.ui.theme.UnlitBarTrack
import com.drivepulse.app.ui.theme.VioletDeep
import kotlin.math.roundToInt

/** Tabular numeral text style helper to keep scores and trip stats aligned cleanly. */
val TabularStyle = TextStyle(fontFeatureSettings = "tnum")

fun scoreAccentColor(score: Int): Color = when {
    score >= 80 -> LavenderAccent
    score >= 60 -> AmberWarning
    else -> CoralSoft
}

fun scoreDotColor(score: Int): Color = when {
    score >= 80 -> OrchidSoft
    score >= 60 -> AmberWarning
    else -> CoralSoft
}

fun scoreBarColorAt(fraction: Float, score: Int): Color {
    val t = fraction.coerceIn(0f, 1f)
    return if (score >= 80) {
        if (t < 0.52f) {
            lerp(VioletDeep, OrchidSoft, t / 0.52f)
        } else {
            lerp(OrchidSoft, DustyRosePlum, (t - 0.52f) / 0.48f)
        }
    } else if (score >= 60) {
        if (t < 0.45f) {
            lerp(VioletDeep, DustyRosePlum, t / 0.45f)
        } else {
            lerp(DustyRosePlum, AmberWarning, (t - 0.45f) / 0.55f)
        }
    } else {
        if (t < 0.5f) {
            lerp(DustyRosePlum, CoralSoft, t / 0.5f)
        } else {
            lerp(CoralSoft, AmberWarning, (t - 0.5f) / 0.5f)
        }
    }
}

@Composable
fun ScoreStatusPill(
    rating: SafetyRating,
    score: Int,
    modifier: Modifier = Modifier
) {
    val dotColor = if (score >= 80) LavenderAccent else scoreDotColor(score)
    val textColor = if (score >= 80) TextPrimary.copy(alpha = 0.92f) else scoreAccentColor(score)
    val bgColor = if (score >= 80) Color(0xFF1F1C36).copy(alpha = 0.72f) else dotColor.copy(alpha = 0.14f)
    val borderColor = if (score >= 80) Color(0xFF423F63).copy(alpha = 0.65f) else dotColor.copy(alpha = 0.38f)

    Surface(
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        shape = RoundedCornerShape(999.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Text(
                text = rating.label,
                color = textColor,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1
            )
        }
    }
}

@Composable
fun PulseSegmentedMeter(
    score: Int,
    modifier: Modifier = Modifier,
    segmentCount: Int = 24,
    barHeight: Dp = 26.dp
) {
    val clamped = score.coerceIn(0, 100)
    val animatedLitCount by animateFloatAsState(
        targetValue = (clamped / 100f) * segmentCount,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "PulseSegments"
    )
    val litSegments = animatedLitCount.roundToInt().coerceIn(0, segmentCount)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(barHeight)
    ) {
        val gap = 4.5.dp.toPx()
        val totalGaps = gap * (segmentCount - 1)
        val barWidth = ((size.width - totalGaps) / segmentCount).coerceAtLeast(2f)
        val corner = CornerRadius(barWidth / 2f, barWidth / 2f)

        for (i in 0 until segmentCount) {
            val x = i * (barWidth + gap)
            val color = if (i < litSegments) {
                scoreBarColorAt(i.toFloat() / (segmentCount - 1).coerceAtLeast(1), clamped)
            } else {
                UnlitBarTrack
            }
            drawRoundRect(
                color = color,
                topLeft = Offset(x, 0f),
                size = Size(barWidth, size.height),
                cornerRadius = corner
            )
        }
    }
}

/**
 * Unclipped full-width radial ambient glow behind the hero safety score.
 * Drawn via Modifier.drawBehind with zIndex(-1f) so the gradient softly fades to
 * Color.Transparent with zero hard circular or rectangular clipping edges.
 */
@Composable
fun PulseAmbientHeroBox(
    score: Int,
    modifier: Modifier = Modifier,
    centerXFraction: Float = 0.5f,
    centerYFraction: Float = 0.44f,
    content: @Composable () -> Unit
) {
    val midColor = when {
        score >= 80 -> GlowRoseMuted.copy(alpha = 0.12f)
        score >= 60 -> AmberWarning.copy(alpha = 0.11f)
        else -> CoralSoft.copy(alpha = 0.12f)
    }
    val coreColor = GlowVioletMid.copy(alpha = 0.28f)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(-1f)
            .drawBehind {
                val glowRadius = size.width * 0.72f
                val glowCenter = Offset(
                    x = size.width * centerXFraction,
                    y = size.height * centerYFraction
                )
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to coreColor,
                        0.45f to midColor,
                        1.0f to Color.Transparent,
                        center = glowCenter,
                        radius = glowRadius
                    ),
                    radius = glowRadius,
                    center = glowCenter
                )
            }
    ) {
        content()
    }
}

/**
 * Borderless tonal section container (#111222 on #070811) with 18.dp corners and 16.dp padding
 * for calm visual separation without harsh outlines.
 */
@Composable
fun TonalSectionCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    verticalSpacing: Dp = 12.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        color = IndigoSurface,
        shape = RoundedCornerShape(18.dp),
        border = null,
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onClick)
                } else {
                    Modifier
                }
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(verticalSpacing),
            content = content
        )
    }
}

/** Consistent uppercase tracked section micro-header with subtle 14.dp lavender icon. */
@Composable
fun SectionMicroHeader(
    icon: ImageVector,
    title: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = LavenderAccent,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = title.uppercase(),
                color = LavenderAccent,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                letterSpacing = 1.2.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        trailing?.invoke()
    }
}

@Composable
fun UnifiedTripComputerStrip(
    metrics: List<Pair<String, String>>,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(18.dp))
            .background(IndigoSurface)
            .padding(vertical = 15.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        metrics.forEachIndexed { index, (value, label) ->
            if (index > 0) {
                Box(
                    modifier = Modifier
                        .width(1.dp)
                        .fillMaxHeight()
                        .padding(vertical = 4.dp)
                        .background(HairlineBorder)
                )
            }
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = value,
                    style = TabularStyle.copy(
                        color = TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = label.uppercase(),
                    color = TextMuted,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 0.8.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

@Composable
fun GradientProgressBar(
    ratio: Float,
    modifier: Modifier = Modifier,
    height: Dp = 6.dp
) {
    val animatedProgress by animateFloatAsState(
        targetValue = ratio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "GradientProgress"
    )
    val shape = RoundedCornerShape(height / 2)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(shape)
            .background(UnlitBarTrack)
    ) {
        if (animatedProgress > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedProgress)
                    .fillMaxHeight()
                    .clip(shape)
                    .background(PulseSignatureBrush)
            )
        }
    }
}

@Composable
fun ScoreEdgeAccentBar(
    score: Int,
    modifier: Modifier = Modifier,
    isJourney: Boolean = false
) {
    val brush = when {
        isJourney -> Brush.verticalGradient(listOf(OrchidSoft, DustyRosePlum, VioletDeep))
        score >= 80 -> Brush.verticalGradient(listOf(OrchidSoft, VioletDeep))
        score >= 60 -> Brush.verticalGradient(listOf(AmberWarning, AmberWarning.copy(alpha = 0.72f)))
        else -> Brush.verticalGradient(listOf(CoralSoft, CoralSoft.copy(alpha = 0.72f)))
    }
    Box(
        modifier = modifier
            .width(3.dp)
            .clip(RoundedCornerShape(2.dp))
            .background(brush)
    )
}
