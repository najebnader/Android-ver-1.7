package com.example.solver

import kotlin.math.*

val functions: Map<String, F> = mapOf(
    "sin" to { v: Double -> sin(v) },
    "cos" to { v: Double -> cos(v) },
    "tan" to { v: Double -> tan(v) },
    "sqrt" to { v: Double -> sqrt(v) },
    "abs" to { v: Double -> abs(v) },
    "exp" to { v: Double -> exp(v) },
    "ln" to { v: Double -> ln(v) },
    "log" to { v: Double -> log10(v) },
    "asin" to { v: Double -> asin(v) },
    "acos" to { v: Double -> acos(v) },
    "atan" to { v: Double -> atan(v) }
)

fun plainText(text: String): String {
    var line = text.lowercase().replace(" ", "").replace("arc", "a").replace("−", "-").replace("π", "pi")
    line = line.replace(Regex("\\|([^|]*)\\|"), "abs($1)")
    for (name in listOf("sin", "cos", "tan")) line = line.replace("$name^-1(", "a$name(").replace("$name^(-1)(", "a$name(")
    return line
}

class Reader(val text: String, val letters: Map<Char, Double> = mapOf(), val named: Map<String, Node> = mapOf(), val names: Collection<String> = functions.keys) {
    var at = 0

    fun take(word: String): Boolean {
        if (!text.startsWith(word, at)) return false
        at += word.length
        return true
    }

    fun sum(): Node {
        var all = product()
        while (true) {
            val a = all
            if (take("+")) {
                val b = product()
                all = Op('+', a, b)
            } else if (take("-")) {
                val b = product()
                all = Op('-', a, b)
            } else return all
        }
    }

    fun product(): Node {
        var all = sign()
        while (true) {
            val a = all
            if (take("*")) {
                val b = sign()
                all = Op('*', a, b)
            } else if (take("/")) {
                val b = sign()
                all = Op('/', a, b)
            } else if (at < text.length && (text[at] == '(' || text[at].isLetter())) {
                val b = power()
                all = Op('*', a, b)
            } else return all
        }
    }

    fun sign(): Node {
        if (!take("-")) return power()
        val a = sign()
        return Op('*', Num(-1.0), a)
    }

    fun power(): Node {
        val a = atom()
        if (!take("^")) return a
        val b = sign()
        return Op('^', a, b)
    }

    fun atom(): Node {
        if (take("(")) return inside()
        for ((name, body) in named) {
            if (take("$name(")) return putX(body, inside())
        }
        for (name in names) {
            if (take("$name(")) return Call(name, inside())
        }
        if (at < text.length && text[at] in letters) return Letter(text[at++], letters)
        if (take("x")) return X
        if (take("pi")) return Num(PI, "pi")
        if (take("e")) return euler
        val digits = text.drop(at).takeWhile { it in '0'..'9' || it == '.' }
        at += digits.length
        val size = Num(digits.toDouble())
        return if (take("∠")) Op('*', size, Call("cis", sign())) else size
    }

    fun inside(): Node {
        val a = sum()
        require(take(")"))
        return a
    }
}

fun readOrNull(text: String, named: Map<String, Node> = mapOf()): Node? = try {
    readFunction(plainText(text), named = named)
} catch (e: IllegalArgumentException) {
    null
}

fun readFunction(text: String, letters: Map<Char, Double> = mapOf(), named: Map<String, Node> = mapOf(), names: Collection<String> = functions.keys): Node {
    val reader = Reader(text, letters, named, names)
    val f = reader.sum()
    require(reader.at == text.length)
    return f
}
