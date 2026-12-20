package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AmethystPrimary
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.VioletGlow

/**
 * Custom vector emblem for sifo AI inspired by the app's faceted violet star prism.
 */
@Composable
fun SifoAvatar(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    isThinking: Boolean = false,
    contentDescriptionText: String? = null,
) {
    val transition = rememberInfiniteTransition(label = "sifo_avatar")
    val pulse by transition.animateFloat(
        initialValue = 0.9f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (isThinking) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "rotation",
    )

    val semanticsModifier = if (contentDescriptionText != null) {
        modifier.semantics { contentDescription = contentDescriptionText }
    } else {
        modifier
    }

    Box(
        modifier = semanticsModifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(DeepPurple, AmethystPrimary)
                )
            )
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size * 0.7f)) {
            val scale = if (isThinking) pulse else 1f
            val cx = this.size.width / 2f
            val cy = this.size.height / 2f
            val outerR = (this.size.minDimension / 2f) * scale
            val innerR = outerR * 0.34f

            rotate(degrees = if (isThinking) rotation else 0f, pivot = Offset(cx, cy)) {
                val starPath = Path().apply {
                    moveTo(cx, cy - outerR)
                    quadraticTo(cx + innerR * 0.4f, cy - innerR * 0.4f, cx + outerR, cy)
                    quadraticTo(cx + innerR * 0.4f, cy + innerR * 0.4f, cx, cy + outerR)
                    quadraticTo(cx - innerR * 0.4f, cy + innerR * 0.4f, cx - outerR, cy)
                    quadraticTo(cx - innerR * 0.4f, cy - innerR * 0.4f, cx, cy - outerR)
                    close()
                }
                drawPath(
                    path = starPath,
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White, SoftLavender, VioletGlow),
                        center = Offset(cx, cy),
                        radius = outerR,
                    )
                )
            }

            if (isThinking) {
                drawCircle(
                    color = SoftLavender.copy(alpha = 0.45f),
                    radius = outerR * 1.15f,
                    style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round),
                )
            }
        }
    }
}
