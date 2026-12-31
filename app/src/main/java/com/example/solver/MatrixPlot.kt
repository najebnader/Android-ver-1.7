package com.example.solver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

class Named(val name: String, val matrix: Matrix, val color: Int)
class Arrow(val to: Point, val color: Int, val name: String = "")
class Shade(val points: List<Point>, val color: Int?)
class Stick(val to: Spot, val color: Int, val name: String = "")

fun drawMatrices(list: List<Named>, still: List<Pair<List<Double>, String>> = listOf()): Answer = when {
    list.all { it.matrix.high == 2 && it.matrix.wide <= 2 } -> drawFlat(list, still)
    list.all { it.matrix.high == 3 && it.matrix.wide <= 3 } -> drawSolid(list, still)
    else -> Answer("", grids = list)
}

fun drawFlat(list: List<Named>, still: List<Pair<List<Double>, String>>): Answer {
    val arrows = mutableListOf<Arrow>()
    val shades = mutableListOf<Shade>()
    if (list.any { it.matrix.wide == 2 }) shades += Shade(listOf(0.0 to 0.0, 1.0 to 0.0, 1.0 to 1.0, 0.0 to 1.0), null)
    for (one in list) {
        val ends = (0 until one.matrix.wide).map { c -> one.matrix.column(c).let { it[0] to it[1] } }
        if (ends.size == 2) {
            val (p, q) = ends
            shades += Shade(listOf(0.0 to 0.0, p, p.first + q.first to p.second + q.second, q), one.color)
        }
        ends.forEachIndexed { n, p -> arrows += Arrow(p, one.color, if (n == 0) one.name else "") }
    }
    val far = (shades.flatMap { it.points } + arrows.map { it.to }).maxOf { hypot(it.first, it.second) }
    for ((v, name) in still) (far * 0.8 / hypot(v[0], v[1])).let { arrows += Arrow(v[0] * it to v[1] * it, 0, name) }

    val points = shades.flatMap { it.points } + arrows.map { it.to } + (0.0 to 0.0)
    val x = (points.minOf { it.first } + points.maxOf { it.first }) / 2
    val y = (points.minOf { it.second } + points.maxOf { it.second }) / 2
    val high = maxOf(points.maxOf { it.second } - y, (points.maxOf { it.first } - x) / 1.2, 0.5) * 1.25
    return Answer("", half = high * 1.2, arrows = arrows, shades = shades, view = View(x - high * 1.2, x + high * 1.2, y - high, y + high))
}

fun drawSolid(list: List<Named>, still: List<Pair<List<Double>, String>>): Answer {
    fun ends(one: Named) = (0 until one.matrix.wide).map { c -> one.matrix.column(c).let { Spot(it[0], it[1], it[2]) } }
    val sticks = list.flatMap { one -> ends(one).mapIndexed { n, p -> Stick(p, one.color, if (n == 0) one.name else "") } }.toMutableList()
    val solids = list.last().let { if (it.matrix.wide == 3) solidOf(ends(it), it.color) else listOf() }
    val zero = Spot(0.0, 0.0, 0.0)
    val far = max(1e-9, (sticks.map { it.to } + solids.flatMap { it.points }).maxOf { it.size })
    for ((v, name) in still) Spot(v[0], v[1], v[2]).let { sticks += Stick(it * (far * 0.8 / it.size), 0, name) }
    val points = sticks.map { it.to } + solids.flatMap { it.points } + zero
    val low = Spot(points.minOf { it.x }, points.minOf { it.y }, points.minOf { it.z })
    val high = Spot(points.maxOf { it.x }, points.maxOf { it.y }, points.maxOf { it.z })
    val size = (high - low).let { maxOf(it.x, it.y, it.z, 1.0) }
    return Answer("", scene = Scene(listOf(), listOf(), null, Box((low + high) * 0.5, size * 0.55), solids, sticks))
}

fun solidOf(sides: List<Spot>, color: Int): List<Patch> {
    val zero = Spot(0.0, 0.0, 0.0)
    return listOf(Triple(0, 1, 2), Triple(1, 2, 0), Triple(2, 0, 1)).flatMap { (i, j, k) ->
        val (u, v) = sides[i] to sides[j]
        val across = u cross v
        if (across.size <= 1e-9 * u.size * v.size) listOf()
        else listOf(zero, sides[k]).map { p -> Patch(listOf(p, p + u, p + u + v, p + v), color, across, across dot p) }
    }
}

fun DrawScope.drawArrow(from: Offset, to: Offset, color: Color, width: Float) {
    val way = to - from
    val far = way.getDistance()
    if (far < 1f) return drawCircle(color, width * 1.5f, to)
    val u = way / far
    val head = min(width * 3.5f, far * 0.6f)
    val side = Offset(-u.y, u.x) * head * 0.55f
    drawLine(color, from, to - u * head * 0.8f, width, StrokeCap.Round)
    val tip = Path()
    tip.moveTo(to.x, to.y)
    for (p in listOf(to - u * head + side, to - u * head - side)) tip.lineTo(p.x, p.y)
    tip.close()
    drawPath(tip, color)
}

fun thicker(color: Int) = if (color == 1) 5f else if (color == 2) 2f else 0f

fun DrawScope.drawArrows(answer: Answer, pen: TextMeasurer?, place: (Point) -> Offset) {
    val width = if (pen == null) 4f else 6f
    for (s in answer.shades) {
        val path = Path()
        s.points.forEachIndexed { n, p -> place(p).let { if (n == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
        path.close()
        val color = if (s.color == null) Color.Gray else paints[s.color]
        drawPath(path, color, alpha = if (s.color == null) 0.35f else 0.16f)
        drawPath(path, color, style = Stroke(width / 4))
    }
    for (a in answer.arrows) drawArrow(place(0.0 to 0.0), place(a.to), paints[a.color], if (pen == null) width else width + thicker(a.color))
    if (pen != null) for (a in answer.arrows) if (a.name != "") label(pen, a.name, place(a.to), place(0.0 to 0.0), paints[a.color])
}

fun DrawScope.label(pen: TextMeasurer, text: String, at: Offset, from: Offset, color: Color) {
    val t = pen.measure(text, TextStyle(color = color, fontSize = 15.sp, background = Color(0xCCFFFFFF)))
    val way = (at - from).let { if (it.getDistance() < 1f) Offset(1f, 0f) else it / it.getDistance() }
    val middle = at + Offset(way.x * (t.size.width / 2 + 10f), way.y * (t.size.height / 2 + 10f))
    val x = (middle.x - t.size.width / 2).coerceIn(0f, max(0f, size.width - t.size.width))
    val y = (middle.y - t.size.height / 2).coerceIn(0f, max(0f, size.height - t.size.height))
    drawText(t, topLeft = Offset(x, y))
}

@Composable
fun GridPlot(grids: List<Named>) {
    val pen = rememberTextMeasurer()
    val high = grids.maxOf { it.matrix.high }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
        val cell = minOf(44.dp, (maxWidth - 24.dp * (grids.size - 1)) / grids.sumOf { it.matrix.wide })
        Canvas(Modifier.fillMaxWidth().height(cell * high + 28.dp)) { drawGrids(grids, cell.toPx(), 24.dp.toPx(), 26.dp.toPx(), pen) }
    }
}

fun DrawScope.drawGrids(grids: List<Named>, cell: Float, gap: Float, top: Float, pen: TextMeasurer?) {
    var x = if (pen == null) (size.width - cell * grids.sumOf { it.matrix.wide } - gap * (grids.size - 1)) / 2 else 1f
    val high = grids.maxOf { it.matrix.high }
    for (one in grids) {
        val m = one.matrix
        val most = m.rows.flatten().maxOf { abs(it.value) }
        if (pen != null) drawText(pen, one.name, Offset(x, 0f), TextStyle(fontSize = 14.sp), size = Size(size.width - x, top))
        val y = top + (high - m.high) * cell / 2
        for (r in 0 until m.high) for (c in 0 until m.wide) {
            val v = m[r, c]
            val strong = if (most == 0.0) 0f else (0.25 + 0.75 * abs(v.value) / most).toFloat()
            val color = if (v.isZero) Color.White else lerp(Color.White, if (v.sign > 0) Color(0xFF5B9BF3) else Color(0xFFF39A3D), strong)
            val at = Offset(x + c * cell, y + r * cell)
            drawRect(color, at, Size(cell, cell))
            drawRect(Color.DarkGray, at, Size(cell, cell), style = Stroke(if (pen == null) 1f else 2f))
            if (pen == null) continue
            for (font in listOf(15, 12, 9, 7)) {
                val t = pen.measure(v.toString(), TextStyle(fontSize = font.sp), maxLines = 1, softWrap = false)
                if (t.size.width > cell - 6f && font > 7) continue
                if (t.size.width <= cell) drawText(t, topLeft = at + Offset((cell - t.size.width) / 2, (cell - t.size.height) / 2))
                break
            }
        }
        x += m.wide * cell + gap
    }
}
