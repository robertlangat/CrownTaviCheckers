package com.crowntave.checkers.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.crowntave.checkers.core.Move
import com.crowntave.checkers.core.Piece
import com.crowntave.checkers.core.Position
import com.crowntave.checkers.core.SessionState
import com.crowntave.checkers.core.Side
import com.crowntave.checkers.core.view.Finish
import com.crowntave.checkers.core.view.PerspectiveCamera
import com.crowntave.checkers.core.view.ThemePalette
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** What to highlight on the board; computed from settings and the session state. */
data class BoardMarks(
    val showTargets: Boolean,
    val showMovable: Boolean,
    val showRequired: Boolean,
)

/** Maps model squares (row 0 = Light's home row) to display cells for the side shown at the bottom. */
class BoardOrientation(val n: Int, val bottom: Side) {
    /** (display column, display row from the top). */
    fun display(r: Int, c: Int): Pair<Int, Int> =
        if (bottom == Side.LIGHT) c to (n - 1 - r) else (n - 1 - c) to r

    /** (model row, model column) for a display cell. */
    fun model(dc: Int, drTop: Int): Pair<Int, Int> =
        if (bottom == Side.LIGHT) (n - 1 - drTop) to dc else drTop to (n - 1 - dc)
}

private fun shade(c: Color, f: Float) = if (f >= 0) lerp(c, Color.White, f) else lerp(c, Color.Black, -f)

// ------------------------------------------------------------------------------------------ shared art

private fun DrawScope.squareFinish(topLeft: Offset, s: Float, base: Color, finish: Finish, seed: Int) {
    drawRect(base, topLeft, Size(s, s))
    when (finish) {
        Finish.WOOD -> for (i in 0 until 4) {
            val y = topLeft.y + s * (0.15f + 0.23f * i + ((seed * 7 + i * 3) % 5) * 0.02f)
            drawLine(shade(base, -0.18f).copy(alpha = 0.35f), Offset(topLeft.x, y), Offset(topLeft.x + s, y + s * 0.04f * ((seed + i) % 3 - 1)), s * 0.02f)
        }
        Finish.STONE -> for (i in 0 until 6) {
            val fx = ((seed * 37 + i * 53) % 97) / 97f; val fy = ((seed * 61 + i * 29) % 89) / 89f
            drawCircle(shade(base, if (i % 2 == 0) 0.12f else -0.12f).copy(alpha = 0.5f), s * 0.03f, Offset(topLeft.x + fx * s, topLeft.y + fy * s))
        }
        Finish.MARBLE -> {
            val f = ((seed * 13) % 7) / 7f
            drawLine(shade(base, -0.15f).copy(alpha = 0.45f), Offset(topLeft.x, topLeft.y + s * f), Offset(topLeft.x + s, topLeft.y + s * (1 - f) * 0.8f), s * 0.015f)
        }
        Finish.LACQUER, Finish.POLISHED -> drawRect(
            Brush.linearGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent), topLeft, Offset(topLeft.x + s, topLeft.y + s)),
            topLeft, Size(s, s),
        )
    }
}

private fun crownPath(center: Offset, w: Float, h: Float): Path = Path().apply {
    val l = center.x - w / 2; val r = center.x + w / 2
    val top = center.y - h / 2; val bot = center.y + h / 2
    moveTo(l, bot)
    lineTo(l - w * 0.05f, top)
    lineTo(l + w * 0.27f, center.y)
    lineTo(center.x, top - h * 0.15f)
    lineTo(r - w * 0.27f, center.y)
    lineTo(r + w * 0.05f, top)
    lineTo(r, bot)
    close()
}

private fun DrawScope.crown(center: Offset, w: Float, h: Float, palette: ThemePalette) {
    val p = crownPath(center, w, h)
    val fill = palette.crown.toColor()
    drawPath(p, fill)
    drawPath(p, shade(fill, -0.55f), style = Stroke(w * 0.07f))
}

private fun pieceColors(code: Int, palette: ThemePalette): Pair<Color, Color> =
    if (code > 0) palette.lightPiece.toColor() to palette.lightPieceRim.toColor()
    else palette.darkPiece.toColor() to palette.darkPieceRim.toColor()

/** Top-down piece with lighting, finish and (for kings) a crown. */
private fun DrawScope.piece2D(center: Offset, r: Float, code: Int, palette: ThemePalette, alpha: Float) {
    val (base, rim) = pieceColors(code, palette)
    // soft shadow
    drawCircle(Color.Black.copy(alpha = 0.28f * alpha), r * 1.02f, center + Offset(r * 0.10f, r * 0.14f))
    drawCircle(
        Brush.radialGradient(
            0f to shade(base, 0.35f), 0.55f to base, 1f to shade(base, -0.30f),
            center = center - Offset(r * 0.35f, r * 0.35f), radius = r * 1.6f,
        ),
        r, center, alpha = alpha,
    )
    drawCircle(rim, r * 0.94f, center, alpha = alpha, style = Stroke(r * 0.12f))
    drawCircle(shade(base, -0.25f), r * 0.66f, center, alpha = 0.5f * alpha, style = Stroke(r * 0.06f))
    when (palette.pieceFinish) {
        Finish.WOOD -> drawCircle(shade(base, -0.15f), r * 0.42f, center, alpha = 0.4f * alpha, style = Stroke(r * 0.04f))
        Finish.MARBLE -> drawLine(shade(base, -0.2f).copy(alpha = 0.4f * alpha), center - Offset(r * 0.5f, r * 0.2f), center + Offset(r * 0.4f, r * 0.35f), r * 0.04f)
        else -> drawCircle(Color.White.copy(alpha = 0.35f * alpha), r * 0.22f, center - Offset(r * 0.38f, r * 0.38f))
    }
    if (Piece.isKing(code)) crown(center + Offset(0f, r * 0.04f), r * 0.95f, r * 0.62f, palette)
}

/** Required-capture badge: filled circle with an exclamation mark (shape cue, not just colour). */
private fun DrawScope.requiredBadge(center: Offset, r: Float, palette: ThemePalette) {
    val fill = palette.required.toColor()
    val ink = if (com.crowntave.checkers.core.view.Themes.contrast(palette.required, 0xFF000000) > 4.5) Color.Black else Color.White
    drawCircle(ink, r * 1.12f, center)
    drawCircle(fill, r, center)
    drawLine(ink, center - Offset(0f, r * 0.55f), center + Offset(0f, r * 0.12f), r * 0.26f, StrokeCap.Round)
    drawCircle(ink, r * 0.14f, center + Offset(0f, r * 0.52f))
}

/** Legal destination: a dot for a simple move, a ring with a cross for a capture landing. */
private fun DrawScope.target(center: Offset, r: Float, capture: Boolean, palette: ThemePalette) {
    val c = palette.destination.toColor()
    val halo = if (com.crowntave.checkers.core.view.Themes.contrast(palette.destination, 0xFF000000) > 6) Color.Black else Color.White
    if (capture) {
        drawCircle(halo.copy(alpha = 0.6f), r * 1.0f, center, style = Stroke(r * 0.42f))
        drawCircle(c, r * 1.0f, center, style = Stroke(r * 0.26f))
        val d = r * 0.42f
        drawLine(c, center - Offset(d, d), center + Offset(d, d), r * 0.2f, StrokeCap.Round)
        drawLine(c, center + Offset(-d, d), center + Offset(d, -d), r * 0.2f, StrokeCap.Round)
    } else {
        drawCircle(halo.copy(alpha = 0.6f), r * 0.62f, center)
        drawCircle(c, r * 0.48f, center)
    }
}

private fun DrawScope.arrow(points: List<Offset>, color: Color, width: Float) {
    if (points.size < 2) return
    for (i in 0 until points.size - 1) drawLine(color, points[i], points[i + 1], width, StrokeCap.Round)
    val a = points[points.size - 2]; val b = points.last()
    val ang = atan2(b.y - a.y, b.x - a.x)
    val head = width * 2.6f
    val p = Path().apply {
        moveTo(b.x, b.y)
        lineTo(b.x - head * cos(ang - 0.5f), b.y - head * sin(ang - 0.5f))
        lineTo(b.x - head * cos(ang + 0.5f), b.y - head * sin(ang + 0.5f))
        close()
    }
    drawPath(p, color)
}

private fun describeBoard(state: SessionState): String {
    val p = state.position ?: return "Board"
    val side = if (state.sideToMove == Side.LIGHT) "Light" else "Dark"
    return "Checkers board, ${p.count(Side.LIGHT)} light and ${p.count(Side.DARK)} dark pieces, $side to move" +
        if (state.captureRequired) ", capture required" else ""
}

// ------------------------------------------------------------------------------------------ 2D board

@Composable
fun Board2D(
    state: SessionState,
    marks: BoardMarks,
    bottom: Side,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val pos: Position = state.position ?: return
    val spec = pos.spec
    val n = spec.size
    val orient = remember(n, bottom) { BoardOrientation(n, bottom) }
    val tap by rememberUpdatedState(onTap)

    Canvas(
        modifier
            .aspectRatio(1f)
            .semantics { contentDescription = describeBoard(state) }
            .pointerInput(n, bottom) {
                detectTapGestures { o ->
                    val frame = size.width * FRAME
                    val cell = (size.width - 2 * frame) / n
                    if (o.x < frame || o.y < frame) return@detectTapGestures
                    val dc = ((o.x - frame) / cell).toInt()
                    val dr = ((o.y - frame) / cell).toInt()
                    if (dc in 0 until n && dr in 0 until n) {
                        val (r, c) = orient.model(dc, dr)
                        tap(spec.sq(r, c))
                    }
                }
            }
    ) {
        val frame = size.width * FRAME
        val cell = (size.width - 2 * frame) / n
        fun topLeft(sq: Int): Offset {
            val (dc, dr) = orient.display(spec.row(sq), spec.col(sq))
            return Offset(frame + dc * cell, frame + dr * cell)
        }
        fun center(sq: Int) = topLeft(sq) + Offset(cell / 2, cell / 2)

        // Frame with a bevel
        drawRoundRect(shade(palette.frame.toColor(), -0.15f), Offset.Zero, size, CornerRadius(frame, frame))
        drawRoundRect(palette.frame.toColor(), Offset(frame * 0.2f, frame * 0.2f), Size(size.width - frame * 0.4f, size.height - frame * 0.4f), CornerRadius(frame * 0.8f, frame * 0.8f))

        for (r in 0 until n) for (c in 0 until n) {
            val sq = spec.sq(r, c)
            val dark = if (spec.orthogonal) (r + c) % 2 == 0 else spec.isPlayable(r, c)
            val base = (if (dark) palette.squareDark else palette.squareLight).toColor()
            squareFinish(topLeft(sq), cell, base, palette.boardFinish, sq)
        }

        // Last move: outlined squares with corner ticks
        state.lastMove?.let { m ->
            val lm = palette.lastMove.toColor()
            for (sq in listOf(m.from, m.to)) {
                val tl = topLeft(sq)
                drawRect(Color.Black.copy(alpha = 0.35f), tl + Offset(cell * 0.05f, cell * 0.05f), Size(cell * 0.9f, cell * 0.9f), style = Stroke(cell * 0.09f))
                drawRect(lm, tl + Offset(cell * 0.05f, cell * 0.05f), Size(cell * 0.9f, cell * 0.9f), style = Stroke(cell * 0.06f))
                val t = cell * 0.24f
                drawPath(Path().apply { moveTo(tl.x, tl.y); lineTo(tl.x + t, tl.y); lineTo(tl.x, tl.y + t); close() }, lm)
            }
        }

        state.selected?.let { sq ->
            val tl = topLeft(sq)
            drawRect(palette.selected.toColor(), tl + Offset(cell * 0.04f, cell * 0.04f), Size(cell * 0.92f, cell * 0.92f), style = Stroke(cell * 0.1f))
        }

        val pending = state.pendingCaptures.toSet()
        val radius = cell * 0.40f
        for (sq in 0 until spec.squares) {
            val code = pos[sq]
            if (code == 0) continue
            val c = center(sq)
            val ghost = sq in pending
            piece2D(c, radius, code, palette, if (ghost) 0.45f else 1f)
            if (ghost) {
                val d = radius * 0.55f
                val x = palette.required.toColor()
                drawLine(x, c - Offset(d, d), c + Offset(d, d), radius * 0.18f, StrokeCap.Round)
                drawLine(x, c + Offset(-d, d), c + Offset(d, -d), radius * 0.18f, StrokeCap.Round)
            }
        }

        if (marks.showMovable && state.partial.isEmpty()) {
            for (sq in state.movable) drawCircle(palette.selected.toColor(), radius * 1.08f, center(sq), style = Stroke(cell * 0.05f))
        }
        if (marks.showRequired && state.captureRequired && state.partial.isEmpty()) {
            for (sq in state.movable) requiredBadge(center(sq) + Offset(radius * 0.72f, -radius * 0.72f), cell * 0.15f, palette)
        }
        if (marks.showTargets) {
            val capture = state.captureRequired || state.partial.isNotEmpty()
            for (sq in state.targets) target(center(sq), cell * 0.22f, capture, palette)
        }
        state.hint?.let { h -> arrow(h.taps().map { center(it) }, palette.selected.toColor().copy(alpha = 0.85f), cell * 0.09f) }
    }
}

private const val FRAME = 0.035f

// ------------------------------------------------------------------------------------------ 3D board

/**
 * Horizontal 3D view: a lightweight perspective render (no 3D engine). Pieces are lit discs with
 * thickness and cast shadows; touches are mapped back through the same camera, trying the top of
 * a piece first so tapping what you see always selects it.
 */
@Composable
fun Board3D(
    state: SessionState,
    marks: BoardMarks,
    bottom: Side,
    onTap: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalPalette.current
    val pos: Position = state.position ?: return
    val spec = pos.spec
    val n = spec.size
    val orient = remember(n, bottom) { BoardOrientation(n, bottom) }
    val tap by rememberUpdatedState(onTap)
    val latestPos by rememberUpdatedState(pos)

    Canvas(
        modifier
            .semantics { contentDescription = describeBoard(state) }
            .pointerInput(n, bottom) {
                detectTapGestures { o ->
                    val cam = PerspectiveCamera(n, size.width.toFloat(), size.height.toFloat())
                    val hit = cam.cellAt(o.x, o.y, MAN_H) { u, vRow ->
                        val (r, c) = orient.model(u, n - 1 - vRow)
                        latestPos[spec.sq(r, c)] != 0
                    } ?: return@detectTapGestures
                    val (r, c) = orient.model(hit.first, n - 1 - hit.second)
                    tap(spec.sq(r, c))
                }
            }
    ) {
        val cam = PerspectiveCamera(n, size.width, size.height)
        fun uv(sq: Int): Pair<Float, Float> {
            val (dc, dr) = orient.display(spec.row(sq), spec.col(sq))
            return dc.toFloat() to (n - 1 - dr).toFloat()
        }
        fun quad(u: Float, v: Float, w: Float, h: Float = 0f): Path {
            val a = cam.project(u, v, h); val b = cam.project(u + w, v, h)
            val c = cam.project(u + w, v + w, h); val d = cam.project(u, v + w, h)
            return Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close() }
        }
        fun centerOf(sq: Int, h: Float = 0f): Offset {
            val (u, v) = uv(sq); val p = cam.project(u + 0.5f, v + 0.5f, h); return Offset(p.x, p.y)
        }

        // Frame: top surface and a front face for thickness
        val frameC = palette.frame.toColor()
        val m = 0.35f
        drawPath(quad(-m, -m, n + 2 * m), shade(frameC, 0.05f))
        run {
            val a = cam.project(-m, -m, 0f); val b = cam.project(n + m, -m, 0f)
            val c = cam.project(n + m, -m, -0.35f); val d = cam.project(-m, -m, -0.35f)
            drawPath(Path().apply { moveTo(a.x, a.y); lineTo(b.x, b.y); lineTo(c.x, c.y); lineTo(d.x, d.y); close() }, shade(frameC, -0.35f))
        }

        for (r in 0 until n) for (c in 0 until n) {
            val sq = spec.sq(r, c)
            val (u, v) = uv(sq)
            val dark = if (spec.orthogonal) (r + c) % 2 == 0 else spec.isPlayable(r, c)
            val base = (if (dark) palette.squareDark else palette.squareLight).toColor()
            // Light falls from the far side: nearer squares slightly brighter.
            drawPath(quad(u, v, 1f), shade(base, 0.04f - 0.08f * (v / n)))
        }
        drawPath(quad(0f, 0f, n.toFloat()), Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.08f), Color.Transparent)))

        state.lastMove?.let { mv ->
            for (sq in listOf(mv.from, mv.to)) {
                val (u, v) = uv(sq)
                drawPath(quad(u + 0.06f, v + 0.06f, 0.88f), Color.Black.copy(alpha = 0.35f), style = Stroke(cam.nearSquarePx * 0.08f))
                drawPath(quad(u + 0.06f, v + 0.06f, 0.88f), palette.lastMove.toColor(), style = Stroke(cam.nearSquarePx * 0.05f))
            }
        }
        state.selected?.let { sq ->
            val (u, v) = uv(sq)
            drawPath(quad(u + 0.04f, v + 0.04f, 0.92f), palette.selected.toColor(), style = Stroke(cam.nearSquarePx * 0.08f))
        }
        if (marks.showTargets) {
            val capture = state.captureRequired || state.partial.isNotEmpty()
            for (sq in state.targets) {
                val (u, v) = uv(sq)
                val k = cam.depthScale(v + 0.5f)
                val c = centerOf(sq)
                target(c, cam.nearSquarePx * 0.2f * k, capture, palette)
            }
        }

        // Pieces, far to near
        val pending = state.pendingCaptures.toSet()
        val squares = (0 until spec.squares).filter { pos[it] != 0 }.sortedByDescending { uv(it).second }
        for (sq in squares) {
            val code = pos[sq]
            val (u, v) = uv(sq)
            disc3D(cam, u + 0.5f, v + 0.5f, code, palette, if (sq in pending) 0.45f else 1f)
        }

        val markR = cam.nearSquarePx * 0.14f
        if (marks.showMovable && state.partial.isEmpty()) {
            for (sq in state.movable) {
                val (u, v) = uv(sq)
                val k = cam.depthScale(v + 0.5f)
                val top = centerOf(sq, pieceHeight(pos[sq]))
                drawOval(palette.selected.toColor(), Offset(top.x - markR * 3f * k, top.y - markR * 1.4f * k), Size(markR * 6f * k, markR * 2.8f * k), style = Stroke(cam.nearSquarePx * 0.04f))
            }
        }
        if (marks.showRequired && state.captureRequired && state.partial.isEmpty()) {
            for (sq in state.movable) {
                val (_, v) = uv(sq)
                val k = cam.depthScale(v + 0.5f)
                requiredBadge(centerOf(sq, pieceHeight(pos[sq]) + 0.45f), markR * k, palette)
            }
        }
        state.hint?.let { h -> arrow(h.taps().map { centerOf(it, 0.35f) }, palette.selected.toColor().copy(alpha = 0.9f), cam.nearSquarePx * 0.07f) }
    }
}

private const val MAN_H = 0.16f
private fun pieceHeight(code: Int) = if (Piece.isKing(code)) MAN_H * 2 else MAN_H

private fun DrawScope.disc3D(cam: PerspectiveCamera, u: Float, v: Float, code: Int, palette: ThemePalette, alpha: Float) {
    val radius = 0.38f
    val (base, rim) = pieceColors(code, palette)
    // Shadow cast toward the viewer-right
    run {
        val c = cam.project(u + 0.10f, v - 0.08f, 0f)
        val rx = cam.project(u + 0.10f + radius, v - 0.08f, 0f).x - c.x
        val front = cam.project(u + 0.10f, v - 0.08f - radius, 0f).y
        val back = cam.project(u + 0.10f, v - 0.08f + radius, 0f).y
        drawOval(Color.Black.copy(alpha = 0.30f * alpha), Offset(c.x - rx, back), Size(2 * rx, front - back))
    }
    val layers = if (Piece.isKing(code)) listOf(0f to MAN_H, MAN_H to 2 * MAN_H) else listOf(0f to MAN_H)
    for ((h0, h1) in layers) {
        val bc = cam.project(u, v, h0)
        val brx = cam.project(u + radius, v, h0).x - bc.x
        val bFront = cam.project(u, v - radius, h0).y; val bBack = cam.project(u, v + radius, h0).y
        val tc = cam.project(u, v, h1)
        val trx = cam.project(u + radius, v, h1).x - tc.x
        val tFront = cam.project(u, v - radius, h1).y; val tBack = cam.project(u, v + radius, h1).y
        val bcy = (bFront + bBack) / 2; val tcy = (tFront + tBack) / 2
        val bry = (bFront - bBack) / 2; val try_ = (tFront - tBack) / 2
        val sideBrush = Brush.horizontalGradient(
            listOf(shade(base, -0.45f), shade(base, -0.05f), shade(base, -0.5f)), startX = tc.x - trx, endX = tc.x + trx,
        )
        drawOval(sideBrush, Offset(bc.x - brx, bcy - bry), Size(2 * brx, 2 * bry), alpha = alpha)
        drawRect(sideBrush, Offset(tc.x - trx, tcy), Size(2 * trx, bcy - tcy), alpha = alpha)
        drawOval(
            Brush.radialGradient(
                0f to shade(base, 0.4f), 0.6f to base, 1f to shade(base, -0.25f),
                center = Offset(tc.x - trx * 0.35f, tcy - try_ * 0.5f), radius = trx * 1.5f,
            ),
            Offset(tc.x - trx, tcy - try_), Size(2 * trx, 2 * try_), alpha = alpha,
        )
        drawOval(rim, Offset(tc.x - trx * 0.92f, tcy - try_ * 0.92f), Size(2 * trx * 0.92f, 2 * try_ * 0.92f), alpha = alpha, style = Stroke(trx * 0.1f))
        drawOval(shade(base, -0.25f), Offset(tc.x - trx * 0.62f, tcy - try_ * 0.62f), Size(2 * trx * 0.62f, 2 * try_ * 0.62f), alpha = 0.5f * alpha, style = Stroke(trx * 0.05f))
    }
    if (Piece.isKing(code)) {
        val tc = cam.project(u, v, 2 * MAN_H)
        val trx = cam.project(u + radius, v, 2 * MAN_H).x - tc.x
        crown(Offset(tc.x, tc.y - trx * 0.28f), trx * 1.0f, trx * 0.62f, palette)
    }
}

/** Small static board for the rules guide, with the example's legal moves drawn as arrows. */
@Composable
fun MiniBoard(position: Position, moves: List<Move>, modifier: Modifier = Modifier) {
    val palette = LocalPalette.current
    val spec = position.spec
    val n = spec.size
    Canvas(modifier.aspectRatio(1f).semantics { contentDescription = "Example position" }) {
        val cell = size.width / n
        for (r in 0 until n) for (c in 0 until n) {
            val dark = if (spec.orthogonal) (r + c) % 2 == 0 else spec.isPlayable(r, c)
            drawRect((if (dark) palette.squareDark else palette.squareLight).toColor(), Offset(c * cell, (n - 1 - r) * cell), Size(cell, cell))
        }
        fun ctr(sq: Int) = Offset((spec.col(sq) + 0.5f) * cell, (n - 1 - spec.row(sq) + 0.5f) * cell)
        for (sq in 0 until spec.squares) if (position[sq] != 0) piece2D(ctr(sq), cell * 0.4f, position[sq], palette, 1f)
        val arrowColor = palette.selected.toColor()
        for (m in moves) arrow(m.taps().map { ctr(it) }, arrowColor, cell * 0.08f)
        drawRect(palette.frame.toColor(), Offset.Zero, size, style = Stroke(cell * 0.08f))
    }
}
