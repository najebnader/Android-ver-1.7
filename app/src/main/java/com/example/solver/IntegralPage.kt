package com.example.solver

import androidx.compose.runtime.*

val integralKeys = keys.map { if (it == "=") "∞" else it }

@Composable
fun IntegralPage() = AskPage(
    titles = listOf("f(x)", "From (optional)", "To (optional)"),
    rows = listOf(1, 2),
    keys = integralKeys,
    menus = mapOf("Basic" to basic, "Methods" to methods, "Areas" to areas)
) { (f, from, to) -> solveIntegral(f, from, to) }
