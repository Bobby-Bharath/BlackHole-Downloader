package com.project.download.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.project.download.ui.theme.BlackHoleTheme

/**
 * Shared spring & motion tokens tuned for high-refresh (120Hz) fluidity.
 */
object SwissSprings {
    val Press = spring<Float>(
        dampingRatio = 0.62f,
        stiffness = 620f,
    )
    val NavSlide = spring<Dp>(
        dampingRatio = 0.78f,
        stiffness = 460f,
    )
    val NavScale = spring<Float>(
        dampingRatio = 0.68f,
        stiffness = 500f,
    )
    val Progress = spring<Float>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = 180f,
    )
    val SmoothTween = tween<Float>(
        durationMillis = 280,
        easing = FastOutSlowInEasing,
    )
}

/**
 * Scales the element smoothly on press using a spring tuned for 120Hz displays.
 * Does not intercept clicks when paired with the same [interactionSource].
 */
fun Modifier.tactilePress(
    interactionSource: MutableInteractionSource,
    pressedScale: Float = 0.94f,
): Modifier = composed {
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) pressedScale else 1f,
        animationSpec = SwissSprings.Press,
        label = "tactilePress",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/**
 * Convenience clickable modifier with spring bounce feedback and no jarring default ripple box.
 */
fun Modifier.bounceClickable(
    enabled: Boolean = true,
    pressedScale: Float = 0.94f,
    onClick: () -> Unit,
): Modifier = composed {
    val interactionSource = remember { MutableInteractionSource() }
    this
        .tactilePress(interactionSource = interactionSource, pressedScale = pressedScale)
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            onClick = onClick,
        )
}

/**
 * Smooth 3-dot oscillating loader (replaces stiff spinners for compact loading states).
 */
@Composable
fun SmoothLoadingDots(
    color: Color = BlackHoleTheme.palette.accent,
    dotSize: Dp = 6.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "dots")
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(dotSize * 0.7f),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(3) { index ->
            val phase by infinite.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(
                        durationMillis = 560,
                        delayMillis = index * 140,
                        easing = FastOutSlowInEasing,
                    ),
                    repeatMode = RepeatMode.Reverse,
                ),
                label = "dot_$index",
            )
            Box(
                modifier = Modifier
                    .size(dotSize)
                    .graphicsLayer {
                        val s = 0.65f + (phase * 0.45f)
                        scaleX = s
                        scaleY = s
                        alpha = phase
                    }
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}

/**
 * Smooth sweeping orbital loader for buttons and sheet headers.
 */
@Composable
fun SmoothOrbitalLoader(
    color: Color = BlackHoleTheme.palette.accent,
    size: Dp = 18.dp,
    strokeWidth: Dp = 2.2.dp,
    modifier: Modifier = Modifier,
) {
    val infinite = rememberInfiniteTransition(label = "orbital")
    val angle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 820, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "angle",
    )
    Canvas(modifier = modifier.size(size)) {
        val stroke = Stroke(width = strokeWidth.toPx(), cap = StrokeCap.Round)
        drawArc(
            color = color.copy(alpha = 0.16f),
            startAngle = 0f,
            sweepAngle = 360f,
            useCenter = false,
            style = stroke,
        )
        drawArc(
            color = color,
            startAngle = angle,
            sweepAngle = 98f,
            useCenter = false,
            style = stroke,
        )
    }
}
