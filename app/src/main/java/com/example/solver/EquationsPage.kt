package com.example.solver

import androidx.compose.runtime.*

@Composable
fun EquationsPage() = AskPage(
    titles = listOf("Equation"),
    rows = listOf(1),
    keys = keys,
    menus = mapOf("Powers" to powers, "Functions" to others, "Trig" to angles)
) { (equation) -> solve(equation) }
