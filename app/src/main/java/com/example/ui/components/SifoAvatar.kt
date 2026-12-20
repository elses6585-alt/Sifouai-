package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmethystPrimary
import com.example.ui.theme.SoftLavender

/**
 * Ultra-lightweight emblem tuned for 2 GB RAM devices (no Canvas/Path allocations).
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
            initialValue = 0.5f,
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
            .background(AmethystPrimary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesome,
            contentDescription = null,
            tint = SoftLavender,
            modifier = Modifier
                .size(size * 0.56f)
                .alpha(pulseAlpha),
        )
    }
}
