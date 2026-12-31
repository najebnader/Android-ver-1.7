package com.example.solver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

class View(val left: Double, val right: Double, val low: Double, val high: Double)

fun viewOf(answer: Answer): View? {
    if (answer.view != null) return answer.view
    if (answer.f == null && answer.field == null) return null
    val f = answer.f ?: { Double.NaN }
    val left = answer.middle - answer.half
    val ys = List(201) { f(left + it * answer.half / 100) }.filter { it.isFinite() }.sorted()
    if (ys.isEmpty()) return if (answer.field == null) null else View(left, left + 2 * answer.half, -5.0, 5.0)
    val bottom = minOf(0.0, ys[ys.size / 10])
    val top = maxOf(0.0, ys[ys.size * 9 / 10])
    val gap = if (top > bottom) (top - bottom) / 8 else 1.0
    return View(left, left + 2 * answer.half, bottom - gap, top + gap)
}

fun shows(view: View, best: View, answer: Answer): Boolean {
    if (answer.roots.any { it in best.left..best.right && it !in view.left..view.right }) return false
    fun holds(v: View, p: Pair<Double, Double>) = p.first in v.left..v.right && p.second in v.low..v.high
    if (answer.dots.any { holds(best, it) && !holds(view, it) }) return false
    val ends = answer.arrows.map { it.to } + answer.shades.flatMap { it.points } + answer.marks.flatMap { it.points }
    if (ends.isNotEmpty() && (ends.any { !holds(view, it) } || view.right - view.left > 4 * (best.right - best.left))) return false
    if (answer.curves.isNotEmpty() && answer.dots.isEmpty()) return answer.curves.all { outline(it.plane, view, 20, 20).size > 3 }
    val f = answer.f ?: return true
    val inside = (0..40).count { f(view.left + it * (view.right - view.left) / 40) in view.low..view.high }
    return inside >= 10
}

@Composable
fun Plot(answer: Answer, turn: Any = answer, grips: List<Grip> = listOf(), onDrag: (Map<String, Double>) -> Unit = {}) {
    if (answer.scene != null) return SpacePlot(answer.scene, turn)
    if (answer.grids.isNotEmpty()) return GridPlot(answer.grids)
    val best = viewOf(answer) ?: return
    val f = answer.f ?: { Double.NaN }
    val half = answer.half

    var left by remember(turn) { mutableStateOf(best.left) }
    var right by remember(turn) { mutableStateOf(best.right) }
    var low by remember(turn) { mutableStateOf(best.low) }
    var high by remember(turn) { mutableStateOf(best.high) }

    var held by remember(turn) { mutableStateOf(false) }
    val gripsNow by rememberUpdatedState(grips)
    val dragNow by rememberUpdatedState(onDrag)

    LaunchedEffect(answer, held) {
        val (dx, dy) = if (grips.isEmpty()) 0.0 to 0.0 else (right - left) / 20 to (high - low) / 20
        if (held || shows(View(left + dx, right - dx, low + dy, high - dy), best, answer)) return@LaunchedEffect
        left = best.left
        right = best.right
        low = best.low
        high = best.high
    }

    val area = answer.area
    val ends = if (area == null) listOf() else listOf(area.first, area.second).filter { it > left && it < right }
    val xs = (List(201) { left + it * (right - left) / 200 } + ends).sorted()
    val pen = rememberTextMeasurer()
    val small = TextStyle(color = Color.DarkGray, fontSize = 11.sp, background = Color.White)

    val touch = Modifier.pointerInput(answer, turn) {
        detectTransformGestures { finger, pan, zoom, _ ->
            val dx = pan.x / size.width * (right - left)
            val dy = pan.y / size.height * (high - low)
            left -= dx
            right -= dx
            low += dy
            high += dy

            val width = (right - left) / zoom
            if (width > half / 500 && width < half * 500) {
                val x = left + finger.x / size.width * (right - left)
                val y = high - finger.y / size.height * (high - low)
                left = x + (left - x) / zoom
                right = x + (right - x) / zoom
                low = y + (low - y) / zoom
                high = y + (high - y) / zoom
            }
        }
    }

    val hold = if (grips.isEmpty()) Modifier else Modifier.pointerInput(turn) {
        awaitEachGesture {
            val down = awaitFirstDown()
            val wide = right - left
            val tall = high - low
            fun place(p: Point) = Offset(((p.first - left) / wide * size.width).toFloat(), ((high - p.second) / tall * size.height).toFloat())
            val i = gripsNow.indices.minBy { (place(gripsNow[it].at) - down.position).getDistance() }
            val gap = place(gripsNow[i].at) - down.position
            if (gap.getDistance() > 32.dp.toPx()) return@awaitEachGesture
            down.consume()
            held = true
            val step = niceStep(wide / 10)
            drag(down.id) { finger ->
                finger.consume()
                val at = finger.position + gap
                val x = left + at.x.coerceIn(0f, size.width.toFloat()) / size.width * wide
                val y = high - at.y.coerceIn(0f, size.height.toFloat()) / size.height * tall
                if (i in gripsNow.indices) dragNow(gripsNow[i].change(round(x / step) * step to round(y / step) * step))
            }
            held = false
        }
    }

    val shape = if (answer.curves.isEmpty() && !answer.complex && answer.arrows.isEmpty() && answer.marks.isEmpty()) Modifier.fillMaxWidth().height(300.dp) else Modifier.widthIn(max = 430.dp).fillMaxWidth().aspectRatio(1.2f)
    Canvas(shape.clipToBounds().then(touch).then(hold)) {
        fun px(x: Double) = ((x - left) / (right - left) * size.width).toFloat()
        fun py(y: Double) = ((high - y) / (high - low) * size.height).toFloat()

        for (x in ticks(left, right)) {
            drawLine(Color.LightGray, Offset(px(x), 0f), Offset(px(x), size.height), 1f)
        }
        for (y in ticks(low, high)) {
            drawLine(Color.LightGray, Offset(0f, py(y)), Offset(size.width, py(y)), 1f)
        }

        drawLine(Color.Gray, Offset(0f, py(0.0)), Offset(size.width, py(0.0)), 2f)
        if (left < 0 && right > 0) {
            drawLine(Color.Gray, Offset(px(0.0), 0f), Offset(px(0.0), size.height), 2f)
        }
        for ((p, q) in xs.zipWithNext()) {
            if (area == null || p < area.first || q > area.second || !joined(f, p, q)) continue
            val part = Path()
            part.moveTo(px(p), py(0.0))
            part.lineTo(px(p), py(f(p)))
            part.lineTo(px(q), py(f(q)))
            part.lineTo(px(q), py(0.0))
            drawPath(part, Color(0x552196F3))
        }
        fun curve(g: F, color: Color, width: Float = 5f) {
            for ((p, q) in xs.zipWithNext()) {
                if (joined(g, p, q)) drawLine(color, Offset(px(p), py(g(p))), Offset(px(q), py(g(q))), width)
            }
        }
        answer.field?.let { slope ->
            for (i in 0..15) for (j in 0..11) {
                val x = left + (i + 0.5) * (right - left) / 16
                val y = low + (j + 0.5) * (high - low) / 12
                val lean = slope(x, y) * (right - left) / (high - low) * size.height / size.width
                if (!lean.isFinite()) continue
                val far = 9.dp.toPx() / sqrt(1 + lean * lean)
                val part = Offset(far.toFloat(), (-far * lean).toFloat())
                drawLine(Color(0xFF9E9E9E), Offset(px(x), py(y)) - part, Offset(px(x), py(y)) + part, 3f)
            }
        }
        for (g in answer.more) curve(g, Color(0xFFE8B080))
        curve(f, Color.Blue)
        for ((i, one) in answer.curves.withIndex()) {
            val color = if (i == 0) Color.Blue else Color(0xFFD86A00)
            val width = if (i == 0) 8f else 4f
            if (one.f != null) curve(one.f, color, width)
            else for (p in outline(one.plane, View(left, right, low, high), 72, 60)) {
                drawLine(color, Offset(px(p.x1), py(p.y1)), Offset(px(p.x2), py(p.y2)), width, StrokeCap.Round)
            }
        }
        answer.second?.let { curve(it, Color(0xFFD86A00)) }
        if (answer.complex && answer.curves.size < 2 && answer.dots.size <= 12) for ((x, y) in answer.dots) {
            drawLine(Color(0xFF7E57C2), Offset(px(0.0), py(0.0)), Offset(px(x), py(y)), 4f)
        }
        fun number(v: Double, x: Float, y: Float, up: Boolean = false) {
            val t = pen.measure(if (up && answer.complex) say(Complex(0.0, v), 12) else show(v, 12), small)
            if (x + t.size.width <= size.width && y >= 0) drawText(t, topLeft = Offset(x, y))
        }
        val line = 16.dp.toPx()
        for (x in ticks(left, right)) number(x, px(x) + 6f, size.height - line)
        for (y in ticks(low, high)) {
            if (py(y) < size.height - line) number(y, 6f, py(y) - line, true)
        }
        if (answer.complex) {
            val re = pen.measure("Re", small)
            if (low < 0 && high > 0) drawText(re, topLeft = Offset(size.width - re.size.width - 4f, py(0.0) + 4f))
            if (left < 0 && right > 0) drawText(pen.measure("Im", small), topLeft = Offset(px(0.0) + 6f, 2f))
        }
        drawArrows(answer, pen) { (x, y) -> Offset(px(x), py(y)) }
        drawMarks(answer.marks, View(left, right, low, high), pen, grips.map { it.at })
        for (grip in grips) Offset(px(grip.at.first), py(grip.at.second)).let {
            drawCircle(Color.White, 10.dp.toPx(), it)
            drawCircle(Color(0xFFD81B60), 7.dp.toPx(), it)
        }
        val dots = answer.dots.filter { (x, y) -> x in left..right && y in low..high }
        val fine = 10.0.pow(floor(log10((right - left) / 300)))
        val used = mutableListOf<Rect>()
        for ((x, y) in dots) {
            drawCircle(Color.Red, 12f, Offset(px(x), py(y)))
            if (dots.size > 6) continue
            val p = round(x / fine) * fine
            val q = round(y / fine) * fine
            val name = if (answer.complex) say(Complex(p, q), 12) else "(${show(p, 12)}, ${show(q, 12)})"
            val t = pen.measure(name, TextStyle(background = Color(0xCCFFFFFF)))
            val fits = px(x) + 9.dp.toPx() + t.size.width <= size.width
            val back = answer.complex && p < 0 && px(x) - 9.dp.toPx() - t.size.width >= 0
            val lift = if (answer.complex && q < 0) 4.dp.toPx() else -26.dp.toPx()
            val side = if (fits && !back) 9.dp.toPx() else -9.dp.toPx() - t.size.width
            val place = Rect(Offset(px(x) + side, (py(y) + lift).coerceIn(0f, size.height - t.size.height)), Size(t.size.width.toFloat(), t.size.height.toFloat()))
            if (used.any { it.overlaps(place) }) continue
            used += place
            drawText(t, topLeft = place.topLeft)
        }
        val seen = answer.roots.filter { it in left..right }
        val unit = 10.0.pow(floor(log10((right - left) / 1000)))
        for (r in seen) {
            val y = answer.level?.invoke(r) ?: 0.0
            drawCircle(Color.Red, 12f, Offset(px(r), py(y)))
            val rise = f(r + unit) - f(r - unit)
            val move = if (rise <= 0) -24.dp.toPx() else 4.dp.toPx()
            val t = pen.measure(show(round(r / unit) * unit, 12))
            val x = px(r) + 6.dp.toPx()
            if (seen.size <= 6 && x + t.size.width <= size.width) drawText(t, topLeft = Offset(x, py(y) + move))
        }
    }
}

fun joined(f: F, p: Double, q: Double): Boolean {
    if (!f(p).isFinite() || !f(q).isFinite()) return false
    if ((f(p) < 0) == (f(q) < 0)) return true
    return abs(f(bisect(f, p, q))) < 1e-6 * maxOf(abs(f(p)), abs(f(q)))
}

fun niceStep(width: Double): Double {
    val raw = width / 5
    val ten = 10.0.pow(floor(log10(raw)))
    return when {
        raw <= ten -> ten
        raw <= 2 * ten -> 2 * ten
        raw <= 5 * ten -> 5 * ten
        else -> 10 * ten
    }
}

fun ticks(from: Double, to: Double): List<Double> {
    val step = niceStep(to - from)
    val first = ceil(from / step).toLong()
    val last = floor(to / step).toLong()
    return (first..last).map { it * step }
}
