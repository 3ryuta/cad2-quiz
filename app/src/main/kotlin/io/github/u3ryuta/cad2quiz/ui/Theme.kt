package io.github.u3ryuta.cad2quiz.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp

private val BlueprintColors = darkColorScheme(
    primary = Color(0xFFFAC775),
    onPrimary = Color(0xFF0B2A4A),
    secondary = Color(0xFF85B7EB),
    onSecondary = Color(0xFF0B2A4A),
    tertiary = Color(0xFF5DCAA5),
    onTertiary = Color(0xFF0B2A4A),
    background = Color(0xFF0B2A4A),
    onBackground = Color(0xFFE6F1FB),
    surface = Color(0xFF0B2A4A),
    onSurface = Color(0xFFE6F1FB),
    surfaceVariant = Color(0xFF133C66),
    onSurfaceVariant = Color(0xFF85B7EB),
    outline = Color(0xFF378ADD),
    outlineVariant = Color(0xFF185FA5),
    error = Color(0xFFF0997B),
    onError = Color(0xFF0B2A4A),
)

@Composable
fun Cad2QuizTheme(content: @Composable () -> Unit) {
    val base = Typography()
    val mono = FontFamily.Monospace
    val typography = base.copy(
        labelLarge = base.labelLarge.copy(fontFamily = mono),
        labelMedium = base.labelMedium.copy(fontFamily = mono),
        labelSmall = base.labelSmall.copy(fontFamily = mono),
    )
    MaterialTheme(colorScheme = BlueprintColors, typography = typography, content = content)
}

fun Modifier.dashedBorder(color: Color): Modifier = drawBehind {
    drawRect(
        color = color,
        style = Stroke(
            width = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
        ),
    )
}
