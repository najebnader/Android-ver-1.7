package com.example.solver

import kotlin.math.*

class Complex(val re: Double, val im: Double) {
    val size get() = hypot(re, im)
    val angle get() = atan2(im + 0.0, re)
    val turn get() = if (angle < -1e-9) angle + 2 * PI else angle
    val conjugate get() = Complex(re, -im)
    val isFinite get() = re.isFinite() && im.isFinite()

    operator fun plus(b: Complex) = Complex(re + b.re, im + b.im)
    operator fun minus(b: Complex) = Complex(re - b.re, im - b.im)
    operator fun times(b: Complex) = Complex(re * b.re - im * b.im, re * b.im + im * b.re)
    operator fun times(k: Double) = Complex(re * k, im * k)
    operator fun div(b: Complex): Complex {
        val d = b.re * b.re + b.im * b.im
        return Complex((re * b.re + im * b.im) / d, (im * b.re - re * b.im) / d)
    }
}

typealias C = (Complex) -> Complex

val i = Complex(0.0, 1.0)
fun real(v: Double) = Complex(v, 0.0)
fun polar(size: Double, angle: Double) = Complex(size * cos(angle), size * sin(angle))

fun exp(z: Complex) = polar(exp(z.re), z.im)
fun ln(z: Complex) = Complex(ln(z.size), z.angle)
fun sin(z: Complex) = Complex(sin(z.re) * cosh(z.im), cos(z.re) * sinh(z.im))
fun cos(z: Complex) = Complex(cos(z.re) * cosh(z.im), -sin(z.re) * sinh(z.im))
fun asin(z: Complex) = i * real(-1.0) * ln(i * z + root(real(1.0) - z * z))
fun atan(z: Complex) = i * 0.5 * (ln(real(1.0) - i * z) - ln(real(1.0) + i * z))

fun root(z: Complex): Complex {
    val t = sqrt((z.size + abs(z.re)) / 2)
    if (t == 0.0) return real(0.0)
    return if (z.re >= 0) Complex(t, z.im / (2 * t)) else Complex(abs(z.im) / (2 * t), if (z.im < 0) -t else t)
}

fun raise(a: Complex, b: Complex): Complex {
    if (b.im == 0.0 && whole(b.re) && abs(b.re) <= 200) {
        val all = (1..abs(b.re).toInt()).fold(real(1.0)) { all, _ -> all * a }
        return if (b.re < 0) real(1.0) / all else all
    }
    if (a.size == 0.0) return if (b.re > 0) real(0.0) else real(Double.NaN)
    return exp(b * ln(a))
}

val complexFunctions: Map<String, C> = mapOf(
    "conj" to { z: Complex -> z.conjugate },
    "re" to { z: Complex -> real(z.re) },
    "im" to { z: Complex -> real(z.im) },
    "arg" to { z: Complex -> real(z.angle) },
    "abs" to { z: Complex -> real(z.size) },
    "cis" to { z: Complex -> exp(i * z * (PI / 180)) },
    "sin" to { z: Complex -> sin(z) },
    "cos" to { z: Complex -> cos(z) },
    "tan" to { z: Complex -> sin(z) / cos(z) },
    "sqrt" to { z: Complex -> root(z) },
    "exp" to { z: Complex -> exp(z) },
    "ln" to { z: Complex -> ln(z) },
    "log" to { z: Complex -> ln(z) * (1 / ln(10.0)) },
    "asin" to { z: Complex -> asin(z) },
    "acos" to { z: Complex -> real(PI / 2) - asin(z) },
    "atan" to { z: Complex -> atan(z) }
)

fun compile(e: Node): C = when (e) {
    is X -> { z -> z }
    is Letter -> { _ -> i }
    is Num -> real(e.value).let { v -> { _ -> v } }
    is Call -> {
        val f = complexFunctions.getValue(e.name)
        val a = compile(e.a)
        val c: C = { z -> f(a(z)) }
        c
    }
    is Op -> {
        val a = compile(e.a)
        val b = compile(e.b)
        when (e.sign) {
            '+' -> { z -> a(z) + b(z) }
            '-' -> { z -> a(z) - b(z) }
            '*' -> { z -> a(z) * b(z) }
            '/' -> { z -> a(z) / b(z) }
            else -> if (e.a is Num && e.a.name == "e") ({ z -> exp(b(z)) }) else ({ z -> raise(a(z), b(z)) })
        }
    }
}

fun largest(e: Node): Double = max(compile(e)(real(0.0)).size, when (e) {
    is Op -> max(largest(e.a), largest(e.b))
    is Call -> largest(e.a)
    else -> 0.0
})

fun trim(z: Complex, size: Double = z.size) =
    Complex(if (abs(z.re) < 1e-12 * size) 0.0 else z.re, if (abs(z.im) < 1e-12 * size) 0.0 else z.im)

fun join(re: String, im: String): String = when {
    im == "" -> re
    re == "0" -> im
    im[0] == '-' -> "$re - ${im.drop(1)}"
    else -> "$re + $im"
}

fun say(z: Complex, digits: Int = 8): String {
    val v = show(z.im, digits)
    return join(show(z.re, digits), if (v == "0") "" else if (v == "1") "i" else if (v == "-1") "-i" else "${v}i")
}

fun exactPart(v: Double): String {
    val t = write(Num(abs(v)))
    val sign = if (v < 0) "-" else ""
    return sign + when {
        t == "0" -> return ""
        "sqrt" in t -> "i*$t"
        else -> t.replace(Regex("^\\d+"), "$0i").replace(Regex("^1i"), "i")
    }
}

fun name(z: Complex): String {
    val known = join(write(Num(z.re)), exactPart(z.im))
    val v = say(z)
    if ('.' in known || known == v) return v
    return if (whole(z.re * 1e6) && whole(z.im * 1e6)) "$known = $v" else "$known ≈ $v"
}
