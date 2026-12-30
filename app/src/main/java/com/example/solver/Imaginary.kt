package com.example.solver

import kotlin.math.*

fun readComplex(text: String) = readFunction(text.replace('z', 'x'), mapOf('i' to 0.0), names = complexFunctions.keys)

fun solveComplex(text: String): Answer {
    val line = plainText(text).replace("z\u0304", "conj(z)")
    if (line == "") return Answer("Write a calculation, such as (3+4i)*(1-2i)\nor an equation, such as z^2 + 4 = 0")
    val letters = line.replace("exp(", "").filter { it in "xz" }.toSet()
    if (letters.size == 2) return Answer("Use one unknown only: z")
    val unknown = "${letters.firstOrNull() ?: 'z'}"
    val sides = try {
        line.split("=").map { readComplex(it) }
    } catch (e: IllegalArgumentException) {
        return Answer("I could not read this. Try z^2 + 4 = 0, |z-1| = 2 or (3+4i)*(1-2i)")
    }
    if (sides.size > 2) return Answer("Write one = sign, such as z^2 + 4 = 0")
    if (sides.size == 1) return if (hasX(sides[0])) Answer("Write one = sign, such as z^2 + 4 = 0") else calculate(sides[0])
    val (left, right) = sides
    val all = minus(left, right)
    if (!hasX(left) && !hasX(right)) {
        val (p, q) = sides.map { compile(it)(real(0.0)) }
        val same = (p - q).size <= 1e-12 * max(largest(left), largest(right))
        return if (same) Answer("True: the two sides are equal") else Answer("Not true: the left side is ${say(trim(p))} and the right side is ${say(trim(q))}")
    }
    if (!isPlain(all)) return solveParts(left, right, unknown, if (powerOfLetter(all) || hasCurve(all)) 10.0 else 100.0)
    val (top, bottom) = ratio(all) ?: return solveNear(all, unknown)
    return solvePolynomial(shorten(top), shorten(bottom), unknown)
}

fun calculate(e: Node): Answer {
    val v = compile(e)(real(0.0))
    if (!v.isFinite) return Answer("This has no value: a division by 0, or a number too large")
    val z = trim(v, largest(e))
    if (z.size == 0.0) return drawComplex("= 0", listOf(z))
    val degrees = show(z.angle * 180 / PI)
    val size = show(z.size)
    val power = "e^(${if (z.angle == 0.0) "0i" else withPi(Complex(0.0, z.angle))})"
    return drawComplex(
        "= ${name(z)}\n\n${result(write(Num(z.size)), z.size, "Size |z|").replace(Regex("^(.*) = (.*) = \\2$"), "$1 = $2")}\n" +
            "Angle arg(z) = $degrees° = ${piName(z.angle)} rad\nPolar form: $size∠$degrees°\n" +
            "Exponential form: ${if (size == "1") power else "$size*$power"}\nConjugate: ${say(z.conjugate)}", listOf(z)
    )
}

val mirrors = listOf("conj", "re", "im", "arg", "abs")

fun isPlain(e: Node): Boolean = when (e) {
    is Op -> isPlain(e.a) && isPlain(e.b)
    is Call -> isPlain(e.a) && !(e.name in mirrors && hasX(e.a))
    else -> true
}

fun hasCurve(e: Node): Boolean = when (e) {
    is Op -> hasCurve(e.a) || hasCurve(e.b)
    is Call -> hasCurve(e.a) || hasX(e.a) && e.name !in mirrors
    else -> false
}

fun many(a: List<Complex>, b: List<Complex>): List<Complex> {
    val all = MutableList(a.size + b.size - 1) { real(0.0) }
    for (p in a.indices) for (q in b.indices) all[p + q] += a[p] * b[q]
    return all
}

fun add(a: List<Complex>, b: List<Complex>, sign: Double) =
    List(max(a.size, b.size)) { a.getOrElse(it) { real(0.0) } + b.getOrElse(it) { real(0.0) } * sign }

fun ratio(e: Node): Pair<List<Complex>, List<Complex>>? {
    val single = listOf(real(1.0))
    if (!hasX(e)) return compile(e)(real(0.0)).takeIf { it.isFinite }?.let { listOf(it) to single }
    if (e is X) return listOf(real(0.0), real(1.0)) to single
    if (e !is Op) return null
    val (a, b) = ratio(e.a) ?: return null
    if (e.sign == '^') {
        if (!plain(e.b) || !whole(number(e.b)) || abs(number(e.b)) > 12) return null
        fun up(k: List<Complex>) = (1..abs(number(e.b)).toInt()).fold(single) { all, _ -> many(all, k) }
        return if (number(e.b) < 0) up(b) to up(a) else up(a) to up(b)
    }
    val (c, d) = ratio(e.b) ?: return null
    return when (e.sign) {
        '*' -> many(a, c) to many(b, d)
        '/' -> many(a, d) to many(b, c)
        else -> {
            val sign = if (e.sign == '+') 1.0 else -1.0
            if (b.size == 1 && d.size == 1) add(a.map { it / b[0] }, c.map { it / d[0] }, sign) to single
            else add(many(a, d), many(c, b), sign) to many(b, d)
        }
    }
}

fun shorten(k: List<Complex>): List<Complex> {
    val size = k.maxOf { it.size }
    return k.take(max(1, k.indexOfLast { it.size > 1e-13 * size } + 1)).map { trim(it, size) }
}

fun valueAt(k: List<Complex>, z: Complex) = k.foldRight(real(0.0)) { c, all -> all * z + c }

fun rootsOf(k: List<Complex>): List<Pair<Complex, Int>> {
    val zeros = k.indexOfFirst { it.size > 0 }
    if (zeros > 0) return listOf(real(0.0) to zeros) + rootsOf(k.drop(zeros))
    val n = k.size - 1
    if (n == 0) return listOf()
    val scale = (k[0].size / k[n].size).pow(1.0 / n)
    val p = List(n + 1) { k[it] / k[n] * scale.pow(it - n) }
    val list = MutableList(n) { polar(1.0 + 0.1 * it / n, 0.4 + 2 * PI * it / n) }
    for (turn in 1..400) {
        var far = 0.0
        for (a in 0 until n) {
            val step = valueAt(p, list[a]) / list.indices.filter { it != a }.fold(real(1.0)) { all, b -> all * (list[a] - list[b]) }
            if (!step.isFinite) continue
            list[a] = list[a] - step
            far = max(far, step.size)
        }
        if (far < 1e-15) break
    }
    for (close in listOf(3e-2, 3e-3, 1e-4, 0.0)) {
        val groups = mutableListOf<MutableList<Complex>>()
        for (z in list) groups.find { g -> g.any { (it - z).size <= close } }?.add(z) ?: groups.add(mutableListOf(z))
        val found = groups.map { g -> settle(p, g.reduce { a, b -> a + b } * (1.0 / g.size), g.size) to g.size }
        val back = found.fold(listOf(real(1.0))) { all, (z, times) -> (1..times).fold(all) { a, _ -> many(a, listOf(z * -1.0, real(1.0))) } }
        if (close == 0.0 || back.indices.all { (back[it] - p[it]).size < 1e-10 * p.maxOf { c -> c.size } }) return found.map { (z, times) -> neatly(k, z * scale, times) to times }
    }
    return listOf()
}

fun settle(k: List<Complex>, start: Complex, times: Int): Complex {
    fun slope(k: List<Complex>) = k.indices.drop(1).map { k[it] * it.toDouble() }
    val f = (1 until times).fold(k) { all, _ -> slope(all) }
    var z = start
    repeat(6) {
        val next = z - valueAt(f, z) / valueAt(slope(f), z)
        if (next.isFinite && (next - start).size < 0.1) z = next
    }
    return z
}

fun neatly(k: List<Complex>, z: Complex, times: Int): Complex {
    var best = z
    val slope = k.indices.drop(1).map { k[it] * it.toDouble() }
    if (times == 1) repeat(3) {
        val next = best - valueAt(k, best) / valueAt(slope, best)
        if (valueAt(k, next).size < valueAt(k, best).size) best = next
    }
    fun near(v: Double) = (round(v * 5040) / 5040).let { if (abs(it - v) < 1e-9 * max(1.0, z.size)) it else v }
    val round = Complex(near(best.re), near(best.im))
    val noise = 1e-13 * k.indices.sumOf { k[it].size * z.size.pow(it) }
    return trim(if (valueAt(k, round).size <= max(noise, valueAt(k, best).size)) round else best)
}

fun solvePolynomial(top: List<Complex>, bottom: List<Complex>, unknown: String): Answer {
    if (top.size == 1) return Answer(if (top[0].size == 0.0) "True for every $unknown" else "No solution")
    val size = bottom.maxOf { it.size }
    val all = rootsOf(top)
    val (lost, found) = all.partition { (z, _) -> bottom.size > 1 && valueAt(bottom, z).size < 1e-9 * size * max(1.0, z.size).pow(bottom.size - 1) }
    val list = found.sortedWith(compareBy({ round(it.first.size * 1e6) }, { it.first.turn }))
    val refused = lost.joinToString("") { "\nNot a solution: $unknown = ${say(it.first)}, it makes a denominator 0" }
    if (list.isEmpty()) return Answer("No solution$refused")
    val n = top.size - 1
    val (c, lead) = top[0] to top[n]
    val isRoot = n > 1 && bottom.size == 1 && c.size > 0 && (1 until n).all { top[it].size == 0.0 }
    val steps = when {
        isRoot -> rootSteps(c * -1.0 / lead, n, unknown)
        n == 2 && bottom.size == 1 -> quadraticSteps(top, unknown)
        top.all { it.im == 0.0 } && list.any { it.first.im != 0.0 } -> "\n\nThe numbers in the equation are real, so the solutions with i come in pairs: a + bi and a - bi"
        else -> ""
    }
    val radius = list[0].first.size
    val circle = if (isRoot && n > 2) listOf(Curve({ x, y -> hypot(x, y) - radius }, null)) else listOf()
    return drawComplex(listOut(list, unknown, "") + refused + steps, list.map { it.first }, circle)
}

fun listOut(list: List<Pair<Complex, Int>>, unknown: String, where: String): String {
    fun line(title: String, z: Complex, times: Int) = "\n$title = ${name(z)}" + if (times > 1) "   ($times times)" else ""
    if (list.size == 1) return "One solution$where:" + line(unknown, list[0].first, list[0].second)
    val title = "${list.size} solutions$where" + if (list.size > 12) ", 12 of them:" else ":"
    return title + list.take(12).withIndex().joinToString("") { (n, p) -> line("$unknown${n + 1}", p.first, p.second) }
}

fun rootSteps(c: Complex, n: Int, unknown: String): String {
    val v = trim(c)
    val degrees = show(v.angle * 180 / PI)
    val part = show(360.0 / n)
    return "\n\nSteps:\n$unknown^$n = ${say(v)} = ${show(v.size)}∠$degrees°\nSize: ${show(v.size)}^(1/$n) = ${show(v.size.pow(1.0 / n))}\n" +
        "Angle: $degrees°/$n = ${show(v.angle * 180 / PI / n)}°, then add 360°/$n = $part° each time" + if (n > 2) "\nBlue circle: all the solutions have the same size" else ""
}

fun quadraticSteps(k: List<Complex>, unknown: String): String {
    val (c, b, a) = k
    val d = trim(b * b - a * c * 4.0, max((b * b).size, (a * c * 4.0).size))
    fun held(z: Complex) = say(z).let { if (' ' in it || it[0] == '-') "($it)" else it }
    return "\n\nSteps:\na = ${say(a)},  b = ${say(b)},  c = ${say(c)}\nΔ = b^2 - 4ac = ${say(d)}\nsqrt(Δ) = ${say(trim(root(d)))}\n" +
        "$unknown = (-b ± sqrt(Δ)) / (2a) = (${say(trim(b * -1.0))} ± ${held(trim(root(d)))}) / ${say(a * 2.0).let { if ('i' in it) "($it)" else it }}"
}

fun overOne(e: Node): Pair<Node, Node> {
    if (e is Call && e.name == "tan" && hasX(e)) return Call("sin", e.a) to Call("cos", e.a)
    if (e !is Op || !hasX(e)) return e to one
    val (a, b) = overOne(e.a)
    if (e.sign == '^') {
        if (b === one || !plain(e.b) || !whole(number(e.b))) return e to one
        val n = Num(abs(number(e.b)))
        return if (number(e.b) > 0) power(a, n) to power(b, n) else power(b, n) to power(a, n)
    }
    val (c, d) = overOne(e.b)
    return when (e.sign) {
        '*' -> times(a, c) to if (b === one && d === one) one else times(b, d)
        '/' -> times(a, d) to times(b, c)
        else -> if (b === one && d === one) e to one else Op(e.sign, times(a, d), times(c, b)) to times(b, d)
    }
}

fun zerosOf(all: Node, range: Double): List<Complex> {
    val (e, bottom) = overOne(all)
    val below = compile(bottom)
    val g = compile(e)
    val slope = derive(e)
    val h = compile(slope)
    val bend = compile(derive(slope))
    val list = mutableListOf<Complex>()

    fun follow(start: Complex, f: C, df: C, turns: Int): Complex? {
        var z = start
        repeat(turns) {
            val step = f(z) / df(z)
            if (!step.isFinite) return z.takeIf { f(z).size == 0.0 }
            z -= step
            if (z.size > 4 * range) return null
            if (step.size < 1e-15 * max(1.0, z.size)) return z
        }
        return z.takeIf { (f(z) / df(z)).size < 1e-6 * max(1.0, z.size) }
    }

    for (a in 0..24) for (b in 0..24) {
        var z = follow(Complex(range * (a / 12.0 - 1) + 0.0137, range * (b / 12.0 - 1) + 0.0071), g, h, 60) ?: continue
        if (max(abs(z.re), abs(z.im)) > range || list.any { (it - z).size < 1e-5 * max(1.0, z.size) }) continue
        if (h(z).size < 1e-4) follow(z, h, bend, 20)?.let { if ((it - z).size < 1e-3 && g(it).size <= max(1e-14, g(z).size)) z = it }
        val round = Complex(round(z.re * 1000) / 1000, round(z.im * 1000) / 1000)
        if ((round - z).size < 1e-7 && g(round).size <= max(1e-15, g(z).size)) z = round
        if (below(z).size < 1e-7) continue
        if (g(z).isFinite && g(z).size < 1e-8 * max(1.0, h(z).size)) list += Complex(if (abs(z.re) < 1e-10) 0.0 else z.re, if (abs(z.im) < 1e-10) 0.0 else z.im)
    }
    return list
}

fun periodOf(g: C): Complex? {
    val spots = listOf(Complex(0.317, 1.19), Complex(-0.83, 0.61), Complex(1.9, -0.37), Complex(-1.3, -0.9))
    for (m in (12 downTo 1).map { it.toDouble() } + listOf(0.5, 1.0 / 3, 0.25)) for (turn in listOf(real(1.0), i)) {
        val t = turn * (2 * PI / m)
        if (spots.all { (g(it + t) - g(it)).size < 1e-10 * max(1.0, g(it).size) }) return t
    }
    return null
}

fun solveNear(e: Node, unknown: String): Answer {
    val g = compile(e)
    val spots = listOf(Complex(0.317, 1.19), Complex(-0.83, 0.61), Complex(1.9, -0.37), Complex(2.3, 2.9)).filter { g(it).isFinite }
    if (spots.isNotEmpty() && spots.all { g(it).size < 1e-12 * largestAt(e, it) }) return Answer("True for every $unknown where both sides exist")
    var range = 10.0
    var list = zerosOf(e, range)
    if (list.isEmpty()) {
        range = 100.0
        list = zerosOf(e, range)
    }
    val where = " with both parts from ${show(-range)} to ${show(range)}"
    if (list.isEmpty()) return Answer("I found no solution$where")
    list = list.sortedWith(compareBy({ round(it.size * 1e6) }, { it.turn }))
    val t = periodOf(g)
    if (t == null) return drawComplex(listOut(list.map { it to 1 }, unknown, where), list)

    fun turns(z: Complex) = if (t.im == 0.0) z.re / t.re else z.im / t.im
    val first = list.map { it - t * round(turns(it)) }.fold(listOf<Complex>()) { all, z ->
        if (all.any { a -> (a - z).let { (it - t * round(turns(it))).size < 1e-5 } }) all else all + z
    }
    val step = piName(max(t.re, t.im)).let { if (t.im == 0.0) it else "$it*i" }
    val every = first.joinToString("") { "\n$unknown = ${if (it.size == 0.0) "" else withPi(it) + " + "}k*$step" }
    return drawComplex("Every solution (k is any whole number):$every\n\n" + listOut(list.map { it to 1 }, unknown, where), list)
}

fun piName(v: Double) = exact(v).let { if ("pi" in it && "sqrt" !in it) it else show(v) }

fun withPi(z: Complex): String {
    val part = piName(abs(z.im))
    val sign = if (z.im < 0) "-" else ""
    return join(piName(z.re), if (z.im == 0.0) "" else if ("pi" in part) "$sign$part*i" else say(Complex(0.0, z.im)))
}

fun largestAt(e: Node, z: Complex): Double = max(compile(e)(z).size, when (e) {
    is Op -> max(largestAt(e.a, z), largestAt(e.b, z))
    is Call -> largestAt(e.a, z)
    else -> 0.0
})

fun solveParts(left: Node, right: Node, unknown: String, range: Double): Answer {
    val g = compile(minus(left, right))
    val u = Plane { x, y -> g(Complex(x, y)).re }
    val v = Plane { x, y -> g(Complex(x, y)).im }
    val spots = Flat(u).spots.map { (x, y) -> Complex(x, y) }.filter { g(it).isFinite }
    fun empty(f: (Complex) -> Double) = spots.isNotEmpty() && spots.all { abs(f(g(it))) <= 1e-12 * (largestAt(left, it) + largestAt(right, it)) }
    val noReal = empty { it.re }
    val noImaginary = empty { it.im }
    if (noReal && noImaginary) return Answer("True for every $unknown")
    if (noReal || noImaginary) return solveShape(if (noReal) v else u, unknown, usesAngle(left) || usesAngle(right))

    val curves = listOf(Curve(u, null), Curve(v, null))
    val (p, q) = curves.map { Flat(it.plane) }
    val lines = if (p.isLine && q.isLine) "\n\nSteps:\nPut $unknown = x + yi, so conj($unknown) = x - yi\nReal part:  ${p.line()}\nImaginary part:  ${q.line()}" else "\n\nMethod: $unknown = x + yi, and the solution is where the real part and the imaginary part are both 0"
    val colours = "\nBlue: real part = 0, orange: imaginary part = 0"
    val first = search(u, v, range)
    val second = if (first == null) null else search(v, u, range)
    if (first == null || second == null) return drawComplex("Infinitely many solutions: every point where the two curves lie on each other$lines$colours", listOf(), curves)
    val points = (first + second).map { Complex(it.first, it.second) } + lowest { x, y -> g(Complex(x, y)).size }
    val list = points.fold(listOf<Complex>()) { all, z -> if (all.any { (it - z).size < 1e-5 * max(1.0, z.size) }) all else all + z }.sortedWith(compareBy({ round(it.size * 1e6) }, { it.turn }))
    val where = if (p.isLine && q.isLine) "" else " with both parts from ${show(-range)} to ${show(range)}"
    if (list.isEmpty()) return drawComplex((if (where == "") "No solution" else "I found no solution$where") + lines + colours, list, curves)
    return drawComplex(listOut(list.map { it to 1 }, unknown, where) + lines + colours, list, curves)
}

fun usesAngle(e: Node): Boolean = e is Call && (e.name == "arg" || usesAngle(e.a)) || e is Op && (usesAngle(e.a) || usesAngle(e.b))

fun solveShape(f: Plane, unknown: String, angle: Boolean): Answer {
    val curve = listOf(Curve(f, null))
    val view = windowOf(curve, listOf())
    val pieces = outline(f, view, 60, 50)
    if (pieces.isEmpty()) {
        val list = lowest(f)
        if (list.isEmpty()) return Answer("I found no solution")
        if (list.size > 3) return drawComplex("Infinitely many solutions, such as $unknown = ${say(list[0])}", list)
        return drawComplex(listOut(list.map { it to 1 }, unknown, ""), list)
    }
    val points = pieces.map { onto(f, it.x1, it.y1) }.filter { it.first.isFinite() && it.second.isFinite() }
    val shape = shapeOf(points).let { if (angle) it.replace("a line", "a half line") else it }
    return drawComplex("Infinitely many solutions: every point on the blue curve\nShape: $shape", listOf(), curve)
}

fun shapeOf(points: List<Point>): String {
    val (a, b) = points[0]
    val (c, d) = points.maxBy { hypot(it.first - a, it.second - b) }
    val far = hypot(c - a, d - b)
    fun off(p: Point) = ((c - a) * (p.second - b) - (d - b) * (p.first - a)) / far
    val third = points.maxBy { abs(off(it)) }
    if (abs(off(third)) < 1e-6 * far) {
        val flat = Flat { x, y -> (d - b) * (x - a) - (c - a) * (y - b) }
        val size = listOf(flat.a, flat.b).first { abs(it) > 1e-9 * far }
        return "a line,  ${Flat { x, y -> flat.f.at(x, y) / size }.line()}  ($lineNames)"
    }
    val (e, f) = third
    val k = 2 * ((c - a) * (f - b) - (d - b) * (e - a))
    val p = (c - a) * (c + a) + (d - b) * (d + b)
    val q = (e - a) * (e + a) + (f - b) * (f + b)
    val x = (p * (f - b) - q * (d - b)) / k
    val y = (q * (c - a) - p * (e - a)) / k
    val r = hypot(a - x, b - y)
    if (points.any { abs(hypot(it.first - x, it.second - y) - r) > 1e-6 * r }) return "a curve"
    fun near(v: Double) = (round(v * 1e6) / 1e6).let { if (abs(it - v) < 1e-8 * max(1.0, r)) it + 0.0 else v }
    return "a circle, centre ${name(Complex(near(x), near(y)))}, radius ${name(real(near(r)))}"
}

const val lineNames = "x is Re, y is Im"

fun lowest(f: Plane): List<Complex> {
    val list = mutableListOf<Complex>()
    for (a in -2..2) for (b in -2..2) {
        var x = a * 4.0 + 0.31
        var y = b * 4.0 - 0.17
        var step = 4.0
        var turns = 0
        while (step > 1e-13 && turns++ < 150) {
            val next = listOf(x + step to y, x - step to y, x to y + step, x to y - step).minBy { (p, q) -> abs(f.at(p, q)).let { if (it.isFinite()) it else 1e300 } }
            if (abs(f.at(next.first, next.second)) < abs(f.at(x, y))) {
                x = next.first
                y = next.second
            } else step /= 2
        }
        val p = round(x * 1e6) / 1e6 + 0.0
        val q = round(y * 1e6) / 1e6 + 0.0
        val z = if (abs(f.at(p, q)) <= max(1e-12, abs(f.at(x, y)))) Complex(p, q) else Complex(x, y)
        if (abs(f.at(x, y)) < 1e-9 && list.none { (it - z).size < 1e-4 }) list += z
    }
    return list
}

fun drawComplex(text: String, points: List<Complex>, curves: List<Curve> = listOf()): Answer {
    val dots = points.map { it.re to it.im }
    val view = if (dots.isEmpty()) windowOf(curves, dots) else windowOf(curves, listOf(0.0 to 0.0) + dots, 13, if (curves.size < 2) 2.0 else 8.0)
    return Answer(text, half = (view.right - view.left) / 2, curves = curves, dots = dots, view = view, complex = true)
}
