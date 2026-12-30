package com.example.solver

import kotlin.math.*

fun undo(e: Node, y: Node): List<Node>? {
    if (e is X) return listOf(y)
    if (e is Call) {
        val inner = when (e.name) {
            "sin" -> Call("asin", y)
            "cos" -> Call("acos", y)
            "tan" -> Call("atan", y)
            "asin" -> Call("sin", y)
            "acos" -> Call("cos", y)
            "atan" -> Call("tan", y)
            "ln" -> power(euler, y)
            "log" -> Op('^', Num(10.0), y)
            "exp" -> ln(y)
            "sqrt" -> square(y)
            else -> return listOf(y, times(Num(-1.0), y)).flatMap { undo(e.a, it) ?: return null }
        }
        return undo(e.a, inner)
    }
    if (e !is Op) return null
    val k = poly(e)
    if (k != null && k.size == 3 && !hasLetter(e)) {
        val (c, b, a) = k
        val root = power(plus(times(Num(1 / a), y), Num(b * b / (4 * a * a) - c / a)), Num(0.5))
        return listOf(plus(Num(-b / (2 * a)), root), minus(Num(-b / (2 * a)), root))
    }
    if (hasX(e.a) && hasX(e.b)) return ratioOfLines(e, y)
    return if (hasX(e.a)) when (e.sign) {
        '+' -> undo(e.a, minus(y, e.b))
        '-' -> undo(e.a, plus(y, e.b))
        '*' -> undo(e.a, over(y, e.b))
        '/' -> undo(e.a, times(y, e.b))
        else -> {
            val root = power(y, power(e.b, Num(-1.0)))
            val both = plain(e.b) && number(e.b) % 2 == 0.0
            (if (both) listOf(root, times(Num(-1.0), root)) else listOf(root)).flatMap { undo(e.a, it) ?: return null }
        }
    } else when (e.sign) {
        '+' -> undo(e.b, minus(y, e.a))
        '-' -> undo(e.b, minus(e.a, y))
        '*' -> undo(e.b, over(y, e.a))
        '/' -> undo(e.b, over(e.a, y))
        else -> undo(e.b, over(ln(y), log(e.a)))
    }
}

fun ratioOfLines(e: Node, y: Node): List<Node>? {
    val list = factors(e).filter { hasX(it.first) }
    val number = product(factors(e).filter { !hasX(it.first) })
    val up = list.filter { it.second == 1.0 }
    val down = list.filter { it.second == -1.0 }
    if (list.size != 2 || up.size != 1 || down.size != 1) return null
    fun line(u: Node): Pair<Node, Node>? {
        val (moving, fixed) = terms(u).partition { hasX(it) }
        val slope = tidy(moving.fold(zero as Node) { all, t -> plus(all, derive(t)) })
        return if (hasX(slope)) null else slope to fixed.fold(zero as Node) { all, t -> plus(all, t) }
    }
    val (a, b) = line(up[0].first) ?: return null
    val (c, d) = line(down[0].first) ?: return null
    val v = over(y, number)
    return listOf(over(minus(times(d, v), b), minus(a, times(c, v))))
}

val points = listOf(-11.7, -7.3, -2.37, -0.61, -0.23, 0.317, 0.731, 1.19, 2.83, 5.41, 11.7)

fun inverse(f: Node): List<Node>? {
    val list = undo(tidy(f), X)?.map { tidy(it) }?.distinctBy { write(it) } ?: return null
    return list.filter { back -> points.count { abs(f(back(it)) - it) < 1e-6 } >= 3 }.ifEmpty { null }
}

fun neat(e: Node): String {
    val short = write(tidy(e))
    val k = poly(e)
    if (k == null || 'e' in short || "pi" in short || k.size > 9) return short
    val long = write(formula(clean(k)))
    return if (long == short) short else "$short = $long"
}

fun solveFunctions(fText: String, gText: String, find: String): Answer {
    if (fText.isBlank()) return Answer("Write f(x), then press Solve.")
    val named = linkedMapOf<String, Node>()
    val bodies = linkedMapOf<String, Node>()
    for ((name, text) in listOf("f" to fText, "g" to gText)) {
        if (text.isBlank()) continue
        val body = readOrNull(text.substringAfter("="), named) ?: return Answer("I could not read $name(x). Try x^2 - 4")
        bodies[name] = body
        named[name] = body
        inverse(body)?.let { named["$name^-1"] = it[0] }
    }
    val f = bodies.getValue("f")
    val g = bodies["g"]
    val line = plainText(find)
    for (name in listOf("f", "g")) {
        if ("$name(" in line && name !in bodies) return Answer("Write $name(x) first.")
        if ("$name^-1(" in line && "$name^-1" !in named) return Answer("I found no formula for $name⁻¹(x).")
    }
    if (line == "" && g == null) return study(f)
    if (line == "") {
        val meet = compare("f(x)=g(x)", named)
        val text = "f(g(x)) = ${neat(putX(f, g!!))}\ng(f(x)) = ${neat(putX(g, f))}\n\nf(x) = g(x):\n${meet.text}\nBlue: f(x), orange: g(x)"
        return Answer(text, f, meet.roots, meet.middle, meet.half, second = g, level = f)
    }
    if ('=' in line) {
        val answer = compare(line, named)
        return if (answer.f == null) answer
        else Answer(answer.text + "\nBlue: left side, orange: right side", answer.second, answer.roots, answer.middle, answer.half,
            second = answer.level, level = answer.second)
    }
    val e = readOrNull(line, named) ?: return Answer("I could not read this. Try f(g(x)) or f(2)")
    val title = line.replace("^-1", "⁻¹")
    if (hasX(e)) return Answer("$title = ${neat(e)}", e)
    if (!e(0.0).isFinite()) return Answer("$title has no value")
    val short = write(tidy(e))
    val text = result(if ('.' in short) "" else short, e(0.0), title)
    val name = listOf("f^-1", "g^-1", "f", "g").firstOrNull { line.startsWith("$it(") }
    val inner = if (name == null) null else readOrNull(line.drop(name.length + 1).dropLast(1), named)
    if (name == null || inner == null) return Answer(text, f)
    val h = named.getValue(name)
    val at = inner(0.0)
    return Answer("$text\nBlue: ${name.replace("^-1", "⁻¹")}(x)", h, listOf(at), at, level = h)
}

fun compare(line: String, named: Map<String, Node>): Answer {
    val answer = solveHard(line, named)
    val sides = line.split("=")
    if (answer.f == null) return answer
    return Answer(answer.text, answer.f, answer.roots, answer.middle, answer.half,
        second = readOrNull(sides[0], named), level = readOrNull(sides[1], named))
}

fun study(f: Node): Answer {
    val zeros = solveHard("f(x)=0", mapOf("f" to f))
    val back = inverse(f)
    val text = "f(x) = 0:\n${zeros.text}\n\nInverse:\n" +
        if (back == null) "I found no formula for f⁻¹(x)"
        else "f⁻¹(x) = ${back.joinToString("   or   ") { write(it) }}" +
            (if (points.any { abs(f(back[0](it)) - it) > 1e-6 }) "\nOnly for the values that f(x) can reach"
            else if (points.any { back[0](it).isNaN() }) "\nThis formula gives a value only for some x" else "") +
            "\nBlue: f(x), orange: f⁻¹(x)"
    return Answer(text, f, zeros.roots, zeros.middle, zeros.half, second = back?.get(0), more = back?.drop(1) ?: listOf())
}
