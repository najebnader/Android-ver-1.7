package com.example.solver

import androidx.compose.runtime.*

val twoKeys = keys.map { if (it == "|x|") "y" else it }

@Composable
fun TwoPage() = AskPage(
    titles = listOf("Equation 1", "Equation 2"),
    rows = listOf(1, 1),
    keys = twoKeys,
    menus = mapOf("Lines" to lines, "Curves" to curves, "Functions" to mixed),
    apart = true
) { (first, second) -> solveTwo(first, second) }
