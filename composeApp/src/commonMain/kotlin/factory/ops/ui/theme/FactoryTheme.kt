package factory.ops.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlin.math.pow

val Canvas = Color(0xFFF2F6FA)
val SurfaceWhite = Color(0xFFFFFFFF)
val Ink = Color(0xFF1A1A1A)
val InkMuted = Color(0xFF5C6B7A)
val Line = Color(0xFFE7EEF5)
val Blue = Color(0xFF003B95)
val Action = Color(0xFF006CE4)
val OnAction = Color(0xFFFFFFFF)
val Hold = Color(0xFFB45309)
val Good = Color(0xFF067647)
val Bad = Color(0xFFC2410C)
val Chip = Color(0xFFE8F1FB)

fun Color.contrastColor(): Color {
    fun linear(channel: Float): Double {
        val value = channel.toDouble()
        return if (value <= 0.03928) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
    }
    fun luminance(color: Color): Double =
        0.2126 * linear(color.red) + 0.7152 * linear(color.green) + 0.0722 * linear(color.blue)
    fun ratio(first: Double, second: Double): Double {
        val lighter = maxOf(first, second)
        val darker = minOf(first, second)
        return (lighter + 0.05) / (darker + 0.05)
    }
    val background = luminance(this)
    return if (ratio(1.0, background) >= ratio(luminance(Ink), background)) Color.White else Ink
}

private val FactoryColors = lightColorScheme(
    primary = Action,
    onPrimary = OnAction,
    background = Canvas,
    onBackground = Ink,
    surface = SurfaceWhite,
    onSurface = Ink,
    onSurfaceVariant = InkMuted,
    outline = Line,
    error = Bad,
    onError = OnAction,
)

object FactoryType {
    val screenTitle = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Ink)
    val section = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
    val body = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Normal, color = Ink)
    val quantity = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink)
    val meta = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.Normal, color = InkMuted)
    val caption = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Normal, color = InkMuted)
}

@Composable
fun FactoryTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = FactoryColors, content = content)
}
