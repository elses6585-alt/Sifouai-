package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmethystPrimary
import com.example.ui.theme.SoftLavender

/**
 * Lightweight vector emblem for sifo AI optimized for low-end devices.
 * Uses flat color fills and avoids per-frame Path/Gradient allocations.
 */
@Composable
fun SifoAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    isThinking: Boolean = false,
    contentDescriptionText: String? = null,
) {
    val semanticsModifier = if (contentDescriptionText != null) {
        modifier.semantics { contentDescription = contentDescriptionText }
    } else {
        modifier
    }

    val pulseAlpha = if (isThinking) {
        val transition = rememberInfiniteTransition(label = "sifo_pulse")
        val value by transition.animateFloat(
            initialValue = 0.55f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 700, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "alpha",
        )
        value
    } else {
        1f
    }

    Box(
        modifier = semanticsModifier
            .size(size)
            .clip(CircleShape)
            .background(AmethystPrimary)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(size * 0.66f)
                .alpha(pulseAlpha)
        ) {
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val outerR = this.size.minDimension / 2f
            val innerR = outerR * 0.34f
            val starPath = Path().apply {
                moveTo(cx, cy - outerR)
                quadraticTo(cx + innerR * 0.4f, cy - innerR * 0.4f, cx + outerR, cy)
                quadraticTo(cx + innerR * 0.4f, cy + innerR * 0.4f, cx, cy + outerR)
                quadraticTo(cx - innerR * 0.4f, cy + innerR * 0.4f, cx - outerR, cy)
                quadraticTo(cx - innerR * 0.4f, cy - innerR * 0.4f, cx, cy - outerR)
                close()
            }
            drawPath(path = starPath, color = SoftLavender)
        }
    }
}
