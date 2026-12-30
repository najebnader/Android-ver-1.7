package com.example.solver

import kotlin.math.abs
import kotlin.math.round

fun bisect(f: F, from: Double, to: Double): Double {
    var a = from
    var b = to
    repeat(60) {
        val m = (a + b) / 2
        if ((f(a) < 0) != (f(m) < 0)) b = m else a = m
    }
    return (a + b) / 2
}

fun findRoots(f: F, range: Double): List<Double> {
    val step = range / 2000
    val slope: F = { x -> f(x + step / 100) - f(x - step / 100) }
    val roots = mutableListOf<Double>()

    for (i in 0 until 4000) {
        val a = -range + i * step
        val b = -range + (i + 1) * step
        val size = listOf(f(a), f(b)).filter { it.isFinite() }.maxOfOrNull { abs(it) } ?: continue

        fun add(x: Double) {
            val nice = round(x * 1000) / 1000
            val r = if (abs(nice - x) < 1e-4 && abs(f(nice)) <= abs(f(x))) nice else x
            if (abs(f(r)) < 1e-6 * size && roots.none { abs(it - r) < 1e-6 }) roots += r
        }

        if (f(a) == 0.0) add(a)
        if ((f(a) < 0) != (f(b) < 0)) {
            add(bisect(f, a, b))
        } else if ((slope(a) < 0) != (slope(b) < 0)) {
            val m = bisect(slope, a, b)
            if ((f(m) < 0) != (f(a) < 0)) {
                add(bisect(f, a, m))
                add(bisect(f, m, b))
            } else add(m)
        }
    }
    return roots.sorted()
}
