package com.deeper.hirz.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.deeper.hirz.ui.theme.Brass
import com.deeper.hirz.ui.theme.HirzTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val brassSweep = listOf(Brass.light, Brass.mid, Brass.dark, Brass.mid, Brass.light)

/**
 * The signature of the bold design: a struck brass seal with a milled rim, holding
 * whatever is being protected in its centre.
 */
@Composable
fun Seal(size: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val face = HirzTheme.colors.surface
    Box(modifier.size(size).shadow(12.dp, CircleShape), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val radius = this.size.minDimension / 2
            val brass = Brush.linearGradient(brassSweep, Offset.Zero, Offset(this.size.width, this.size.height))
            drawCircle(brass, radius)
            // The milled rim: short cuts all the way round.
            val teeth = 56
            repeat(teeth) { index ->
                val angle = 2.0 * PI * index / teeth
                val direction = Offset(cos(angle).toFloat(), sin(angle).toFloat())
                drawLine(
                    Brass.dark,
                    center + direction * (radius * 0.91f),
                    center + direction * radius,
                    strokeWidth = radius * 0.025f,
                )
            }
            drawCircle(face, radius * 0.82f)
            drawCircle(brass, radius * 0.82f, style = Stroke(radius * 0.035f))
            drawCircle(Brass.mid.copy(alpha = 0.45f), radius * 0.72f, style = Stroke(radius * 0.012f))
        }
        content()
    }
}

/** Faint rings of the seal pressed into the page, centred near its top. */
fun Modifier.sealWatermark(strength: Float = 0.09f, centreX: Float = 0.5f, centreY: Float = 0.14f): Modifier =
    drawBehind {
        val centre = Offset(size.width * centreX, size.height * centreY)
        val step = 34.dp.toPx()
        repeat(6) { index ->
            drawCircle(
                Brass.mid.copy(alpha = strength * (1f - index / 7f)),
                radius = step * (index + 2),
                center = centre,
                style = Stroke(if (index % 2 == 0) 1.5.dp.toPx() else 0.75.dp.toPx()),
            )
        }
    }

/** A rim lit from above: bright along the top edge, shaded along the bottom. */
fun litRim(isDark: Boolean): Brush = Brush.verticalGradient(
    if (isDark) {
        listOf(Color.White.copy(alpha = 0.18f), Color.White.copy(alpha = 0.03f))
    } else {
        listOf(Color.White, Color(0x33201600))
    },
)
