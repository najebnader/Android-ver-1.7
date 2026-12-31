package com.example.solver

import kotlin.math.*

class Bars(val matrix: Matrix)
class Line(vararg val parts: Any) {
    override fun toString() = parts.joinToString(" ") { if (it is Bars) "|${it.matrix}|" else it.toString() }
}
class MatrixAnswer(val lines: List<Line>, val drawing: Answer = Answer(""))

val withTwo = listOf("A + B", "A − B", "A × B", "A ÷ B")
val withOne = listOf("det A", "A⁻¹", "Aᵀ", "A²", "Rank", "λ", "Type")

fun small(n: Int) = "₀₁₂₃₄"[n]
fun held(v: Ratio) = if (v.sign < 0) "($v)" else "$v"
fun gives(v: Ratio) = if (readRatio("$v") == v) "= $v" else "≈ $v"
fun count(n: Int, word: String) = if (n == 1) "1 $word" else "$n ${word}s"
fun say(vararg text: String) = MatrixAnswer(text.map { Line(it) })

fun solveMatrix(op: String, a: Matrix, b: Matrix): MatrixAnswer {
    val answer = when (op) {
        "A + B" -> addMatrices(a, b, "+") { x, y -> x + y }
        "A − B" -> addMatrices(a, b, "-") { x, y -> x - y }
        "A × B" -> multiplyMatrices(a, b)
        "A ÷ B" -> divideMatrices(a, b)
        "Aᵀ" -> transpose(a)
        "Rank" -> rankOf(a)
        "Type" -> typeOf(a)
        else -> {
            if (!a.isSquare) return say("A is ${a.size}. This needs a square matrix, with as many rows as columns, such as 2 × 2 or 3 × 3.")
            when (op) {
                "det A" -> determinant(a)
                "A⁻¹" -> inverse(a)
                "A²" -> squareOf(a)
                else -> eigenvalues(a)
            }
        }
    }
    val rounded = answer.lines.flatMap { it.parts.toList() }.any { p -> p is Matrix && !p.all { _, _, v -> readRatio(v.toString()) == v } }
    return if (rounded) MatrixAnswer(answer.lines + Line("Long numbers are rounded to 6 digits."), answer.drawing) else answer
}

fun entries(c: Matrix, make: (Int, Int) -> String): List<Line> {
    val places = (0 until c.high).flatMap { r -> (0 until c.wide).map { r to it } }
    val lines = places.take(9).map { (r, k) -> Line("c${small(r + 1)}${small(k + 1)} = ${make(r, k)} ${gives(c[r, k])}") }
    return if (places.size > 9) lines + Line("The other numbers in the same way.") else lines
}

fun addMatrices(a: Matrix, b: Matrix, sign: String, work: (Matrix, Matrix) -> Matrix): MatrixAnswer {
    val word = if (sign == "+") "add" else "subtract"
    if (a.high != b.high || a.wide != b.wide) return say("To $word, A and B need the same size.", "A is ${a.size}, and B is ${b.size}. Change one of the two sizes.")
    val c = work(a, b)
    val rule = if (sign == "+") "Add the two numbers in the same place:" else "Subtract the two numbers in the same place:"
    return MatrixAnswer(
        listOf(Line(a, sign, b, "=", c), Line(), Line(rule)) + entries(c) { r, k -> "${a[r, k]} $sign ${held(b[r, k])}" } + legend("A $sign B"),
        drawMatrices(listOf(Named("A", a, 1), Named("B", b, 2), Named("A $sign B", c, 0)))
    )
}

fun legend(result: String) = listOf(Line(), Line("Blue: A, orange: B, red: $result"))

fun product(a: Matrix, b: Matrix, c: Matrix) = listOf(Line("Row of the first, times column of the second: multiply the pairs and add:")) +
    entries(c) { r, k -> (0 until a.wide).joinToString(" + ") { "${held(a[r, it])}·${held(b[it, k])}" } }

fun multiplyMatrices(a: Matrix, b: Matrix): MatrixAnswer {
    val number = if (b.high == 1 && b.wide == 1) b[0, 0] else if (a.high == 1 && a.wide == 1) a[0, 0] else null
    if (number != null) {
        val (m, name) = if (b.high == 1 && b.wide == 1) a to "A" else b to "B"
        val c = m * number
        return MatrixAnswer(
            listOf(Line(a, "×", b, "=", c), Line(), Line("One of the two is a single number, so multiply every number of $name by it:")) + entries(c) { r, k -> "${held(m[r, k])}·${held(number)}" } + Line() + Line("Blue: $name, red: A × B"),
            drawMatrices(listOf(Named(name, m, 1), Named("A × B", c, 0)))
        )
    }
    if (a.wide != b.high) return say(
        "To multiply, the columns of A must be as many as the rows of B.",
        "A is ${a.size}: it has ${count(a.wide, "column")}. B is ${b.size}: it has ${count(b.high, "row")}.",
        "Change one of the two sizes."
    )
    val c = a * b
    val lines = mutableListOf(Line(a, "×", b, "=", c), Line(), Line("Size: (${a.size}) × (${b.size}) gives ${c.size}"))
    lines += product(a, b, c)
    if (a.isSquare && b.isSquare && a.high > 1) {
        val back = b * a
        lines += listOf(Line(), Line("The other order: B × A =", back), Line(if (back == c) "Here both orders give the same." else "So the order matters: A × B is not B × A."))
        lines += Line("det A · det B = ${held(a.det)}·${held(b.det)} ${gives(c.det)} = det (A × B)")
    }
    return MatrixAnswer(lines + legend("A × B"), drawMatrices(listOf(Named("A", a, 1), Named("B", b, 2), Named("A × B", c, 0))))
}

fun divideMatrices(a: Matrix, b: Matrix): MatrixAnswer {
    if (b.high == 1 && b.wide == 1) {
        val k = b[0, 0]
        if (k.isZero) return say("B is 0, and nothing can be divided by 0.")
        val c = a * (ratio(1) / k)
        return MatrixAnswer(
            listOf(Line(a, "÷", b, "=", c), Line(), Line("B is a single number, so divide every number of A by it:")) + entries(c) { r, n -> "${a[r, n]} ÷ ${held(k)}" } + Line() + Line("Blue: A, red: A ÷ B"),
            drawMatrices(listOf(Named("A", a, 1), Named("A ÷ B", c, 0)))
        )
    }
    if (!b.isSquare) return say("To divide by B, B must be square, with as many rows as columns.", "B is ${b.size}. Change its size.")
    if (a.wide != b.high) return say("To divide by B, the columns of A must be as many as the rows of B.", "A has ${count(a.wide, "column")}, and B has ${count(b.high, "row")}. Change one of the two sizes.")
    val rule = Line("Matrices have no direct division. A ÷ B means A × B⁻¹, where B⁻¹ is the inverse of B.")
    if (b.det.isZero) return MatrixAnswer(
        listOf(Line("A ÷ B does not exist."), Line(), rule, Line("det B =", Bars(b), "= 0, so B has no inverse, the same way that a number cannot be divided by 0."), Line(), Line("Orange: B is flat")),
        drawMatrices(listOf(Named("B", b, 2)))
    )
    val back = b.inverse
    val c = a * back
    return MatrixAnswer(
        listOf(Line(a, "÷", b, "=", c), Line(), rule, Line("1. det B =", Bars(b), gives(b.det)), Line("2. B⁻¹ =", back), Line("3. A × B⁻¹ =", a, "×", back, "=", c)) +
            product(a, back, c) + Line() + Line("Check: (A ÷ B) × B =", c * b, "= A") + legend("A ÷ B"),
        drawMatrices(listOf(Named("A", a, 1), Named("B", b, 2), Named("A ÷ B", c, 0)))
    )
}

fun determinant(a: Matrix): MatrixAnswer {
    val lines = mutableListOf(Line("det A =", Bars(a), gives(a.det)), Line())
    if (a.high == 1) lines += Line("The determinant of one number is the number itself.")
    if (a.high == 2) {
        lines += Line("Main diagonal minus the other diagonal, a·d - b·c:")
        lines += Line("${held(a[0, 0])}·${held(a[1, 1])} - ${held(a[0, 1])}·${held(a[1, 0])} = ${a[0, 0] * a[1, 1]} - ${held(a[0, 1] * a[1, 0])} ${gives(a.det)}")
    }
    if (a.high > 2) {
        lines += Line("Go along row 1. Cover the row and the column of each number, and take the determinant of the rest. The signs are +, -, +, …")
        lines += Line(*(0 until a.wide).flatMap { listOf((if (it == 0) "" else if (it % 2 == 0) "+ " else "- ") + held(a[0, it]) + " ·", Bars(a.without(0, it))) }.toTypedArray())
        lines += Line("= " + (0 until a.wide).joinToString("") { (if (it == 0) "" else if (it % 2 == 0) " + " else " - ") + held(a[0, it]) + "·" + held(a.without(0, it).det) } + " " + gives(a.det))
    }
    lines += Line()
    val size = if (a.det.sign < 0) -a.det else a.det
    if (a.high == 2) lines += Line("The blue area is $size times the grey square." + if (a.det.sign < 0) " The minus sign means that the two arrows changed sides." else "")
    if (a.high == 3) lines += Line("The volume of the blue box is $size times a box with the sides 1, 1, 1.")
    lines += Line(if (a.det.isZero) "det A = 0, so A has no inverse." else "det A is not 0, so A has an inverse.")
    return MatrixAnswer(lines, drawMatrices(listOf(Named("A", a, 1))))
}

fun inverse(a: Matrix): MatrixAnswer {
    if (a.det.isZero) return MatrixAnswer(
        listOf(Line("A has no inverse."), Line(), Line("det A =", Bars(a), "= 0, and the inverse needs 1 ÷ det A."), Line(), Line("Blue: A is flat")),
        drawMatrices(listOf(Named("A", a, 1)))
    )
    val c = a.inverse
    val lines = mutableListOf(Line("A⁻¹ =", c), Line(), Line("1. det A =", Bars(a), gives(a.det)))
    if (a.high == 2) {
        lines += Line("2. Swap the two numbers of the main diagonal, and change the sign of the other two:", a.cofactors.turned)
    } else if (a.high > 2) {
        lines += Line("2. Cover the row and the column of each number, take the determinant of the rest, and change every second sign:", a.cofactors)
        lines += Line("Turn the rows into columns:", a.cofactors.turned)
    }
    lines += Line("${if (a.high == 1) 2 else 3}. Divide ${if (a.high == 1) "1" else "every number"} by det A = ${a.det}:", c)
    lines += listOf(Line(), Line("Check: A × A⁻¹ =", a * c), Line(), Line("Blue: A, red: A⁻¹"))
    return MatrixAnswer(lines, drawMatrices(listOf(Named("A", a, 1), Named("A⁻¹", c, 0))))
}

fun transpose(a: Matrix): MatrixAnswer {
    val c = a.turned
    val lines = mutableListOf(Line("Aᵀ =", c), Line(), Line("Row 1 of A becomes column 1, row 2 becomes column 2, and so on."), Line("Size: ${a.size} becomes ${c.size}"))
    if (a == c) lines += Line("Aᵀ = A, so A is symmetric.")
    if (a.isSquare && a.high > 1) lines += Line("The determinant stays the same: ${a.det}")
    return MatrixAnswer(lines + Line() + colours, Answer("", grids = listOf(Named("A", a, 1), Named("Aᵀ", c, 0))))
}

val colours = Line("Blue: positive, orange: negative, white: 0. A stronger colour is a larger number.")

fun squareOf(a: Matrix): MatrixAnswer {
    val c = a * a
    return MatrixAnswer(
        listOf(Line("A² =", a, "×", a, "=", c), Line()) + product(a, a, c) + Line("Not the same as the square of every number.") + Line() + Line("Blue: A, red: A²"),
        drawMatrices(listOf(Named("A", a, 1), Named("A²", c, 0)))
    )
}

fun rankOf(a: Matrix): MatrixAnswer {
    val rows = a.rows.toMutableList()
    val steps = mutableListOf<Line>()
    var done = 0
    for (c in 0 until a.wide) {
        val k = (done until a.high).firstOrNull { !rows[it][c].isZero } ?: continue
        if (k != done) {
            rows[done] = rows[k].also { rows[k] = rows[done] }
            steps += Line("Swap R${small(done + 1)} and R${small(k + 1)}:", Matrix(rows.toList()))
        }
        for (r in done + 1 until a.high) {
            val size = rows[r][c] / rows[done][c]
            if (size.isZero) continue
            rows[r] = rows[r].zip(rows[done]) { x, y -> x - y * size }
            val sign = if (size.sign < 0) "+" else "-"
            val plain = if (size.sign < 0) -size else size
            steps += Line("R${small(r + 1)} $sign ${if (plain == ratio(1)) "" else "$plain·"}R${small(done + 1)}:", Matrix(rows.toList()))
        }
        done++
    }
    val lines = mutableListOf(Line("Rank of A = $done"), Line(), Line("Make zeros under the first number of each row, one row at a time:"), Line(a))
    lines += steps
    lines += Line(if (done == 0) "Every row is 0." else if (done == 1) "1 row is left that is not all 0, so the rank is 1." else "$done rows are left that are not all 0, so the rank is $done.")
    if (a.isSquare) lines += Line(if (done == a.high) "The rank is full, so A has an inverse." else "The rank is less than ${a.high}, so det A = 0 and A has no inverse.")
    return MatrixAnswer(lines + Line() + colours, Answer("", grids = listOf(Named("A", a, 1), Named("At the end", Matrix(rows.toList()), 0))))
}

fun typeOf(a: Matrix): MatrixAnswer {
    val all = kinds.filter { it.fits(a) }
    val lines = mutableListOf(Line("${all[0].name} matrix:", a), Line(all[0].meaning.replaceFirstChar { it.uppercase() } + "."), Line("Size: ${a.size}"))
    if (all.size > 1) {
        lines += listOf(Line(), Line("It is also:"))
        for (k in all.drop(1)) lines += Line("•  ${k.name}: ${k.meaning}")
    }
    return MatrixAnswer(lines + Line() + colours, Answer("", grids = listOf(Named("A", a, 1))))
}

fun polynomialOf(a: Matrix): List<Ratio> {
    val n = a.high
    val k = MutableList(n + 1) { ratio(1) }
    var m = identity(n)
    for (step in 1..n) {
        val next = a * m
        k[n - step] = (0 until n).fold(ratio(0)) { sum, i -> sum + next[i, i] } / ratio(-step)
        m = next + identity(n) * k[n - step]
    }
    return k
}

fun eigenvalues(a: Matrix): MatrixAnswer {
    val k = polynomialOf(a)
    val left = write(formula(k.map { it.value }.toDoubleArray())).replace('x', 'λ')
    val top = k.map { real(it.value) }
    val solved = solvePolynomial(top, listOf(real(1.0)), "λ").text.replace("solution", "eigenvalue").split("\n\n")
    val lines = solved[0].split("\n").map { Line(it) }.toMutableList()
    val found = rootsOf(top).map { it.first }.sortedWith(compareBy({ round(it.size * 1e6) }, { it.turn }))
    val real = found.filter { it.im == 0.0 }.map { it.re }
    val vectors = real.map { it to stillLines(a, it) }

    lines += listOf(Line(), Line("An eigenvalue λ and its arrow v fit A·v = λ·v: A makes v longer or shorter, but does not turn it."))
    for ((v, list) in vectors) lines += Line("λ = ${show(v, 6)}:  v = " + list.joinToString("  and  ") { p -> p.joinToString(", ", "(", ")") { show(it, 6) } })
    if (found.any { it.im != 0.0 }) lines += Line(if (real.isEmpty()) "No eigenvalue is real, so A turns every arrow." else "The eigenvalues with i have no arrow in the drawing.")
    lines += listOf(Line(), Line("Steps: det (λI - A) = 0"), Line("$left = 0"))
    if (solved.size > 1) lines += solved[1].split("\n").drop(1).map { Line(it) }
    lines += listOf(Line(), Line("Blue: A" + if (real.isEmpty()) "" else ", red: the arrows v"))
    return MatrixAnswer(lines, drawMatrices(listOf(Named("A", a, 1)), vectors.flatMap { (v, list) -> list.map { it to "λ = ${show(v, 4)}" } }))
}

fun stillLines(a: Matrix, value: Double): List<List<Double>> {
    val n = a.high
    val m = Array(n) { r -> DoubleArray(n) { c -> a[r, c].value - if (r == c) value else 0.0 } }
    val size = 1e-7 * max(abs(value), a.rows.flatten().maxOf { abs(it.value) })
    val columns = mutableListOf<Int>()
    for (c in 0 until n) {
        val r = columns.size
        val k = (r until n).maxByOrNull { abs(m[it][c]) } ?: break
        if (abs(m[k][c]) <= size) continue
        m[r] = m[k].also { m[k] = m[r] }
        val first = m[r][c]
        for (i in 0 until n) m[r][i] /= first
        for (j in 0 until n) if (j != r) {
            val times = m[j][c]
            for (i in 0 until n) m[j][i] -= times * m[r][i]
        }
        columns += c
    }
    return (0 until n).filter { it !in columns }.map { free ->
        neatArrow(List(n) { c -> if (c == free) 1.0 else if (c in columns) -m[columns.indexOf(c)][free] else 0.0 })
    }
}

fun neatArrow(v: List<Double>): List<Double> {
    for (times in 1..60) {
        val next = v.map { it * times }
        if (next.all { abs(it - round(it)) < 1e-8 * times }) {
            val sign = if (next.first { abs(it) > 1e-8 } < 0) -1 else 1
            return next.map { round(it) * sign + 0.0 }
        }
    }
    return v
}
