package com.example.solver

import kotlin.math.*

const val DIVERGES = "The integral diverges: it has no finite value."
const val UNDEFINED = "The function is not defined on the whole interval."
const val UNSURE = "I could not find a reliable value for this integral."

class Total(val value: Double, val problem: String = "")

fun infinite(f: F, p: Double, side: Double): Boolean {
    val unit = side * max(1.0, abs(p))
    val near = abs(f(p + unit * 1e-7))
    val far = abs(f(p + unit * 1e-4))
    if (near.isInfinite()) return true
    return far > 0 && ln(near / far) / ln(1000.0) > 0.985
}

fun quadrature(f: F, p: Double, q: Double): Double? {
    fun safe(x: Double): Double {
        if (f(x).isFinite()) return f(x)
        val step = 1e-7 * max(1.0, abs(x))
        val near = (f(x - step) + f(x + step)) / 2
        return if (x - step > p && x + step < q && near.isFinite()) near else 0.0
    }
    fun pair(u: Double): Double {
        val s = PI / 2 * sinh(u)
        val near = (q - p) / (1 + exp(2 * s))
        val weight = (q - p) / 2 * PI / 2 * cosh(u) / cosh(s).pow(2)
        return weight * (safe(p + near) + safe(q - near))
    }
    var step = 1.0
    var sum = pair(0.0) / 2 + (1..6).sumOf { pair(it.toDouble()) }
    var before = sum
    repeat(10) { round ->
        step /= 2
        sum += (0 until (6 / step).toInt() step 2).sumOf { pair((it + 1) * step) }
        val now = sum * step
        val error = abs(now - before)
        if (round > 2 && error < 1e-12 * max(1.0, abs(now))) return now
        if (round == 9 && error < 1e-7 * max(1.0, abs(now))) return now
        before = now
    }
    return null
}

fun kinks(e: Node, range: Double, middle: Double): List<Double> = when (e) {
    is Op -> kinks(e.a, range, middle) + kinks(e.b, range, middle)
    is Call -> kinks(e.a, range, middle) +
        if (e.name == "abs") findRoots({ e.a(middle + it) }, range).map { it + middle } else listOf()
    else -> listOf()
}

fun area(f: Node, a: Double, b: Double): Total {
    var low = max(a, -60.0)
    var high = min(b, 60.0)
    if (a.isFinite()) { low = a; if (b.isInfinite()) high = max(60.0, a + 60) }
    if (b.isFinite()) { high = b; if (a.isInfinite()) low = min(-60.0, b - 60) }
    val holes = List(2000) { f(low + (it + 0.5) * (high - low) / 2000).isNaN() }
    if (holes.zipWithNext().any { it.first && it.second }) return Total(0.0, UNDEFINED)

    val middle = (low + high) / 2
    val half = (high - low) / 2
    val poles = findRoots({ 1 / f(middle + it) }, half).map { it + middle }
    val inside = (poles + kinks(f, half, middle)).filter { it > low + 1e-9 && it < high - 1e-9 }.distinct().sorted()
    val ends = listOf(low) + inside + high
    var total = 0.0

    fun add(g: F, p: Double, q: Double): String {
        if (infinite(g, p, 1.0) || infinite(g, q, -1.0)) return DIVERGES
        total += quadrature(g, p, q) ?: return UNSURE
        return ""
    }
    for ((p, q) in ends.zipWithNext()) add(f, p, q).let { if (it != "") return Total(0.0, it) }
    if (b.isInfinite()) add({ s -> f(high - 1 + 1 / s) / (s * s) }, 0.0, 1.0).let { if (it != "") return Total(0.0, it) }
    if (a.isInfinite()) add({ s -> f(low + 1 - 1 / s) / (s * s) }, 0.0, 1.0).let { if (it != "") return Total(0.0, it) }
    return Total(total)
}

fun exact(v: Double): String {
    val names = listOf(1.0 to "", PI to "pi", sqrt(PI) to "sqrt(pi)")
    for ((size, name) in names) {
        val (p, q) = fraction(v / size, 100) ?: continue
        return write(times(Num(p / q), if (name == "") one else Num(size, name)))
    }
    return ""
}

fun readEnd(text: String): Node? = when (val line = plainText(text)) {
    "inf", "+inf" -> Num(Double.POSITIVE_INFINITY, "∞")
    "-inf" -> Num(Double.NEGATIVE_INFINITY, "-∞")
    else -> readOrNull(line)?.takeIf { !hasX(it) && it(0.0).isFinite() }
}

fun solveIntegral(function: String, from: String, to: String): Answer {
    if (function.isBlank()) return Answer("Write f(x), then press Solve.")
    val f = readOrNull(function) ?: return Answer("I could not read f(x). Try x^2 or x*sin(x)")
    if (from.isBlank() != to.isBlank()) return Answer("Write both From and To, or leave both empty.")
    val used = linkedSetOf<String>()
    val answer = antiderivative(f, used)
    var text = if (answer == null) "I found no formula for ∫ f(x) dx"
    else "∫ f(x) dx = ${write(answer)} + C\nChecked: its derivative is f(x)"
    if (used.isNotEmpty()) text += "\nMethods: ${used.joinToString(", ")}"
    if (from.isBlank()) {
        if (answer != null) text += "\nBlue: f(x), orange: its integral"
        return Answer(text, f, second = answer)
    }

    val a = readEnd(from) ?: return Answer("I could not read From. Try 0, pi/2 or -inf")
    val b = readEnd(to) ?: return Answer("I could not read To. Try 3, pi/2 or inf")
    val low = min(a(0.0), b(0.0))
    val high = max(a(0.0), b(0.0))
    val turn = if (a(0.0) > b(0.0)) -1.0 else 1.0
    val total = if (low == high) Total(0.0) else area(f, low, high)
    text += "\n\nFrom ${write(a)} to ${write(b)}:\n" +
        if (total.problem != "") total.problem else value(answer, a, b, turn * total.value)

    val ends = listOf(low, high).filter { it.isFinite() }
    val middle = when {
        ends.size == 2 -> ends.average()
        low.isFinite() -> low + 4
        high.isFinite() -> high - 4
        else -> 0.0
    }
    val wide = if (ends.size == 2 && high > low) (high - low) * 0.75 else 5.0
    return Answer(text, f, middle = middle, half = wide, area = low to high)
}

fun value(answer: Node?, a: Node, b: Node, number: Double): String {
    if (answer != null && a(0.0).isFinite() && b(0.0).isFinite()) {
        val difference = answer(b(0.0)) - answer(a(0.0))
        if (abs(difference - number) < 1e-6 * max(1.0, abs(number))) {
            val formula = write(tidy(minus(putX(answer, b), putX(answer, a))))
            val short = if ('.' in formula || formula.length > 40) exact(difference) else formula
            return result(short, difference)
        }
    }
    return result(exact(number), number)
}

fun result(formula: String, number: Double, title: String = "∫ f(x) dx"): String {
    val digits = show(number)
    val sign = if (abs(digits.toDouble() - number) <= 1e-13 * abs(number)) "=" else "≈"
    return when (formula) {
        "" -> "$title ≈ $digits"
        digits -> "$title = $digits"
        else -> "$title = $formula $sign $digits"
    }
}
