package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.core.MonitorStatus
import com.example.core.OverallState
import com.example.ui.theme.IndigoDeep
import com.example.ui.theme.LocalStatusPalette
import com.example.ui.theme.TealAccentDark
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun PhobeLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(10.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(IndigoDeep, primary, accent.copy(alpha = 0.85f)),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.68f)) {
            val w = this.size.width
            val h = this.size.height
            val shield = Path().apply {
                moveTo(w * 0.5f, h * 0.06f)
                lineTo(w * 0.88f, h * 0.22f)
                lineTo(w * 0.88f, h * 0.52f)
                cubicTo(w * 0.88f, h * 0.76f, w * 0.70f, h * 0.90f, w * 0.5f, h * 0.96f)
                cubicTo(w * 0.30f, h * 0.90f, w * 0.12f, h * 0.76f, w * 0.12f, h * 0.52f)
                lineTo(w * 0.12f, h * 0.22f)
                close()
            }
            drawPath(shield, color = Color.White.copy(alpha = 0.95f), style = Stroke(width = w * 0.11f))
            drawArc(
                color = TealAccentDark,
                startAngle = -140f,
                sweepAngle = 210f,
                useCenter = false,
                topLeft = Offset(w * 0.31f, h * 0.31f),
                size = Size(w * 0.38f, h * 0.38f),
                style = Stroke(width = w * 0.09f, cap = StrokeCap.Round),
            )
            drawLine(
                color = TealAccentDark,
                start = Offset(w * 0.5f, h * 0.5f),
                end = Offset(w * 0.68f, h * 0.34f),
                strokeWidth = w * 0.09f,
                cap = StrokeCap.Round,
            )
            drawCircle(color = Color.White, radius = w * 0.07f, center = Offset(w * 0.5f, h * 0.5f))
        }
    }
}

@Composable
fun StatusBadge(
    status: MonitorStatus,
    modifier: Modifier = Modifier,
) {
    val palette = LocalStatusPalette.current
    val (bg, fg) = when (status) {
        MonitorStatus.HEALTHY -> palette.healthyContainer to palette.healthy
        MonitorStatus.SLOW -> palette.slowContainer to palette.slow
        MonitorStatus.FAILED -> palette.failedContainer to palette.failed
        MonitorStatus.PENDING -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(fg),
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = status.label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = fg,
            )
        }
    }
}

@Composable
fun PulsingLiveDot(
    state: OverallState,
    modifier: Modifier = Modifier,
) {
    val palette = LocalStatusPalette.current
    val dotColor = when (state) {
        OverallState.READY -> TealAccentDark
        OverallState.RUNNING -> palette.healthy
        OverallState.PAUSED -> palette.slow
    }
    val transition = rememberInfiniteTransition(label = "live_pulse")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse_alpha",
    )
    Box(
        modifier = modifier.size(12.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (state != OverallState.PAUSED) {
            Box(
                modifier = Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(dotColor.copy(alpha = alpha * 0.4f)),
            )
        }
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(dotColor),
        )
    }
}

fun formatRelativeTime(timestampMillis: Long?): String {
    if (timestampMillis == null) return "Never"
    val diff = System.currentTimeMillis() - timestampMillis
    return when {
        diff < 0 -> {
            val ahead = -diff
            when {
                ahead < 60_000L -> "in <1m"
                ahead < 3_600_000L -> "in ${ahead / 60_000L}m"
                ahead < 86_400_000L -> "in ${ahead / 3_600_000L}h"
                else -> "in ${ahead / 86_400_000L}d"
            }
        }
        diff < 60_000L -> "just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> "${diff / 3_600_000L}h ago"
        else -> SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timestampMillis))
    }
}

fun formatShortTime(timestampMillis: Long): String {
    return SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(timestampMillis))
}

fun formatDateTime(timestampMillis: Long): String {
    return SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(timestampMillis))
}
