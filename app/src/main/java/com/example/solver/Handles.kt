package com.example.solver

import androidx.compose.ui.geometry.Offset
import kotlin.math.*

class Handle(val spot: Offset, val change: (Offset) -> Map<Char, Double>)

fun handles(name: String, g: Map<Char, Double>): List<Handle> {
    fun v(letter: Char) = g.getValue(letter)
    val step = 10.0.pow(floor(log10(shapes.getValue(name).size.keys.filter { it != 'θ' }.maxOf { v(it) } / 2)) - 1)
    fun nice(value: Double) = max(round(value / step), 1.0) * step
    fun along(letter: Char, x: Double, y: Double, value: (Offset) -> Double) = Handle(point(x, y)) { mapOf(letter to nice(value(it))) }
    fun far(p: Offset, x: Double, y: Double) = (p - point(x, y)).getDistance().toDouble()
    val round = { p: Offset -> far(p, 0.0, 0.0) }

    return when (name) {
        "Square" -> listOf(along('a', v('a'), v('a')) { max(it.x, it.y).toDouble() })
        "Rectangle" -> listOf(Handle(point(v('a'), v('b'))) { mapOf('a' to nice(it.x.toDouble()), 'b' to nice(it.y.toDouble())) })
        "Triangle" -> {
            val x = (v('a').pow(2) + v('c').pow(2) - v('b').pow(2)) / (2 * v('a'))
            val y = sqrt(max(v('c').pow(2) - x * x, 0.0))
            listOf(
                Handle(point(v('a'), 0.0)) { mapOf('a' to nice(it.x.toDouble()), 'b' to nice(far(point(nice(it.x.toDouble()), 0.0), x, y))) },
                Handle(point(x, y)) { mapOf('c' to nice(far(it, 0.0, 0.0)), 'b' to nice(far(it, v('a'), 0.0))) }
            )
        }
        "Parallelogram" -> {
            val x = sqrt(max(v('b').pow(2) - v('h').pow(2), 0.0))
            listOf(
                along('a', v('a'), 0.0) { it.x.toDouble() },
                Handle(point(x, v('h'))) { p ->
                    val h = nice(p.y.toDouble())
                    mapOf('h' to h, 'b' to max(h, nice(hypot(max(p.x, 0f).toDouble(), h))))
                }
            )
        }
        "Rhombus" -> listOf(
            along('p', v('p') / 2, 0.0) { 2.0 * it.x },
            along('q', 0.0, v('q') / 2) { 2.0 * it.y }
        )
        "Trapezoid" -> {
            val k = v('a') - v('b')
            val x = if (k == 0.0) 0.0 else (k * k + v('c').pow(2) - v('d').pow(2)) / (2 * k)
            val y = sqrt(max(v('c').pow(2) - x * x, 0.0))
            fun sides(a: Double, b: Double, x: Double, y: Double) =
                if (abs(a - b) < step / 2) mapOf() else mapOf('a' to a, 'b' to b, 'c' to hypot(x, y), 'd' to hypot(a - x - b, y))
            listOf(
                Handle(point(v('a'), 0.0)) { sides(nice(it.x.toDouble()), v('b'), x, y) },
                Handle(point(x + v('b'), y)) { sides(v('a'), nice(it.x - x), x, y) },
                Handle(point(x, y)) { sides(v('a'), v('b'), round(it.x / step) * step, nice(it.y.toDouble())) }
            )
        }
        "Circular sector" -> {
            val angle = v('θ') * PI / 180
            listOf(
                along('r', v('r'), 0.0, round),
                Handle(point(v('r') * cos(angle), v('r') * sin(angle))) { p ->
                    val turn = round(atan2(p.y.toDouble(), p.x.toDouble()) * 180 / PI)
                    mapOf('θ' to if (turn > 0) turn else turn + 360)
                }
            )
        }
        "Circle", "Sphere", "Hemisphere" -> listOf(along('r', v('r'), 0.0, round))
        "Cube" -> listOf(along('a', v('a'), 0.0) { it.x.toDouble() })
        "Cuboid" -> listOf(
            along('a', v('a'), 0.0) { it.x.toDouble() },
            along('b', v('a') + 0.4 * v('b'), 0.4 * v('b')) { it.y / 0.4 },
            along('c', 0.0, v('c')) { it.y.toDouble() }
        )
        "Square pyramid" -> listOf(
            along('a', v('a'), 0.0) { it.x.toDouble() },
            along('h', 0.7 * v('a'), 0.2 * v('a') + v('h')) { it.y - 0.2 * v('a') }
        )
        "Conical frustum" -> listOf(
            along('R', v('R'), 0.0) { max(it.x.toDouble(), v('r') + step) },
            along('r', -v('r'), v('h')) { min(-it.x.toDouble(), v('R') - step) },
            along('h', 0.0, v('h')) { it.y.toDouble() }
        )
        else -> listOf(
            along('r', v('r'), 0.0) { it.x.toDouble() },
            along('h', 0.0, v('h')) { it.y.toDouble() }
        )
    }
}
