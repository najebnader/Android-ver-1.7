package com.example.solver

import kotlin.math.*
import kotlin.random.Random

class Found(val values: Map<Char, Double>, val used: Map<Char, String> = mapOf())

fun lawError(law: String, values: Map<Char, Double>): () -> Double {
    val (left, right) = law.replace(" ", "").split("=").map { readFunction(it, values) }
    return {
        val a = left(0.0)
        val b = right(0.0)
        if (a == b) 0.0 else (a - b) / (abs(a) + abs(b))
    }
}

fun solveOne(law: String, known: Map<Char, Double>, letter: Char): List<Double> {
    val (left, right) = law.replace(" ", "").split("=").map { side ->
        swap(readFunction(side, known + (letter to 1.0))) { if (it !is Letter) null else if (it.name == letter) X else Num(it(0.0)) }
    }
    if (hasX(left) != hasX(right)) {
        val (side, value) = if (hasX(left)) left to right(0.0) else right to left(0.0)
        val answers = undo(side, Num(value))
        if (answers != null) return answers.map { it(0.0) }.filter { it > 0 && it.isFinite() }.distinct()
    }
    val values = known.toMutableMap()
    values[letter] = 1.0
    val error = lawError(law, values)
    val f: F = { t -> values[letter] = exp(t); error() }
    return findRoots(f, 40.0).map { exp(it) }
}

fun dimension(letter: Char) = when (letter) {
    'V' -> 3
    'A', 'L', 'S' -> 2
    'θ' -> 0
    else -> 1
}

fun solveMany(laws: List<String>, known: Map<Char, Double>, letters: List<Char>): List<List<Double>>? {
    val n = letters.size
    val values = known.toMutableMap()
    for (letter in letters) values[letter] = 1.0
    val errors = laws.map { lawError(it, values) }

    fun at(u: List<Double>): List<Double> {
        for (i in 0 until n) values[letters[i]] = exp(u[i])
        return errors.map { it() }
    }
    fun far(u: List<Double>) = at(u).sumOf { abs(it) }
    fun newtonStep(u: List<Double>): List<Double?> {
        val rows = List(n) { DoubleArray(n + 1) }
        for (j in 0 until n) {
            val more = at(List(n) { if (it == j) u[it] + 1e-5 else u[it] })
            val less = at(List(n) { if (it == j) u[it] - 1e-5 else u[it] })
            for (i in 0 until n) rows[i][j] = (more[i] - less[i]) / 2e-5
        }
        val now = at(u)
        for (i in 0 until n) rows[i][n] = -now[i]
        return eliminate(rows.toMutableList())
    }

    val sizes = known.filter { dimension(it.key) > 0 }.map { ln(it.value) / dimension(it.key) }
    val usual = if (sizes.isEmpty()) 1.0 else sizes.average()
    val random = Random(0)
    val found = mutableListOf<List<Double>>()
    repeat(200) {
        var u = List(n) {
            val d = dimension(letters[it])
            (if (d == 0) ln(60.0) else usual * d) + random.nextDouble(-2.5, 2.5)
        }
        for (turn in 1..60) {
            if (at(u).all { abs(it) < 1e-15 }) break
            val step = newtonStep(u).map { it ?: 0.0 }
            var part = 1 / max(1.0, step.maxOf { abs(it) })
            fun next() = List(n) { u[it] + step[it] * part }
            while (part > 0.01 && far(next()) > far(u)) part /= 2
            u = next()
        }
        val near = u.map { ln(round(exp(it) * 10000) / 10000) }
        if (far(near) < 1e-14) u = near
        val good = u.all { abs(it) < 60 } && at(u).all { abs(it) < 1e-11 }
        if (good && found.none { old -> old.zip(u).all { (p, q) -> abs(p - q) < 1e-4 } }) found += u
    }
    if (found.count { null in newtonStep(it) } > 6) return null
    return found.map { u -> u.map { exp(it) } }
}

fun eliminate(rows: MutableList<DoubleArray>): List<Double?> {
    val n = rows.size
    val rowOf = mutableMapOf<Int, DoubleArray>()
    for (c in 0 until n) {
        val row = rows.maxByOrNull { abs(it[c]) }!!
        if (abs(row[c]) < 1e-7) continue
        rows.remove(row)
        for (other in rows + rowOf.values) {
            val times = other[c] / row[c]
            for (j in c..n) other[j] -= times * row[j]
        }
        rowOf[c] = row
        if (rows.isEmpty()) break
    }
    return List(n) { c -> rowOf[c]?.let { it[n] / it[c] } }
}

fun groups(laws: List<String>, k: Int): List<List<String>> {
    if (k == 0) return listOf(listOf())
    return laws.indices.flatMap { i -> groups(laws.drop(i + 1), k - 1).map { listOf(laws[i]) + it } }
}

fun complete(shape: Shape, now: Found): List<Found> {
    fun unknown(law: String) = law.filter { it in shape.names && it !in now.values }.toList().distinct()
    fun always(law: String) = listOf(10.0, 7.0).all { v ->
        lawError(law, now.values + unknown(law).associateWith { it.code / v })() == 0.0
    }
    val (ready, open) = shape.laws.partition { unknown(it).isEmpty() }
    if (ready.any { abs(lawError(it, now.values)()) > 1e-6 }) return listOf()
    val left = open.filter { !always(it) }

    val endless = mutableListOf<List<String>>()
    for (k in 1..4) {
        for (group in groups(left, k)) {
            if (endless.any { group.containsAll(it) }) continue
            val letters = group.flatMap { unknown(it) }.distinct()
            if (letters.size != k) continue
            val rows = if (k == 1) solveOne(group[0], now.values, letters[0]).map { listOf(it) }
                else solveMany(group, now.values, letters)
            if (rows == null) {
                endless += group
                continue
            }
            val used = letters.associateWith { group.joinToString(" and ") }
            return rows.flatMap { row -> complete(shape, Found(now.values + letters.zip(row), now.used + used)) }
        }
    }
    return listOf(now)
}

class ShapeAnswer(val text: String, val found: List<Found> = listOf())

fun pretty(law: String) = law.replace("pi", "π").replace("*", "·").replace("^2", "²").replace("^3", "³")

fun solveShape(name: String, typed: Map<Char, String>): ShapeAnswer {
    val shape = shapes.getValue(name)
    val known = mutableMapOf<Char, Double>()
    for ((letter, text) in typed) {
        if (text == "") continue
        val value = try { readFunction(text)(Double.NaN) } catch (e: IllegalArgumentException) { Double.NaN }
        if (!value.isFinite() || value <= 0) return ShapeAnswer("${shape.names[letter]} must be a positive number")
        known[letter] = value
    }
    if (known.isEmpty()) return ShapeAnswer("Write what you know, then press Solve.\n\n" + shape.laws.joinToString("\n") { pretty(it) })

    val found = complete(shape, Found(known)).filter { f ->
        shape.limits.all { limit ->
            limit.any { it in shape.names && it !in f.values } || readFunction(limit.replace(" ", ""), f.values)(0.0) > -1e-7
        }
    }.distinctBy { f -> f.values.values.map { show(it, 5) }.sorted() }
    if (found.isEmpty()) return ShapeAnswer("No such shape exists with these values")

    val lines = mutableListOf<String>()
    for ((i, f) in found.withIndex()) {
        if (found.size > 1) lines += "Solution ${i + 1}:"
        for ((letter, title) in shape.names) {
            if (letter in f.used) lines += "$title:  $letter = ${show(f.values.getValue(letter))}\n        ${pretty(f.used.getValue(letter))}"
        }
    }
    val missing = shape.names.filter { it.key !in found[0].values }.values
    if (missing.isNotEmpty()) lines += "Add another value to find: " + missing.joinToString(", ")
    return ShapeAnswer(lines.joinToString("\n"), found)
}
