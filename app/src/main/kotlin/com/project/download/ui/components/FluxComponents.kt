package com.project.download.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowCircleDown
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowCircleDown
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.InsertDriveFile
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.project.download.core.model.DownloadEvent
import com.project.download.core.model.DownloadQueue
import com.project.download.core.model.DownloadSegment
import com.project.download.core.model.DownloadStatus
import com.project.download.core.model.DownloadTask
import com.project.download.core.model.EngineType
import com.project.download.core.model.FilePriority
import com.project.download.core.model.PersistedTorrentFile
import com.project.download.core.service.FormatUtils
import com.project.download.engine.torrent.TorrentLiveStats
import com.project.download.ui.playlists.PlaylistItem
import com.project.download.ui.playlists.PlaylistStore
import com.project.download.ui.theme.BlackHoleTheme
import com.project.download.ui.theme.ArchivoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Ambient Swiss Glass canvas with soft accent-tinted radial glow matching the Stitch design.
 */
@Composable
fun SwissAmbientCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val p = BlackHoleTheme.palette
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(p.canvas),
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val glowAlpha = if (p.isLight) 0.14f else 0.10f
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(p.accent.copy(alpha = glowAlpha), Color.Transparent),
                    center = Offset(size.width * 0.92f, size.height * 0.08f),
                    radius = size.width * 0.95f,
                ),
            )
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(p.accent.copy(alpha = glowAlpha * 0.55f), Color.Transparent),
                    center = Offset(size.width * 0.08f, size.height * 0.88f),
                    radius = size.width * 0.85f,
                ),
            )
        }
        CompositionLocalProvider(LocalContentColor provides p.ink) {
            content()
        }
    }
}

/**
 * Frosted Swiss Glass card container.
 */
@Composable
fun SwissGlassCard(
    modifier: Modifier = Modifier,
    accentTinted: Boolean = false,
    cornerRadius: Dp = 22.dp,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val p = BlackHoleTheme.palette
    val shape = RoundedCornerShape(cornerRadius)
    val bg = if (accentTinted) p.glass else p.glass
    val borderColor = if (accentTinted) p.accent.copy(alpha = 0.28f) else p.hairline
    val clickMod = if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .then(clickMod),
        shape = shape,
        color = bg,
        border = BorderStroke(1.dp, borderColor),
        shadowElevation = 0.dp,
    ) {
        Column(
            modifier = if (accentTinted) {
                Modifier.background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            p.accent.copy(alpha = if (p.isLight) 0.07f else 0.12f),
                        ),
                    ),
                )
            } else {
                Modifier
            },
            content = content,
        )
    }
}

/**
 * Signature Swiss Header: accent status dot (`•`) + bold title + optional right actions.
 */
@Composable
fun SwissHeader(
    title: String,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
    trailing: @Composable () -> Unit = {},
) {
    val p = BlackHoleTheme.palette
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(9.dp)
                    .clip(CircleShape)
                    .background(dotColor ?: p.accent),
            )
            Text(
                text = title,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = (-0.9).sp,
                color = p.ink,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            trailing()
        }
    }
}

@Composable
fun GlassCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color? = null,
    size: Dp = 40.dp,
    active: Boolean = false,
) {
    val p = BlackHoleTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (active) p.ink else p.glass,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "circleBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (active) p.ink else p.hairline,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "circleBorder",
    )
    val iconColor by animateColorAsState(
        targetValue = tint ?: if (active) p.canvas else p.ink,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "circleIcon",
    )
    Surface(
        modifier = Modifier
            .size(size)
            .tactilePress(interactionSource, pressedScale = 0.88f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = if (active) p.canvas else p.ink),
                onClick = onClick,
            ),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = iconColor,
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
fun SwissPillFilter(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    dotColor: Color? = null,
) {
    val p = BlackHoleTheme.palette
    val interactionSource = remember { MutableInteractionSource() }
    val bgColor by animateColorAsState(
        targetValue = if (selected) p.ink else p.glass,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "pillBg",
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) p.ink else p.hairline,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "pillBorder",
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) p.canvas else p.ink,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "pillText",
    )
    Surface(
        modifier = modifier
            .tactilePress(interactionSource, pressedScale = 0.93f)
            .clip(CircleShape)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(bounded = true, color = if (selected) p.canvas else p.ink),
                onClick = onClick,
            ),
        shape = CircleShape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor),
                )
            }
            Text(
                text = text,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = textColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * Swiss Glass open hero live throughput display (matching downloads_swiss_glass).
 */
@Composable
fun LiveThroughputHero(
    networkLabel: String,
    activeCount: Int,
    totalSpeedBytesPerSec: Long,
    speedHistory: List<Long>,
    queueLabel: String,
    freeSpaceText: String,
    hasActiveDownloads: Boolean,
    onToggleAll: () -> Unit,
    onClickArea: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = BlackHoleTheme.palette
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClickArea)
            .padding(horizontal = 20.dp),
    ) {
        Text(
            text = "$networkLabel · $activeCount ACTIVE",
            fontFamily = ArchivoFontFamily,
            fontSize = 11.sp,
            letterSpacing = 0.8.sp,
            color = p.inkMuted,
        )
        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val formatted = FormatUtils.formatSpeed(totalSpeedBytesPerSec)
            val valPart = formatted.substringBefore(' ')
            val unitPart = formatted.substringAfter(' ', "B/s")
            Row(verticalAlignment = Alignment.Bottom) {
                Text(
                    text = valPart,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-1.4).sp,
                    color = p.ink,
                    lineHeight = 42.sp,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = unitPart,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = p.inkMuted,
                    modifier = Modifier.padding(bottom = 5.dp),
                )
            }

            Surface(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(onClick = onToggleAll),
                shape = CircleShape,
                color = p.glass,
                border = BorderStroke(1.dp, p.hairline),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = if (hasActiveDownloads) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = p.accent,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = if (hasActiveDownloads) "Pause all" else "Resume all",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = p.ink,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        SpeedSparkline(
            samples = speedHistory,
            lineColor = p.accent,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp),
        )

        Spacer(Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = queueLabel.uppercase(),
                fontFamily = ArchivoFontFamily,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
                color = p.inkMuted,
            )
            Text(
                text = "$freeSpaceText FREE",
                fontFamily = ArchivoFontFamily,
                fontSize = 11.sp,
                letterSpacing = 0.6.sp,
                color = p.inkMuted,
            )
        }
    }
}

@Composable
fun SpeedSparkline(
    samples: List<Long>,
    lineColor: Color = BlackHoleTheme.palette.accent,
    modifier: Modifier = Modifier,
) {
    val data = if (samples.size < 2) List(24) { 0L } else samples
    val targetMax = (data.maxOrNull() ?: 1L).coerceAtLeast(1024L * 1024L).toFloat()
    val animatedMax by animateFloatAsState(
        targetValue = targetMax,
        animationSpec = tween(420, easing = FastOutSlowInEasing),
        label = "sparkMax",
    )
    // Smooth live progress morph between incoming ticks for 120Hz fluidity
    val transition = remember(samples.hashCode()) { Animatable(0f) }
    var previousData by remember { mutableStateOf(data) }
    LaunchedEffect(samples) {
        transition.snapTo(0f)
        transition.animateTo(1f, tween(380, easing = FastOutSlowInEasing))
        previousData = data
    }
    val progress = transition.value

    val infinite = rememberInfiniteTransition(label = "pulse")
    val pulseScale by infinite.animateFloat(
        initialValue = 1f,
        targetValue = 2.1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseScale",
    )
    val pulseAlpha by infinite.animateFloat(
        initialValue = 0.45f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "pulseAlpha",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val count = data.size
        val dx = w / (count - 1).coerceAtLeast(1)

        fun interpolated(idx: Int): Float {
            val prev = previousData.getOrElse(idx) { data[idx] }.toFloat()
            val curr = data[idx].toFloat()
            return prev + (curr - prev) * progress
        }

        val linePath = Path()
        val fillPath = Path()
        var lastPx = 0f
        var lastPy = h - 6f

        for (idx in 0 until count) {
            val px = idx * dx
            val normalized = (interpolated(idx) / animatedMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val py = h - 6f - (normalized * (h - 14f))
            if (idx == 0) {
                linePath.moveTo(px, py)
                fillPath.moveTo(px, h)
                fillPath.lineTo(px, py)
            } else {
                val prevX = (idx - 1) * dx
                val prevNorm = (interpolated(idx - 1) / animatedMax.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val prevY = h - 6f - (prevNorm * (h - 14f))
                val cx = (prevX + px) / 2f
                linePath.cubicTo(cx, prevY, cx, py, px, py)
                fillPath.cubicTo(cx, prevY, cx, py, px, py)
            }
            lastPx = px
            lastPy = py
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(lineColor.copy(alpha = 0.22f), lineColor.copy(alpha = 0.04f), Color.Transparent),
                startY = 0f,
                endY = h,
            ),
        )
        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 4.4f, cap = StrokeCap.Round),
        )
        val hasActivity = (data.lastOrNull() ?: 0L) > 0L
        if (hasActivity) {
            drawCircle(
                color = lineColor.copy(alpha = pulseAlpha),
                radius = 5.5f * pulseScale,
                center = Offset(lastPx, lastPy),
            )
        }
        drawCircle(
            color = lineColor,
            radius = 5.5f,
            center = Offset(lastPx, lastPy),
        )
    }
}

@Composable
fun SegmentedProgressBar(
    totalBytes: Long,
    fallbackProgress: Float,
    segments: List<DownloadSegment>,
    fillColor: Color = BlackHoleTheme.palette.accent,
    isActive: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val p = BlackHoleTheme.palette
    val trackColor = p.hairline
    val smoothFallback by animateFloatAsState(
        targetValue = fallbackProgress.coerceIn(0f, 1f),
        animationSpec = SwissSprings.Progress,
        label = "segProgress",
    )

    val infinite = rememberInfiniteTransition(label = "barFx")
    val shimmerPhase by infinite.animateFloat(
        initialValue = -0.25f,
        targetValue = 1.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(1650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerPhase",
    )
    val particlePhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "particlePhase",
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(if (isActive) 12.dp else 5.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isActive) 12.dp else 5.dp),
        ) {
            val barH = if (isActive) 5.dp.toPx() else size.height
            val barTop = (size.height - barH) / 2f
            val corner = CornerRadius(barH, barH)

            drawRoundRect(
                color = trackColor,
                topLeft = Offset(0f, barTop),
                size = Size(size.width, barH),
                cornerRadius = corner,
            )

            var leadX = 0f
            if (segments.isNotEmpty() && totalBytes > 0L) {
                segments.forEach { seg ->
                    if (seg.endByte >= seg.startByte) {
                        val segStart = (seg.startByte.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                        val segDone = (seg.currentByte.toFloat() / totalBytes.toFloat()).coerceIn(segStart, 1f)
                        val x = segStart * size.width
                        val width = ((segDone - segStart) * size.width).coerceAtLeast(if (seg.currentByte > seg.startByte) 3f else 0f)
                        if (width > 0f) {
                            drawRoundRect(
                                color = fillColor,
                                topLeft = Offset(x, barTop),
                                size = Size(width, barH),
                                cornerRadius = corner,
                            )
                            leadX = maxOf(leadX, x + width)
                        }
                    }
                }
            } else if (smoothFallback > 0f) {
                val w = size.width * smoothFallback
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(0f, barTop),
                    size = Size(w, barH),
                    cornerRadius = corner,
                )
                leadX = w
            }

            if (isActive && leadX > 4f && leadX < size.width) {
                // Soft traveling shimmer sweep inside the filled region
                val sweepW = (size.width * 0.22f).coerceAtLeast(24f)
                val sweepCenter = leadX * shimmerPhase
                val startX = (sweepCenter - sweepW / 2f).coerceAtLeast(0f)
                val endX = (sweepCenter + sweepW / 2f).coerceAtMost(leadX)
                if (endX > startX) {
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.50f), Color.Transparent),
                            startX = startX,
                            endX = endX,
                        ),
                        topLeft = Offset(startX, barTop),
                        size = Size(endX - startX, barH),
                        cornerRadius = corner,
                    )
                }

                // Trailing glowing particles drifting off the leading edge
                val centerY = barTop + barH / 2f
                val particleCount = 5
                for (i in 0 until particleCount) {
                    val t = (particlePhase + i * (1f / particleCount)) % 1f
                    val driftX = leadX - (t * 26.dp.toPx())
                    val driftY = centerY + (kotlin.math.sin((i * 1.9f + t * 5f).toDouble()).toFloat() * (t * 5.dp.toPx()))
                    val alpha = (1f - t).coerceIn(0f, 1f) * 0.75f
                    val radius = (1f - t * 0.55f) * 2.2.dp.toPx()
                    if (driftX >= 0f) {
                        drawCircle(
                            color = fillColor.copy(alpha = alpha),
                            radius = radius,
                            center = Offset(driftX, driftY),
                        )
                    }
                }

                // Crisp glowing leading-edge bead
                drawCircle(
                    color = fillColor.copy(alpha = 0.28f),
                    radius = 5.5.dp.toPx(),
                    center = Offset(leadX, centerY),
                )
                drawCircle(
                    color = fillColor,
                    radius = 3.0.dp.toPx(),
                    center = Offset(leadX, centerY),
                )
            }
        }
    }
}

private data class SwissNavItem(
    val label: String,
    val iconActive: ImageVector,
    val iconInactive: ImageVector,
)

/**
 * Frosted Swiss Glass pill navigation dock with spring-animated sliding pill indicator
 * and tactile `+` FAB.
 */
@Composable
fun FloatingGlassNavBar(
    selectedTab: Int,
    onSelectTab: (Int) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val p = BlackHoleTheme.palette
    val items = remember {
        listOf(
            SwissNavItem("Downloads", Icons.Rounded.ArrowCircleDown, Icons.Outlined.ArrowCircleDown),
            SwissNavItem("Anime", Icons.Rounded.PlayCircle, Icons.Outlined.PlayCircle),
            SwissNavItem("Rules", Icons.Rounded.Tune, Icons.Outlined.Tune),
            SwissNavItem("Settings", Icons.Rounded.Settings, Icons.Outlined.Settings),
        )
    }

    val glassTop = if (p.isLight) Color(0xC2FFFFFF) else Color(0x8824262E)
    val glassBottom = if (p.isLight) Color(0x96FFFFFF) else Color(0x6616181D)
    val specularBorder = Brush.verticalGradient(
        colors = if (p.isLight) {
            listOf(Color.White.copy(alpha = 0.92f), Color.White.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.08f))
        } else {
            listOf(Color.White.copy(alpha = 0.28f), Color.White.copy(alpha = 0.08f), Color.White.copy(alpha = 0.03f))
        },
    )
    val innerRim = if (p.isLight) Color.White.copy(alpha = 0.65f) else Color.White.copy(alpha = 0.12f)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .height(62.dp)
                .shadow(
                    elevation = if (p.isLight) 16.dp else 10.dp,
                    shape = CircleShape,
                    ambientColor = Color.Black.copy(alpha = if (p.isLight) 0.16f else 0.55f),
                    spotColor = p.accent.copy(alpha = if (p.isLight) 0.08f else 0.22f),
                )
                .clip(CircleShape)
                .background(Brush.verticalGradient(listOf(glassTop, glassBottom)))
                .border(1.2.dp, specularBorder, CircleShape)
                .padding(5.dp),
        ) {
            val slotWidth = maxWidth / items.size
            val indicatorOffset by animateDpAsState(
                targetValue = slotWidth * selectedTab,
                animationSpec = SwissSprings.NavSlide,
                label = "navPillOffset",
            )

            // Subtle inner specular highlight strip across top of dock
            Box(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth(0.72f)
                    .height(1.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(Color.Transparent, innerRim, Color.Transparent),
                        ),
                    ),
            )

            // Sliding frosted active pill
            Box(
                modifier = Modifier
                    .offset(x = indicatorOffset)
                    .width(slotWidth)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .background(
                        if (p.isLight) {
                            Brush.verticalGradient(listOf(p.ink.copy(alpha = 0.94f), p.ink))
                        } else {
                            Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.20f), Color.White.copy(alpha = 0.10f)))
                        },
                    )
                    .border(
                        width = if (p.isLight) 0.dp else 1.dp,
                        color = if (p.isLight) Color.Transparent else Color.White.copy(alpha = 0.22f),
                        shape = CircleShape,
                    ),
            )

            // Tab items row
            Row(modifier = Modifier.fillMaxSize()) {
                items.forEachIndexed { index, item ->
                    val selected = selectedTab == index
                    val interactionSource = remember { MutableInteractionSource() }
                    val tint by animateColorAsState(
                        targetValue = when {
                            selected && p.isLight -> p.canvas
                            selected -> Color.White
                            else -> p.inkMuted
                        },
                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                        label = "navTint_$index",
                    )
                    val iconScale by animateFloatAsState(
                        targetValue = if (selected) 1.08f else 0.96f,
                        animationSpec = SwissSprings.NavScale,
                        label = "navIconScale_$index",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .tactilePress(interactionSource, pressedScale = 0.90f)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interactionSource,
                                indication = null,
                                onClick = { onSelectTab(index) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (selected) item.iconActive else item.iconInactive,
                            contentDescription = item.label,
                            tint = tint,
                            modifier = Modifier
                                .size(20.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = item.label,
                            fontSize = 10.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = tint,
                            maxLines = 1,
                        )
                    }
                }
            }
        }

        // Tactile glass-rimmed accent `+` FAB
        val fabInteraction = remember { MutableInteractionSource() }
        Box(
            modifier = Modifier
                .size(58.dp)
                .tactilePress(fabInteraction, pressedScale = 0.88f)
                .shadow(
                    elevation = if (p.isLight) 14.dp else 10.dp,
                    shape = CircleShape,
                    spotColor = p.accent.copy(alpha = 0.55f),
                    ambientColor = p.accent.copy(alpha = 0.35f),
                )
                .clip(CircleShape)
                .background(
                    Brush.verticalGradient(
                        listOf(p.accent.copy(alpha = 0.92f), p.accent),
                    ),
                )
                .border(
                    1.dp,
                    Color.White.copy(alpha = if (p.isLight) 0.45f else 0.25f),
                    CircleShape,
                )
                .clickable(
                    interactionSource = fabInteraction,
                    indication = null,
                    onClick = onAddClick,
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = "Add",
                tint = p.onAccent,
                modifier = Modifier.size(27.dp),
            )
        }
    }
}

/**
 * Swiss Glass Download Details Bottom Sheet (matching download_details_sheet_swiss_glass).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadDetailsSheet(
    task: DownloadTask,
    segments: List<DownloadSegment>,
    events: List<DownloadEvent>,
    speedHistory: List<Long>,
    queues: List<DownloadQueue>,
    torrentFiles: List<PersistedTorrentFile> = emptyList(),
    torrentStats: TorrentLiveStats? = null,
    onSetFilePriority: (Int, FilePriority) -> Unit = { _, _ -> },
    onSetAllFilesPriority: (FilePriority) -> Unit = {},
    onOpenTorrentFile: (PersistedTorrentFile) -> Unit = {},
    onDeleteTorrentFile: (PersistedTorrentFile) -> Unit = {},
    onForceRecheck: () -> Unit = {},
    onStopSeeding: () -> Unit = {},
    onMoveToQueue: (Long) -> Unit = {},
    onPauseResume: () -> Unit,
    onOpenExternal: () -> Unit,
    onRefreshLink: () -> Unit,
    onDelete: (Boolean) -> Unit,
    onDismiss: () -> Unit,
) {
    val p = BlackHoleTheme.palette
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var innerTab by remember { mutableIntStateOf(0) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val isTorrent = task.engineType == EngineType.TORRENT || torrentFiles.isNotEmpty()
    val isSeeding = isTorrent && torrentStats?.stateLabel == "SEEDING"
    val isDownloading = !isSeeding && (task.status == DownloadStatus.DOWNLOADING ||
        task.status == DownloadStatus.PROBING ||
        task.status == DownloadStatus.QUEUED)
    val tabLabels = remember(isTorrent) {
        if (isTorrent) listOf("General", "Speed", "Files", "Log")
        else listOf("General", "Speed", "Segments", "Log")
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = p.canvas,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Eyebrow + Title + Close button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    val eyebrow = buildString {
                        append(task.engineType.name)
                        if (isSeeding && torrentStats != null) {
                            append(" · SEEDING · ↑ ${FormatUtils.formatSpeed(torrentStats.uploadRateBytesPerSec)}")
                        } else if (isTorrent && torrentStats != null) {
                            append(" · ${torrentStats.numSeeds} SEEDS")
                        } else if (!isTorrent && task.maxThreads > 1) {
                            append(" · ${task.activeThreads}/${task.maxThreads} THREADS")
                        }
                    }
                    Text(
                        text = eyebrow,
                        fontFamily = ArchivoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.8.sp,
                        color = p.accent,
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = task.fileName,
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Bold,
                        color = p.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.width(10.dp))
                GlassCircleIconButton(Icons.Rounded.Close, "Close", onClick = onDismiss, size = 36.dp)
            }

            // Hero Progress Card (accent tinted)
            SwissGlassCard(accentTinted = true) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${(task.progressFraction * 100).toInt()}%",
                        fontSize = 36.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = p.ink,
                        letterSpacing = (-1).sp,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "${FormatUtils.formatBytes(task.downloadedBytes)} / ${FormatUtils.formatBytes(task.totalBytes)}",
                            fontFamily = ArchivoFontFamily,
                            fontSize = 12.sp,
                            color = p.inkMuted,
                        )
                        if (isSeeding && torrentStats != null) {
                            Text(
                                text = "↑ ${FormatUtils.formatSpeed(torrentStats.uploadRateBytesPerSec)} · Ratio ${String.format(Locale.US, "%.2f", torrentStats.shareRatio)}",
                                fontFamily = ArchivoFontFamily,
                                fontSize = 12.sp,
                                color = p.ok,
                                fontWeight = FontWeight.SemiBold,
                            )
                        } else if (isDownloading) {
                            Text(
                                text = "${FormatUtils.formatSpeed(task.speedBytesPerSec)} · ${FormatUtils.formatEta(task.etaSeconds)} left",
                                fontFamily = ArchivoFontFamily,
                                fontSize = 12.sp,
                                color = p.ink,
                            )
                        }
                    }
                    SegmentedProgressBar(
                        totalBytes = task.totalBytes,
                        fallbackProgress = task.progressFraction,
                        segments = segments,
                        fillColor = if (isSeeding) p.ok else p.accent,
                        isActive = isDownloading,
                        modifier = Modifier.height(12.dp),
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { if (isSeeding) onStopSeeding() else onPauseResume() },
                            modifier = Modifier.weight(1f),
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isSeeding) p.err else p.accent,
                                contentColor = Color.White,
                            ),
                        ) {
                            Icon(
                                imageVector = if (isDownloading || isSeeding) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = when {
                                    isSeeding -> "Stop Seed"
                                    isDownloading -> "Pause"
                                    else -> "Resume"
                                },
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        val videoExtsHero = remember { setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "ts") }
                        val playableTorrentVideo = remember(isTorrent, torrentFiles) {
                            if (!isTorrent) null
                            else torrentFiles.firstOrNull { f ->
                                val ext = f.path.substringAfterLast('.', "").lowercase()
                                val isDoneFile = f.sizeBytes > 0L && f.downloadedBytes >= f.sizeBytes
                                ext in videoExtsHero && (isDoneFile || f.downloadedBytes >= 2L * 1024L * 1024L)
                            }
                        }
                        val showHeroOpenButton = !isTorrent || playableTorrentVideo != null
                        if (showHeroOpenButton) {
                            OutlinedButton(
                                onClick = {
                                    if (playableTorrentVideo != null) onOpenTorrentFile(playableTorrentVideo)
                                    else onOpenExternal()
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, p.hairline),
                                colors = ButtonDefaults.outlinedButtonColors(containerColor = p.glass, contentColor = p.ink),
                            ) {
                                Icon(Icons.Rounded.PlayArrow, null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(4.dp))
                                val heroLabel = when {
                                    playableTorrentVideo != null -> {
                                        val done = playableTorrentVideo.sizeBytes > 0L && playableTorrentVideo.downloadedBytes >= playableTorrentVideo.sizeBytes
                                        if (done) "Play" else "Stream"
                                    }
                                    task.status == DownloadStatus.COMPLETED -> "Open"
                                    else -> "Stream"
                                }
                                Text(heroLabel, fontWeight = FontWeight.SemiBold)
                            }
                        }
                        GlassCircleIconButton(
                            icon = Icons.Rounded.FolderOpen,
                            contentDescription = "Open in File Manager",
                            onClick = { openInFileManager(context, task.filePath.ifBlank { task.destinationDir }) },
                        )
                        Box {
                            GlassCircleIconButton(Icons.Rounded.MoreHoriz, "More", onClick = { showMoreMenu = true })
                            DropdownMenu(
                                expanded = showMoreMenu,
                                onDismissRequest = { showMoreMenu = false },
                                containerColor = p.glassStrong,
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Open in File Manager") },
                                    leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        openInFileManager(context, task.filePath.ifBlank { task.destinationDir })
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Refresh Link") },
                                    leadingIcon = { Icon(Icons.Rounded.Link, null) },
                                    onClick = { showMoreMenu = false; onRefreshLink() },
                                )
                                DropdownMenuItem(
                                    text = { Text("Copy URL") },
                                    leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) },
                                    onClick = { showMoreMenu = false; copyToClipboard(context, "Download URL", task.url) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Share Link") },
                                    leadingIcon = { Icon(Icons.Rounded.Share, null) },
                                    onClick = {
                                        showMoreMenu = false
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/plain"
                                            putExtra(Intent.EXTRA_TEXT, task.url)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Share link"))
                                    },
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Record", color = p.err) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = p.err) },
                                    onClick = { showMoreMenu = false; onDelete(false) },
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete + File", color = p.err) },
                                    leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = p.err) },
                                    onClick = { showMoreMenu = false; onDelete(true) },
                                )
                            }
                        }
                    }
                }
            }

            // Pill Segmented Tabs with spring-animated sliding pill indicator
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .clip(CircleShape)
                    .background(p.ink.copy(alpha = 0.06f))
                    .border(1.dp, p.hairline, CircleShape)
                    .padding(4.dp),
            ) {
                val slotWidth = maxWidth / tabLabels.size
                val indicatorOffset by animateDpAsState(
                    targetValue = slotWidth * innerTab,
                    animationSpec = SwissSprings.NavSlide,
                    label = "detailsTabSlide",
                )
                Box(
                    modifier = Modifier
                        .offset(x = indicatorOffset)
                        .width(slotWidth)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(p.ink),
                )
                Row(modifier = Modifier.fillMaxSize()) {
                    tabLabels.forEachIndexed { idx, label ->
                        val selected = innerTab == idx
                        val interactionSource = remember { MutableInteractionSource() }
                        val textColor by animateColorAsState(
                            targetValue = if (selected) p.canvas else p.inkMuted,
                            animationSpec = tween(200, easing = FastOutSlowInEasing),
                            label = "detailsTabText_$idx",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .tactilePress(interactionSource, pressedScale = 0.92f)
                                .clip(CircleShape)
                                .clickable(
                                    interactionSource = interactionSource,
                                    indication = null,
                                    onClick = { innerTab = idx },
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = textColor,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }

            // Inner Tabs Content with fluid direction-aware slide + fade transition
            AnimatedContent(
                targetState = innerTab,
                transitionSpec = {
                    val forward = targetState > initialState
                    val enter = slideInHorizontally(tween(240, easing = FastOutSlowInEasing)) { w ->
                        if (forward) w / 6 else -w / 6
                    } + fadeIn(tween(200, easing = FastOutSlowInEasing))
                    val exit = slideOutHorizontally(tween(190, easing = FastOutSlowInEasing)) { w ->
                        if (forward) -w / 8 else w / 8
                    } + fadeOut(tween(140, easing = FastOutSlowInEasing))
                    enter togetherWith exit
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(animationSpec = tween(240, easing = FastOutSlowInEasing)),
                label = "detailsTabContent",
            ) { currentTab ->
            when (currentTab) {
                0 -> SwissGlassCard {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        DetailRow("Engine", task.engineType.name)
                        DetailRow("Status", task.status.name)
                        if (isTorrent && torrentStats != null) {
                            DetailRow("Swarm", "${torrentStats.numSeeds} seeds · ${torrentStats.numPeers} peers")
                        } else {
                            DetailRow("Threads", "${task.activeThreads} / ${task.maxThreads}")
                        }
                        DetailRow("Save Path", task.filePath)
                        if (queues.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Queue", fontSize = 13.sp, color = p.inkMuted)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    queues.take(2).forEach { q ->
                                        SwissPillFilter(
                                            text = q.name,
                                            selected = task.queueId == q.id,
                                            onClick = { onMoveToQueue(q.id) },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatMiniCard("Current", FormatUtils.formatSpeed(task.speedBytesPerSec), Modifier.weight(1f))
                        StatMiniCard("Average", FormatUtils.formatSpeed(task.avgSpeedBytesPerSec), Modifier.weight(1f))
                        StatMiniCard("Peak", FormatUtils.formatSpeed(task.peakSpeedBytesPerSec), Modifier.weight(1f))
                        StatMiniCard("Time", FormatUtils.formatEta(task.elapsedActiveSeconds), Modifier.weight(1f))
                    }
                    SwissGlassCard {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("LIVE SPEED", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted)
                            Spacer(Modifier.height(6.dp))
                            SpeedSparkline(samples = speedHistory, modifier = Modifier.fillMaxWidth().height(84.dp))
                        }
                    }
                    if (isTorrent) {
                        SwissGlassCard {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text("TORRENT SWARM", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.accent, fontWeight = FontWeight.SemiBold)
                                    OutlinedButton(onClick = onForceRecheck, shape = CircleShape, border = BorderStroke(1.dp, p.hairline)) {
                                        Text("Force Recheck", fontSize = 12.sp)
                                    }
                                }
                                if (torrentStats != null) {
                                    DetailRow("State", torrentStats.stateLabel)
                                    DetailRow("Seeds", "${torrentStats.numSeeds} (${torrentStats.listSeeds} total)")
                                    DetailRow("Peers", "${torrentStats.numPeers} (${torrentStats.listPeers} total)")
                                    DetailRow("Connections", "${torrentStats.numConnections}")
                                    DetailRow("Upload", FormatUtils.formatSpeed(torrentStats.uploadRateBytesPerSec))
                                    DetailRow("Ratio", "${FormatUtils.formatBytes(torrentStats.totalUploadedBytes)} (${String.format(Locale.US, "%.2f", torrentStats.shareRatio)})")
                                    DetailRow("Pieces", "${torrentStats.piecesDone} / ${torrentStats.piecesTotal}")
                                } else {
                                    Text("Resume torrent to inspect live peers & seeds.", fontSize = 12.sp, color = p.inkMuted)
                                }
                            }
                        }
                    }
                }

                2 -> Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (isTorrent) {
                            if (torrentFiles.isEmpty()) {
                                SwissGlassCard {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        SmoothLoadingDots(color = p.accent, dotSize = 6.dp)
                                        Text("Fetching torrent metadata to list files…", fontSize = 13.sp, color = p.inkMuted)
                                    }
                                }
                            } else {
                                val doneCount = torrentFiles.count { it.sizeBytes > 0 && it.downloadedBytes >= it.sizeBytes }
                                val selectedCount = torrentFiles.count { it.isSelected }
                                val totalFileBytes = torrentFiles.sumOf { if (it.isSelected) it.sizeBytes else 0L }
                                val doneFileBytes = torrentFiles.sumOf { if (it.isSelected) it.downloadedBytes else 0L }

                                // Summary header card
                                val mediaExtsForPl = remember { setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "ts", "mp3", "flac", "aac", "m4a", "ogg", "opus", "wav") }
                                val mediaFilesForPl = remember(torrentFiles) {
                                    torrentFiles
                                        .filter { it.path.substringAfterLast('.', "").lowercase() in mediaExtsForPl }
                                        .sortedBy { it.path.lowercase() }
                                }
                                SwissGlassCard {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(10.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "$doneCount of ${torrentFiles.size} complete",
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = p.ink,
                                                )
                                                Text(
                                                    text = "$selectedCount selected · ${FormatUtils.formatBytes(doneFileBytes)} / ${FormatUtils.formatBytes(totalFileBytes)}",
                                                    fontFamily = ArchivoFontFamily,
                                                    fontSize = 11.sp,
                                                    color = p.inkMuted,
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                SwissPillFilter(
                                                    text = "All",
                                                    selected = selectedCount == torrentFiles.size,
                                                    onClick = { onSetAllFilesPriority(FilePriority.NORMAL) },
                                                )
                                                SwissPillFilter(
                                                    text = "None",
                                                    selected = selectedCount == 0,
                                                    onClick = { onSetAllFilesPriority(FilePriority.SKIP) },
                                                )
                                            }
                                        }
                                        if (mediaFilesForPl.size >= 2) {
                                            OutlinedButton(
                                                onClick = {
                                                    val items = mediaFilesForPl.map { f ->
                                                        val ext = f.path.substringAfterLast('.', "").lowercase()
                                                        val isAudio = ext in setOf("mp3", "flac", "aac", "m4a", "ogg", "opus", "wav")
                                                        PlaylistItem(
                                                            title = f.path.substringAfterLast('/'),
                                                            filePath = "${task.destinationDir}/${f.path}",
                                                            mimeType = if (isAudio) "audio/*" else "video/*",
                                                            sizeBytes = f.sizeBytes,
                                                        )
                                                    }
                                                    PlaylistStore.createPlaylist(
                                                        context = context,
                                                        name = task.fileName,
                                                        description = "Batch · ${items.size} media files",
                                                        initialItems = items,
                                                    )
                                                    Toast.makeText(context, "Saved \"${task.fileName}\" (${items.size} items) to Playlists", Toast.LENGTH_SHORT).show()
                                                },
                                                shape = CircleShape,
                                                border = BorderStroke(1.dp, p.accent.copy(alpha = 0.35f)),
                                                colors = ButtonDefaults.outlinedButtonColors(
                                                    containerColor = p.accent.copy(alpha = 0.08f),
                                                    contentColor = p.accent,
                                                ),
                                                modifier = Modifier.fillMaxWidth(),
                                            ) {
                                                Icon(Icons.Rounded.PlaylistAdd, null, modifier = Modifier.size(18.dp))
                                                Spacer(Modifier.width(6.dp))
                                                Text("Save ${mediaFilesForPl.size} media files as Playlist", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                            }
                                        }
                                    }
                                }

                                val prevBytesMap = remember { mutableMapOf<Int, Long>() }
                                val prevTimeRef = remember { mutableStateOf(System.currentTimeMillis()) }
                                val fileSpeeds = remember(torrentFiles) {
                                    val now = System.currentTimeMillis()
                                    val dtSec = ((now - prevTimeRef.value) / 1000.0).coerceAtLeast(0.5)
                                    val map = mutableMapOf<Int, Long>()
                                    torrentFiles.forEach { f ->
                                        val prev = prevBytesMap[f.fileIndex]
                                        if (prev != null && f.downloadedBytes > prev) {
                                            map[f.fileIndex] = ((f.downloadedBytes - prev) / dtSec).toLong()
                                        }
                                        prevBytesMap[f.fileIndex] = f.downloadedBytes
                                    }
                                    prevTimeRef.value = now
                                    map
                                }

                                val videoExts = setOf("mp4", "mkv", "webm", "avi", "mov", "m4v", "ts")
                                val audioExts = setOf("mp3", "flac", "aac", "m4a", "ogg", "opus", "wav")
                                torrentFiles.forEach { file ->
                                    val isDone = file.sizeBytes > 0L && file.downloadedBytes >= file.sizeBytes
                                    val ext = file.path.substringAfterLast('.', "").lowercase()
                                    val isVideo = ext in videoExts
                                    val isAudio = ext in audioExts
                                    val canStreamNow = isVideo && !isDone && file.downloadedBytes >= 2L * 1024L * 1024L
                                    val fileSpeed = if (isDownloading && !isDone) (fileSpeeds[file.fileIndex] ?: 0L) else 0L
                                    var fileMenuOpen by remember { mutableStateOf(false) }
                                    val statusLabel = when {
                                        isDone -> "Complete"
                                        !file.isSelected -> "Skipped"
                                        !isDownloading -> "Paused"
                                        fileSpeed > 0L -> FormatUtils.formatSpeed(fileSpeed)
                                        file.downloadedBytes > 0L -> "Waiting"
                                        else -> "Pending"
                                    }
                                    val smoothProgress by animateFloatAsState(
                                        targetValue = file.progressFraction.coerceIn(0f, 1f),
                                        animationSpec = SwissSprings.Progress,
                                        label = "fileProg_${file.fileIndex}",
                                    )
                                    val badgeColor by animateColorAsState(
                                        targetValue = when {
                                            isDone -> p.ok
                                            !file.isSelected -> p.inkMuted
                                            fileSpeed > 0L -> p.accent
                                            isVideo -> Color(0xFF7C3AED)
                                            isAudio -> Color(0xFF0284C7)
                                            else -> p.inkMuted
                                        },
                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                        label = "fileBadge_${file.fileIndex}",
                                    )
                                    val barColor by animateColorAsState(
                                        targetValue = if (isDone) p.ok else if (file.isSelected) p.accent else p.inkMuted.copy(alpha = 0.35f),
                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                        label = "fileBar_${file.fileIndex}",
                                    )

                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(18.dp),
                                        color = p.glass,
                                        border = BorderStroke(
                                            1.dp,
                                            if (fileSpeed > 0L && !isDone) p.accent.copy(alpha = 0.30f) else p.hairline,
                                        ),
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 11.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            ) {
                                                // Circular type/selection badge
                                                Box(
                                                    modifier = Modifier
                                                        .size(38.dp)
                                                        .clip(CircleShape)
                                                        .background(badgeColor.copy(alpha = 0.14f))
                                                        .clickable(enabled = !isDone) {
                                                            onSetFilePriority(
                                                                file.fileIndex,
                                                                if (file.isSelected) FilePriority.SKIP else FilePriority.NORMAL,
                                                            )
                                                        },
                                                    contentAlignment = Alignment.Center,
                                                ) {
                                                    Icon(
                                                        imageVector = when {
                                                            isDone -> Icons.Rounded.Check
                                                            isVideo -> Icons.Rounded.Movie
                                                            isAudio -> Icons.Rounded.AudioFile
                                                            else -> Icons.Rounded.InsertDriveFile
                                                        },
                                                        contentDescription = null,
                                                        tint = badgeColor,
                                                        modifier = Modifier.size(18.dp),
                                                    )
                                                }

                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                    Text(
                                                        text = file.path.substringAfterLast('/'),
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = if (file.isSelected || isDone) p.ink else p.inkMuted,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis,
                                                        lineHeight = 17.sp,
                                                    )
                                                    Row(
                                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Text(
                                                            text = "${FormatUtils.formatBytes(file.downloadedBytes)} / ${FormatUtils.formatBytes(file.sizeBytes)}",
                                                            fontFamily = ArchivoFontFamily,
                                                            fontSize = 11.sp,
                                                            color = p.inkMuted,
                                                        )
                                                        Text(
                                                            text = "·  $statusLabel",
                                                            fontFamily = ArchivoFontFamily,
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            color = if (isDone) p.ok else if (fileSpeed > 0L) p.accent else p.inkMuted,
                                                        )
                                                    }
                                                }

                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    if (isDone) {
                                                        GlassCircleIconButton(
                                                            icon = Icons.Rounded.PlayArrow,
                                                            contentDescription = "Open",
                                                            onClick = { onOpenTorrentFile(file) },
                                                            tint = p.ok,
                                                            size = 32.dp,
                                                        )
                                                    } else {
                                                        if (canStreamNow) {
                                                            GlassCircleIconButton(
                                                                icon = Icons.Rounded.Movie,
                                                                contentDescription = "Stream",
                                                                onClick = {
                                                                    onSetFilePriority(file.fileIndex, FilePriority.HIGH)
                                                                    onOpenTorrentFile(file)
                                                                },
                                                                tint = p.accent,
                                                                size = 32.dp,
                                                            )
                                                        }
                                                        val showPauseIcon = isDownloading && file.isSelected
                                                        GlassCircleIconButton(
                                                            icon = if (showPauseIcon) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                            contentDescription = if (showPauseIcon) "Pause" else "Resume",
                                                            onClick = {
                                                                if (showPauseIcon) onSetFilePriority(file.fileIndex, FilePriority.SKIP)
                                                                else {
                                                                    onSetFilePriority(file.fileIndex, FilePriority.NORMAL)
                                                                    if (!isDownloading) onPauseResume()
                                                                }
                                                            },
                                                            size = 32.dp,
                                                        )
                                                    }
                                                    Box {
                                                        IconButton(
                                                            onClick = { fileMenuOpen = true },
                                                            modifier = Modifier.size(30.dp),
                                                        ) {
                                                            Icon(Icons.Rounded.MoreVert, "Options", tint = p.inkMuted, modifier = Modifier.size(18.dp))
                                                        }
                                                        DropdownMenu(expanded = fileMenuOpen, onDismissRequest = { fileMenuOpen = false }, containerColor = p.glassStrong) {
                                                            if (isDone) {
                                                                DropdownMenuItem(text = { Text("Open / Play") }, leadingIcon = { Icon(Icons.Rounded.PlayArrow, null) }, onClick = { fileMenuOpen = false; onOpenTorrentFile(file) })
                                                            } else {
                                                                if (isVideo) {
                                                                    DropdownMenuItem(
                                                                        text = { Text(if (canStreamNow) "Play while downloading" else "Try play (boost priority)") },
                                                                        leadingIcon = { Icon(Icons.Rounded.Movie, null) },
                                                                        onClick = {
                                                                            fileMenuOpen = false
                                                                            onSetFilePriority(file.fileIndex, FilePriority.HIGH)
                                                                            onOpenTorrentFile(file)
                                                                        },
                                                                    )
                                                                } else {
                                                                    DropdownMenuItem(text = { Text("Open") }, leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) }, onClick = { fileMenuOpen = false; onOpenTorrentFile(file) })
                                                                }
                                                                DropdownMenuItem(text = { Text("Priority: High") }, onClick = { fileMenuOpen = false; onSetFilePriority(file.fileIndex, FilePriority.HIGH) })
                                                                DropdownMenuItem(text = { Text("Priority: Normal") }, onClick = { fileMenuOpen = false; onSetFilePriority(file.fileIndex, FilePriority.NORMAL) })
                                                                DropdownMenuItem(text = { Text("Priority: Low") }, onClick = { fileMenuOpen = false; onSetFilePriority(file.fileIndex, FilePriority.LOW) })
                                                                DropdownMenuItem(text = { Text("Skip / Pause") }, onClick = { fileMenuOpen = false; onSetFilePriority(file.fileIndex, FilePriority.SKIP) })
                                                            }
                                                            DropdownMenuItem(
                                                                text = { Text("Open in File Manager") },
                                                                leadingIcon = { Icon(Icons.Rounded.FolderOpen, null) },
                                                                onClick = {
                                                                    fileMenuOpen = false
                                                                    openInFileManager(context, "${task.destinationDir}/${file.path}")
                                                                },
                                                            )
                                                            DropdownMenuItem(text = { Text("Copy path") }, leadingIcon = { Icon(Icons.Rounded.ContentCopy, null) }, onClick = { fileMenuOpen = false; copyToClipboard(context, "File path", "${task.destinationDir}/${file.path}") })
                                                            DropdownMenuItem(text = { Text("Delete file", color = p.err) }, leadingIcon = { Icon(Icons.Rounded.Delete, null, tint = p.err) }, onClick = { fileMenuOpen = false; onDeleteTorrentFile(file) })
                                                        }
                                                    }
                                                }
                                            }

                                            // Smooth progress bar + percentage label
                                            Row(
                                                modifier = Modifier.fillMaxWidth().padding(start = 48.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .height(4.dp)
                                                        .clip(CircleShape)
                                                        .background(p.hairline),
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .fillMaxWidth(smoothProgress)
                                                            .height(4.dp)
                                                            .clip(CircleShape)
                                                            .background(barColor),
                                                    )
                                                }
                                                Text(
                                                    text = "${(smoothProgress * 100).toInt()}%",
                                                    fontFamily = ArchivoFontFamily,
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = if (isDone) p.ok else p.inkMuted,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        } else if (segments.isEmpty()) {
                            SwissGlassCard {
                                Text(
                                    text = "Single-stream transfer or non-HTTP engine.",
                                    fontSize = 13.sp,
                                    color = p.inkMuted,
                                    modifier = Modifier.padding(16.dp),
                                )
                            }
                        } else {
                            SwissGlassCard {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("${segments.count { it.isComplete }}/${segments.size} segments complete", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = p.ink)
                                    segments.forEach { seg ->
                                        val segTotal = if (seg.endByte >= seg.startByte) seg.endByte - seg.startByte + 1 else 0L
                                        val segDone = (seg.currentByte - seg.startByte).coerceAtLeast(0L)
                                        val frac = if (segTotal > 0L) (segDone.toFloat() / segTotal.toFloat()).coerceIn(0f, 1f) else 0f
                                        val smoothFrac by animateFloatAsState(
                                            targetValue = frac,
                                            animationSpec = SwissSprings.Progress,
                                            label = "segFrac_${seg.segmentIndex}",
                                        )
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Text("#${seg.segmentIndex + 1}", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted, modifier = Modifier.width(24.dp))
                                            Box(modifier = Modifier.weight(1f).height(5.dp).clip(CircleShape).background(p.hairline)) {
                                                Box(modifier = Modifier.fillMaxWidth(smoothFrac).height(5.dp).clip(CircleShape).background(p.accent))
                                            }
                                            Text("${(smoothFrac * 100).toInt()}%", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted, modifier = Modifier.width(34.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                3 -> SwissGlassCard {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ACTIVITY LOG", fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.accent, fontWeight = FontWeight.SemiBold)
                        if (events.isEmpty()) {
                            Text("No events logged yet.", fontSize = 13.sp, color = p.inkMuted)
                        } else {
                            val fmt = remember { SimpleDateFormat("MMM d, HH:mm:ss", Locale.getDefault()) }
                            events.forEach { ev ->
                                Column(modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
                                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(
                                            text = ev.eventType,
                                            fontFamily = ArchivoFontFamily,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = when (ev.eventType) {
                                                "COMPLETED" -> p.ok
                                                "FAILED", "CANCELLED" -> p.err
                                                "PAUSED" -> p.warn
                                                else -> p.accent
                                            },
                                        )
                                        Text(fmt.format(Date(ev.timestamp)), fontFamily = ArchivoFontFamily, fontSize = 11.sp, color = p.inkMuted)
                                    }
                                    Text(ev.message, fontSize = 13.sp, color = p.ink)
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun StatMiniCard(label: String, value: String, modifier: Modifier = Modifier) {
    val p = BlackHoleTheme.palette
    SwissGlassCard(modifier = modifier, cornerRadius = 16.dp) {
        Column(modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, fontFamily = ArchivoFontFamily, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = p.ink, maxLines = 1)
            Text(label, fontSize = 10.sp, color = p.inkMuted, maxLines = 1)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    val p = BlackHoleTheme.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top,
    ) {
        Text(label, fontSize = 13.sp, color = p.inkMuted)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = p.ink,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f, fill = false),
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
}

/**
 * Opens the target file's folder (or directory itself) in the user's file manager.
 * Falls back cleanly across Android Files / third-party explorers / Downloads app / clipboard.
 */
fun openInFileManager(context: Context, targetPath: String) {
    val clean = targetPath.trim()
    if (clean.isBlank()) {
        Toast.makeText(context, "No path available", Toast.LENGTH_SHORT).show()
        return
    }
    val f = java.io.File(clean)
    val folder = if (f.isDirectory) f else (f.parentFile ?: f)
    val extRoot = android.os.Environment.getExternalStorageDirectory().absolutePath.trimEnd('/')
    val folderAbs = folder.absolutePath
    val relPath = if (folderAbs.startsWith(extRoot)) {
        folderAbs.removePrefix(extRoot).trimStart('/')
    } else {
        folderAbs.trimStart('/')
    }

    // 1. Standard DocumentsContract directory intent (Google Files, Android Files, MiXplorer, Solid Explorer)
    val docUri = android.net.Uri.Builder()
        .scheme("content")
        .authority("com.android.externalstorage.documents")
        .appendPath("document")
        .appendPath("primary:$relPath")
        .build()

    val candidates = listOf(
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(docUri, "vnd.android.document/directory")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(
                android.provider.DocumentsContract.buildTreeDocumentUri(
                    "com.android.externalstorage.documents",
                    "primary:$relPath",
                ),
                "vnd.android.document/directory",
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        },
        Intent(android.app.DownloadManager.ACTION_VIEW_DOWNLOADS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )

    for (intent in candidates) {
        val launched = runCatching { context.startActivity(intent); true }.getOrDefault(false)
        if (launched) return
    }

    copyToClipboard(context, "Folder path", folderAbs)
    Toast.makeText(context, "No file manager handled intent; copied: $folderAbs", Toast.LENGTH_LONG).show()
}
