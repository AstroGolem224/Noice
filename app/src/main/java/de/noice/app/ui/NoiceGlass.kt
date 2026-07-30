package de.noice.app.ui

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Composable
internal fun NoiceBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .background(
                Brush.verticalGradient(
                    0f to Color(0xFF2A2117),
                    0.42f to colors.background,
                    1f to Color(0xFF120F0D),
                ),
            )
            .drawBehind { drawNoiceNoise() },
    ) {
        val nativeBlur = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Modifier.blur(44.dp)
        } else {
            Modifier
        }
        Box(
            Modifier
                .align(Alignment.TopEnd)
                .offset(x = 78.dp, y = (-72).dp)
                .size(250.dp)
                .then(nativeBlur)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x66FFD447),
                            Color(0x18F59E3D),
                            Color.Transparent,
                        ),
                    ),
                    RoundedCornerShape(50),
                ),
        )
        Box(
            Modifier
                .align(Alignment.CenterStart)
                .offset(x = (-110).dp, y = 80.dp)
                .size(230.dp)
                .then(nativeBlur)
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            Color(0x3DF27A52),
                            Color(0x12F59E3D),
                            Color.Transparent,
                        ),
                    ),
                    RoundedCornerShape(50),
                ),
        )
        Box(
            Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0x0AFFFFFF), Color(0x14000000)),
                    ),
                ),
        )
        content()
    }
}

@Composable
internal fun GlassPane(
    modifier: Modifier = Modifier,
    radius: Dp = 24.dp,
    padding: PaddingValues = PaddingValues(16.dp),
    elevated: Boolean = false,
    content: @Composable () -> Unit,
) {
    val shape = RoundedCornerShape(radius)
    val colors = MaterialTheme.colorScheme
    val border = Brush.linearGradient(
        colors = listOf(
            Color(0x70FFD980),
            colors.outlineVariant.copy(alpha = 0.48f),
            Color(0x38F27A52),
        ),
        tileMode = TileMode.Clamp,
    )
    Surface(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color.White.copy(alpha = if (elevated) 0.10f else 0.07f),
                        Color(0xFF211D18).copy(alpha = 0.62f),
                    ),
                ),
            )
            .border(width = 1.dp, brush = border, shape = shape),
        shape = shape,
        color = colors.surface.copy(alpha = if (elevated) 0.90f else 0.78f),
        contentColor = colors.onSurface,
        tonalElevation = if (elevated) 6.dp else 2.dp,
        shadowElevation = if (elevated) 8.dp else 2.dp,
    ) {
        Box(Modifier.padding(padding)) { content() }
    }
}

internal fun Color.glass(alpha: Float = 0.90f): Color = copy(alpha = alpha)

private fun DrawScope.drawNoiceNoise() {
    val dot = Color.White.copy(alpha = 0.018f)
    repeat(220) { index ->
        val x = ((index * 73) % 997) / 997f * size.width
        val y = ((index * 151 + 31) % 991) / 991f * size.height
        drawCircle(dot, radius = if (index % 5 == 0) 1.1f else 0.65f, center = androidx.compose.ui.geometry.Offset(x, y))
    }
}
