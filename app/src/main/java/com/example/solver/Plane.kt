package com.example.solver

import kotlin.math.*

fun interface Plane {
    fun at(x: Double, y: Double): Double
}

fun plane(e: Node): Plane = when (e) {
    is X -> Plane { x, _ -> x }
    is Letter -> Plane { _, y -> y }
    is Num -> Plane { _, _ -> e.value }
    is Call -> {
        val f = functions.getValue(e.name)
        val a = plane(e.a)
        Plane { x, y -> f(a.at(x, y)) }
    }
    is Op -> {
        val a = plane(e.a)
        val b = plane(e.b)
        when (e.sign) {
            '+' -> Plane { x, y -> a.at(x, y) + b.at(x, y) }
            '-' -> Plane { x, y -> a.at(x, y) - b.at(x, y) }
            '*' -> Plane { x, y -> a.at(x, y) * b.at(x, y) }
            '/' -> Plane { x, y -> a.at(x, y) / b.at(x, y) }
            else -> Plane { x, y -> a.at(x, y).pow(b.at(x, y)) }
        }
    }
}

class Curve(val plane: Plane, val f: F?)

class Piece(val x1: Double, val y1: Double, val x2: Double, val y2: Double)

fun outline(f: Plane, view: View, across: Int, up: Int): List<Piece> {
    fun x(i: Int) = view.left + i * (view.right - view.left) / across
    fun y(j: Int) = view.low + j * (view.high - view.low) / up
    val values = Array(across + 1) { i -> DoubleArray(up + 1) { j -> f.at(x(i), y(j)) } }

    fun crossing(i: Int, j: Int, k: Int, l: Int): Pair<Double, Double>? {
        val p = values[i][j]
        val q = values[k][l]
        if (!p.isFinite() || !q.isFinite() || (p < 0) == (q < 0)) return null
        var from = 0.0
        var to = 1.0
        fun point(t: Double) = x(i) + t * (x(k) - x(i)) to y(j) + t * (y(l) - y(j))
        repeat(12) {
            val t = (from + to) / 2
            val (a, b) = point(t)
            if ((f.at(a, b) < 0) == (p < 0)) from = t else to = t
        }
        val (a, b) = point((from + to) / 2)
        return if (abs(f.at(a, b)) <= max(abs(p), abs(q)) / 2) a to b else null
    }

    val list = mutableListOf<Piece>()
    fun join(p: Pair<Double, Double>, q: Pair<Double, Double>) = list.add(Piece(p.first, p.second, q.first, q.second))
    for (i in 0 until across) for (j in 0 until up) {
        val negative = listOf(values[i][j], values[i + 1][j], values[i + 1][j + 1], values[i][j + 1]).count { it < 0 }
        if (negative == 0 || negative == 4) continue
        val bottom = crossing(i, j, i + 1, j)
        val right = crossing(i + 1, j, i + 1, j + 1)
        val top = crossing(i, j + 1, i + 1, j + 1)
        val left = crossing(i, j, i, j + 1)
        val sides = listOfNotNull(bottom, right, top, left)
        if (sides.size == 2) join(sides[0], sides[1])
        if (sides.size == 4) {
            val center = f.at((x(i) + x(i + 1)) / 2, (y(j) + y(j + 1)) / 2)
            if ((center < 0) == (values[i][j] < 0)) {
                join(bottom!!, right!!)
                join(top!!, left!!)
            } else {
                join(bottom!!, left!!)
                join(top!!, right!!)
            }
        }
    }
    return list
}

fun slopes(f: Plane, x: Double, y: Double): Pair<Double, Double> {
    val h = 1e-6 * maxOf(1.0, abs(x), abs(y))
    return (f.at(x + h, y) - f.at(x - h, y)) / (2 * h) to (f.at(x, y + h) - f.at(x, y - h)) / (2 * h)
}

fun distance(f: Plane, x: Double, y: Double): Double {
    val value = f.at(x, y)
    val (a, b) = slopes(f, x, y)
    return if (value == 0.0) 0.0 else abs(value) / hypot(a, b)
}

fun crossingPoint(f: Plane, g: Plane, x0: Double, y0: Double): Pair<Double, Double>? {
    var x = x0
    var y = y0
    for (turn in 1..60) {
        val p = f.at(x, y)
        val q = g.at(x, y)
        val (a, b) = slopes(f, x, y)
        val (c, d) = slopes(g, x, y)
        val size = a * d - b * c
        if (size == 0.0 || p == 0.0 && q == 0.0) break
        val dx = (p * d - q * b) / size
        val dy = (q * a - p * c) / size
        x -= dx
        y -= dy
        if (!x.isFinite() || !y.isFinite()) return null
        if (abs(dx) + abs(dy) < 1e-15 * (abs(x) + abs(y))) break
    }
    fun error(x: Double, y: Double) = max(distance(f, x, y), distance(g, x, y))
    val near = round(x * 1000) / 1000
    val close = round(y * 1000) / 1000
    val limit = 1e-8 * maxOf(1.0, abs(x), abs(y))
    if (abs(near - x) + abs(close - y) < 1e-4 && error(near, close) <= min(error(x, y), limit)) return near to close
    return if (error(x, y) < limit) x to y else null
}
