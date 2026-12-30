package com.example.solver

import androidx.compose.runtime.*

val threeKeys = listOf(
    "x", "y", "z", "x²", "√", "|x|",
    "sin", "cos", "tan", "ln", "log", "eˣ",
    "7", "8", "9", "(", ")", "⌫",
    "4", "5", "6", "×", "÷", "^",
    "1", "2", "3", "+", "−", "=",
    "0", ".", "π", "e", "1/x", "tan⁻¹"
)

@Composable
fun ThreePage() = AskPage(
    titles = listOf("Equation 1", "Equation 2", "Equation 3"),
    rows = listOf(1, 1, 1),
    keys = threeKeys,
    menus = mapOf("Planes" to flats, "Surfaces" to surfaces),
    apart = true
) { solveThree(it) }
