package com.example.solver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.*

val paints = listOf(Color.Red, Color(0xFF2962FF), Color(0xFFE07A10), Color(0xFF2E9E4F))

@Composable
fun SpacePlot(scene: Scene, turn: Any) {
    var box by remember(turn) { mutableStateOf(scene.box) }
    var around by remember(turn) { mutableStateOf(firstTurn(scene)) }
    var up by remember(turn) { mutableStateOf(0.42) }
    var zoom by remember(turn) { mutableStateOf(1.0) }
    val parts = remember(scene, box) { partsOf(scene, box, 9, 24) }
    val pen = rememberTextMeasurer()

    LaunchedEffect(scene) {
        val lost = scene.dots.any { scene.box.holds(it) && !box.holds(it) } || scene.dots.isEmpty() && parts.map { it.number }.toSet().size < scene.surfaces.size
        val out = scene.sticks.any { !box.holds(it.to) } || scene.solids.any { s -> s.points.any { !box.holds(it) } }
        if (lost || out || scene.box.half > 2 * box.half || scene.box.half < box.half / 3) box = scene.box
    }
    val touch = Modifier.pointerInput(turn) {
        detectTransformGestures { _, pan, pinch, _ ->
            around -= pan.x / size.width * PI
            up = (up + pan.y / size.height * PI).coerceIn(-1.5, 1.5)
            zoom = (zoom * pinch).coerceIn(0.4, 6.0)
        }
    }
    Canvas(Modifier.widthIn(max = 430.dp).fillMaxWidth().aspectRatio(1.3f).clipToBounds().then(touch)) {
        drawSpace(scene, box, parts, around, up, zoom, pen)
    }
}

fun eyeAt(around: Double, up: Double) = Spot(cos(up) * cos(around), cos(up) * sin(around), sin(up))

fun firstTurn(scene: Scene): Double {
    val planes = scene.surfaces.mapNotNull { it.across }
    fun open(around: Double) = planes.minOfOrNull { abs((it dot eyeAt(around, 0.42)) / it.size) } ?: 1.0
    val turns = List(24) { -1.05 + (if (it % 2 == 0) 1 else -1) * ((it + 1) / 2) * PI / 12 }
    return turns.firstOrNull { open(it) > 0.35 } ?: turns.maxBy { open(it) }
}

fun DrawScope.drawSpace(scene: Scene, box: Box, parts: List<Patch>, around: Double, up: Double, zoom: Double, pen: TextMeasurer?) {
    val eye = eyeAt(around, up)
    val right = Spot(-sin(around), cos(around), 0.0)
    val top = eye cross right
    val scale = zoom * min(size.height / 3.3, size.width / 3.3) / box.half
    fun place(p: Spot): Offset {
        val q = p - box.middle
        return Offset((size.width / 2 + (q dot right) * scale).toFloat(), (size.height / 2 - (q dot top) * scale).toFloat())
    }
    val thin = if (pen == null) 1f else 2f
    fun corner(a: Int, b: Int, c: Int) = box.middle + Spot(a * box.half, b * box.half, c * box.half)
    val sides = listOf(-1, 1)
    for (a in sides) for (b in sides) {
        for ((p, q) in listOf(corner(a, b, -1) to corner(a, b, 1), corner(a, -1, b) to corner(a, 1, b), corner(-1, a, b) to corner(1, a, b))) {
            drawLine(Color(0xFFD0D0D0), place(p), place(q), thin)
        }
    }

    for (part in fromFarToNear(parts, eye)) {
        val color = paints[part.number]
        if (part.across == null) {
            drawLine(color, place(part.points[0]), place(part.points[1]), thin * 1.5f, StrokeCap.Round, alpha = 0.75f)
            continue
        }
        val path = Path()
        part.points.forEachIndexed { n, p -> place(p).let { if (n == 0) path.moveTo(it.x, it.y) else path.lineTo(it.x, it.y) } }
        path.close()
        drawPath(path, color, alpha = 0.55f)
        drawPath(path, color, style = Stroke(thin))
    }

    scene.line?.let { (start, way) ->
        val far = way * (4 * box.half / way.size)
        val near = start - way * (((start - box.middle) dot way) / (way dot way))
        val ends = axes.fold(listOf(near - far, near + far)) { line, axis ->
            val level = axis dot box.middle
            clip(clip(line, axis, level - box.half, 1.0), axis, level + box.half, -1.0)
        }
        if (ends.size == 2) drawLine(Color.Red, place(ends[0]), place(ends[1]), thin * 4, StrokeCap.Round)
    }
    val zero = place(Spot(0.0, 0.0, 0.0))
    for (s in scene.sticks) drawArrow(zero, place(s.to), paints[s.color], if (pen == null) 4f else 6f + thicker(s.color))
    val dots = scene.dots.filter { box.holds(it) }
    for (p in dots) drawCircle(Color.Red, if (pen == null) 3.dp.toPx() else 5.dp.toPx(), place(p))
    if (pen == null) return

    val small = TextStyle(color = Color.DarkGray, fontSize = 11.sp)
    fun word(text: String, at: Offset, style: TextStyle = small) {
        val t = pen.measure(text, style)
        drawText(t, topLeft = Offset(at.x - t.size.width / 2, (at.y - t.size.height / 2).coerceIn(0f, size.height - t.size.height)))
    }
    val a = if (eye.x > 0) 1 else -1
    val b = if (eye.y > 0) 1 else -1
    val c = if (eye.z >= 0) -1 else 1
    val (d, e) = listOf(-1 to -1, -1 to 1, 1 to -1, 1 to 1).minBy { (d, e) -> place(corner(d, e, 0)).x }
    val gap = 9.dp.toPx()
    fun scaleLine(name: String, axis: Spot, edge: Spot) {
        val away = place(edge) - place(box.middle)
        val side = if (away.getDistance() < 1f) Offset(0f, gap) else away / away.getDistance() * gap * 1.3f
        val middle = axis dot box.middle
        val first = place(edge - axis * box.half)
        val last = place(edge + axis * box.half)
        if ((last - first).getDistance() < 5 * gap) return
        for (v in ticks(middle - box.half, middle + box.half)) {
            if (abs(v - middle) > box.half * 0.93) continue
            val p = edge + axis * (v - middle)
            drawLine(Color.Gray, place(p), place(p) + side * 0.35f, 2f)
            if (abs(v - middle) > 1e-9 + box.half * 0.12) word(show(v, 6), place(p) + side)
        }
        word(name, place(edge) + side * 2f, TextStyle(color = Color.Black, fontSize = 14.sp))
    }
    scaleLine("x", axes[0], corner(0, b, c))
    scaleLine("y", axes[1], corner(a, 0, c))
    scaleLine("z", axes[2], corner(d, e, 0))

    for (s in scene.sticks) if (s.name != "") label(pen, s.name, place(s.to), zero, paints[s.color])
    val used = mutableListOf<Rect>()
    val fine = 10.0.pow(floor(log10(box.half / 150)))
    if (dots.size <= 6) for (p in dots) {
        fun near(v: Double) = show(round(v / fine) * fine, 12)
        val t = pen.measure("(${near(p.x)}, ${near(p.y)}, ${near(p.z)})", TextStyle(background = Color(0xCCFFFFFF)))
        val at = place(p)
        val x = if (at.x + gap + t.size.width <= size.width) at.x + gap else at.x - gap - t.size.width
        val spot = Rect(Offset(x, (at.y - 24.dp.toPx()).coerceIn(0f, size.height - t.size.height)), Size(t.size.width.toFloat(), t.size.height.toFloat()))
        if (used.any { it.overlaps(spot) }) continue
        used += spot
        drawText(t, topLeft = spot.topLeft)
    }
}

fun clip(line: List<Spot>, across: Spot, level: Double, side: Double): List<Spot> {
    if (line.size < 2) return listOf()
    val (p, q) = line
    val a = ((across dot p) - level) * side
    val b = ((across dot q) - level) * side
    if (a < 0 && b < 0) return listOf()
    val middle = if ((a < 0) != (b < 0)) p + (q - p) * (a / (a - b)) else p
    return listOf(if (a < 0) middle else p, if (b < 0) middle else q)
}
