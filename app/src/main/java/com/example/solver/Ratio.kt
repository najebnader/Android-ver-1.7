package com.example.solver

import java.math.BigDecimal
import java.math.BigInteger

class Ratio(a: BigInteger, b: BigInteger = BigInteger.ONE, val point: Boolean = false) {
    private val shared = a.gcd(b) * b.signum().toBigInteger()
    val top: BigInteger = a / shared
    val bottom: BigInteger = b / shared

    operator fun plus(b: Ratio) = Ratio(top * b.bottom + b.top * bottom, bottom * b.bottom, point || b.point)
    operator fun minus(b: Ratio) = this + -b
    operator fun times(b: Ratio) = Ratio(top * b.top, bottom * b.bottom, point || b.point)
    operator fun div(b: Ratio) = Ratio(top * b.bottom, bottom * b.top, point || b.point)
    operator fun unaryMinus() = Ratio(-top, bottom, point)

    val sign get() = top.signum()
    val isZero get() = sign == 0
    val value get() = BigDecimal(top).divide(BigDecimal(bottom), java.math.MathContext.DECIMAL64).toDouble()

    override fun equals(other: Any?) = other is Ratio && top == other.top && bottom == other.bottom
    override fun hashCode() = top.hashCode() * 31 + bottom.hashCode()
    override fun toString(): String {
        val whole = top.toString()
        if (bottom == BigInteger.ONE && whole.length <= 12) return whole
        return if (point || whole.length > 6 || bottom.toString().length > 5) show(value, 6) else "$top/$bottom"
    }
}

fun ratio(v: Int) = Ratio(v.toBigInteger())

fun readRatio(text: String): Ratio? {
    val parts = text.ifEmpty { "0" }.split("/").map { it.toBigDecimalOrNull() ?: return null }
    val point = '.' in text
    fun one(v: BigDecimal) = Ratio(v.movePointRight(maxOf(v.scale(), 0)).toBigIntegerExact(), BigInteger.TEN.pow(maxOf(v.scale(), 0)), point)
    if (parts.size == 1) return one(parts[0])
    if (parts.size > 2 || parts[1].signum() == 0) return null
    return one(parts[0]) / one(parts[1])
}
