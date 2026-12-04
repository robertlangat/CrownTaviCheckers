package com.crowntave.checkers.core.view

import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/** A 2D point in screen pixels or in board units. */
data class Pt(val x: Float, val y: Float)

/**
 * Lightweight pinhole camera for the Horizontal 3D board. Board coordinates: u = column (0..n),
 * v = row (0..n, 0 nearest the viewer), h = height above the board in square units.
 * The same math draws the board and maps touches back to squares, so selection stays exact.
 */
class PerspectiveCamera(
    val n: Int,
    val viewWidth: Float,
    val viewHeight: Float,
    pitchDegrees: Float = 52f,
    distance: Float = 1.25f,
    private val margin: Float = 0.04f,
) {
    private val theta = Math.toRadians(pitchDegrees.toDouble())
    private val sinT = sin(theta).toFloat()
    private val cosT = cos(theta).toFloat()
    // Camera sits behind the near edge, raised, looking at the board centre.
    private val camZ = -distance * n
    private val camY = run {
        // Choose height so the optical axis passes through the board centre.
        val dz = n / 2f - camZ
        dz * (sinT / cosT)
    }
    private var scale = 1f
    private var offX = 0f
    private var offY = 0f

    init {
        // Fit board corners (and the top of a tall piece) into the view.
        val pts = ArrayList<Pt>()
        for (u in listOf(0f, n.toFloat())) for (v in listOf(0f, n.toFloat())) for (h in listOf(0f, 0.6f)) {
            pts += raw(u, v, h)
        }
        pts += raw(-0.35f, -0.35f, 0f); pts += raw(n + 0.35f, -0.35f, 0f)
        pts += raw(-0.35f, n + 0.35f, 0f); pts += raw(n + 0.35f, n + 0.35f, 0f)
        val minX = pts.minOf { it.x }; val maxX = pts.maxOf { it.x }
        val minY = pts.minOf { it.y }; val maxY = pts.maxOf { it.y }
        val availW = viewWidth * (1 - 2 * margin)
        val availH = viewHeight * (1 - 2 * margin)
        scale = min(availW / (maxX - minX), availH / (maxY - minY))
        offX = viewWidth / 2f - scale * (minX + maxX) / 2f
        offY = viewHeight / 2f - scale * (minY + maxY) / 2f
    }

    /** Projection before fitting (focal length 1, principal point 0). Screen y grows downward. */
    private fun raw(u: Float, v: Float, h: Float): Pt {
        val x = u - n / 2f
        val y = h - camY
        val z = v - camZ
        val yc = y * cosT + z * sinT
        val zc = -y * sinT + z * cosT
        return Pt(x / zc, -yc / zc)
    }

    fun project(u: Float, v: Float, h: Float = 0f): Pt {
        val p = raw(u, v, h)
        return Pt(offX + scale * p.x, offY + scale * p.y)
    }

    /** Size multiplier at board point (u, v) relative to the near edge (for piece radii). */
    fun depthScale(v: Float): Float {
        val near = project(n / 2f + 0.5f, 0f).x - project(n / 2f, 0f).x
        val here = project(n / 2f + 0.5f, v).x - project(n / 2f, v).x
        return here / near
    }

    /** Pixel width of one square at the near edge. */
    val nearSquarePx: Float get() = project(1f, 0f).x - project(0f, 0f).x

    /** Inverse projection onto the plane at height [h]. Returns board units (u, v) or null. */
    fun unproject(sx: Float, sy: Float, h: Float = 0f): Pt? {
        val a = (sx - offX) / scale
        val b = -(sy - offY) / scale
        // Ray direction in world: a*right + b*up + forward
        val dx = a
        val dy = b * cosT - sinT
        val dz = b * sinT + cosT
        if (dy >= 0f) return null
        val t = (h - camY) / dy
        if (t <= 0f) return null
        val x = dx * t
        val z = camZ + dz * t
        return Pt(x + n / 2f, z)
    }

    /** Square under a touch, trying the top surface of pieces first, then the board surface. */
    fun cellAt(sx: Float, sy: Float, pieceTop: Float, hasPiece: (col: Int, row: Int) -> Boolean): Pair<Int, Int>? {
        unproject(sx, sy, pieceTop)?.let { p ->
            val c = p.x.toInt(); val r = p.y.toInt()
            if (p.x >= 0 && p.y >= 0 && c < n && r < n && hasPiece(c, r)) return c to r
        }
        val p = unproject(sx, sy, 0f) ?: return null
        if (p.x < 0 || p.y < 0) return null
        val c = p.x.toInt(); val r = p.y.toInt()
        return if (c < n && r < n) c to r else null
    }

    fun boundsHeight(): Float = max(viewHeight, 0f)
}
