package com.example.solver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

class Part(
    val points: List<Offset>,
    val letter: Char = ' ',
    val color: Color = Color.Blue,
    val dashed: Boolean = false,
    val fill: Boolean = false,
    val away: Offset? = null
)

fun point(x: Double, y: Double) = Offset(x.toFloat(), y.toFloat())

fun inside(letter: Char, from: Offset, to: Offset, away: Offset? = null) =
    Part(listOf(from, to), letter, Color.Red, dashed = true, away = away)

fun polygon(letters: String, points: List<Offset>): List<Part> =
    listOf(Part(points, fill = true)) + points.indices.map { Part(listOf(points[it], points[(it + 1) % points.size]), letters[it]) }

fun arc(r: Double, y: Double, high: Double, from: Double, to: Double) = List(61) {
    val u = (from + (to - from) * it / 60) * PI / 180
    point(r * cos(u), y + high * r * sin(u))
}

fun ring(r: Double, y: Double) = listOf(
    Part(arc(r, y, 0.35, 180.0, 360.0)),
    Part(arc(r, y, 0.35, 0.0, 180.0), dashed = true)
)

fun parts(name: String, g: Map<Char, Double>): List<Part> {
    fun v(letter: Char) = g.getValue(letter)
    val o = point(0.0, 0.0)
    return when (name) {
        "Square", "Rectangle" -> {
            val a = v('a')
            val b = g['b'] ?: a
            polygon(if (name == "Square") "aa  " else "ab  ", listOf(o, point(a, 0.0), point(a, b), point(0.0, b))) +
                inside('d', o, point(a, b))
        }
        "Triangle" -> {
            val x = (v('a').pow(2) + v('c').pow(2) - v('b').pow(2)) / (2 * v('a'))
            val y = sqrt(max(v('c').pow(2) - x * x, 0.0))
            polygon("abc", listOf(o, point(v('a'), 0.0), point(x, y))) + height(x, y, v('a'))
        }
        "Parallelogram" -> {
            val x = sqrt(max(v('b').pow(2) - v('h').pow(2), 0.0))
            polygon("ab  ", listOf(o, point(v('a'), 0.0), point(v('a') + x, v('h')), point(x, v('h')))) + height(x, v('h'), v('a'))
        }
        "Rhombus" -> {
            val p = v('p') / 2
            val q = v('q') / 2
            polygon(" a  ", listOf(point(-p, 0.0), point(0.0, -q), point(p, 0.0), point(0.0, q))) +
                inside('p', point(-p, 0.0), o) + inside(' ', o, point(p, 0.0)) +
                inside('q', o, point(0.0, q)) + inside(' ', o, point(0.0, -q))
        }
        "Trapezoid" -> {
            val k = v('a') - v('b')
            val x = if (k == 0.0) 0.0 else (k * k + v('c').pow(2) - v('d').pow(2)) / (2 * k)
            val y = sqrt(max(v('c').pow(2) - x * x, 0.0))
            polygon("adbc", listOf(o, point(v('a'), 0.0), point(x + v('b'), y), point(x, y))) + height(x, y, v('a'))
        }
        "Circle", "Circular sector" -> {
            val r = v('r')
            val angle = g['θ'] ?: 360.0
            val edge = arc(r, 0.0, 1.0, 0.0, angle)
            if (name == "Circle") listOf(Part(edge, fill = true), Part(edge), inside('r', o, point(r, 0.0)))
            else listOf(
                Part(edge + o, fill = true), Part(edge, 's'), Part(listOf(o, edge.last())),
                Part(arc(r / 4, 0.0, 1.0, 0.0, angle), 'θ', Color(0xFFD86A00), away = o), inside('r', o, point(r, 0.0))
            )
        }
        "Cube", "Cuboid" -> {
            val a = v('a')
            val b = g['b'] ?: a
            val c = g['c'] ?: a
            fun p(x: Double, y: Double, z: Double) = point(x + 0.4 * y, z + 0.4 * y)
            val back = p(0.0, b, 0.0)
            polygon(if (name == "Cube") "a  a" else "a  c", listOf(o, p(a, 0.0, 0.0), p(a, 0.0, c), p(0.0, 0.0, c))) +
                polygon(if (name == "Cube") "a   " else "b   ", listOf(p(a, 0.0, 0.0), p(a, b, 0.0), p(a, b, c), p(a, 0.0, c))) +
                polygon("    ", listOf(p(0.0, 0.0, c), p(a, 0.0, c), p(a, b, c), p(0.0, b, c))) +
                listOf(o, p(a, b, 0.0), p(0.0, b, c)).map { Part(listOf(back, it), dashed = true) }
        }
        "Square pyramid" -> {
            val a = v('a')
            fun p(x: Double, y: Double) = point(x + 0.4 * y, 0.4 * y)
            val top = p(a / 2, a / 2) + point(0.0, v('h'))
            polygon("a  ", listOf(o, p(a, 0.0), top)) + polygon("   ", listOf(p(a, 0.0), p(a, a), top)) +
                listOf(o, p(a, a), top).map { Part(listOf(p(0.0, a), it), dashed = true) } +
                inside('h', p(a / 2, a / 2), top, away = p(a, a)) + inside('s', p(a, a / 2), top)
        }
        "Sphere" -> {
            val edge = arc(v('r'), 0.0, 1.0, 0.0, 360.0)
            listOf(Part(edge, fill = true), Part(edge)) + ring(v('r'), 0.0) + inside('r', o, point(v('r'), 0.0))
        }
        "Hemisphere" -> {
            val edge = arc(v('r'), 0.0, 1.0, 0.0, 180.0)
            listOf(Part(edge + arc(v('r'), 0.0, 0.35, 180.0, 360.0), fill = true), Part(edge)) +
                ring(v('r'), 0.0) + inside('r', o, point(v('r'), 0.0))
        }
        else -> {
            val h = v('h')
            val low = g['R'] ?: v('r')
            val high = if (name == "Cone") 0.0 else v('r')
            val lean = ((low - high) * 0.35 / h).coerceIn(-1.0, 1.0)
            val x = sqrt(1 - lean * lean)
            val right = listOf(point(low * x, 0.35 * low * lean), point(high * x, h + 0.35 * high * lean))
            val left = right.map { Offset(-it.x, it.y) }
            listOf(
                Part(arc(low, 0.0, 0.35, 180.0, 360.0) + arc(high, h, 0.35, 0.0, 180.0), fill = true),
                Part(right, if (name == "Cylinder") ' ' else 's'), Part(left), Part(arc(high, h, 0.35, 0.0, 360.0))
            ) + ring(low, 0.0) + inside('h', o, point(0.0, h)) +
                inside(if ('R' in g) 'R' else 'r', o, point(low, 0.0)) +
                (if ('R' in g) listOf(inside('r', point(0.0, h), point(-high, h))) else listOf())
        }
    }
}

fun height(x: Double, y: Double, base: Double): List<Part> {
    val end = x.coerceIn(0.0, base)
    val away = point(2 * x - base / 2, y / 2)
    return listOf(inside('h', point(x, 0.0), point(x, y), away), Part(listOf(point(end, 0.0), point(x, 0.0)), color = Color.Gray, dashed = true))
}

class Frame(val middle: Offset, val zoom: Float, val size: IntSize) {
    val center = Offset(size.width / 2f, size.height / 2f)
    fun place(p: Offset) = Offset(center.x + (p.x - middle.x) * zoom, center.y - (p.y - middle.y) * zoom)
    fun back(p: Offset) = Offset(middle.x + (p.x - center.x) / zoom, middle.y - (p.y - center.y) / zoom)
}

fun frame(parts: List<Part>, size: IntSize, density: Density, free: Boolean): Frame {
    val points = parts.flatMap { it.points }
    val middle = Offset(points.minOf { it.x } + points.maxOf { it.x }, points.minOf { it.y } + points.maxOf { it.y }) / 2f
    val wide = points.maxOf { it.x } - points.minOf { it.x }
    val tall = points.maxOf { it.y } - points.minOf { it.y }
    val (sides, ends) = with(density) { 150.dp.toPx() to 50.dp.toPx() }
    val zoom = minOf((size.width - sides) / wide, (size.height - ends) / tall)
    return Frame(middle, if (free) zoom * 0.65f else zoom, size)
}

fun fits(parts: List<Part>, frame: Frame): Boolean {
    val points = parts.flatMap { it.points }.map { frame.place(it) }
    val big = maxOf(points.maxOf { it.x } - points.minOf { it.x }, points.maxOf { it.y } - points.minOf { it.y })
    return big > frame.size.height / 5 && points.all { it.x > 0 && it.x < frame.size.width && it.y > 0 && it.y < frame.size.height }
}

@Composable
fun Sketch(name: String, values: Map<Char, Double>, onMove: ((Map<Char, Double>) -> Unit)? = null) {
    val size0 = shapes.getValue(name).size
    val exact = size0.keys.all { it in values }
    val g = if (exact) values else size0
    val parts = parts(name, g)
    val pen = rememberTextMeasurer()
    val small = TextStyle(fontSize = 13.sp, background = Color.White)
    var kept by remember(name, onMove == null) { mutableStateOf<Frame?>(null) }
    val now by rememberUpdatedState(g)
    val move by rememberUpdatedState(onMove)

    fun view(size: IntSize, density: Density) = kept?.takeIf { it.size == size } ?: frame(parts(name, now), size, density, move != null)

    val touch = if (onMove == null) Modifier else Modifier.pointerInput(name) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val view = view(size, this)
            val handles = handles(name, now)
            val i = handles.indices.minByOrNull { (view.place(handles[it].spot) - down.position).getDistance() }!!
            val gap = view.place(handles[i].spot) - down.position
            if (gap.getDistance() > 36.dp.toPx()) return@awaitEachGesture
            kept = view
            down.consume()
            drag(down.id) { finger ->
                finger.consume()
                move?.invoke(handles(name, now)[i].change(view.back(finger.position + gap)))
            }
            if (!fits(parts(name, now), view)) kept = null
        }
    }

    Text(if (onMove != null) "$name: drag the red points" else if (exact) name else "$name (not to scale)")
    Canvas(Modifier.fillMaxWidth().height(if (onMove == null) 200.dp else 300.dp).then(touch)) {
        val view = view(IntSize(size.width.toInt(), size.height.toInt()), this)
        val middle = parts.flatMap { it.points }.map { view.place(it) }.let { p ->
            Offset(p.minOf { it.x } + p.maxOf { it.x }, p.minOf { it.y } + p.maxOf { it.y }) / 2f
        }
        for (part in parts) {
            val path = Path()
            path.moveTo(view.place(part.points[0]).x, view.place(part.points[0]).y)
            for (p in part.points) path.lineTo(view.place(p).x, view.place(p).y)
            if (part.fill) drawPath(path, Color.Blue, alpha = 0.1f)
            else drawPath(path, part.color, style = Stroke(5f, pathEffect =
                if (part.dashed) PathEffect.dashPathEffect(floatArrayOf(14f, 10f)) else null))
        }
        for (part in parts) {
            if (part.letter == ' ') continue
            val i = part.points.size / 2
            val p = view.place(part.points[i - 1])
            val q = view.place(part.points[i])
            val spot = (p + q) / 2f
            var out = Offset(p.y - q.y, q.x - p.x)
            out /= max(out.getDistance(), 1e-6f)
            val from = part.away?.let { view.place(it) } ?: middle
            if ((spot.x - from.x) * out.x + (spot.y - from.y) * out.y < -1) out = -out
            val value = values[part.letter]
            val t = pen.measure(if (value == null) "${part.letter}" else "${part.letter} = ${show(value, 5)}", small)
            val far = abs(out.x) * t.size.width / 2 + abs(out.y) * t.size.height / 2 + 5.dp.toPx()
            drawText(t, part.color, spot + out * far - Offset(t.size.width / 2f, t.size.height / 2f))
        }
        if (onMove != null) for (handle in handles(name, g)) {
            drawCircle(Color.White, 11.dp.toPx(), view.place(handle.spot))
            drawCircle(Color(0xFFD81B60), 8.dp.toPx(), view.place(handle.spot))
        }
    }
}
