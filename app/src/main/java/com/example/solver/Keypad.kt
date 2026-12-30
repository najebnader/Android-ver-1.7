package com.example.solver

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.InterceptPlatformTextInput
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.awaitCancellation

val keys = listOf(
    "sin", "cos", "tan", "ln", "log", "√",
    "sin⁻¹", "cos⁻¹", "tan⁻¹", "x²", "eˣ", "1/x",
    "7", "8", "9", "(", ")", "⌫",
    "4", "5", "6", "×", "÷", "^",
    "1", "2", "3", "+", "−", "=",
    "x", "0", ".", "π", "e", "|x|"
)

val numberKeys = listOf(
    "7", "8", "9", "÷", "⌫",
    "4", "5", "6", "×", "(",
    "1", "2", "3", "−", ")",
    "0", ".", "√", "π", "+"
)

val meaning = mapOf(
    "sin⁻¹" to "asin(", "cos⁻¹" to "acos(", "tan⁻¹" to "atan(", "x²" to "^2", "eˣ" to "e^(", "1/x" to "1/(",
    "conj" to "conj(", "Re" to "Re(", "Im" to "Im(", "arg" to "arg(", "z\u0304" to "z\u0304",
    "f(x)" to "f(", "g(x)" to "g(", "f⁻¹" to "f^-1(", "y′" to "y'", "y″" to "y''",
    "sin" to "sin(", "cos" to "cos(", "tan" to "tan(", "ln" to "ln(", "log" to "log(",
    "∞" to "inf", "√" to "sqrt(", "|x|" to "abs(", "π" to "pi", "×" to "*", "÷" to "/", "−" to "-"
)

fun press(key: String, old: TextFieldValue): TextFieldValue {
    var before = old.text.take(old.selection.min)
    val after = old.text.drop(old.selection.max)
    if (key != "⌫") {
        before += meaning[key] ?: key
    } else if (old.selection.collapsed) {
        val last = meaning.values.filter { before.endsWith(it) }.maxByOrNull { it.length } ?: "1"
        before = before.dropLast(last.length)
    }
    return TextFieldValue(before + after, TextRange(before.length))
}

@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun Field(title: String, value: TextFieldValue, modifier: Modifier, onTouch: () -> Unit, onChange: (TextFieldValue) -> Unit) {
    val touch = remember { MutableInteractionSource() }
    LaunchedEffect(touch) {
        touch.interactions.collect { if (it is PressInteraction.Press) onTouch() }
    }
    InterceptPlatformTextInput({ _, _ -> awaitCancellation() }) {
        OutlinedTextField(
            value = value,
            onValueChange = onChange,
            modifier = modifier,
            label = { Text(title) },
            singleLine = true,
            interactionSource = touch
        )
    }
}

@Composable
fun Keypad(keys: List<String>, columns: Int, onKey: (String) -> Unit) {
    for (row in keys.chunked(columns)) {
        Row {
            for (key in row) {
                FilledTonalButton(
                    onClick = { onKey(key) },
                    modifier = Modifier.weight(1f).padding(horizontal = 2.dp),
                    contentPadding = PaddingValues(0.dp)
                ) { Text(key) }
            }
        }
    }
}
