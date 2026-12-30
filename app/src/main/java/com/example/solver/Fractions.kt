package com.example.solver

import kotlin.math.*

fun clean(k: DoubleArray): DoubleArray {
    val size = k.maxOf { abs(it) }
    return k.copyOf(maxOf(1, k.indexOfLast { abs(it) > 1e-10 * size } + 1))
}

fun multiply(a: DoubleArray, b: DoubleArray): DoubleArray {
    val all = DoubleArray(a.size + b.size - 1)
    for (i in a.indices) for (j in b.indices) all[i + j] += a[i] * b[j]
    return all
}

fun divide(a: DoubleArray, b: DoubleArray): Pair<DoubleArray, DoubleArray> {
    val rest = a.copyOf()
    val result = DoubleArray(maxOf(1, a.size - b.size + 1))
    for (i in a.size - b.size downTo 0) {
        result[i] = rest[i + b.size - 1] / b.last()
        for (j in b.indices) rest[i + j] -= result[i] * b[j]
    }
    return result to clean(rest.copyOf(maxOf(1, minOf(a.size, b.size - 1))))
}

fun poly(e: Node): DoubleArray? = when {
    !hasX(e) -> doubleArrayOf(e(0.0))
    e is X -> doubleArrayOf(0.0, 1.0)
    e is Op && e.sign == '+' -> {
        val a = poly(e.a)
        val b = poly(e.b)
        if (a == null || b == null) null
        else clean(DoubleArray(maxOf(a.size, b.size)) { a.getOrElse(it) { 0.0 } + b.getOrElse(it) { 0.0 } })
    }
    e is Op && e.sign == '*' -> poly(e.a)?.let { a -> poly(e.b)?.let { b -> multiply(a, b) } }
    e is Op && e.sign == '^' && plain(e.b) && whole(number(e.b)) && number(e.b) in 1.0..12.0 ->
        poly(e.a)?.let { a -> (1..number(e.b).toInt()).fold(doubleArrayOf(1.0)) { all, _ -> multiply(all, a) } }
    else -> null
}

fun common(a: DoubleArray, b: DoubleArray): DoubleArray {
    var p = a
    var q = b
    while (q.size > 1 || q[0] != 0.0) {
        if (q.size == 1) return doubleArrayOf(1.0)
        val rest = divide(p, q).second
        val small = rest.all { abs(it) < 1e-9 * p.maxOf { v -> abs(v) } }
        p = q.map { it / q.last() }.toDoubleArray()
        q = if (small) doubleArrayOf(0.0) else rest
    }
    return p
}

fun fractionOf(e: Node): Pair<DoubleArray, DoubleArray>? {
    if (!hasX(e)) return if (e(0.0).isFinite()) doubleArrayOf(e(0.0)) to doubleArrayOf(1.0) else null
    if (e is X) return doubleArrayOf(0.0, 1.0) to doubleArrayOf(1.0)
    if (e !is Op) return null
    val (a, b) = fractionOf(e.a) ?: return null
    if (e.sign == '^') {
        if (!plain(e.b) || !whole(number(e.b)) || abs(number(e.b)) > 8) return null
        val n = number(e.b).toInt()
        fun up(k: DoubleArray) = (1..abs(n)).fold(doubleArrayOf(1.0)) { all, _ -> multiply(all, k) }
        return if (n >= 0) up(a) to up(b) else up(b) to up(a)
    }
    val (c, d) = fractionOf(e.b) ?: return null
    if (e.sign == '*') return multiply(a, c) to multiply(b, d)
    if (e.sign == '/') return multiply(a, d) to multiply(b, c)
    val p = multiply(a, d)
    val q = multiply(c, b)
    val turn = if (e.sign == '-') -1 else 1
    return DoubleArray(maxOf(p.size, q.size)) { p.getOrElse(it) { 0.0 } + turn * q.getOrElse(it) { 0.0 } } to multiply(b, d)
}

fun reduce(e: Node): Node {
    if (hasLetter(e)) return e
    val (up, down) = fractionOf(e) ?: return e
    val top = clean(up)
    val bottom = clean(down)
    if (top.all { it == 0.0 }) return zero
    val same = common(top, bottom)
    return tidy(over(formula(divide(top, same).first), formula(divide(bottom, same).first)))
}

fun formula(k: DoubleArray): Node = k.indices.reversed().fold(zero as Node) { all, i ->
    plus(all, times(Num(k[i]), power(X, Num(i.toDouble()))))
}

fun at(k: DoubleArray, x: Double) = k.foldRight(0.0) { c, all -> all * x + c }

fun quadratics(k: DoubleArray): List<DoubleArray>? {
    val n = k.size - 1
    val re = DoubleArray(n) { 0.9.pow(it) * cos(0.4 + 2.0 * it) * 2 }
    val im = DoubleArray(n) { 0.9.pow(it) * sin(0.4 + 2.0 * it) * 2 }
    repeat(500) {
        for (i in 0 until n) {
            var a = k[n]
            var b = 0.0
            for (c in n - 1 downTo 0) {
                val next = a * re[i] - b * im[i] + k[c]
                b = a * im[i] + b * re[i]
                a = next
            }
            var p = k[n]
            var q = 0.0
            for (j in 0 until n) if (j != i) {
                val next = p * (re[i] - re[j]) - q * (im[i] - im[j])
                q = p * (im[i] - im[j]) + q * (re[i] - re[j])
                p = next
            }
            val size = p * p + q * q
            re[i] -= (a * p + b * q) / size
            im[i] -= (b * p - a * q) / size
        }
    }
    fun nice(v: Double) = if (abs(round(v * 60) / 60 - v) < 1e-5) round(v * 60) / 60 else v
    val list = (0 until n).filter { im[it] > 0 }.map { doubleArrayOf(nice(re[it] * re[it] + im[it] * im[it]), nice(-2 * re[it]), 1.0) }
    val back = list.fold(doubleArrayOf(k[n])) { all, q -> multiply(all, q) }
    if (back.size != k.size || k.indices.any { abs(back[it] - k[it]) > 1e-8 * k.maxOf { v -> abs(v) } }) return null
    return list
}

fun pieces(k: DoubleArray): List<DoubleArray>? {
    val list = mutableListOf<DoubleArray>()
    var rest = k
    val range = 1 + k.maxOf { abs(it / k.last()) }
    for (r in findRoots({ at(k, it) }, minOf(range, 1000.0))) {
        while (rest.size > 1) {
            val (next, left) = divide(rest, doubleArrayOf(-r, 1.0))
            if (abs(left[0]) > 1e-9 * rest.maxOf { abs(it) } * maxOf(1.0, abs(r)).pow(rest.size - 1)) break
            list += doubleArrayOf(-r, 1.0)
            rest = next
        }
    }
    if (rest.size == 1) return list
    if (rest.size % 2 == 0) return null
    return list + (quadratics(rest) ?: return null)
}

fun fractions(list: List<Pair<Node, Double>>): Node? {
    if (list.any { !whole(it.second) || poly(it.first) == null }) return null
    val (up, down) = list.partition { it.second > 0 }
    var top = doubleArrayOf(1.0)
    for ((base, n) in up) top = multiply(top, poly(power(base, Num(n))) ?: return null)
    val parts = mutableListOf<DoubleArray>()
    var bottom = doubleArrayOf(1.0)
    for ((base, n) in down) {
        val k = poly(base)!!
        val some = pieces(k) ?: return null
        repeat(-n.toInt()) {
            parts += some
            bottom = multiply(bottom, k)
        }
    }
    val (whole, rest) = divide(top, bottom)
    var all: Node = zero
    for (i in whole.indices) all = plus(all, times(Num(whole[i] / (i + 1)), power(X, Num(i + 1.0))))
    if (parts.isEmpty()) return all

    class Unknown(val piece: DoubleArray, val n: Int, val up: DoubleArray)
    val unknowns = mutableListOf<Unknown>()
    for (same in parts.groupBy { p -> p.joinToString { show(it, 7) } }.values) {
        for (n in 1..same.size) {
            unknowns += Unknown(same[0], n, doubleArrayOf(1.0))
            if (same[0].size == 3) unknowns += Unknown(same[0], n, doubleArrayOf(0.0, 1.0))
        }
    }
    val columns = unknowns.map { u ->
        val others = (1..u.n).fold(bottom) { left, _ -> divide(left, u.piece).first }
        multiply(others, u.up)
    }
    val rows = MutableList(unknowns.size) { i ->
        DoubleArray(unknowns.size + 1) { j -> (if (j < columns.size) columns[j] else rest).getOrElse(i) { 0.0 } }
    }
    val values = eliminate(rows)
    for (n in unknowns.map { it.n }.distinct()) {
        for (group in unknowns.indices.filter { unknowns[it].n == n }.groupBy { unknowns[it].piece }.values) {
            val piece = unknowns[group[0]].piece
            val c = values[group[0]] ?: return null
            val part = if (piece.size == 2) overLinear(piece, n, c)
            else overQuadratic(piece, n, values[group[1]] ?: return null, c)
            all = plus(all, part)
        }
    }
    return all
}

fun overLinear(piece: DoubleArray, n: Int, c: Double): Node {
    val u = formula(piece)
    if (abs(c) < 1e-10) return zero
    if (n == 1) return times(Num(c), Call("ln", Call("abs", u)))
    return times(Num(c / (1 - n)), power(u, Num(1.0 - n)))
}

fun overQuadratic(piece: DoubleArray, n: Int, b: Double, c: Double): Node {
    val u = formula(piece)
    val p = piece[1]
    val d = 4 * piece[0] - p * p
    val top = formula(clean(doubleArrayOf(p, 2.0)))
    val part = when {
        abs(b) < 1e-10 -> zero
        n == 1 -> times(Num(b / 2), Call("ln", u))
        else -> times(Num(b / 2 / (1 - n)), power(u, Num(1.0 - n)))
    }
    fun flat(m: Int): Node =
        if (m == 1) times(Num(2 / sqrt(d)), Call("atan", tidy(times(Num(1 / sqrt(d)), top))))
        else plus(
            times(Num(1 / ((m - 1) * d)), times(top, power(u, Num(1.0 - m)))),
            times(Num(2.0 * (2 * m - 3) / ((m - 1) * d)), flat(m - 1))
        )
    val rest = c - b * p / 2
    return if (abs(rest) < 1e-10) part else plus(part, times(Num(rest), flat(n)))
}
