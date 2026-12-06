package factory.ops.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import factory.ops.ui.theme.Blue
import factory.ops.ui.theme.OnAction
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FactoryMark(
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    plate: Color = Blue,
    ink: Color = OnAction,
) {
    Canvas(
        modifier
            .size(size)
            .semantics { contentDescription = description },
    ) {
        val radius = this.size.minDimension * 0.22f
        drawRoundRect(color = plate, cornerRadius = CornerRadius(radius, radius))
        val width = this.size.width
        val height = this.size.height
        fun at(px: Float, py: Float) = Offset(width * px, height * py)
        drawGear(at(0.37f, 0.30f), width * 0.09f, width * 0.145f, 8, 0f, ink, plate)
        drawGear(at(0.61f, 0.33f), width * 0.07f, width * 0.11f, 6, (PI / 6.0).toFloat(), ink, plate)
        val thread = width * 0.018f
        repeat(3) { index ->
            val offset = index * 0.022f
            drawThread(at(0.14f, 0.52f + offset), at(0.42f, 0.54f + offset * 0.5f), at(0.86f, 0.46f + offset * 0.35f), thread, ink)
            drawThread(at(0.14f, 0.76f + offset), at(0.42f, 0.74f + offset * 0.5f), at(0.86f, 0.84f + offset * 0.25f), thread, ink)
        }
        drawRoundRect(
            color = ink,
            topLeft = at(0.46f, 0.615f),
            size = Size(width * 0.18f, height * 0.07f),
            cornerRadius = CornerRadius(height * 0.035f, height * 0.035f),
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawGear(
    center: Offset,
    root: Float,
    tip: Float,
    teeth: Int,
    rotation: Float,
    ink: Color,
    plate: Color,
) {
    drawPath(cog(center, root, tip, teeth, rotation), ink)
    drawCircle(plate, root * 0.42f, center)
    drawCircle(ink, root * 0.16f, center)
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawThread(
    start: Offset,
    bend: Offset,
    end: Offset,
    width: Float,
    ink: Color,
) {
    val path = Path().apply {
        moveTo(start.x, start.y)
        lineTo(bend.x, bend.y)
        lineTo(end.x, end.y)
    }
    drawPath(path, ink, style = Stroke(width, cap = StrokeCap.Round, join = StrokeJoin.Round))
}

private fun cog(center: Offset, root: Float, tip: Float, teeth: Int, rotation: Float): Path {
    val path = Path()
    val sweep = (2.0 * PI / teeth).toFloat()
    val tooth = sweep * 0.46f
    for (index in 0 until teeth) {
        val start = index * sweep - (PI.toFloat() / 2f) + rotation
        val points = listOf(
            point(center, start, root),
            point(center, start + tooth * 0.18f, tip),
            point(center, start + tooth * 0.82f, tip),
            point(center, start + tooth, root),
            point(center, start + sweep, root),
        )
        points.forEachIndexed { pointIndex, offset ->
            if (index == 0 && pointIndex == 0) path.moveTo(offset.x, offset.y) else path.lineTo(offset.x, offset.y)
        }
    }
    path.close()
    return path
}

private fun point(center: Offset, angle: Float, radius: Float): Offset =
    Offset(center.x + cos(angle) * radius, center.y + sin(angle) * radius)
