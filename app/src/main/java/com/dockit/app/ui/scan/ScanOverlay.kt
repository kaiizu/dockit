package com.dockit.app.ui.scan

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.dockit.app.core.scan.Quad
import kotlin.math.hypot

@Composable
fun ScanOverlay(
    quad: Quad?,
    aspect: Float,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val safeAspect = if (aspect.isFinite() && aspect > 0f) aspect else 0.75f
        val content = contentRect(size.width, size.height, safeAspect)
        if (quad == null) {
            drawSearchingFrame(content)
            return@Canvas
        }
        val points = quad.points.map {
            Offset(
                content.left + it.x * content.width,
                content.top + it.y * content.height,
            )
        }
        val quadPath = Path().apply {
            moveTo(points[0].x, points[0].y)
            lineTo(points[1].x, points[1].y)
            lineTo(points[2].x, points[2].y)
            lineTo(points[3].x, points[3].y)
            close()
        }
        val dimPath = Path().apply {
            fillType = PathFillType.EvenOdd
            addRect(Rect(0f, 0f, size.width, size.height))
            addPath(quadPath)
        }
        drawPath(dimPath, Color.Black.copy(alpha = 0.38f))

        val accent = Color(0xFF70F3BC)
        drawPath(
            path = quadPath,
            color = accent.copy(alpha = 0.22f),
            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round),
        )
        drawPath(
            path = quadPath,
            color = accent,
            style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round),
        )
        for (index in points.indices) {
            val point = points[index]
            val previous = points[(index + 3) % 4]
            val next = points[(index + 1) % 4]
            drawCornerLine(point, previous, accent)
            drawCornerLine(point, next, accent)
            drawCircle(Color.White, radius = 3.dp.toPx(), center = point)
        }
    }
}

private fun contentRect(width: Float, height: Float, aspect: Float): Rect {
    // PreviewView usa FIT_CENTER: la imagen completa cabe en la pantalla.
    val viewAspect = width / height
    val contentWidth: Float
    val contentHeight: Float
    if (viewAspect > aspect) {
        contentHeight = height
        contentWidth = height * aspect
    } else {
        contentWidth = width
        contentHeight = width / aspect
    }
    val left = (width - contentWidth) / 2f
    val top = (height - contentHeight) / 2f
    return Rect(left, top, left + contentWidth, top + contentHeight)
}

private fun DrawScope.drawSearchingFrame(content: Rect) {
    val inset = 18.dp.toPx()
    val length = 26.dp.toPx()
    val color = Color.White.copy(alpha = 0.55f)
    val stroke = 2.dp.toPx()
    val left = content.left + inset
    val top = content.top + inset
    val right = content.right - inset
    val bottom = content.bottom - inset
    // Esquinas del visor de búsqueda.
    drawLine(color, Offset(left, top), Offset(left + length, top), stroke, StrokeCap.Round)
    drawLine(color, Offset(left, top), Offset(left, top + length), stroke, StrokeCap.Round)
    drawLine(color, Offset(right, top), Offset(right - length, top), stroke, StrokeCap.Round)
    drawLine(color, Offset(right, top), Offset(right, top + length), stroke, StrokeCap.Round)
    drawLine(color, Offset(left, bottom), Offset(left + length, bottom), stroke, StrokeCap.Round)
    drawLine(color, Offset(left, bottom), Offset(left, bottom - length), stroke, StrokeCap.Round)
    drawLine(color, Offset(right, bottom), Offset(right - length, bottom), stroke, StrokeCap.Round)
    drawLine(color, Offset(right, bottom), Offset(right, bottom - length), stroke, StrokeCap.Round)
}

private fun DrawScope.drawCornerLine(origin: Offset, towards: Offset, color: Color) {
    val dx = towards.x - origin.x
    val dy = towards.y - origin.y
    val length = hypot(dx.toDouble(), dy.toDouble()).toFloat().coerceAtLeast(1f)
    val end = Offset(
        origin.x + dx / length * 22.dp.toPx(),
        origin.y + dy / length * 22.dp.toPx(),
    )
    drawLine(color, origin, end, 4.dp.toPx(), StrokeCap.Round)
}
