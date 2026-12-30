package com.example.solver

import kotlin.math.*

val places = listOf(Spot(0.317, 1.19, -0.53), Spot(-2.37, 0.731, 1.61), Spot(1.9, -0.61, 2.47), Spot(5.41, 2.83, -3.1), Spot(-0.83, -3.7, 0.29), Spot(3.3, 7.1, 6.2), Spot(-6.1, 4.7, -1.3))

fun Spot.with(letter: Char, v: Double) = when (letter) {
    'x' -> Spot(v, y, z)
    'y' -> Spot(x, v, z)
    else -> Spot(x, y, v)
}

fun Space.at(p: Spot) = at(p.x, p.y, p.z)

fun steady(value: (Int, Double) -> Double): Double? {
    val fits = (0..6).filter { value(it, 0.0).isFinite() }
    if (fits.size < 3) return null
    val size = value(fits[0], 1.0) - value(fits[0], 0.0)
    if (abs(size) < 1e-12 || !size.isFinite()) return null
    for (n in fits) for (v in listOf(-6.3, -1.0, 0.4, 1.0, 5.2)) {
        val start = value(n, 0.0)
        if (!(abs(value(n, v) - start - v * size) < 1e-9 * (1 + abs(start) + abs(v * size)))) return null
    }
    return size
}

class Third(val title: String, val left: Node, val right: Node, val number: Int = 0) {
    val all = minus(left, right)
    val f = space(all)
    private fun near(v: Double) = if (v.isFinite()) show(v, 12).toDouble() else v
    val c = f.at(0.0, 0.0, 0.0)
    val across = Spot(near(f.at(1.0, 0.0, 0.0) - c), near(f.at(0.0, 1.0, 0.0) - c), near(f.at(0.0, 0.0, 1.0) - c))
    val level = near(-c) + 0.0
    val isFlat = places.all { p -> abs((across dot p) - level - f.at(p)) <= 1e-9 * (1 + abs(across.x * p.x) + abs(across.y * p.y) + abs(across.z * p.z) + abs(c)) }
    val row get() = doubleArrayOf(across.x, across.y, across.z, level)

    fun size(letter: Char) = steady { n, v -> f.at(places[n].with(letter, v)) }
    fun alone(letter: Char, size: Double): Node {
        val rest = if (letter == 'x') putX(all, zero) else put(all, letter, zero)
        return gather(open(tidy(times(Num(-1 / near(size)), rest))))
    }
}

fun readThird(text: String, number: Int): Third {
    val sides = plainText(text).split("=")
    if (sides.size != 2) throw IllegalArgumentException("Equation $number needs one = sign, such as x + y + z = 6")
    try {
        val letters = mapOf('y' to 0.0, 'z' to 0.0)
        return Third("equation $number", readFunction(sides[0], letters), readFunction(sides[1], letters), number)
    } catch (e: IllegalArgumentException) {
        throw IllegalArgumentException("I could not read equation $number. Try x + y + z = 6 or x^2 + y^2 + z^2 = 14")
    }
}

fun solveThree(texts: List<String>): Answer {
    if (texts.any { it.isBlank() }) return Answer("Write three equations with x, y and z, then press Solve.")
    val list = try {
        texts.mapIndexed { n, t -> readThird(t, n + 1) }
    } catch (e: IllegalArgumentException) {
        return Answer(e.message!!)
    }
    if (list.all { it.isFlat }) return solvePlanes(list)
    val names = Regex("[a-z]+").findAll(plainText(texts.joinToString(" , "))).any { it.value.any { c -> c !in "xyz" } } || list.any { powerOfLetter(it.all) }
    return solveSurfaces(list, if (names) 20.0 else 100.0)
}

fun rowText(r: DoubleArray): String {
    val left = plus(plus(times(Num(r[0]), X), times(Num(r[1]), Letter('y', mapOf()))), times(Num(r[2]), Letter('z', mapOf())))
    return "${write(left)} = ${write(Num(r[3]))}"
}

fun common(a: Double, b: Double): Double = if (b == 0.0) abs(a) else common(b, a % b)

class Steps(start: List<DoubleArray>) {
    val rows = start.toMutableList()
    val columns = mutableListOf<Int>()
    val text = StringBuilder(rows.withIndex().joinToString("") { (n, r) -> "\n(${n + 1})  ${rowText(r)}" })

    init {
        for (c in 0..2) {
            val r = columns.size
            val k = (r..2).firstOrNull { rows[it][c] != 0.0 } ?: continue
            if (k != r) {
                rows[r] = rows[k].also { rows[k] = rows[r] }
                text.append("\nSwap (${r + 1}) and (${k + 1})")
            }
            for (j in r + 1..2) if (rows[j][c] != 0.0) remove(j, r, c)
            columns += c
        }
    }

    fun remove(j: Int, r: Int, c: Int) {
        val p = rows[r][c]
        val q = rows[j][c]
        val nice = whole(p) && whole(q) && max(abs(p), abs(q)) < 1e6
        val size = if (nice) common(p, q) * sign(p) else p
        val mine = p / size
        val other = q / size
        rows[j] = DoubleArray(4) {
            val a = mine * rows[j][it]
            val b = other * rows[r][it]
            if (it == c || abs(a - b) <= 1e-12 * (abs(a) + abs(b))) 0.0 else a - b
        }
        fun part(k: Double) = if (k == 1.0) "" else "${write(Num(k))}·"
        text.append("\n${part(mine)}(${j + 1}) ${if (other < 0) "+" else "-"} ${part(abs(other))}(${r + 1})  →  (${j + 1})  ${rowText(rows[j])}")
    }
}

fun cramer(a: Spot, b: Spot, c: Spot, d: Spot): Spot? {
    val size = a dot (b cross c)
    if (size == 0.0) return null
    return ((b cross c) * d.x + (c cross a) * d.y + (a cross b) * d.z) * (1 / size)
}

const val letters = "xyz"

fun solvePlanes(list: List<Third>): Answer {
    val steps = Steps(list.map { it.row })
    val text = "\n\nSteps (remove one letter at a time):${steps.text}"
    val rank = steps.columns.size
    if ((rank..2).any { steps.rows[it][3] != 0.0 }) return drawThree("No solution: ${whyNot(list)}$text\nThe last line is never true.", list, listOf())
    if (rank == 0) return Answer("True for every x, y and z")
    if (rank == 1) return drawThree("Infinitely many solutions:\nevery point of the plane  ${rowText(steps.rows[0])}$text", list, listOf())
    if (rank == 2) {
        val (start, way) = meeting(steps)
        val free = (0..2).first { it !in steps.columns }
        fun part(p: Spot, n: Int) = listOf(p.x, p.y, p.z)[n]
        val lines = (0..2).joinToString("") { n ->
            "\n${letters[n]} = " + if (n == free) "t" else write(plus(Num(part(start, n)), times(Num(part(way, n)), Letter('t', mapOf()))))
        }
        return drawThree("Infinitely many solutions: the planes meet in a line\n(t is any number)$lines$text", list, listOf(), start to way)
    }
    val (a, b, c) = list.map { it.across }
    val p = cramer(a, b, c, Spot(list[0].level, list[1].level, list[2].level))!!
    val spot = Spot(p.x + 0.0, p.y + 0.0, p.z + 0.0)
    val named = listOf(exactly("x", spot.x), exactly("y", spot.y), exactly("z", spot.z))
    val short = named.map { if (" = " in it) it.substringBefore(" ≈").split(" = ").take(2).joinToString(" = ") else it }
    return drawThree("${named.joinToString("\n")}$text\nThen (3) gives ${short[2]},  (2) gives ${short[1]},  (1) gives ${short[0]}", list, listOf(spot))
}

fun meeting(steps: Steps): Pair<Spot, Spot> {
    val free = (0..2).first { it !in steps.columns }
    fun along(t: Double, fixed: Boolean): Spot {
        val v = DoubleArray(3)
        v[free] = t
        for (r in steps.columns.indices.reversed()) {
            val row = steps.rows[r]
            val c = steps.columns[r]
            v[c] = ((if (fixed) row[3] else 0.0) - (c + 1..2).sumOf { row[it] * v[it] }) / row[c]
        }
        return Spot(v[0], v[1], v[2])
    }
    return along(0.0, true) to along(1.0, false)
}

fun whyNot(list: List<Third>): String {
    list.firstOrNull { it.across.size == 0.0 && it.level != 0.0 }?.let { return "equation ${it.number} is never true" }
    for ((p, q) in listOf(list[0] to list[1], list[0] to list[2], list[1] to list[2])) {
        val size = p.across.size * q.across.size
        val isParallel = (p.across cross q.across).size <= 1e-9 * size
        val gap = abs(p.level * q.across.size - q.level * p.across.size * sign(p.across dot q.across))
        if (size > 0 && isParallel && gap > 1e-9 * size) return "planes ${p.number} and ${q.number} are parallel"
    }
    return "the planes meet two by two, in parallel lines"
}

fun solveSurfaces(list: List<Third>, range: Double): Answer {
    fun empty(e: Third) = places.map { e.f.at(it) }.let { v -> v.all { it.isFinite() && abs(it - v[0]) <= 1e-12 * max(1.0, abs(v[0])) } }
    list.firstOrNull { empty(it) }?.let {
        val same = abs(it.c) < 1e-12
        return drawThree("Equation ${it.number} has no x, y or z left, so it is ${if (same) "always" else "never"} true.", list, listOf())
    }
    val (p, q, r) = list
    fun less(a: Third, b: Third) = Third("equation ${a.number} - equation ${b.number}", a.all, b.all)
    val ways = listOf(p to listOf(q, r), q to listOf(p, r), r to listOf(p, q), less(p, q) to listOf(p, r), less(p, r) to listOf(p, q), less(q, r) to listOf(q, p))
    for ((from, others) in ways) for (letter in "zyx") {
        val size = from.size(letter) ?: continue
        return replace(list, from, others, letter, size, range)
    }
    val points = follow(list.map { it.f }, range) ?: return drawThree("The surfaces share a whole part, so there are infinitely many solutions.", list, listOf())
    return drawThree(listThree(points, range) + "\n\nMethod: I start from many points and move each one to the surfaces (Newton's method).", list, points)
}

fun replace(list: List<Third>, from: Third, others: List<Third>, letter: Char, size: Double, range: Double): Answer {
    fun spot(u: Double, v: Double): Spot {
        val p = when (letter) { 'x' -> Spot(0.0, u, v); 'y' -> Spot(u, 0.0, v); else -> Spot(u, v, 0.0) }
        return p.with(letter, -from.f.at(p) / size)
    }
    val alone = from.alone(letter, size)
    fun put(e: Node) = write((if (letter == 'x') putX(e, alone) else put(e, letter, alone)).let { if (plain(alone)) tidy(it) else it })
    val steps = "\n\nSteps:\nFrom ${from.title}:  $letter = ${write(alone)}\nPut it in the others:" + others.joinToString("") { "\n${put(it.left)} = ${put(it.right)}" }

    val (f, g) = others.map { e -> Plane { u, v -> e.f.at(spot(u, v)) } }
    val pairs = solvePair(f, g, range) ?: return drawThree("The surfaces share a whole part, so there are infinitely many solutions.$steps", list, listOf())
    val points = pairs.map { (u, v) -> spot(u, v) }.filter { it.size.isFinite() && maxOf(abs(it.x), abs(it.y), abs(it.z)) <= range }.map { neat(it) }
    return drawThree(listThree(points, range) + steps, list, points)
}

fun neat(p: Spot): Spot {
    fun near(v: Double) = (round(v * 1e6) / 1e6).let { if (abs(it - v) < 1e-10 * max(1.0, p.size)) it + 0.0 else v }
    return Spot(near(p.x), near(p.y), near(p.z))
}

fun solvePair(f: Plane, g: Plane, range: Double): List<Point>? {
    fun nothing(h: Plane) = places.map { h.at(it.x, it.y) }.filter { it.isFinite() }.let { v -> v.size > 2 && v.all { abs(it) < 1e-11 } }
    if (nothing(f) || nothing(g)) {
        val other = if (nothing(f)) g else f
        return if (nothing(other) || outline(other, View(-range, range, -range, range), 160, 160).isNotEmpty() || outline(other, View(-5.0, 5.0, -5.0, 5.0), 60, 60).isNotEmpty()) null else listOf()
    }
    for (swap in listOf(false, true)) for ((one, two) in listOf(f to g, g to f)) {
        fun point(t: Double, v: Double) = if (swap) v to t else t to v
        fun value(h: Plane, p: Point) = h.at(p.first, p.second)
        val size = steady { n, v -> value(one, point(places[n].x, v)) } ?: continue
        fun full(t: Double) = point(t, -value(one, point(t, 0.0)) / size)
        val test = List(200) { full(-range + (it + 0.37) * range / 100) }
        if (test.count { (x, y) -> value(two, x to y).isFinite() && distance(two, x, y) < 1e-9 * maxOf(1.0, abs(x), abs(y)) } > 10) return null
        return findRoots({ t -> value(two, full(t)) }, range).map { full(it) }
    }
    val first = search(f, g, range) ?: return null
    val second = search(g, f, range) ?: return null
    val touch = lowest { x, y -> hypot(f.at(x, y), g.at(x, y)) }.map { it.re to it.im }
    return (first + second + touch).fold(listOf()) { all, p -> if (all.any { hypot(it.first - p.first, it.second - p.second) < 1e-4 * maxOf(1.0, abs(p.first), abs(p.second)) }) all else all + p }
}

fun slope(f: Space, p: Spot): Spot {
    val h = 1e-6 * max(1.0, p.size)
    fun one(d: Spot) = (f.at(p + d * h) - f.at(p - d * h)) / (2 * h)
    return Spot(one(axes[0]), one(axes[1]), one(axes[2]))
}

fun follow(list: List<Space>, range: Double): List<Spot>? {
    val points = mutableListOf<Spot>()
    val flat = mutableListOf<Spot>()
    val (f, g, h) = list
    for (size in listOf(2.0, 8.0, range / 2)) for (a in -2..2) for (b in -2..2) for (c in -2..2) {
        var p = Spot((a + 0.13) * size / 2, (b - 0.21) * size / 2, (c + 0.31) * size / 2)
        var done = false
        for (turn in 1..40) {
            val step = cramer(slope(f, p), slope(g, p), slope(h, p), Spot(f.at(p), g.at(p), h.at(p))) ?: break
            if (!step.size.isFinite()) break
            p -= step
            if (p.size > 10 * range) break
            done = step.size < 1e-11 * max(1.0, p.size)
            if (done) break
        }
        val near = listOf(f, g, h).all { abs(it.at(p)) <= 1e-9 * max(1e-9, slope(it, p).size) * max(1.0, p.size) }
        if (!near || maxOf(abs(p.x), abs(p.y), abs(p.z)) > range) continue
        val s = listOf(f, g, h).map { slope(it, p) }
        val isFlat = abs(s[0] dot (s[1] cross s[2])) <= 1e-6 * s[0].size * s[1].size * s[2].size
        val store = if (isFlat || !done) flat else points
        if (store.none { (it - p).size < (if (store === flat) 1e-3 else 1e-5) * max(1.0, p.size) }) store += neat(p)
    }
    if (flat.size > 12 || flat.isNotEmpty() && slide(list) > 12) return null
    return points + flat.filter { p -> points.none { (it - p).size < 1e-3 } }.map { p ->
        val q = Spot(round(p.x * 1e4) / 1e4 + 0.0, round(p.y * 1e4) / 1e4 + 0.0, round(p.z * 1e4) / 1e4 + 0.0)
        if (list.all { abs(it.at(q)) <= abs(it.at(p)) + 1e-14 }) q else p
    }
}

fun slide(list: List<Space>): Int {
    val found = mutableListOf<Spot>()
    for (a in -2..2) for (b in -2..2) for (c in -2..2) {
        var p = Spot(a * 2 + 0.37, b * 2 - 0.71, c * 2 + 1.13)
        for (turn in 1..30) {
            val v = list.map { it.at(p) }
            val s = list.map { slope(it, p) }
            val k = 0.01 * v.sumOf { abs(it) } + 1e-12
            fun column(axis: Spot) = s.fold(axis * k) { all, one -> all + one * (one dot axis) }
            val step = cramer(column(axes[0]), column(axes[1]), column(axes[2]), s.indices.fold(Spot(0.0, 0.0, 0.0)) { all, n -> all + s[n] * v[n] }) ?: break
            if (!step.size.isFinite()) break
            p -= step
            if (step.size < 1e-10) break
        }
        if (list.all { abs(it.at(p)) < 1e-9 } && found.none { (it - p).size < 1e-3 }) found += p
    }
    return found.size
}

fun listThree(points: List<Spot>, range: Double): String {
    val where = "for x, y and z from ${show(-range)} to ${show(range)}"
    if (points.isEmpty()) return "I found no real solution $where"
    if (points.size == 1) return "One real solution $where:\n" + points[0].let { "${exactly("x", it.x)}\n${exactly("y", it.y)}\n${exactly("z", it.z)}" }
    val near = points.sortedBy { it.size }.take(9).sortedWith(compareBy({ round(it.x * 1e6) }, { round(it.y * 1e6) }, { it.z }))
    return "${points.size} real solutions $where" + (if (points.size > 9) ", the 9 nearest to 0:" else ":") + near.withIndex().joinToString("") { (n, p) ->
        "\n(${n + 1})  x = ${show(p.x)},  y = ${show(p.y)},  z = ${show(p.z)}"
    }
}

fun drawThree(text: String, list: List<Third>, points: List<Spot>, line: Pair<Spot, Spot>? = null): Answer {
    val surfaces = list.filter { !it.isFlat || it.across.size > 0 }.map { Surface(it.f, if (it.isFlat) it.across else null, it.level, it.number) }
    val dots = points.sortedBy { it.size }.take(20)
    val note = "\n\nBlue: equation 1, orange: equation 2, green: equation 3" + (if (line == null) "" else ", red: the solutions") + "\nMove a finger over the drawing to turn it."
    return Answer(text + note, scene = Scene(surfaces, dots, line, boxOf(surfaces, dots, line)))
}

fun boxOf(surfaces: List<Surface>, dots: List<Spot>, line: Pair<Spot, Spot>?): Box {
    val seen = dots.take(9).toMutableList()
    if (line != null) seen += line.let { (p, d) -> p - d * ((p dot d) / (d dot d)) }
    for (s in surfaces) if (s.across == null) closed(s.f)?.let { seen += it }
    if (seen.isEmpty()) for (s in surfaces) if (s.across != null) seen += s.across * (s.level / (s.across dot s.across))
    if (seen.isEmpty()) return Box(Spot(0.0, 0.0, 0.0), 5.0)
    val low = Spot(seen.minOf { it.x }, seen.minOf { it.y }, seen.minOf { it.z })
    val high = Spot(seen.maxOf { it.x }, seen.maxOf { it.y }, seen.maxOf { it.z })
    val size = (high - low).let { maxOf(it.x, it.y, it.z) }
    return Box((low + high) * 0.5, if (size < 1e-9) 5.0 else max(size * 1.3, min(10.0, size * 8)) / 2)
}

fun closed(f: Space): List<Spot>? {
    for (size in listOf(10.0, 100.0)) {
        val n = 16
        fun place(k: Int) = size * (2.0 * k / n - 1) + 0.0123 * size
        val below = List(n + 1) { a -> List(n + 1) { b -> BooleanArray(n + 1) { c -> f.at(place(a), place(b), place(c)) < 0 } } }
        val found = mutableListOf<Spot>()
        for (a in 0 until n) for (b in 0 until n) for (c in 0 until n) {
            val here = below[a][b][c]
            if (here == below[a + 1][b][c] && here == below[a][b + 1][c] && here == below[a][b][c + 1]) continue
            if (listOf(a, b, c).any { it == 0 || it == n - 1 }) return null
            found += Spot(place(a) + size / n, place(b) + size / n, place(c) + size / n)
        }
        if (found.size > 20) return listOf(
            Spot(found.minOf { it.x }, found.minOf { it.y }, found.minOf { it.z }), Spot(found.maxOf { it.x }, found.maxOf { it.y }, found.maxOf { it.z })
        )
    }
    return null
}
