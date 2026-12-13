package com.dockit.app.core.scan

import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class NormPoint(val x: Float, val y: Float) {
    fun distanceTo(other: NormPoint): Float {
        val dx = x - other.x
        val dy = y - other.y
        return sqrt(dx * dx + dy * dy)
    }
}

/**
 * Cuatro esquinas normalizadas (0..1) del documento, en orden
 * superior-izquierda, superior-derecha, inferior-derecha, inferior-izquierda.
 */
data class Quad(
    val tl: NormPoint,
    val tr: NormPoint,
    val br: NormPoint,
    val bl: NormPoint,
) {
    val points: List<NormPoint> get() = listOf(tl, tr, br, bl)

    fun area(): Float {
        val pts = points
        var sum = 0f
        for (index in pts.indices) {
            val current = pts[index]
            val next = pts[(index + 1) % pts.size]
            sum += current.x * next.y - next.x * current.y
        }
        return abs(sum) / 2f
    }

    fun isUsable(): Boolean {
        if (points.any { it.x < -0.05f || it.x > 1.05f || it.y < -0.05f || it.y > 1.05f }) {
            return false
        }
        if (area() < 0.035f) return false
        val minPairDistance = 0.035f
        for (i in points.indices) {
            for (j in i + 1 until points.size) {
                if (points[i].distanceTo(points[j]) < minPairDistance) return false
            }
        }
        return true
    }

    fun maxCornerDistance(other: Quad): Float {
        return points.indices.maxOf { points[it].distanceTo(other.points[it]) }
    }

    /** Un cuadrilátero de documento debe ser convexo y no cruzarse. */
    fun isConvex(): Boolean {
        val p = points
        fun cross(a: NormPoint, b: NormPoint, c: NormPoint): Float =
            (b.x - a.x) * (c.y - a.y) - (b.y - a.y) * (c.x - a.x)
        val values = (0 until 4).map { cross(p[it], p[(it + 1) % 4], p[(it + 2) % 4]) }
        return values.all { it > 0.00005f } || values.all { it < -0.00005f }
    }

    /** Válido para confirmar el recorte manual. */
    fun isValidCrop(): Boolean = area() >= 0.02f && isConvex()

    companion object {
        fun ordered(points: List<NormPoint>): Quad? {
            if (points.size != 4) return null
            val sortedByY = points.sortedBy { it.y }
            val top = sortedByY.take(2).sortedBy { it.x }
            val bottom = sortedByY.takeLast(2).sortedBy { it.x }
            return Quad(
                tl = top[0],
                tr = top[1],
                br = bottom[1],
                bl = bottom[0],
            ).takeIf { it.isUsable() }
        }

        fun centerFallback(): Quad = Quad(
            tl = NormPoint(0.06f, 0.08f),
            tr = NormPoint(0.94f, 0.08f),
            br = NormPoint(0.94f, 0.92f),
            bl = NormPoint(0.06f, 0.92f),
        )
    }
}

enum class ScanFilter(val label: String) {
    Auto("Auto"),
    Color("Color"),
    Gray("Gris"),
    Bw("B&N"),
}

data class ScanPage(
    val id: Long,
    val rawFile: File,
    val previewFile: File,
    val width: Int,
    val height: Int,
)

/** Captura completa pendiente de ajustar las esquinas. */
data class PendingScan(
    val file: File,
    val width: Int,
    val height: Int,
    val quad: Quad,
    val detected: Quad?,
)
