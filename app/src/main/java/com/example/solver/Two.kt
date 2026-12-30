package com.example.solver

import kotlin.math.*

typealias Point = Pair<Double, Double>

open class Flat(val f: Plane) {
    val spots = listOf(0.317 to 1.19, -2.37 to 0.731, 1.9 to -0.61, 5.41 to 2.83, -0.83 to -3.7, 3.3 to 7.1, -6.1 to 4.7)

    val c = f.at(0.0, 0.0)
    val a = rounded(f.at(1.0, 0.0) - c)
    val b = rounded(f.at(0.0, 1.0) - c)
    val isLine = spots.all { (x, y) -> abs(a * x + b * y + c - f.at(x, y)) <= 1e-9 * (1 + abs(a * x) + abs(b * y) + abs(c)) }
    fun rounded(v: Double) = if (v.isFinite()) show(v, 12).toDouble() else v
    fun line() = write(plus(times(Num(a), X), times(Num(b), Letter('y', mapOf())))) + " = " + show(if (abs(c) < 1e-12) 0.0 else rounded(-c))
}

class Equation(val number: Int, val left: Node, val right: Node) : Flat(plane(minus(left, right))) {
    val all = minus(left, right)
    val isEmpty = !hasX(all) && !hasLetter(all) || spots.map { (x, y) -> f.at(x, y) }.let { v -> v.all { it.isFinite() && abs(it - v[0]) <= 1e-12 * max(1.0, abs(v[0])) } }

    fun alone(letter: Char): Node? {
        fun value(p: Point, v: Double) = if (letter == 'y') f.at(p.first, v) else f.at(v, p.second)
        val fits = spots.filter { value(it, 0.0).isFinite() }
        if (fits.size < 3) return null
        val size = value(fits[0], 1.0) - value(fits[0], 0.0)
        if (size == 0.0 || !size.isFinite()) return null
        for (p in fits) for (v in listOf(-6.3, -1.0, 0.4, 1.0, 5.2)) {
            val start = value(p, 0.0)
            if (!(abs(value(p, v) - start - v * size) < 1e-9 * (1 + abs(start) + abs(v * size)))) return null
        }
        val rest = if (letter == 'y') put(all, 'y', zero) else putX(all, zero)
        return gather(open(tidy(times(Num(-1 / rounded(size)), rest))))
    }
}

fun readTwo(text: String, number: Int): Equation {
    val sides = plainText(text).split("=")
    if (sides.size != 2) throw IllegalArgumentException("Equation $number needs one = sign, such as x + y = 5")
    try {
        val letters = mapOf('y' to 0.0)
        return Equation(number, readFunction(sides[0], letters), readFunction(sides[1], letters))
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("I could not read equation $number. Try x + y = 5 or x^2 + y^2 = 25")
    }
}

fun solveTwo(first: String, second: String): Answer {
    if (first.isBlank() || second.isBlank()) return Answer("Write two equations with x and y, then press Solve.")
    val p: Equation
    val q: Equation
    try {
        p = readTwo(first, 1)
        q = readTwo(second, 2)
    } catch (e: IllegalArgumentException) {
        return Answer(e.message!!)
    }
    for (e in listOf(p, q)) {
        if (e.isEmpty) return drawTwo("Equation ${e.number} has no x and no y left, so it is ${if (abs(e.c) < 1e-12) "always" else "never"} true.", p, q, listOf())
    }
    if (p.isLine && q.isLine) return solveLines(p, q)

    val names = Regex("[a-z]+").findAll(plainText(first + second)).any { it.value.any { c -> c !in "xy" } } || listOf(p, q).any { powerOfLetter(it.all) }
    val range = if (names) 20.0 else 100.0
    for (letter in "yx") for ((from, into) in listOf(p to q, q to p)) {
        val alone = from.alone(letter) ?: continue
        return substitute(p, q, from, into, letter, alone, range)
    }
    val points = search(p.f, q.f, range) ?: return drawTwo("The two curves share a whole part, so there are infinitely many solutions.", p, q, listOf())
    return drawTwo(list(points, "x and y from ${show(-range)} to ${show(range)}") + "\n\nMethod: I follow curve 1 and look where it crosses curve 2 (Newton's method).", p, q, points)
}

fun powerOfLetter(e: Node): Boolean = when (e) {
    is Op -> e.sign == '^' && (hasX(e.b) || hasLetter(e.b)) || powerOfLetter(e.a) || powerOfLetter(e.b)
    is Call -> powerOfLetter(e.a)
    else -> false
}

fun solveLines(p: Equation, q: Equation): Answer {
    val d = p.a * q.b - q.a * p.b
    val e = -p.c
    val f = -q.c
    val dx = e * q.b - f * p.b
    val dy = p.a * f - q.a * e
    fun small(v: Double, one: Double, two: Double) = abs(v) <= 1e-12 * (abs(one) + abs(two))
    if (small(d, p.a * q.b, q.a * p.b)) {
        val same = small(dx, e * q.b, f * p.b) && small(dy, p.a * f, q.a * e)
        val text = if (same) "The two equations are the same line:\nevery point on it is a solution." else "The two lines are parallel:\nthere is no solution."
        return drawTwo("$text\n\nD = ${show(p.a)}·${sized(q.b)} - ${sized(q.a)}·${sized(p.b)} = 0", p, q, listOf())
    }
    val x = dx / d + 0.0
    val y = dy / d + 0.0
    val steps = """
        |Steps (Cramer's rule):
        |D  = ${show(p.a)}·${sized(q.b)} - ${sized(q.a)}·${sized(p.b)} = ${show(d)}
        |Dx = ${show(e)}·${sized(q.b)} - ${sized(f)}·${sized(p.b)} = ${show(dx)}
        |Dy = ${show(p.a)}·${sized(f)} - ${sized(q.a)}·${sized(e)} = ${show(dy)}
        |x = Dx/D,  y = Dy/D
    """.trimMargin()
    return drawTwo("${exactly("x", x)}\n${exactly("y", y)}\n\n$steps", p, q, listOf(x to y))
}

fun sized(v: Double) = if (v < 0) "(${show(v)})" else show(v)
fun exactly(name: String, v: Double) = result(write(Num(v)).let { if ('.' in it) "" else it }, v, name).let { if (whole(v * 1e6)) it.replace("≈", "=") else it }

fun list(points: List<Point>, where: String): String {
    if (points.isEmpty()) return "I found no real solution for $where"
    val near = points.sortedBy { hypot(it.first, it.second) }.take(9).sortedWith(compareBy({ it.first }, { it.second }))
    val title = when (points.size) {
        1 -> "One real solution for $where:"
        in 2..9 -> "${points.size} real solutions for $where:"
        else -> "${points.size} real solutions for $where, the 9 nearest to 0:"
    }
    if (near.size == 1) return "$title\n${exactly("x", near[0].first)}\n${exactly("y", near[0].second)}"
    return title + near.withIndex().joinToString("") { (i, p) -> "\nx${i + 1} = ${show(p.first)},  y${i + 1} = ${show(p.second)}" }
}

fun substitute(p: Equation, q: Equation, from: Equation, into: Equation, letter: Char, alone: Node, range: Double): Answer {
    val other = if (letter == 'y') "x" else "y"
    val h = plane(alone)
    fun place(e: Node) = if (letter == 'y') put(e, 'y', alone) else putX(e, alone)
    fun point(t: Double) = if (letter == 'y') t to h.at(t, 0.0) else h.at(0.0, t) to t
    val f: F = { t -> point(t).let { (x, y) -> into.f.at(x, y) } }
    val steps = "Steps:\nFrom equation ${from.number}:  $letter = ${write(alone)}\nPut it in equation ${into.number}:  ${write(place(into.left))} = ${write(place(into.right))}" + together(place(into.all))

    val test = List(200) { -range + (it + 0.37) * range / 100 }.filter { f(it).isFinite() }
    val same = test.count { t -> val (x, y) = point(t); abs(f(t)) <= 1e-12 * (abs(plane(into.left).at(x, y)) + abs(plane(into.right).at(x, y))) }
    if (same > 10) return drawTwo("The two curves share a whole part, so there are infinitely many solutions.\n\n$steps", p, q, listOf())
    val points = findRoots(f, range).map { point(it) }.filter { it.first.isFinite() && it.second.isFinite() }.map { (x, y) -> x + 0.0 to y + 0.0 }
    return drawTwo(list(points, "$other from ${show(-range)} to ${show(range)}") + "\n\n$steps", p, q, points)
}

fun together(e: Node): String {
    if (hasLetter(e)) return ""
    val k = clean(poly(e) ?: return "")
    if (k.size !in 3..9) return ""
    return "\nTogether:  ${write(formula(if (k.last() < 0) k.map { -it }.toDoubleArray() else k))} = 0"
}

fun onto(f: Plane, x: Double, y: Double): Point {
    var p = x to y
    repeat(6) {
        val (a, b) = slopes(f, p.first, p.second)
        val step = f.at(p.first, p.second) / (a * a + b * b)
        if (step.isFinite()) p = p.first - step * a to p.second - step * b
    }
    return p
}

fun share(f: Plane, g: Plane, range: Double) = listOf(range, range / 10, range / 100).any { size ->
    val pieces = outline(f, View(-size, size, -size, size), 60, 60)
    val points = pieces.filterIndexed { i, _ -> i % (pieces.size / 60 + 1) == 0 }.map { onto(f, it.x1, it.y1) }
    points.count { (x, y) -> max(distance(f, x, y), distance(g, x, y)) < 1e-9 * maxOf(1.0, abs(x), abs(y)) && touching(f, g, x to y) } >= 5
}

fun search(f: Plane, g: Plane, range: Double): List<Point>? {
    if (share(f, g, range)) return null
    val points = mutableListOf<Point>()
    for (size in listOf(range, range / 10, range / 100)) {
        val box = View(-size, size, -size, size)
        val cell = size / 80
        for (piece in outline(f, box, 160, 160)) {
            val x = (piece.x1 + piece.x2) / 2
            val y = (piece.y1 + piece.y2) / 2
            val crosses = (g.at(piece.x1, piece.y1) < 0) != (g.at(piece.x2, piece.y2) < 0)
            if (!crosses && !(distance(g, x, y) < cell)) continue
            val (a, b) = crossingPoint(f, g, x, y) ?: continue
            if (max(abs(a), abs(b)) > range || hypot(a - x, b - y) > 20 * cell) continue
            if (points.any { hypot(it.first - a, it.second - b) < 1e-5 * maxOf(1.0, abs(a), abs(b)) }) continue
            points += a + 0.0 to b + 0.0
            if (points.size == 200) return points
        }
    }
    return points.sortedWith(compareBy({ it.first }, { it.second }))
}

fun touching(f: Plane, g: Plane, p: Point): Boolean {
    val (a, b) = slopes(f, p.first, p.second)
    val (c, d) = slopes(g, p.first, p.second)
    return abs(a * d - b * c) <= 1e-6 * hypot(a, b) * hypot(c, d)
}

fun drawTwo(text: String, p: Equation, q: Equation, points: List<Point>): Answer {
    val curves = listOf(p, q).map { Curve(it.f, it.alone('y')) }
    val view = windowOf(curves, points)
    return Answer("$text\nBlue: equation 1, orange: equation 2", half = (view.right - view.left) / 2, curves = curves, dots = points, view = view)
}

fun windowOf(curves: List<Curve>, points: List<Point>, most: Int = 6, air: Double = 8.0): View {
    val seen = if (points.size <= most) points.toMutableList() else points.sortedBy { hypot(it.first, it.second) }.take(4).toMutableList()
    for (curve in curves) closedCurve(curve.plane)?.let { seen += it }
    return if (seen.isEmpty()) firstView(curves) else around(seen, air)
}

fun closedCurve(f: Plane): List<Point>? {
    for (size in listOf(10.0, 100.0)) {
        val pieces = outline(f, View(-size, size, -size, size), 60, 60)
        if (pieces.isEmpty()) continue
        val xs = pieces.flatMap { listOf(it.x1, it.x2) }
        val ys = pieces.flatMap { listOf(it.y1, it.y2) }
        val edge = size * 0.96
        if (xs.min() > -edge && xs.max() < edge && ys.min() > -edge && ys.max() < edge && pieces.size > 7) return listOf(xs.min() to ys.min(), xs.max() to ys.max())
    }
    return null
}

fun firstView(curves: List<Curve>): View {
    for (size in listOf(5.0, 10.0, 30.0, 100.0)) {
        val view = View(-size * 1.2, size * 1.2, -size, size)
        if (curves.all { outline(it.plane, view, 40, 40).isNotEmpty() }) return view
    }
    return View(-6.0, 6.0, -5.0, 5.0)
}

fun around(points: List<Point>, air: Double): View {
    val x = points.map { it.first }
    val y = points.map { it.second }
    var wide = x.max() - x.min()
    var tall = (y.max() - y.min()) * 1.2
    if (max(wide, tall) < 6 * min(wide, tall) || min(wide, tall) < 1e-6 * max(wide, tall) || max(wide, tall) < 10) {
        wide = max(wide, tall)
        tall = wide
    }
    fun room(size: Double) = if (size < 1e-9) 5.0 else max(size * 1.4, min(10.0, size * air)) / 2
    val middle = (x.max() + x.min()) / 2
    val level = (y.max() + y.min()) / 2
    return View(middle - room(wide), middle + room(wide), level - room(tall) / 1.2, level + room(tall) / 1.2)
}
