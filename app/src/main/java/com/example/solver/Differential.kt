package com.example.solver

import kotlin.math.*

fun put(e: Node, letter: Char, value: Node) = swap(e) { if (it is Letter && it.name == letter) value else null }
fun has(e: Node, letter: Char): Boolean = when (e) {
    is Letter -> e.name == letter
    is Op -> has(e.a, letter) || has(e.b, letter)
    is Call -> has(e.a, letter)
    else -> false
}

fun readOde(text: String, letters: Map<Char, Double>): Node? {
    var line = plainText(text).replace("’", "'").replace("′", "'").replace("y(x)", "y")
    line = line.replace("d^2y/dx^2", "y''").replace("d2y/dx2", "y''").replace("dy/dx", "y'")
    line = line.replace("y''", "S").replace("y'", "D")
    val sides = line.split("=")
    if (sides.size != 2) return null
    return try {
        minus(readFunction(sides[0], letters), readFunction(sides[1], letters))
    } catch (e: IllegalArgumentException) {
        null
    }
}

fun noSize(e: Node) = swap(e) { if (it is Call && it.name == "ln" && it.a is Call && it.a.name == "abs") ln(it.a.a) else null }
fun raise(e: Node) = tidy(power(euler, noSize(e)))
fun primitive(e: Node): Node? = antiderivative(tidy(e), linkedSetOf())
val constant = Letter('C', mapOf())

class Ode(val e: Node, val letters: MutableMap<Char, Double>) {
    val order = if (has(e, 'S')) 2 else 1
    val top = if (order == 2) 'S' else 'D'
    var kind = ""
    var hidden = ""
    var partly = false

    fun value(x: Double, y: Double, d: Double, s: Double): Double {
        letters['y'] = y
        letters['D'] = d
        letters['S'] = s
        return e(x)
    }

    fun highest(x: Double, y: Double, d: Double): Double {
        val rest = if (order == 2) value(x, y, d, 0.0) else value(x, y, 0.0, 0.0)
        val more = if (order == 2) value(x, y, d, 1.0) else value(x, y, 1.0, 0.0)
        return -rest / (more - rest)
    }

    val samples = listOf(0.317, 0.731, 1.19, 2.83, -0.61, -2.37, 5.41)

    fun near(a: Double, b: Double) = !a.isFinite() || !b.isFinite() || abs(a - b) < 1e-8 * maxOf(1.0, abs(a), abs(b))

    fun isLost() = samples.all { x ->
        listOf(0.7, 1.9, -1.3).all { y ->
            val s = if (order == 2) 1.0 else 0.0
            near(value(x, y, 0.4, 0.0), value(x, y, 0.4 + 1 - s, s))
        }
    }

    fun isExplicit() = samples.all { x ->
        listOf(0.7, 1.9, -1.3).all { y ->
            val low = if (order == 2) value(x, y, 0.4, 0.0) else value(x, y, 0.0, 0.0)
            val one = if (order == 2) value(x, y, 0.4, 1.0) else value(x, y, 1.0, 0.0)
            val two = if (order == 2) value(x, y, 0.4, 2.0) else value(x, y, 2.0, 0.0)
            near(two - low, 2 * (one - low))
        }
    }

    fun setTo(y: Node, d: Node, s: Node) = put(put(put(e, 'y', y), 'D', d), 'S', s)
    val rest get() = tidy(setTo(zero, zero, zero))
    fun partOf(which: Char) = tidy(minus(
        setTo(if (which == 'y') one else zero, if (which == 'D') one else zero, if (which == 'S') one else zero),
        setTo(zero, zero, zero)
    ))

    fun isLinear() = samples.count { value(it, 0.0, 0.0, 0.0).isFinite() } > 2 && samples.all { x ->
        val r = value(x, 0.0, 0.0, 0.0)
        if (r.isNaN()) return@all true
        val a = value(x, 1.0, 0.0, 0.0) - r
        val b = value(x, 0.0, 1.0, 0.0) - r
        val c = value(x, 0.0, 0.0, 1.0) - r
        r.isFinite() && a.isFinite() && b.isFinite() && c.isFinite() &&
            listOf(listOf(0.7, 1.9, -1.3), listOf(-1.7, 0.6, 2.2), listOf(2.4, -0.8, 0.9)).all { (y, d, s) ->
                near(value(x, y, d, s), r + a * y + b * d + c * s)
            }
    }

    fun solutions(): List<Node> {
        val list = if (order == 2) secondOrder() else firstOrder()
        return list.map { simplest(tidy(it)) }.distinctBy { write(it) }.filter { works(it) }
    }

    fun simplest(y: Node): Node {
        fun sizes(e: Node): List<Double> = when {
            !has(e, 'C') || e is Letter -> listOf()
            isSum(e) -> terms(e).filter { has(it, 'C') }.flatMap { listOf(split(it).first) + sizes(it) }
            e is Op -> sizes(e.a) + sizes(e.b)
            e is Call -> sizes(e.a)
            else -> listOf()
        }
        val list = sizes(y).flatMap { listOf(it, -it) } + -1.0
        return (listOf(y) + list.map { tidy(put(y, 'C', times(Num(1 / it), constant))) }).minByOrNull { write(it).length }!!
    }

    fun works(y: Node): Boolean {
        val d = derive(y)
        val s = derive(d)
        val all = listOf(1.3 to 0.7, -0.8 to 1.6, 2.1 to -1.2, 0.4 to 0.9, -9.7 to 3.0, 8.3 to 5.0).flatMap { (p, q) ->
            fun fill(n: Node) = put(put(put(n, 'C', Num(p)), 'A', Num(p)), 'B', Num(q))
            val (a, b, c) = listOf(y, d, s).map { fill(it) }
            samples.filter { abs(a(it)) < 1e6 && abs(b(it)) < 1e6 && abs(c(it)) < 1e8 }.map { x ->
                val size = 1 + listOf(a(x), b(x), c(x)).maxOf { abs(it) }
                abs(value(x, a(x), b(x), c(x))) / size
            }.filter { it.isFinite() }
        }
        val good = all.count { it < 1e-6 }
        if (good >= 4 && good < all.size) partly = true
        return good >= 4 && good * 3 >= all.size
    }

    fun firstOrder(): List<Node> {
        if (isLinear()) {
            kind = "first order, linear"
            val a = partOf('D')
            return listOfNotNull(line(over(partOf('y'), a), times(Num(-1.0), over(rest, a))))
        }
        if (!isExplicit()) return listOf()
        val none = put(e, 'D', zero)
        val slope = tidy(times(Num(-1.0), over(none, tidy(minus(put(e, 'D', one), none)))))
        fun f(x: Double, y: Double): Double {
            letters['y'] = y
            return slope(x)
        }

        for ((x0, y0) in listOf(0.0 to 0.0, 0.0 to 1.0, 1.0 to 0.0, 1.0 to 1.0, 1.0 to 2.0, 2.0 to 1.0, 0.5 to 0.5)) {
            val c = f(x0, y0)
            if (!c.isFinite() || c == 0.0) continue
            if (!samples.all { x -> samples.all { y -> near(f(x, y) * c, f(x, y0) * f(x0, y)) } }) break
            val inY = reduce(put(putX(slope, Num(x0)), 'y', X))
            val inX = reduce(over(put(slope, 'y', Num(y0)), Num(c)))
            kind = "first order, separable"
            return separate(inY, primitive(inX) ?: return listOf(), Letter('y', letters))
        }
        if (samples.all { x -> samples.all { y -> near(f(x, y), f(2 * x, 2 * y)) } }) {
            kind = "first order, homogeneous (v = y/x)"
            val inV = reduce(minus(put(putX(slope, one), 'y', X), X))
            return separate(inV, ln(X), over(Letter('y', letters), X)).map { times(X, it) }
        }
        for (n in listOf(2.0, 3.0, -1.0, 0.5, -2.0, 4.0)) {
            val one = put(slope, 'y', one)
            val two = put(slope, 'y', Num(2.0))
            val q = tidy(times(Num(1 / (2.0.pow(n) - 2)), minus(two, times(Num(2.0), one))))
            val p = tidy(minus(q, one))
            if (!samples.all { x -> listOf(0.6, 1.7, 3.1).all { y -> near(f(x, y), q(x) * y.pow(n) - p(x) * y) } }) continue
            kind = "first order, Bernoulli (u = y^${show(1 - n)})"
            val u = line(times(Num(1 - n), p), times(Num(1 - n), q)) ?: return listOf()
            val y = power(tidy(u), Num(1 / (1 - n)))
            return if ((1 - n) % 2 == 0.0) listOf(y, times(Num(-1.0), y)) else listOf(y)
        }
        kind = "first order"
        return listOf()
    }

    fun line(p: Node, q: Node): Node? {
        val whole = primitive(p) ?: return null
        val shrink = raise(times(Num(-1.0), whole))
        val inside = primitive(times(q, raise(whole))) ?: return null
        return plus(spread(shrink, inside), times(constant, shrink))
    }

    fun separate(inY: Node, right: Node, name: Node): List<Node> {
        val left = primitive(over(one, inY)) ?: return listOf()
        hidden = "${write(gather(open(tidy(putX(left, name)))))} = ${write(tidy(plus(right, constant)))}"
        val logs = terms(noSize(left)).map { split(it) }
        if (logs.all { (_, u) -> u is Call && u.name == "ln" }) {
            val k = logs.minByOrNull { abs(it.first) }!!.first
            val base = logs.fold(one as Node) { all, (n, u) -> times(all, power((u as Call).a, Num(n / k))) }
            return undo(tidy(base), tidy(times(constant, raise(times(Num(1 / k), right))))) ?: listOf()
        }
        return undo(tidy(left), plus(noSize(right), constant)) ?: listOf()
    }

    fun secondOrder(): List<Node> {
        kind = "second order"
        if (!isLinear()) return listOf()
        val a = partOf('S')
        val b = tidy(over(partOf('D'), a))
        val c = tidy(over(partOf('y'), a))
        val r = tidy(times(Num(-1.0), over(rest, a)))
        val even = tidy(times(X, b))
        val square = tidy(times(square(X), c))
        val steady = !hasX(b) && !hasX(c)
        val pair = when {
            steady -> roots(b(0.0), c(0.0), X)
            !hasX(even) && !hasX(square) -> roots(even(0.0) - 1, square(0.0), ln(X))
            else -> return listOf()
        }
        kind = "second order, linear" + if (steady) ", constant coefficients" else " (Euler)"
        val (u, v) = pair.map { tidy(it) }
        val all = plus(times(Letter('A', mapOf()), u), times(Letter('B', mapOf()), v))
        if (split(r).first == 0.0 || write(r) == "0") return listOf(all)
        val extra = (if (steady) guess(b(0.0), c(0.0), r) else null) ?: vary(u, v, r) ?: return listOf()
        return listOf(plus(all, if (steady) extra else noSize(extra)))
    }

    fun roots(b: Double, c: Double, t: Node): List<Node> {
        val d = b * b - 4 * c
        fun e(k: Double) = power(euler, times(Num(k), t))
        val size = Num(sqrt(abs(d)) / 2)
        return when {
            abs(d) < 1e-12 -> listOf(e(-b / 2), times(t, e(-b / 2)))
            d > 0 -> listOf(e((-b + sqrt(d)) / 2), e((-b - sqrt(d)) / 2))
            else -> listOf("cos", "sin").map { times(e(-b / 2), Call(it, times(size, t))) }
        }
    }

    fun vary(u: Node, v: Node, r: Node): Node? {
        val wronskian = gather(open(tidy(minus(times(u, derive(v)), times(v, derive(u))))))
        val w = if (samples.all { near(wronskian(it), wronskian(0.5)) }) Num(wronskian(0.5)) else wronskian
        val first = primitive(over(times(v, r), w)) ?: return null
        val second = primitive(over(times(u, r), w)) ?: return null
        return minus(spread(v, second), spread(u, first))
    }

    fun guess(b: Double, c: Double, r: Node): Node? {
        var sum: Node = zero
        for (term in open(tidy(swap(r) { lower(it) }))) {
            var n = 0
            var a = 0.0
            var w = 0.0
            for ((base, k) in factors(term)) {
                if (!hasX(base)) continue
                val grow = base is Op && base.sign == '^' && !hasX(base.a)
                val wave = base is Call && (base.name == "sin" || base.name == "cos") && k == 1.0 && w == 0.0
                if (base is X && whole(k) && k in 1.0..8.0) n = k.toInt()
                else if (grow) a += (slope((base as Op).b) ?: return null) * k * ln(base.a(0.0))
                else if (wave) w = abs(slope((base as Call).a) ?: return null)
                else return null
            }
            val real = a * a - w * w + b * a + c
            val other = w * (2 * a + b)
            val hits = if (abs(real) + abs(other) > 1e-9) 0 else if (abs(2 * a + b) + w > 1e-9) 1 else 2
            val shapes = (hits..n + hits).flatMap { m ->
                val part = times(power(X, Num(m.toDouble())), power(euler, times(Num(a), X)))
                if (w == 0.0) listOf(part) else listOf("cos", "sin").map { times(part, Call(it, times(Num(w), X))) }
            }.map { tidy(it) }
            sum = plus(sum, match(shapes, b, c, term) ?: return null)
        }
        return sum
    }

    fun lower(e: Node): Node? {
        if (e !is Op || e.sign != '^' || !plain(e.b) || number(e.b) != 2.0 || e.a !is Call) return null
        val wave = times(Num(if (e.a.name == "cos") 0.5 else -0.5), Call("cos", times(Num(2.0), e.a.a)))
        return if (e.a.name == "sin" || e.a.name == "cos") plus(Num(0.5), wave) else null
    }

    fun match(shapes: List<Node>, b: Double, c: Double, r: Node): Node? {
        val left = shapes.map { y ->
            val d = derive(y)
            tidy(plus(derive(d), plus(times(Num(b), d), times(Num(c), y))))
        }
        fun row(x: Double) = DoubleArray(shapes.size + 1) { if (it < shapes.size) left[it](x) else r(x) }
        val rows = MutableList(shapes.size) { i -> row(-1.1 + 2.3 * (i + 0.5) / shapes.size) }
        for (line in rows) line.maxOf { abs(it) }.let { size -> if (size > 0) for (j in line.indices) line[j] /= size }
        val exact = eliminate(rows).map { v ->
            val n = v ?: return null
            (1..720).firstOrNull { abs(n * it - round(n * it)) < 1e-6 }?.let { round(n * it) / it } ?: n
        }
        val answer = shapes.zip(exact).fold(zero as Node) { all, (y, k) -> plus(all, times(Num(k), y)) }
        val good = listOf(0.37, 1.43, -0.92).all { x ->
            val now = left.zip(exact).sumOf { (l, k) -> l(x) * k }
            abs(now - r(x)) < 1e-9 * max(1.0, abs(r(x)))
        }
        return if (good) answer else null
    }

    fun start(general: Node, x0: Node, y0: Node, d0: Node?): Node? {
        fun at(n: Node) = tidy(putX(n, x0))
        fun good(y: Node) = abs(y(x0(0.0)) - y0(0.0)) < 1e-6 * max(1.0, abs(y0(0.0)))
        if (order == 1) {
            val now = put(at(general), 'C', X)
            val exact = undo(tidy(now), y0)?.map { tidy(it) } ?: findRoots({ now(it) - y0(0.0) }, 100.0).map { Num(it) }
            return exact.filter { it(0.0).isFinite() }.map { tidy(put(general, 'C', it)) }.firstOrNull { good(it) && (hasX(it) || works(it)) }
        }
        fun with(a: Node, b: Node, n: Node) = put(put(n, 'A', a), 'B', b)
        val slope = derive(general)
        fun three(n: Node) = listOf(at(with(zero, zero, n)), at(with(one, zero, n)), at(with(zero, one, n)))
        val (r, u, v) = three(general)
        val (s, p, q) = three(slope)
        val a = tidy(minus(u, r))
        val b = tidy(minus(v, r))
        val c = tidy(minus(p, s))
        val d = tidy(minus(q, s))
        val y = tidy(minus(y0, r))
        val z = tidy(minus(d0!!, s))
        val whole = tidy(minus(times(a, d), times(b, c)))
        val first = tidy(over(minus(times(y, d), times(b, z)), whole))
        val second = tidy(over(minus(times(a, z), times(c, y)), whole))
        if (!first(0.0).isFinite() || !second(0.0).isFinite()) return null
        return tidy(with(first, second, general)).takeIf { good(it) }
    }

    fun walk(x0: Double, y0: Double, d0: Double, step: Double, count: Int): List<Double> {
        val list = mutableListOf(y0)
        var x = x0
        var y = y0
        var d = d0
        fun change(x: Double, y: Double, d: Double) = if (order == 2) d to highest(x, y, d) else highest(x, y, 0.0) to 0.0
        repeat(count) {
            val (a1, b1) = change(x, y, d)
            val (a2, b2) = change(x + step / 2, y + step / 2 * a1, d + step / 2 * b1)
            val (a3, b3) = change(x + step / 2, y + step / 2 * a2, d + step / 2 * b2)
            val (a4, b4) = change(x + step, y + step * a3, d + step * b3)
            y += step / 6 * (a1 + 2 * a2 + 2 * a3 + a4)
            d += step / 6 * (b1 + 2 * b2 + 2 * b3 + b4)
            x += step
            list += y
        }
        return list
    }

    fun numeric(x0: Double, y0: Double, d0: Double): F {
        fun side(step: Double): List<Double> {
            val rough = walk(x0, y0, d0, step, 500)
            val fine = walk(x0, y0, d0, step / 2, 1000)
            return rough.indices.map { fine[2 * it] }.withIndex()
                .takeWhile { (i, y) -> abs(y) < 1e6 && abs(y - rough[i]) < 1e-6 * max(1.0, abs(y)) }.map { it.value }
        }
        val right = side(0.01)
        val left = side(-0.01)
        return { x ->
            val list = if (x >= x0) right else left
            val at = abs(x - x0) / 0.01
            val i = min(floor(at + 1e-9).toInt(), list.size - 1)
            if (at > list.size - 1 + 1e-6) Double.NaN
            else list[i] + (at - i) * (list.getOrElse(i + 1) { list[i] } - list[i])
        }
    }
}

fun window(f: F, middle: Double): Double = listOf(5.0, 3.0, 2.0, 1.5, 1.0).firstOrNull { half ->
    val sizes = List(41) { abs(f(middle - half + it * half / 20)) }.filter { it.isFinite() }.sorted()
    sizes.isNotEmpty() && sizes[sizes.size * 9 / 10] < 50 * (1 + (abs(f(middle)).takeIf { it.isFinite() } ?: 0.0))
} ?: 1.0

fun solveDifferential(text: String, start: String, y0Text: String, d0Text: String): Answer {
    if (text.isBlank()) return Answer("Write an equation with y', then press Solve.")
    val letters = mutableMapOf('y' to 1.0, 'D' to 1.0, 'S' to 1.0)
    var e = readOde(text, letters) ?: return Answer("I could not read this. Try y' = 2x*y or y'' + y = 0")
    if (!has(e, 'D') && !has(e, 'S')) return Answer("Write y' (or y'') in the equation, such as y' = 2x*y")
    if (has(e, 'S') && Ode(e, letters).isLost()) e = tidy(put(e, 'S', zero))
    if (!has(e, 'D') && !has(e, 'S') || Ode(e, letters).isLost()) return Answer("The number of y' is 0, so there is no y' to solve.")
    val ode = Ode(e, letters)
    if (!ode.isExplicit()) return Answer("I can solve only equations where ${if (ode.order == 2) "y''" else "y'"} has no power and is in no function.")
    val given = listOf(start, y0Text) + if (ode.order == 2) listOf(d0Text) else listOf()
    if (given.any { it.isBlank() } && given.any { it.isNotBlank() }) {
        return Answer("Write " + (if (ode.order == 2) "x₀, y(x₀) and y'(x₀)" else "x₀ and y(x₀)") + ", or leave them all empty.")
    }
    val numbers = given.filter { it.isNotBlank() }.map { readOrNull(it)?.takeIf { n -> !hasX(n) && n(0.0).isFinite() } ?: return Answer("The start values must be numbers, such as 0 or pi/2") }

    val list = ode.solutions()
    val field = if (ode.order == 1) { x: Double, y: Double -> ode.highest(x, y, 0.0) } else null
    var out = "Type: ${ode.kind}\n"
    out += if (list.isEmpty() && ode.hidden != "") ode.hidden + "\n(I could not write y alone)"
    else if (list.isEmpty()) "I found no formula for y"
    else list.joinToString("\nor ") { "y = ${write(it)}" } + "\nChecked: it fits the equation" + if (ode.partly) " (not for every x)" else ""

    if (numbers.isEmpty()) {
        if (list.isEmpty()) return Answer("$out\nWrite x₀ and y(x₀) to see the solution that starts there.", field = field)
        fun family(a: Double, b: Double) = list.map { put(put(put(it, 'C', Num(a)), 'A', Num(a)), 'B', Num(b)) }
        val more = if (ode.order == 1) listOf(-2.0, -1.0, 0.5, 2.0).flatMap { family(it, 0.0) } else family(0.0, 1.0) + family(1.0, 1.0)
        val first = if (ode.order == 1) "C = 1" else "A = 1, B = 0"
        return Answer("$out\nBlue: $first, orange: other constants", family(1.0, 0.0)[0], half = window(family(1.0, 0.0)[0], 0.0), more = more, field = field)
    }
    val (x0, y0) = numbers.map { it(0.0) }
    val d0 = numbers.getOrNull(2)?.let { it(0.0) } ?: 0.0
    val title = "With y(${write(numbers[0])}) = ${write(numbers[1])}" + if (ode.order == 2) ", y'(${write(numbers[0])}) = ${write(numbers[2])}" else ""
    val curve = ode.numeric(x0, y0, d0)
    val still = ode.order == 1 && ode.samples.all { abs(ode.highest(x0 + it, y0, 0.0)) < 1e-12 }
    val exact = if (still) tidy(numbers[1]) else list.firstNotNullOfOrNull { general ->
        ode.start(general, numbers[0], numbers[1], numbers.getOrNull(2))
            ?.takeIf { y -> listOf(-0.4, -0.1, 0.1, 0.4).all { h -> curve(x0 + h).isNaN() || abs(y(x0 + h) - curve(x0 + h)) < 1e-4 * max(1.0, abs(curve(x0 + h))) } }
    }
    val dot = listOf(x0)
    if (exact != null) return Answer("$out\n\n$title:\ny = ${write(exact)}", exact, dot, x0, window(exact, x0), level = { y0 }, field = field)
    if (curve(x0 + 0.01).isNaN() && curve(x0 - 0.01).isNaN()) return Answer("$out\n\n$title:\nNo solution can start at this point.", field = field)
    val steps = listOf(1.0, 0.1, 0.01).map { size -> (-2..5).filter { it != 0 }.map { x0 + it * size }.filter { !curve(it).isNaN() } }
    val table = (steps.firstOrNull { it.size > 2 } ?: listOf()).joinToString("") { "\ny(${show(it, 6)}) ≈ ${show(curve(it), 6)}" }
    return Answer("$out\n\n$title, by the Runge-Kutta method:$table", curve, dot, x0, window(curve, x0), level = { y0 }, field = field)
}
