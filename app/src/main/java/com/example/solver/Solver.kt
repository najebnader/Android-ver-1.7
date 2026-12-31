package com.example.solver

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.sqrt

fun show(v: Double, digits: Int = 8): String =
    BigDecimal(v).round(MathContext(digits)).stripTrailingZeros().toPlainString()

fun solveQuadratic(a: Double, b: Double, c: Double): String {
    val d = delta(a, b, c)
    val middle = -b / (2 * a)
    val part = sqrt(abs(d)) / abs(2 * a)
    val roots = when {
        d > 0 -> "x1 = ${show(middle - part)}\nx2 = ${show(middle + part)}"
        d < 0 -> "x1 = ${show(middle)} - ${show(part)}i\nx2 = ${show(middle)} + ${show(part)}i"
        else -> "x = ${show(middle)}"
    }
    return "Δ = ${show(d)}\n$roots"
}

fun readSide(side: String): DoubleArray {
    val k = doubleArrayOf(0.0, 0.0, 0.0)
    val terms = side.replace("*x", "x").replace("-", "+-").split("+")
    for (term in terms) {
        if (term == "") continue
        val power = if (term.endsWith("x^2")) 2 else if (term.endsWith("x")) 1 else 0
        val number = when (power) {
            2 -> term.dropLast(3)
            1 -> term.dropLast(1)
            else -> term
        }
        k[power] += when {
            power > 0 && number == "" -> 1.0
            power > 0 && number == "-" -> -1.0
            else -> number.toDouble()
        }
    }
    return k
}

fun delta(a: Double, b: Double, c: Double): Double {
    val d = b * b - 4 * a * c
    return if (abs(d) < 1e-12 * b * b) 0.0 else d
}

fun readEquation(text: String): DoubleArray? {
    val line = text.lowercase().replace(" ", "")
    val sides = line.split("=")
    if (sides.size != 2 || "" in sides) return null
    if (line.any { it !in "0123456789.x^+-*=" }) return null
    try {
        val left = readSide(sides[0])
        val right = readSide(sides[1])
        return DoubleArray(3) { left[it] - right[it] }
    } catch (e: NumberFormatException) {
        return null
    }
}

class Answer(
    val text: String,
    val f: F? = null,
    val roots: List<Double> = listOf(),
    val middle: Double = 0.0,
    val half: Double = 5.0,
    val second: F? = null,
    val area: Pair<Double, Double>? = null,
    val level: F? = null,
    val more: List<F> = listOf(),
    val field: ((Double, Double) -> Double)? = null,
    val curves: List<Curve> = listOf(),
    val dots: List<Pair<Double, Double>> = listOf(),
    val view: View? = null,
    val complex: Boolean = false,
    val scene: Scene? = null,
    val arrows: List<Arrow> = listOf(),
    val shades: List<Shade> = listOf(),
    val grids: List<Named> = listOf(),
    val marks: List<Mark> = listOf()
)

fun solve(text: String): Answer {
    val k = readEquation(text) ?: return solveHard(text)
    val (c, b, a) = k
    if (a == 0.0 && b == 0.0) return Answer(if (c == 0.0) "Every x is a solution" else "No solution")
    val f: F = { x -> a * x * x + b * x + c }
    val roots = realRoots(a, b, c)
    if (a == 0.0) return Answer("x = ${show(roots[0])}", f, roots, roots[0])
    val wide = sqrt(abs(delta(a, b, c))) / abs(a)
    return Answer(solveQuadratic(a, b, c), f, roots, -b / (2 * a), if (wide > 0) wide else 5.0)
}

fun realRoots(a: Double, b: Double, c: Double): List<Double> {
    if (a == 0.0) return listOf(-c / b)
    val d = delta(a, b, c)
    val middle = -b / (2 * a)
    val part = sqrt(abs(d)) / abs(2 * a)
    return when {
        d > 0 -> listOf(middle - part, middle + part)
        d < 0 -> listOf()
        else -> listOf(middle)
    }
}

fun solveHard(text: String, named: Map<String, Node> = mapOf()): Answer {
    val line = plainText(text)
    val sides = line.split("=")
    if (sides.size != 2) return Answer("Write one = sign, such as x^3 - 8 = 0")
    val left: F
    val right: F
    try {
        left = readFunction(sides[0], named = named)
        right = readFunction(sides[1], named = named)
    } catch (e: IllegalArgumentException) {
        return Answer("I could not read this. Try x^3 - 8 = 0 or sin(x) = 0.5")
    }
    val range = if (line.any { it in 'a'..'z' && it != 'x' }) 20.0 else 100.0

    val test = List(200) { -range + (it + 0.37) * range / 100 }.filter { (left(it) - right(it)).isFinite() }
    val same = test.count { left(it) != 0.0 && abs(left(it) - right(it)) <= 1e-13 * abs(left(it)) }
    if (same > 0 && same == test.size) return Answer("True for every x where both sides exist")
    val f: F = { x -> left(x) - right(x) }
    if (same > 10) return Answer("True for a whole range of x", f)

    val roots = findRoots(f, range)
    val where = "from ${show(-range)} to ${show(range)}"
    if (roots.isEmpty()) return Answer("I found no real solution $where", f)
    val near = roots.sortedBy { abs(it) }
    val title = if (roots.size > 6) "${roots.size} real solutions $where, the 6 nearest to 0:" else "Real solutions $where:"
    val list = near.take(6).sorted().map { "\nx = ${show(it)}" }.joinToString("")
    val three = near.take(3)
    val wide = three.max() - three.min()
    return Answer(title + list, f, roots, (three.max() + three.min()) / 2, if (wide > 0) wide else 5.0)
}
