package com.example.solver

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Picture(item: String, solve: () -> Answer) {
    val answer by produceState(Answer(""), item) { value = withContext(Dispatchers.Default) { solve() } }
    val parts = remember(answer) { answer.scene?.let { partsOf(it, it.box, 5, 14) } ?: listOf() }
    val view = remember(answer) {
        val v = viewOf(answer)
        val more = if (v == null || answer.curves.isEmpty() && !answer.complex && answer.arrows.isEmpty() && answer.marks.isEmpty()) 0.0 else (v.right - v.left) / 8
        if (v == null) null else View(v.left - more, v.right + more, v.low, v.high)
    }
    Canvas(Modifier.padding(vertical = 4.dp).size(84.dp, 56.dp).clipToBounds()) {
        val scene = answer.scene
        if (scene != null) {
            drawRect(Color(0xFFF7F7F7))
            drawSpace(scene, scene.box, parts, firstTurn(scene), 0.42, 1.0, null)
        }
        if (answer.grids.isNotEmpty()) {
            val cell = minOf(14.dp.toPx(), size.height / answer.grids.maxOf { it.matrix.high } - 2f, (size.width - 6.dp.toPx() * (answer.grids.size - 1)) / answer.grids.sumOf { it.matrix.wide } - 1f)
            drawGrids(answer.grids, cell, 6.dp.toPx(), (size.height - cell * answer.grids.maxOf { it.matrix.high }) / 2, null)
        }
        if (view == null) return@Canvas
        fun place(x: Double, y: Double) = Offset(
            ((x - view.left) / (view.right - view.left) * size.width).toFloat(),
            ((view.high - y) / (view.high - view.low) * size.height).toFloat()
        )
        drawRect(Color(0xFFF7F7F7))
        drawLine(Color.LightGray, place(view.left, 0.0), place(view.right, 0.0), 2f)
        drawLine(Color.LightGray, place(0.0, view.low), place(0.0, view.high), 2f)

        val xs = List(81) { view.left + it * (view.right - view.left) / 80 }
        fun curve(g: F, color: Color) {
            for ((p, q) in xs.zipWithNext()) {
                if (joined(g, p, q)) drawLine(color, place(p, g(p)), place(q, g(q)), 4f)
            }
        }
        val f = answer.f
        val area = answer.area
        if (f != null && area != null) for (x in xs) {
            if (x in area.first..area.second && f(x).isFinite()) drawLine(Color(0x552196F3), place(x, 0.0), place(x, f(x)), size.width / 80)
        }
        for (g in answer.more) curve(g, Color(0xFFE8B080))
        if (f != null) curve(f, Color.Blue)
        answer.second?.let { curve(it, Color(0xFFD86A00)) }
        for ((i, one) in answer.curves.withIndex()) {
            val color = if (i == 0) Color.Blue else Color(0xFFD86A00)
            if (one.f != null) curve(one.f, color)
            else for (p in outline(one.plane, view, 42, 28)) drawLine(color, place(p.x1, p.y1), place(p.x2, p.y2), 4f)
        }
        if (answer.complex && answer.curves.size < 2) for ((x, y) in answer.dots) drawLine(Color(0xFF7E57C2), place(0.0, 0.0), place(x, y), 3f)
        drawArrows(answer, null) { (x, y) -> place(x, y) }
        drawMarks(answer.marks, view, null)
        for ((x, y) in answer.dots) drawCircle(Color.Red, 3.dp.toPx(), place(x, y))
        for (r in answer.roots) {
            if (r in view.left..view.right) drawCircle(Color.Red, 3.dp.toPx(), place(r, answer.level?.invoke(r) ?: 0.0))
        }
    }
}
