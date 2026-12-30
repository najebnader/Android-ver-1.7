package com.example.solver

import androidx.compose.runtime.*

val complexKeys = listOf(
    "z", "i", "z\u0304", "|", "∠", "arg",
    "Re", "Im", "conj", "ln", "√", "eˣ",
    "7", "8", "9", "(", ")", "⌫",
    "4", "5", "6", "×", "÷", "^",
    "1", "2", "3", "+", "−", "=",
    "0", ".", "π", "e", "sin", "cos"
)

@Composable
fun ComplexPage() = AskPage(
    titles = listOf("Calculation or equation in z"),
    rows = listOf(1),
    keys = complexKeys,
    menus = mapOf("Calculate" to calculations, "Solve z" to withZ, "Symbols" to symbols)
) { (text) -> solveComplex(text) }
