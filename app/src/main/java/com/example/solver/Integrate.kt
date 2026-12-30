package com.example.solver

import kotlin.math.*

fun ln(u: Node): Node = Call("ln", u)
fun size(u: Node): Node = Call("abs", u)
fun square(u: Node) = power(u, Num(2.0))
fun rate(u: Node) = tidy(derive(u))
fun spread(a: Node, b: Node) = gather(terms(a).flatMap { x -> terms(b).map { tidy(times(x, it)) } })
fun slope(e: Node): Double? = poly(e)?.takeIf { it.size == 2 }?.get(1)

class Integrator {
    val used = linkedSetOf<String>()
    var work = 0

    fun integrate(raw: Node, deep: Int = 0): Node? {
        val e = tidy(raw)
        if (deep > 5 || work++ > 400) return null
        if (!hasX(e)) return times(e, X)
        if (isSum(e)) {
            if (poly(e) == null) used += "Sum rule"
            return terms(e).fold(zero as Node?) { all, t -> all?.let { a -> integrate(t, deep)?.let { plus(a, it) } } }
        }
        val (fixed, moving) = factors(e).partition { !hasX(it.first) }
        if (fixed.isNotEmpty()) {
            val c = product(fixed)
            return integrate(product(moving), deep)?.let { times(c, it) }
        }
        val powers = moving.all { poly(it.first) != null } && moving.any { degree(it.first) == 1.0 }
        return table(e)
            ?: fractions(moving)?.also { if (moving.any { it.second < 0 } && terms(it).size > 1) used += "Partial fractions" }
            ?: (if (powers) expand(moving, deep) else null)
            ?: trig(moving, deep)
            ?: substitute(e, deep)
            ?: parts(moving, deep)
            ?: expand(moving, deep)
            ?: reduce(e).let { if (write(it) == write(e)) null else integrate(it, deep + 1) }
    }

    fun table(e: Node): Node? {
        val hasNumber = e is Op && e.sign == '^' && plain(e.b)
        val base = if (hasNumber) (e as Op).a else e
        val n = if (hasNumber) number((e as Op).b) else 1.0
        if (slope(base) != null) {
            val up = if (n == -1.0) ln(size(base)) else times(Num(1 / (n + 1)), power(base, Num(n + 1)))
            return over(up, rate(base))
        }
        if (e is Op && e.sign == '^' && !hasX(e.a)) {
            slope(e.b) ?: return null
            return over(e, times(rate(e.b), log(e.a)))
        }
        val k = poly(base)
        if (k != null && k.size == 3 && abs(n) == 0.5) return root(base, k, n)
        if (base !is Call) return null
        if (base.name == "ln" && base.a is Call && base.a.name == "abs" && n == 1.0) {
            slope(base.a.a) ?: return null
            return over(minus(times(base.a.a, base), base.a.a), rate(base.a.a))
        }
        val u = base.a
        slope(u) ?: return null
        return power(base.name, n, u)?.let { over(it, rate(u)) }
    }

    fun power(name: String, n: Double, u: Node): Node? {
        val s = Call("sin", u)
        val c = Call("cos", u)
        val twice = Call("sin", tidy(times(Num(2.0), u)))
        return when {
            name == "ln" && n == 1.0 -> minus(times(u, ln(u)), u)
            name == "log" && n == 1.0 -> minus(times(u, Call(name, u)), over(u, ln(Num(10.0))))
            name == "abs" && n == 1.0 -> times(Num(0.5), times(u, size(u)))
            name == "asin" && n == 1.0 -> plus(times(u, Call(name, u)), power(minus(one, square(u)), Num(0.5)))
            name == "acos" && n == 1.0 -> minus(times(u, Call(name, u)), power(minus(one, square(u)), Num(0.5)))
            name == "atan" && n == 1.0 -> minus(times(u, Call(name, u)), times(Num(0.5), ln(plus(one, square(u)))))
            name !in listOf("sin", "cos", "tan") || !whole(n) || abs(n) > 12 -> null
            n == 0.0 -> u
            name == "sin" && n == 1.0 -> times(Num(-1.0), c)
            name == "cos" && n == 1.0 -> s
            name == "tan" && n == 1.0 -> times(Num(-1.0), ln(size(c)))
            name == "sin" && n == -1.0 -> ln(size(Call("tan", tidy(times(Num(0.5), u)))))
            name == "cos" && n == -1.0 -> ln(size(over(plus(one, s), c)))
            name == "tan" && n == -1.0 -> ln(size(s))
            name == "sin" && n == 2.0 -> minus(times(Num(0.5), u), times(Num(0.25), twice))
            name == "cos" && n == 2.0 -> plus(times(Num(0.5), u), times(Num(0.25), twice))
            name == "sin" && n == -2.0 -> times(Num(-1.0), power(Call("tan", u), Num(-1.0)))
            name == "cos" && n == -2.0 -> Call("tan", u)
            name == "tan" && n > 1 -> power(name, n - 2, u)?.let { minus(times(Num(1 / (n - 1)), power(Call(name, u), Num(n - 1))), it) }
            name == "tan" -> power(name, n + 2, u)?.let { minus(times(Num(1 / (n + 1)), power(Call(name, u), Num(n + 1))), it) }
            else -> {
                val side = if (name == "sin") -1.0 else 1.0
                val both = { m: Double -> if (name == "sin") times(power(s, Num(m)), c) else times(power(c, Num(m)), s) }
                if (n > 0) power(name, n - 2, u)?.let { plus(times(Num(side / n), both(n - 1)), times(Num((n - 1) / n), it)) }
                else power(name, n + 2, u)?.let { plus(times(Num(-side / (n + 1)), both(n + 1)), times(Num((n + 2) / (n + 1)), it)) }
            }
        }
    }

    fun root(q: Node, k: DoubleArray, n: Double): Node? {
        val (c, b, a) = k
        val d = b * b - 4 * a * c
        val top = formula(clean(doubleArrayOf(b, 2 * a)))
        if (d == 0.0 || a < 0 && d < 0) return null
        val first = if (a < 0) times(Num(1 / sqrt(-a)), Call("asin", tidy(times(Num(-1 / sqrt(d)), top))))
        else times(Num(1 / sqrt(a)), ln(size(tidy(plus(times(Num(sqrt(a)), power(q, Num(0.5))), times(Num(0.5), top))))))
        if (n < 0) return first
        return plus(times(Num(1 / (4 * a)), times(top, power(q, Num(0.5)))), times(Num(-d / (8 * a)), first))
    }

    fun trig(list: List<Pair<Node, Double>>, deep: Int): Node? {
        val calls = list.map { it.first as? Call ?: return null }
        if (calls.any { it.name !in listOf("sin", "cos", "tan") || slope(it.a) == null }) return null
        if (calls.map { write(it.a) }.distinct().size > 1) return different(list, deep)
        if (list.any { !whole(it.second) }) return null
        val u = calls[0].a
        fun count(name: String) = list.filter { (it.first as Call).name == name }.sumOf { it.second }
        val m = count("sin") + count("tan")
        val n = count("cos") - count("tan")
        val rest = minus(one, square(X))
        val (inside, name, sign) = when {
            n > 0 && n % 2 != 0.0 -> Triple(times(power(X, Num(m)), power(rest, Num((n - 1) / 2))), "sin", 1.0)
            m > 0 && m % 2 != 0.0 -> Triple(times(power(X, Num(n)), power(rest, Num((m - 1) / 2))), "cos", -1.0)
            m > 0 && m % 2 == 0.0 && n % 2 == 0.0 && n >= 0 -> {
                used += "Trigonometric identities"
                val c = Call("cos", u)
                return integrate(times(power(minus(one, square(c)), Num(m / 2)), power(c, Num(n))), deep + 1)
            }
            (m + n) % 2 == 0.0 && m + n <= -2 ->
                Triple(times(power(X, Num(m)), power(plus(one, square(X)), Num(-(m + n) / 2 - 1))), "tan", 1.0)
            else -> return null
        }
        used += "Substitution"
        return integrate(inside, deep + 1)?.let { over(times(Num(sign), putX(it, Call(name, u))), rate(u)) }
    }

    fun different(list: List<Pair<Node, Double>>, deep: Int): Node? {
        if (list.size != 2 || list.any { it.second != 1.0 }) return null
        val (a, b) = list.map { it.first as Call }.sortedByDescending { it.name }
        if (a.name == "tan" || b.name == "tan") return null
        val low = tidy(minus(a.a, b.a))
        val high = tidy(plus(a.a, b.a))
        val sum = when {
            a.name != b.name -> plus(Call("sin", low), Call("sin", high))
            a.name == "sin" -> minus(Call("cos", low), Call("cos", high))
            else -> plus(Call("cos", low), Call("cos", high))
        }
        used += "Trigonometric identities"
        return integrate(sum, deep + 1)?.let { times(Num(0.5), it) }
    }

    fun inner(e: Node): List<Node> = when {
        !hasX(e) || e is X -> listOf()
        e is Op -> listOf(e) + inner(e.a) + inner(e.b)
        e is Call -> listOf(e) + inner(e.a)
        else -> listOf()
    }

    fun substitute(e: Node, deep: Int): Node? {
        val list = inner(e).drop(1).filter { !(it is Op && it.sign == '*') }.map {
            if (it is Op && it.sign == '^' && plain(it.b)) {
                val n = abs(number(it.b))
                power(it.a, Num(if (n % 1 == 0.5) 0.5 else n))
            } else it
        }.distinctBy { write(it) }
        for (u in list.sortedByDescending { write(it).length }) {
            val rest = tidy(over(e, derive(u)))
            val clear = inTerms(rest, u) ?: continue
            if (write(clear) == write(e)) continue
            val before = used.toList()
            used += "Substitution"
            val answer = integrate(clear, deep + 1)
            if (answer != null) return putX(answer, u)
            used.clear()
            used += before
        }
        return null
    }

    fun inTerms(e: Node, u: Node): Node? {
        val word = write(u)
        val letter = Letter('u', mapOf())
        val rooted = u is Op && u.sign == '^' && isSum(u.a) && plain(u.b)
        val body = if (rooted) (u as Op).a else u
        val new = if (rooted) power(letter, Num(1 / number((u as Op).b))) else letter
        val list = if (isSum(body)) terms(body) else listOf(body)
        val (line, rest) = list.partition { hasX(it) }
        val (size, core) = if (line.size == 1) split(line[0]) else 1.0 to X
        val back = if (rest.isEmpty()) times(Num(1 / size), new) else times(Num(1 / size), minus(new, rest[0]))
        val changed = swap(e) { t ->
            val same = when {
                write(t) == word -> 1.0
                t is Op && t.sign == '^' && u is Op && u.sign == '^' && write(t.a) == write(u.a) && !hasX(u.a) -> ratio(t.b, u.b)
                else -> null
            }
            val part = degree(core)
            val m = degree(t)
            if (t is X && u is Call && u.name == "ln" && u.a is X) return@swap Op('^', euler, new)
            if (same != null) power(letter, Num(same))
            else if (rooted && write(t) == write(body)) new
            else if (line.size == 1 && rest.size < 2 && part > 0 && m != 0.0 && m > -1000 && whole(m / part)) power(back, Num(m / part))
            else null
        }
        if (hasX(changed)) return null
        return tidy(swap(changed) { if (it is Letter) X else null })
    }

    fun ratio(a: Node, b: Node): Double? {
        val r = tidy(over(a, b))
        return if (plain(r) && whole(number(r))) number(r) else null
    }

    fun parts(list: List<Pair<Node, Double>>, deep: Int): Node? {
        wave(list)?.let { return it }
        val first = list.firstOrNull { (b, n) -> b is Call && b.name in listOf("ln", "log", "asin", "acos", "atan") && n > 0 && whole(n) }
        val u = if (first != null) listOf(first) else list.filter { (b, n) -> n > 0 && whole(n) && poly(b) != null }
        if (u.isEmpty()) return null
        val a = product(u)
        val rest = product(list - u.toSet())
        val next = if (first != null) deep + 1 else deep
        return byParts(a, rest, next)
            ?: if (first == null && degree(a) >= 2) byParts(over(a, X), times(X, rest), deep + 1) else null
    }

    fun byParts(a: Node, rest: Node, deep: Int): Node? {
        val b = integrate(rest, deep + 1) ?: return null
        val left = integrate(times(b, derive(a)), deep) ?: return null
        used += "Integration by parts"
        return minus(spread(tidy(a), tidy(b)), left)
    }

    fun wave(list: List<Pair<Node, Double>>): Node? {
        if (list.size != 2 || list.any { it.second != 1.0 }) return null
        val e = list.map { it.first }.firstOrNull { it is Op && it.sign == '^' && !hasX(it.a) } as? Op ?: return null
        val w = list.map { it.first }.firstOrNull { it is Call } as? Call ?: return null
        val a = (slope(e.b) ?: return null) * ln(e.a(0.0))
        val b = slope(w.a) ?: return null
        val s = Call("sin", w.a)
        val c = Call("cos", w.a)
        val sum = when (w.name) {
            "sin" -> minus(times(Num(a), s), times(Num(b), c))
            "cos" -> plus(times(Num(a), c), times(Num(b), s))
            else -> return null
        }
        used += "Integration by parts"
        return spread(times(Num(1 / (a * a + b * b)), e), sum)
    }

    fun expand(list: List<Pair<Node, Double>>, deep: Int): Node? {
        var all = listOf<Node>(one)
        for ((base, n) in list) {
            val open = isSum(base) && whole(n) && n in 1.0..8.0
            val some = if (open) terms(base) else listOf(power(base, Num(n)))
            repeat(if (open) n.toInt() else 1) { all = all.flatMap { a -> some.map { times(a, it) } } }
            if (all.size > 200) return null
        }
        return if (all.size < 2) null else integrate(gather(all.map { tidy(it) }), deep + 1)
    }
}

fun antiderivative(f: Node, used: MutableSet<String>): Node? {
    val rules = Integrator()
    val answer = rules.integrate(f)?.let { tidy(it) } ?: return null
    if (!checks(answer, f)) return null
    used += rules.used
    return gather(terms(answer).filter { hasX(it) })
}

fun checks(answer: Node, f: F): Boolean {
    val slope = derive(answer)
    val points = listOf(-45.3, -7.3, -2.37, -0.61, -0.23, 0.317, 0.731, 1.19, 2.83, 5.41, 11.7, 37.1, 123.4, 351.7).filter { abs(f(it)) < 1e100 }
    val good = points.count { abs(slope(it) - f(it)) < 1e-6 * maxOf(1.0, abs(f(it))) }
    return good == points.size && good > 0
}
