package com.example.solver

import kotlin.math.*

typealias F = (Double) -> Double

sealed class Node : F

object X : Node() {
    override fun invoke(x: Double) = x
}

class Num(val value: Double, val name: String = "") : Node() {
    override fun invoke(x: Double) = value
}

class Letter(val name: Char, val letters: Map<Char, Double>) : Node() {
    override fun invoke(x: Double) = letters.getValue(name)
}

class Call(val name: String, val a: Node) : Node() {
    override fun invoke(x: Double) = functions.getValue(name)(a(x))
}

class Op(val sign: Char, val a: Node, val b: Node) : Node() {
    override fun invoke(x: Double) = when (sign) {
        '+' -> a(x) + b(x)
        '-' -> a(x) - b(x)
        '*' -> a(x) * b(x)
        '/' -> a(x) / b(x)
        else -> a(x).pow(b(x))
    }
}

val zero = Num(0.0)
val one = Num(1.0)
val euler = Num(E, "e")

fun plain(e: Node) = e is Num && e.name == ""
fun number(e: Node) = (e as Num).value

fun hasX(e: Node): Boolean = when (e) {
    is X -> true
    is Op -> hasX(e.a) || hasX(e.b)
    is Call -> hasX(e.a)
    else -> false
}

fun hasLetter(e: Node): Boolean = when (e) {
    is Letter -> true
    is Op -> hasLetter(e.a) || hasLetter(e.b)
    is Call -> hasLetter(e.a)
    else -> false
}

fun plus(a: Node, b: Node): Node = when {
    plain(a) && plain(b) -> Num(number(a) + number(b))
    plain(a) && number(a) == 0.0 -> b
    plain(b) && number(b) == 0.0 -> a
    else -> Op('+', a, b)
}

fun times(a: Node, b: Node): Node = when {
    plain(a) && plain(b) -> Num(number(a) * number(b))
    plain(b) -> times(b, a)
    plain(a) && number(a) == 0.0 -> zero
    plain(a) && number(a) == 1.0 -> b
    b is Op && b.sign == '*' && plain(b.a) -> times(times(a, b.a), b.b)
    a is Op && a.sign == '*' && plain(a.a) -> times(a.a, times(a.b, b))
    else -> Op('*', a, b)
}

fun power(a: Node, b: Node): Node = when {
    plain(b) && number(b) == 0.0 -> one
    plain(b) && number(b) == 1.0 -> a
    plain(a) && plain(b) && number(a).pow(number(b)).isFinite() -> Num(number(a).pow(number(b)))
    a is Op && a.sign == '^' && !hasX(a.a) -> power(a.a, times(a.b, b))
    else -> Op('^', a, b)
}

fun minus(a: Node, b: Node) = plus(a, times(Num(-1.0), b))
fun over(a: Node, b: Node) = times(a, power(b, Num(-1.0)))

fun derive(e: Node): Node = when (e) {
    is X -> one
    is Num, is Letter -> zero
    is Op -> {
        val da = derive(e.a)
        val db = derive(e.b)
        when (e.sign) {
            '+' -> plus(da, db)
            '-' -> minus(da, db)
            '*' -> plus(times(da, e.b), times(e.a, db))
            '/' -> over(minus(times(da, e.b), times(e.a, db)), power(e.b, Num(2.0)))
            else -> when {
                !hasX(e.b) -> times(times(e.b, power(e.a, plus(e.b, Num(-1.0)))), da)
                !hasX(e.a) -> times(times(e, log(e.a)), db)
                else -> times(e, plus(times(db, Call("ln", e.a)), times(e.b, over(da, e.a))))
            }
        }
    }
    is Call -> if (e.name == "ln" && e.a is Call && e.a.name == "abs") over(derive(e.a.a), e.a.a) else {
        val a = e.a
        val outside = when (e.name) {
            "sin" -> Call("cos", a)
            "cos" -> times(Num(-1.0), Call("sin", a))
            "tan" -> power(Call("cos", a), Num(-2.0))
            "ln" -> power(a, Num(-1.0))
            "log" -> power(times(Call("ln", Num(10.0)), a), Num(-1.0))
            "exp" -> e
            "sqrt" -> times(Num(0.5), power(a, Num(-0.5)))
            "abs" -> over(a, e)
            "asin" -> power(minus(one, power(a, Num(2.0))), Num(-0.5))
            "acos" -> times(Num(-1.0), power(minus(one, power(a, Num(2.0))), Num(-0.5)))
            else -> power(plus(one, power(a, Num(2.0))), Num(-1.0))
        }
        times(outside, derive(a))
    }
}

fun log(c: Node): Node = if (c is Num && c.name == "e") one else Call("ln", c)

fun fraction(v: Double, most: Int = 1000): Pair<Double, Int>? {
    for (q in 1..most) {
        val p = round(v * q)
        if (abs(v * q - p) < 1e-10 * max(1.0, abs(p))) return p to q
    }
    return null
}

fun rootOf(v: Double): Pair<Double, Int>? {
    val (p, q) = fraction(v * v, 100) ?: return null
    if (p * q > 10000 || p == 0.0) return null
    var inside = (p * q).toInt()
    var outside = 1
    for (k in 2..100) while (inside % (k * k) == 0) {
        inside /= k * k
        outside *= k
    }
    return sign(v) * outside / q to inside
}

fun terms(e: Node, sign: Double = 1.0): List<Node> = when {
    e is Op && e.sign == '+' -> terms(e.a, sign) + terms(e.b, sign)
    e is Op && e.sign == '-' -> terms(e.a, sign) + terms(e.b, -sign)
    else -> listOf(times(Num(sign), e))
}

fun write(e: Node): String {
    val all = terms(e).map { writeTerm(it) }.filter { it != "0" }
    if (all.isEmpty()) return "0"
    val first = all.firstOrNull { it[0] != '-' } ?: all[0]
    val list = listOf(first) + (all - first)
    return list.drop(1).fold(list[0]) { all, t -> if (t[0] == '-') "$all - ${t.drop(1)}" else "$all + $t" }
}

fun writeTerm(e: Node): String {
    val top = mutableListOf<String>()
    val bottom = mutableListOf<String>()
    var number = 1.0
    fun wrap(a: Node) = write(a).let { if (terms(a).size > 1 || it[0] == '-') "($it)" else it }
    fun add(a: Node, up: Boolean) {
        when {
            plain(a) -> if (up) number *= number(a) else number /= number(a)
            a is Op && a.sign == '*' -> { add(a.a, up); add(a.b, up) }
            a is Op && a.sign == '/' -> { add(a.a, up); add(a.b, !up) }
            a is Op && a.sign == '^' && plain(a.b) && number(a.b) < 0 -> add(power(a.a, Num(-number(a.b))), !up)
            else -> (if (up) top else bottom) += when (a) {
                is Op -> if (a.sign != '^') wrap(a) else if (plain(a.b) && number(a.b) == 0.5) "sqrt(${write(a.a)})" else {
                    val base = if (a.a is Op || plain(a.a) && write(a.a).any { it !in "0123456789" }) "(${write(a.a)})" else write(a.a)
                    val exponent = write(a.b)
                    if (exponent.all { it in '0'..'9' } || a.b is X || a.b is Num && a.b.name != "") "$base^$exponent" else "$base^($exponent)"
                }
                is X -> "x"
                is Num -> a.name
                is Letter -> "${a.name}"
                is Call -> if (a.name == "ln" && a.a is Call && a.a.name == "abs") "ln|${write(a.a.a)}|" else "${a.name}(${write(a.a)})"
            }
        }
    }
    add(e, true)
    if (fraction(number) == null) {
        val root = rootOf(number)
        if (root != null) {
            number = root.first
            top.add(0, "sqrt(${root.second})")
        }
    }
    val (p, q) = fraction(number) ?: (number to 1)
    if (p == 0.0) return "0"
    val size = if (abs(p) == 1.0 && top.isNotEmpty()) "" else show(abs(p))
    if (q != 1) bottom.add(0, "$q")
    val link = if (size != "" && top.isNotEmpty() && top[0][0] in '0'..'9') "*" else ""
    val up = size + link + top.joinToString("*")
    val down = bottom.joinToString("*")
    val all = if (bottom.isEmpty()) up else if (bottom.size == 1) "$up/$down" else "$up/($down)"
    return if (p < 0) "-$all" else all
}
