package com.example.solver

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

sealed class Mark(val points: List<Point>)
class Side(val from: Point, val to: Point, val color: Int, val name: String = "", val dashed: Boolean = false) : Mark(listOf(from, to))
class Endless(val from: Point, val way: Point, val color: Int, val name: String = "") : Mark(listOf())
class Corner(val at: Point, val one: Point, val two: Point) : Mark(listOf())
class Arc(val at: Point, val from: Double, val to: Double, val name: String) : Mark(listOf())
class Filled(val corners: List<Point>, val color: Int) : Mark(corners)
class Dot(val at: Point, val color: Int, val name: String = "") : Mark(listOf(at))

fun viewAround(points: List<Point>, least: Double = 0.5): View {
    val x = (points.minOf { it.first } + points.maxOf { it.first }) / 2
    val y = (points.minOf { it.second } + points.maxOf { it.second }) / 2
    val high = maxOf(points.maxOf { it.second } - y, (points.maxOf { it.first } - x) / 1.2, least) * 1.25
    return View(x - high * 1.2, x + high * 1.2, y - high, y + high)
}

fun drawMarks(marks: List<Mark>, grips: List<Grip>): Answer {
    val points = marks.flatMap { it.points } + grips.map { it.at }
    if (points.isEmpty()) return Answer("")
    val wide = maxOf(points.maxOf { it.first } - points.minOf { it.first }, points.maxOf { it.second } - points.minOf { it.second }, 1.0)
    val far = points.maxOf { max(abs(it.first), abs(it.second)) }
    val view = viewAround(if (far <= 4 * wide) points + (0.0 to 0.0) else points, if (marks.any { it is Endless }) 3.0 else 0.5)
    return Answer("", half = (view.right - view.left) / 2, view = view, marks = marks)
}

fun within(view: View, from: Point, way: Point): Pair<Double, Double>? {
    var low = Double.NEGATIVE_INFINITY
    var high = Double.POSITIVE_INFINITY
    for ((start, step, ends) in listOf(Triple(from.first, way.first, view.left to view.right), Triple(from.second, way.second, view.low to view.high))) {
        if (step == 0.0) {
            if (start < ends.first || start > ends.second) return null
            continue
        }
        val (a, b) = (ends.first - start) / step to (ends.second - start) / step
        low = max(low, min(a, b))
        high = min(high, max(a, b))
    }
    return if (low < high) low to high else null
}

fun crosses(box: Rect, line: Pair<Offset, Offset>): Boolean {
    val (p, way) = line.first to line.second - line.first
    val sides = View(box.left.toDouble(), box.right.toDouble(), box.top.toDouble(), box.bottom.toDouble())
    val (from, to) = within(sides, p.x.toDouble() to p.y.toDouble(), way.x.toDouble() to way.y.toDouble()) ?: return false
    return from < 1 && to > 0
}

fun DrawScope.drawMarks(marks: List<Mark>, view: View, pen: TextMeasurer?, grips: List<Point> = listOf()) {
    fun place(p: Point) = Offset(((p.first - view.left) / (view.right - view.left) * size.width).toFloat(), ((view.high - p.second) / (view.high - view.low) * size.height).toFloat())
    fun unit(p: Offset) = p.getDistance().let { if (it < 1e-3f) Offset(0f, -1f) else p / it }
    val thin = if (pen == null) 3f else 5f
    val dots = marks.filterIsInstance<Dot>()
    val used = (dots.map { it.at } + grips).map { Rect(place(it), 9.dp.toPx()) }.toMutableList()
    val drawn = mutableListOf<Pair<Offset, Offset>>()
    val names = mutableListOf<() -> Unit>()

    fun write(name: String, at: Offset, way: Offset, color: Color, gap: Float = 7.dp.toPx()): Boolean {
        if (pen == null || name == "") return true
        val t = pen.measure(name, TextStyle(color = color, fontSize = 14.sp, background = Color(0xCCFFFFFF)))
        val spots = listOf(0, 40, -40, 80, -80, 120, -120, 180).map { turn ->
            val a = turn * PI / 180
            val u = Offset((way.x * cos(a) - way.y * sin(a)).toFloat(), (way.x * sin(a) + way.y * cos(a)).toFloat())
            val far = min((t.size.width / 2 + gap) / max(abs(u.x), 1e-3f), (t.size.height / 2 + gap) / max(abs(u.y), 1e-3f))
            val middle = at + u * far
            Rect(middle - Offset(t.size.width / 2f, t.size.height / 2f), Size(t.size.width.toFloat(), t.size.height.toFloat()))
        }
        val free = spots.filter { s -> s.left >= 0 && s.top >= 0 && s.right <= size.width && s.bottom <= size.height && used.none { it.overlaps(s) } }
        val spot = free.firstOrNull { s -> drawn.none { crosses(s, it) } } ?: free.firstOrNull() ?: return false
        used += spot
        drawText(t, topLeft = spot.topLeft)
        return true
    }

    val spots = marks.flatMap { it.points }.map { place(it) }
    val middle = if (spots.isEmpty()) center else spots.reduce { a, b -> a + b } / spots.size.toFloat()
    for (mark in marks) when (mark) {
        is Filled -> {
            val path = Path()
            mark.corners.map { place(it) }.forEachIndexed { n, p -> if (n == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y) }
            path.close()
            drawPath(path, paints[mark.color], alpha = 0.16f)
        }
        is Endless -> within(view, mark.from, mark.way)?.let { (low, high) ->
            fun at(t: Double) = place(mark.from.first + mark.way.first * t to mark.from.second + mark.way.second * t)
            drawLine(paints[mark.color], at(low), at(high), thin, StrokeCap.Round)
            drawn += at(low) to at(high)
            val way = unit(at(high) - at(low))
            names += { write(mark.name, at(low + (high - low) * 0.86), Offset(-way.y, way.x).let { if (it.y > 0) it else -it }, paints[mark.color]) }
        }
        is Side -> {
            val (p, q) = place(mark.from) to place(mark.to)
            val dash = if (mark.dashed) PathEffect.dashPathEffect(if (pen == null) floatArrayOf(6f, 5f) else floatArrayOf(14f, 10f)) else null
            drawLine(paints[mark.color], p, q, if (mark.dashed) thin * 0.8f else thin, if (mark.dashed) StrokeCap.Butt else StrokeCap.Round, dash)
            drawn += p to q
            val out = unit(q - p).let { Offset(-it.y, it.x) }.let { u -> if (((p + q) / 2f - middle).let { it.x * u.x + it.y * u.y } < 0) -u else u }
            if ((q - p).getDistance() > 8.dp.toPx()) names += { listOf(0.5f, 0.3f, 0.7f).any { write(mark.name, p + (q - p) * it, out, paints[mark.color], 4.dp.toPx()) } }
        }
        is Corner -> {
            val at = place(mark.at)
            val far = if (pen == null) 9f else 11.dp.toPx()
            val (a, b) = unit(place(mark.one) - at) * far to unit(place(mark.two) - at) * far
            for ((p, q) in listOf(a to a + b, b to a + b)) drawLine(Color.DarkGray, at + p, at + q, thin * 0.6f)
        }
        is Arc -> {
            val at = place(mark.at)
            val far = if (pen == null) 26f else 42.dp.toPx()
            val lift = (view.right - view.left) / (view.high - view.low) * size.height / size.width
            val curve = List(25) { mark.from + (mark.to - mark.from) * it / 24 }.map { at + unit(Offset(cos(it).toFloat(), (-sin(it) * lift).toFloat())) * far }
            for ((p, q) in curve.zipWithNext()) drawLine(Color.Red, p, q, thin * 0.8f, StrokeCap.Round)
            names += { write(mark.name, curve[12], unit(curve[12] - at), Color.Red, 3.dp.toPx()) }
        }
        is Dot -> Unit
    }
    for (dot in dots) drawCircle(paints[dot.color], if (pen == null) 3.dp.toPx() else 6.dp.toPx(), place(dot.at))
    for (name in names) name()
    for (dot in dots) {
        val at = place(dot.at)
        if (dot.name != "" && at.x in 0f..size.width && at.y in 0f..size.height) write(dot.name, at, unit(at - middle).let { if (dot.color == 0 && dots.size > 2) Offset(0.6f, 0.8f) else it }, paints[dot.color], 11.dp.toPx())
    }
}
