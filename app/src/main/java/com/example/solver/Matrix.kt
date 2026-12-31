package com.example.solver

fun matrix(high: Int, wide: Int, make: (Int, Int) -> Ratio) = Matrix(List(high) { r -> List(wide) { c -> make(r, c) } })
fun identity(n: Int) = matrix(n, n) { r, c -> ratio(if (r == c) 1 else 0) }

class Matrix(val rows: List<List<Ratio>>) {
    val high = rows.size
    val wide = rows[0].size
    val isSquare = high == wide
    val size get() = "$high × $wide"
    operator fun get(r: Int, c: Int) = rows[r][c]

    operator fun plus(b: Matrix) = matrix(high, wide) { r, c -> this[r, c] + b[r, c] }
    operator fun minus(b: Matrix) = matrix(high, wide) { r, c -> this[r, c] - b[r, c] }
    operator fun times(k: Ratio) = matrix(high, wide) { r, c -> this[r, c] * k }
    operator fun times(b: Matrix) = matrix(high, b.wide) { r, c ->
        (0 until wide).fold(ratio(0)) { sum, k -> sum + this[r, k] * b[k, c] }
    }

    val turned get() = matrix(wide, high) { r, c -> this[c, r] }
    fun without(row: Int, column: Int) = matrix(high - 1, wide - 1) { r, c ->
        this[if (r < row) r else r + 1, if (c < column) c else c + 1]
    }

    val det: Ratio by lazy {
        if (high == 1) this[0, 0]
        else (0 until wide).fold(ratio(0)) { sum, c -> sum + this[0, c] * cofactor(0, c) }
    }
    fun cofactor(r: Int, c: Int): Ratio {
        val rest = if (high == 1) ratio(1) else without(r, c).det
        return if ((r + c) % 2 == 0) rest else -rest
    }
    val cofactors get() = matrix(high, wide) { r, c -> cofactor(r, c) }
    val inverse get() = cofactors.turned * (ratio(1) / det)

    fun column(c: Int) = rows.map { it[c].value }
    override fun equals(other: Any?) = other is Matrix && rows == other.rows
    override fun hashCode() = rows.hashCode()
    override fun toString() = rows.joinToString("; ", "[", "]") { it.joinToString(" ") }
}

class Kind(val name: String, val meaning: String, val fits: (Matrix) -> Boolean)

fun Matrix.all(test: (Int, Int, Ratio) -> Boolean) = rows.indices.all { r -> rows[r].indices.all { c -> test(r, c, this[r, c]) } }

val kinds = listOf(
    Kind("Zero", "every number is 0") { m -> m.all { _, _, v -> v.isZero } },
    Kind("Identity", "1 on the main diagonal and 0 everywhere else") { it.isSquare && it == identity(it.high) },
    Kind("Scalar", "one number repeated on the main diagonal and 0 everywhere else") { it.isSquare && it == identity(it.high) * it[0, 0] },
    Kind("Diagonal", "0 everywhere outside the main diagonal") { m -> m.isSquare && m.all { r, c, v -> r == c || v.isZero } },
    Kind("Upper triangular", "0 below the main diagonal") { m -> m.isSquare && m.all { r, c, v -> r <= c || v.isZero } },
    Kind("Lower triangular", "0 above the main diagonal") { m -> m.isSquare && m.all { r, c, v -> r >= c || v.isZero } },
    Kind("Symmetric", "the same numbers on both sides of the main diagonal, Aᵀ = A") { it.isSquare && it == it.turned },
    Kind("Skew-symmetric", "opposite numbers on both sides of the main diagonal, Aᵀ = -A") { it.isSquare && it == it.turned * ratio(-1) },
    Kind("Row", "only one row") { it.high == 1 },
    Kind("Column", "only one column") { it.wide == 1 },
    Kind("Square", "as many rows as columns") { it.isSquare },
    Kind("Rectangular", "the numbers of rows and columns are different") { !it.isSquare }
)
