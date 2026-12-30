package com.example.solver

import kotlin.math.*

fun whole(v: Double) = v % 1.0 == 0.0
fun isSum(e: Node) = e is Op && (e.sign == '+' || e.sign == '-')
fun simple(e: Node): Boolean = plain(e) || e is Op && simple(e.a) && simple(e.b)

fun tidy(e: Node): Node = when {
    simple(e) && e(0.0).isFinite() -> Num(e(0.0))
    isSum(e) -> gather(terms(e).flatMap { terms(tidy(it)) })
    e is Op || e is Call && e.name in listOf("sqrt", "exp") -> product(factors(e))
    e is Call -> call(e.name, tidy(e.a))
    else -> e
}

fun call(name: String, a: Node): Node {
    val inside = if (a is Call && a.name == "abs") a.a else a
    if (name == "ln" && inside is Op && inside.sign == '^' && !hasX(inside.a)) return tidy(times(inside.b, log(inside.a)))
    if (hasX(a) && split(a).first < 0) {
        val positive = Call(name, times(Num(-1.0), a))
        if (name in listOf("sin", "tan", "asin", "atan")) return times(Num(-1.0), positive)
        if (name in listOf("cos", "abs")) return positive
    }
    if (hasX(a) || hasLetter(a)) return Call(name, a)
    val v = functions.getValue(name)(a(0.0))
    if (name in listOf("asin", "acos", "atan") && v != 0.0) {
        fraction(v / PI, 12)?.let { return times(Num(it.first / it.second), Num(PI, "pi")) }
    }
    val known = fraction(v, 12)?.let { it.first / it.second } ?: v.takeIf { rootOf(it) != null }
    return known?.let { Num(it) } ?: Call(name, a)
}

fun split(e: Node): Pair<Double, Node> = when {
    plain(e) -> number(e) to one
    e is Op && e.sign == '*' && plain(e.a) -> number(e.a) to e.b
    else -> 1.0 to e
}

fun degree(e: Node): Double = when {
    e is X -> 1.0
    e is Op && e.sign == '^' && e.a is X && plain(e.b) -> number(e.b)
    !hasX(e) -> -1000.0
    else -> 0.0
}

fun gather(list: List<Node>): Node {
    val same = list.map { split(it) }.groupBy { write(it.second) }
    val sums = same.map { (text, group) ->
        val total = group.sumOf { it.first }
        val clean = if (abs(total) < 1e-12 * group.maxOf { abs(it.first) }) 0.0 else total
        Triple(text, group[0].second, clean)
    }
    val sorted = sums.sortedWith(compareBy({ -degree(it.second) }, { it.first }))
    return sorted.fold(zero as Node) { all, t -> plus(all, times(Num(t.third), t.second)) }
}

fun factors(e: Node, n: Double = 1.0): List<Pair<Node, Double>> {
    if (e is Op && e.sign == '*' && whole(n)) return factors(e.a, n) + factors(e.b, n)
    if (e is Op && e.sign == '/' && whole(n)) return factors(e.a, n) + factors(e.b, -n)
    if (e is Call && e.name == "sqrt") return factors(tidy(e.a), n / 2)
    if (e is Call && e.name == "exp") return factors(Op('^', euler, e.a), n)
    if (e is Op && e.sign == '^') {
        val up = tidy(e.b)
        if (plain(up) && (whole(n) || number(up) % 2 != 0.0)) return factors(tidy(e.a), n * number(up))
        return listOf(Op('^', tidy(e.a), up) to n)
    }
    val t = tidy(e)
    if (!isSum(t)) return if (t is Op && t.sign != '^' && whole(n)) factors(t, n) else listOf(t to n)
    val low = terms(t).minOf { degree(split(it).second).coerceAtLeast(-999.0) % 999 }
    if (low < 0 && whole(n)) {
        return listOf(X to low * n) + factors(gather(terms(t).map { tidy(times(it, power(X, Num(-low)))) }), n)
    }
    val size = common(t)
    if (size == 1.0 || !whole(n)) return listOf(t to n)
    return listOf(Num(size) to n, gather(terms(t).map { times(Num(1 / size), it) }) to n)
}

fun common(e: Node): Double {
    fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)
    val numbers = terms(e).map { split(it).first }
    val parts = numbers.map { fraction(it) ?: return 1.0 }
    if (parts.any { abs(it.first) > 1e9 }) return 1.0
    val top = parts.map { abs(it.first).toLong() }.reduce(::gcd)
    val bottom = parts.map { it.second.toLong() }.reduce { a, b -> a / gcd(a, b) * b }
    return sign(numbers[0]) * top / bottom
}

fun product(list: List<Pair<Node, Double>>): Node {
    var number = 1.0
    val bases = linkedMapOf<String, Pair<Node, Double>>()
    val growing = linkedMapOf<String, Pair<Node, Node>>()
    for ((base, n) in list) {
        val raised = if (plain(base)) number(base).pow(n) else Double.NaN
        if (raised.isFinite()) {
            number *= raised
        } else if (base is Op && base.sign == '^' && !hasX(base.a)) {
            for (term in terms(base.b)) {
                val (times, up) = split(term)
                if (base.a === euler && up is Call && up.name == "ln") {
                    val key = write(up.a)
                    bases[key] = up.a to n * times + (bases[key]?.second ?: 0.0)
                } else {
                    val key = write(base.a)
                    val old = growing[key]?.second ?: zero
                    growing[key] = base.a to plus(old, times(Num(n), term))
                }
            }
        } else {
            val key = write(base)
            bases[key] = base to n + (bases[key]?.second ?: 0.0)
        }
    }
    val alone = bases["e"]
    val grown = growing["e"]
    if (alone != null && grown != null) {
        growing["e"] = grown.first to plus(grown.second, Num(alone.second))
        bases.remove("e")
    }
    val powers = bases.values.filter { abs(it.second) > 1e-12 }.map { power(it.first, Num(it.second)) } +
        growing.values.map { power(it.first, tidy(it.second)) }
    val (moving, fixed) = powers.partition { hasX(it) }
    val all = (fixed + moving.sortedByDescending { abs(degree(it)) }).fold(one as Node) { a, b -> times(a, b) }
    if (isSum(all)) return gather(terms(all).map { times(Num(number), it) })
    return times(Num(number), all)
}

fun open(e: Node): List<Node> {
    if (isSum(e)) return terms(e).flatMap { open(it) }
    val list = factors(e)
    val sum = list.firstOrNull { isSum(it.first) && whole(it.second) && it.second in 1.0..8.0 } ?: return listOf(e)
    val others = list - sum + listOf(sum.first to sum.second - 1)
    return terms(sum.first).flatMap { open(product(others + (it to 1.0))) }
}

fun swap(e: Node, change: (Node) -> Node?): Node = change(e) ?: when (e) {
    is Op -> Op(e.sign, swap(e.a, change), swap(e.b, change))
    is Call -> Call(e.name, swap(e.a, change))
    else -> e
}

fun putX(e: Node, u: Node) = swap(e) { if (it is X) u else null }
