package com.example.solver

import kotlin.math.*

class Pin(val x: Ratio, val y: Ratio) {
    val at get() = x.value to y.value
    override fun toString() = "($x, $y)"
}

class Grip(val at: Point, val change: (Point) -> Map<String, Double>)
class Solved(val lines: List<Line>, val marks: List<Mark> = listOf(), val grips: List<Grip> = listOf()) {
    val drawing by lazy { drawMarks(marks, grips) }
}
class Law(val formula: String, val boxes: List<List<String>>, val example: String, val solve: (List<Ratio>) -> Solved) {
    val names = boxes.flatten()
}

val twoPoints = listOf(listOf("x₁", "y₁", "x₂", "y₂"))

val laws = mapOf(
    "Distance" to Law("d = √((x₂ - x₁)² + (y₂ - y₁)²)", twoPoints, "1 2 5 5") { distance(it) },
    "Section formula" to Law("(x, y) = ((m·x₂ + n·x₁) ÷ (m + n),  (m·y₂ + n·y₁) ÷ (m + n))", twoPoints + listOf(listOf("m", "n")), "1 1 7 4 2 1") { section(it) },
    "Midpoint" to Law("(x, y) = ((x₁ + x₂) ÷ 2,  (y₁ + y₂) ÷ 2)", twoPoints, "1 1 7 5") { midpoint(it) },
    "Slope of a line" to Law("m = (y₂ - y₁) ÷ (x₂ - x₁)", twoPoints, "1 1 5 4") { slope(it) },
    "Equation of a line" to Law("y = mx + c", listOf(listOf("m", "c")), "2 1") { straight(it) },
    "Point-slope form" to Law("y - y₁ = m(x - x₁)", listOf(listOf("x₁", "y₁", "m")), "1 2 3") { pointSlope(it) },
    "Angle between two lines" to Law("tan θ = |(m₁ - m₂) ÷ (1 + m₁·m₂)|", listOf(listOf("m₁", "m₂")), "3 1/2") { between(it) },
    "Parallel and perpendicular" to Law("Parallel: m₁ = m₂\nPerpendicular: m₁·m₂ = -1", listOf(listOf("m₁", "c₁", "m₂", "c₂")), "2 1 2 -3") { compare(it) },
    "Distance of a point from a line" to Law("d = |A·x₁ + B·y₁ + C| ÷ √(A² + B²)\nfor the line Ax + By + C = 0", listOf(listOf("x₁", "y₁"), listOf("A", "B", "C")), "5 5 3 4 -10") { fromLine(it) },
    "Area of a triangle" to Law("Area = ½·|x₁(y₂ - y₃) + x₂(y₃ - y₁) + x₃(y₁ - y₂)|", twoPoints + listOf(listOf("x₃", "y₃")), "1 1 5 2 3 6") { triangle(it) }
)

fun solveLaw(name: String, typed: Map<String, String>): Solved {
    val law = laws.getValue(name)
    val numbers = law.names.map { box ->
        val text = typed[box] ?: ""
        if (text == "") return Solved(listOf(Line("Write a number for $box, then press Solve.")))
        readRatio(text) ?: return Solved(listOf(Line("I could not read $box = \"$text\". Try 3, -2, 0.5 or 1/2")))
    }
    return law.solve(numbers)
}

val Ratio.size get() = if (sign < 0) -this else this
fun under(v: Ratio) = if ('/' in "$v") "√($v)" else "√$v"
fun rooted(name: String, v: Double) = exactly(name, v).replace(Regex("sqrt\\((\\d+)\\)"), "√$1").replace(Regex("(= √\\d+) \\1(?= |$)"), "$1")
fun lines(vararg text: String) = text.map { if (it == "") Line() else Line(it) }
fun grip(p: Pin, x: String, y: String) = Grip(p.at) { (a, b) -> mapOf(x to a, y to b) }
fun degrees(v: Double) = show(v * 180 / PI).let { if (abs(it.toDouble() - v * 180 / PI) < 1e-9) "= $it°" else "≈ $it°" }

fun term(k: Ratio, letter: String): String = when {
    k == ratio(1) -> letter
    k == ratio(-1) -> "-$letter"
    '/' in "$k" -> "${if (k.top == 1.toBigInteger()) "" else if (k.top == (-1).toBigInteger()) "-" else k.top}$letter/${k.bottom}"
    else -> "$k$letter"
}

fun sum(vararg terms: Pair<Ratio, String>): String {
    val kept = terms.filter { !it.first.isZero }
    if (kept.isEmpty()) return "0"
    fun one(k: Ratio, letter: String) = if (letter == "") "$k" else term(k, letter)
    return kept.drop(1).fold(one(kept[0].first, kept[0].second)) { all, (k, letter) -> all + (if (k.sign < 0) " - " else " + ") + one(k.size, letter) }
}

fun lineOf(m: Ratio, c: Ratio) = "y = " + sum(m to "x", c to "")
fun less(letter: String, v: Ratio) = sum(ratio(1) to letter, -v to "")

fun steps(p: Pin, q: Pin, names: Boolean): List<Mark> {
    val corner = q.x.value to p.y.value
    val (dx, dy) = q.x - p.x to q.y - p.y
    if (dx.isZero || dy.isZero) return listOf()
    return listOf(
        Side(p.at, corner, 2, if (names) "x₂ - x₁ = $dx" else "${dx.size}", true),
        Side(corner, q.at, 2, if (names) "y₂ - y₁ = $dy" else "${dy.size}", true),
        Corner(corner, p.at, q.at)
    )
}

fun distance(v: List<Ratio>): Solved {
    val (p, q) = Pin(v[0], v[1]) to Pin(v[2], v[3])
    val (dx, dy) = q.x - p.x to q.y - p.y
    val square = dx * dx + dy * dy
    val d = sqrt(square.value)
    val last = when {
        square.isZero -> "The two points are the same, so the distance is 0."
        dx.isZero || dy.isZero -> "The points are on one ${if (dx.isZero) "vertical" else "flat"} line, so this is only a subtraction."
        else -> "The dashed sides and d make a right triangle, so this is the rule of Pythagoras."
    }
    return Solved(
        lines(
            rooted("d", d), "", "Steps:",
            "x₂ - x₁ = ${q.x} - ${held(p.x)} ${gives(dx)}",
            "y₂ - y₁ = ${q.y} - ${held(p.y)} ${gives(dy)}",
            "d² = ${held(dx)}² + ${held(dy)}² ${gives(square)}",
            rooted("d = ${under(square)}", d), last
        ),
        listOf(Side(p.at, q.at, 1, "d")) + steps(p, q, false) + Dot(p.at, 1, "$p") + Dot(q.at, 1, "$q"),
        listOf(grip(p, "x₁", "y₁"), grip(q, "x₂", "y₂"))
    )
}

fun section(v: List<Ratio>): Solved {
    val (p, q) = Pin(v[0], v[1]) to Pin(v[2], v[3])
    val (m, n) = v[4] to v[5]
    val grips = listOf(grip(p, "x₁", "y₁"), grip(q, "x₂", "y₂"))
    val ends = listOf(Dot(p.at, 1, "$p"), Dot(q.at, 1, "$q"))
    val all = m + n
    if (all.isZero) return Solved(lines("There is no such point.", "", "m + n = 0, and nothing can be divided by 0. Change m or n."), ends + Side(p.at, q.at, 1), grips)
    fun part(a: Ratio, b: Ratio) = (m * b + n * a) / all
    val found = Pin(part(p.x, q.x), part(p.y, q.y))
    fun step(letter: String, a: Ratio, b: Ratio) =
        "$letter = (m·$letter₂ + n·$letter₁) ÷ (m + n) = (${held(m)}·${held(b)} + ${held(n)}·${held(a)}) ÷ ${held(all)} ${gives(part(a, b))}"
    val place = if (m.sign * n.sign < 0) "m and n have different signs, so P is on the same line but outside the two points." else "P is between the two points."
    return Solved(
        lines("P = $found", "", "Steps:", step("x", p.x, q.x), step("y", p.y, q.y), place, "Its distances from the two points have the ratio ${m.size} : ${n.size}"),
        listOf(Side(p.at, found.at, 2, "m"), Side(found.at, q.at, 3, "n")) + ends + Dot(found.at, 0, "P $found"), grips
    )
}

fun midpoint(v: List<Ratio>): Solved {
    val (p, q) = Pin(v[0], v[1]) to Pin(v[2], v[3])
    val two = ratio(2)
    val m = Pin((p.x + q.x) / two, (p.y + q.y) / two)
    val half = hypot((q.x - p.x).value, (q.y - p.y).value) / 2
    return Solved(
        lines(
            "Midpoint = $m", "", "Steps:",
            "x = (x₁ + x₂) ÷ 2 = (${p.x} + ${held(q.x)}) ÷ 2 ${gives(m.x)}",
            "y = (y₁ + y₂) ÷ 2 = (${p.y} + ${held(q.y)}) ÷ 2 ${gives(m.y)}",
            rooted("Its distance from each point", half)
        ),
        listOf(Side(p.at, q.at, 1), Dot(p.at, 1, "$p"), Dot(q.at, 1, "$q"), Dot(m.at, 0, "$m")),
        listOf(grip(p, "x₁", "y₁"), grip(q, "x₂", "y₂"))
    )
}

fun slope(v: List<Ratio>): Solved {
    val (p, q) = Pin(v[0], v[1]) to Pin(v[2], v[3])
    val (dx, dy) = q.x - p.x to q.y - p.y
    val grips = listOf(grip(p, "x₁", "y₁"), grip(q, "x₂", "y₂"))
    val ends = listOf(Dot(p.at, 1, "$p"), Dot(q.at, 1, "$q"))
    if (dx.isZero && dy.isZero) return Solved(lines("The two points are the same, so many lines pass through them. Move one point."), ends, grips)
    val line = Endless(p.at, dx.value to dy.value, 1)
    if (dx.isZero) return Solved(lines("The line is vertical, so it has no slope.", "", "x₂ - x₁ = ${q.x} - ${held(p.x)} = 0, and nothing can be divided by 0.", "The line: x = ${p.x}"), listOf(line) + ends, grips)
    val m = dy / dx
    val way = if (m.isZero) "The line is flat: it does not go up or down." else "From left to right the line goes ${if (m.sign > 0) "up" else "down"}: 1 step to the right, then ${m.size} ${if (m.sign > 0) "up" else "down"}."
    return Solved(
        lines(
            "m ${gives(m)}", "", "Steps:",
            "m = (${q.y} - ${held(p.y)}) ÷ (${q.x} - ${held(p.x)}) = $dy ÷ ${held(dx)} ${gives(m)}", way,
            "The line: ${lineOf(m, p.y - m * p.x)}",
            "Its angle with the x axis: tan⁻¹($m) ${degrees(atan(m.value))}"
        ),
        listOf(line) + steps(p, q, true) + ends, grips
    )
}

fun step(from: Pin, m: Ratio): List<Mark> {
    val (x, y) = from.at
    if (m.isZero) return listOf(Dot(x + 1 to y, 1))
    return listOf(Side(x to y, x + 1 to y, 2, "1", true), Side(x + 1 to y, x + 1 to y + m.value, 2, "m = $m", true), Corner(x + 1 to y, x to y, x + 1 to y + m.value))
}

fun straight(v: List<Ratio>): Solved {
    val (m, c) = v
    val start = Pin(ratio(0), c)
    val cut = if (m.isZero) null else Pin(-c / m, ratio(0))
    val way = if (m.isZero) "m = 0, so the line is flat." else "m = $m: 1 step to the right, then ${m.size} ${if (m.sign > 0) "up" else "down"}."
    return Solved(
        lines(
            lineOf(m, c), "", way,
            "c = $c: the line cuts the y axis at $start",
            if (cut == null) (if (c.isZero) "This line is the x axis itself." else "It never cuts the x axis.") else "It cuts the x axis at $cut, because x = -c ÷ m = ${-c} ÷ ${held(m)} ${gives(cut.x)}",
            "Points on it: " + (0..3).joinToString(", ") { Pin(ratio(it), m * ratio(it) + c).toString() }
        ),
        listOf<Mark>(Endless(start.at, 1.0 to m.value, 1)) + step(start, m) + Dot(start.at, 1, "$start") + listOfNotNull(cut?.takeIf { !c.isZero && abs(it.x.value) <= 12 }?.let { Dot(it.at, 0, "$it") }),
        listOf(Grip(start.at) { (_, y) -> mapOf("c" to y) }, Grip(1.0 to (m + c).value) { (_, y) -> mapOf("m" to y - c.value) })
    )
}

fun pointSlope(v: List<Ratio>): Solved {
    val p = Pin(v[0], v[1])
    val m = v[2]
    val c = p.y - m * p.x
    val right = if (p.x.isZero || m.isZero) sum(m to "x") else (if (m == ratio(1)) "" else if (m == ratio(-1)) "-" else held(m).let { if ('/' in it && it[0] != '(') "($it)" else it }) + "(${less("x", p.x)})"
    return Solved(
        lines(
            lineOf(m, c), "", "Steps:", "${less("y", p.y)} = $right",
            "c = y₁ - m·x₁ = ${p.y} - ${held(m)}·${held(p.x)} ${gives(c)}",
            "So y = mx + c is ${lineOf(m, c)}",
            "Check with the point: ${held(m)}·${held(p.x)} + ${held(c)} ${gives(m * p.x + c)}, and this is y₁"
        ),
        listOf<Mark>(Endless(p.at, 1.0 to m.value, 1)) + step(p, m) + Dot(p.at, 1, "$p"),
        listOf(grip(p, "x₁", "y₁"), Grip(p.x.value + 1 to (p.y + m).value) { (_, y) -> mapOf("m" to y - p.y.value) })
    )
}

fun wedge(at: Point, m: Ratio, n: Ratio): Arc {
    val a = atan(m.value)
    val b = atan(n.value)
    return Arc(at, a, if (b - a > PI / 2) b - PI else if (a - b > PI / 2) b + PI else b, "θ")
}

fun angleSteps(m: Ratio, n: Ratio): List<String> {
    val below = ratio(1) + m * n
    val work = "1 + m₁·m₂ = 1 + ${held(m)}·${held(n)} ${gives(below)}"
    if (below.isZero) return listOf(work, "Nothing can be divided by 0, so tan θ does not exist: this happens only at θ = 90°.")
    val t = ((m - n) / below).size
    return listOf("m₁ - m₂ = $m - ${held(n)} ${gives(m - n)}", work, "tan θ = |${m - n} ÷ ${held(below)}| ${gives(t)}", "θ = tan⁻¹($t) ${degrees(atan(t.value))}")
}

fun angle(m: Ratio, n: Ratio) = (ratio(1) + m * n).let { if (it.isZero) PI / 2 else atan(((m - n) / it).size.value) }

fun between(v: List<Ratio>): Solved {
    val (m, n) = v
    val zero = 0.0 to 0.0
    fun grip(name: String, k: Ratio, far: Double) = Grip(hypot(1.0, k.value).let { far / it to far * k.value / it }) { (x, y) -> if (x == 0.0) mapOf() else mapOf(name to round(y / x * 20) / 20) }
    val last = if (m == n) "The slopes are equal, so the lines are parallel." else if (angle(m, n) == PI / 2) "The lines are perpendicular." else "The other angle between the lines is 180° - θ ${degrees(PI - angle(m, n))}"
    return Solved(
        lines("θ ${degrees(angle(m, n))}", "", "Steps:", *angleSteps(m, n).toTypedArray(), last, "Moving a line up or down does not change the angle, so both are drawn through (0, 0)."),
        listOf<Mark>(Endless(zero, 1.0 to m.value, 1, "m₁ = $m"), Endless(zero, -1.0 to -n.value, 2, "m₂ = $n")) + (if (m == n) listOf() else if (angle(m, n) == PI / 2) listOf(Corner(zero, 1.0 to m.value, 1.0 to n.value)) else listOf(wedge(zero, m, n))),
        listOf(grip("m₁", m, 4.0), grip("m₂", n, -4.0))
    )
}

fun compare(v: List<Ratio>): Solved {
    val (m, c, n, d) = v
    val across = m * n == ratio(-1)
    val meet = if (m == n) null else ((d - c) / (m - n)).let { Pin(it, m * it + c) }
    val first = if (m == n && c == d) "The two lines are the same line." else if (m == n) "The lines are parallel." else if (across) "The lines are perpendicular." else "The lines are not parallel and not perpendicular."
    val result = mutableListOf(
        first, "", "Line 1: ${lineOf(m, c)}", "Line 2: ${lineOf(n, d)}", "",
        "Parallel needs m₁ = m₂:  $m ${if (m == n) "=" else "≠"} $n, ${if (m == n) "yes" else "no"}",
        "Perpendicular needs m₁·m₂ = -1:  ${held(m)}·${held(n)} ${gives(m * n)}, ${if (across) "yes" else "no"}"
    )
    if (m == n && c != d) result += "The slopes are equal and c₁ ≠ c₂, so the lines never meet."
    if (meet != null) result += "They meet at $meet" + if (across) ", at 90°." else ". The angle there ${degrees(angle(m, n))}"
    result += "Every line parallel to line 1 has the slope $m. Every line perpendicular to it " + if (m.isZero) "is vertical." else "has the slope ${ratio(-1) / m}."
    val marks = mutableListOf<Mark>(Endless(0.0 to c.value, 1.0 to m.value, 1, "Line 1"), Endless(0.0 to d.value, 1.0 to n.value, 2, "Line 2"))
    if (meet != null && max(abs(meet.x.value), abs(meet.y.value)) <= 12) {
        if (across) marks += Corner(meet.at, meet.x.value + 1 to (meet.y + m).value, meet.x.value + 1 to (meet.y + n).value)
        marks += Dot(meet.at, 0, "$meet")
    }
    fun grips(a: String, b: String, k: Ratio, e: Ratio, x: Double) = listOf(Grip(0.0 to e.value) { (_, y) -> mapOf(b to y) }, Grip(x to k.value * x + e.value) { (_, y) -> mapOf(a to (y - e.value) / x) })
    return Solved(lines(*result.toTypedArray()), marks, grips("m₁", "c₁", m, c, 2.0) + grips("m₂", "c₂", n, d, -2.0))
}

fun fromLine(v: List<Ratio>): Solved {
    val p = Pin(v[0], v[1])
    val (a, b, c) = v.drop(2)
    val square = a * a + b * b
    val grips = listOf(grip(p, "x₁", "y₁"))
    if (square.isZero) return Solved(lines("A and B are both 0, so Ax + By + C = 0 is not a line. Change A or B."), listOf(Dot(p.at, 1, "$p")), grips)
    val value = a * p.x + b * p.y + c
    val far = value.size.value / sqrt(square.value)
    val foot = Pin(p.x - a * value / square, p.y - b * value / square)
    val name = sum(a to "x", b to "y", c to "") + " = 0"
    val marks = mutableListOf<Mark>(Endless(foot.at, b.value to -a.value, 1, name))
    if (!value.isZero) marks += listOf(Side(p.at, foot.at, 0, "d", true), Corner(foot.at, p.at, foot.x.value + b.value to foot.y.value - a.value), Dot(foot.at, 0, "$foot"))
    return Solved(
        lines(
            rooted("d", far), "", "The line: $name", "", "Steps:",
            "|A·x₁ + B·y₁ + C| = |${held(a)}·${held(p.x)} + ${held(b)}·${held(p.y)} + ${held(c)}| ${gives(value.size)}",
            rooted("√(A² + B²) = ${under(square)}", sqrt(square.value)),
            rooted("d = ${value.size} ÷ ${under(square)}", far),
            if (value.isZero) "The distance is 0, so the point is on the line." else "The nearest point of the line is $foot. The way to it makes 90° with the line."
        ),
        marks + Dot(p.at, 1, "$p"), grips
    )
}

fun triangle(v: List<Ratio>): Solved {
    val (p, q, r) = v.chunked(2).map { Pin(it[0], it[1]) }
    val parts = listOf(Triple(p, q, r), Triple(q, r, p), Triple(r, p, q)).map { (a, b, c) -> "${held(a.x)}·(${b.y} - ${held(c.y)})" to a.x * (b.y - c.y) }
    val all = parts.fold(ratio(0)) { sum, part -> sum + part.second }
    val area = all.size / ratio(2)
    val work = listOf("x₁(y₂ - y₃)", "x₂(y₃ - y₁)", "x₃(y₁ - y₂)").zip(parts) { name, (text, value) -> "$name = $text ${gives(value)}" }
    val corners = listOf(p, q, r)
    return Solved(
        lines(
            "Area ${gives(area)}", "", "Steps:", *work.toTypedArray(),
            "Together: ${parts.joinToString(" + ") { held(it.second) }} ${gives(all)}",
            "Area = |$all| ÷ 2 ${gives(area)}",
            if (area.isZero) "The area is 0, so the three points are on one line." else "The bars | | remove the minus sign: an area is never negative."
        ),
        listOf<Mark>(Filled(corners.map { it.at }, 1)) + corners.indices.map { Side(corners[it].at, corners[(it + 1) % 3].at, 1) } + corners.map { Dot(it.at, 1, "$it") },
        listOf(grip(p, "x₁", "y₁"), grip(q, "x₂", "y₂"), grip(r, "x₃", "y₃"))
    )
}
