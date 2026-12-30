package com.example.solver

import androidx.compose.runtime.*

val differentialKeys = keys.map { mapOf("|x|" to "y", "eˣ" to "y′", "1/x" to "y″")[it] ?: it }

@Composable
fun DifferentialPage() = AskPage(
    titles = listOf("Equation with y' or y''", "x₀", "y(x₀)", "y'(x₀)"),
    rows = listOf(1, 3),
    keys = differentialKeys,
    menus = mapOf("First order" to firstOrder, "Second order" to secondOrder, "Start" to withStart)
) { (equation, x0, y0, d0) -> solveDifferential(equation, x0, y0, d0) }
