package com.example.solver

import androidx.compose.runtime.*

val functionKeys = keys.map { mapOf("eˣ" to "f(x)", "1/x" to "g(x)", "|x|" to "f⁻¹")[it] ?: it }

@Composable
fun FunctionsPage() = AskPage(
    titles = listOf("f(x)", "g(x) (optional)", "Find (optional), such as f(g(x)) or f(2)"),
    rows = listOf(1, 1, 1),
    keys = functionKeys,
    menus = mapOf("One function" to inverses, "f and g" to pairs)
) { (f, g, find) -> solveFunctions(f, g, find) }
