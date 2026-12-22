package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp

/** Soft aurora glow behind the whole app; the glass layers sit on top of it. */
@Composable
fun GlassBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(GlassBase)
            .drawBehind {
                val w = size.width
                val h = size.height
                drawRect(
                    Brush.radialGradient(
                        listOf(AuroraViolet.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(w * 0.15f, h * 0.10f), radius = w * 1.0f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(AuroraCyan.copy(alpha = 0.32f), Color.Transparent),
                        center = Offset(w * 0.95f, h * 0.45f), radius = w * 0.95f
                    )
                )
                drawRect(
                    Brush.radialGradient(
                        listOf(AuroraRose.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(w * 0.20f, h * 0.95f), radius = w * 1.0f
                    )
                )
            }
    ) { content() }
}

/** Frosted glass panel: translucent fill, light top edge, hairline border. */
fun Modifier.glass(
    shape: Shape = RoundedCornerShape(22.dp),
    strong: Boolean = false
): Modifier {
    val top = if (strong) 0x40FFFFFF else 0x2EFFFFFF
    val bottom = if (strong) 0x1AFFFFFF else 0x10FFFFFF
    return this
        .clip(shape)
        .background(Brush.verticalGradient(listOf(Color(top), Color(bottom))))
        .border(
            width = 1.dp,
            brush = Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.38f), Color.White.copy(alpha = 0.04f))
            ),
            shape = shape
        )
}
