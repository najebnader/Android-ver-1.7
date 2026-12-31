package com.example.solver

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

class Ready(val law: String, val numbers: String) {
    val typed = laws.getValue(law).names.zip(numbers.split(" ")).toMap()
}

@Composable
fun CoordinatePage() {
    var name by rememberSaveable { mutableStateOf("Distance") }
    var typed by rememberSaveable { mutableStateOf(mapOf<String, String>()) }
    var picked by rememberSaveable { mutableStateOf("x₁") }
    var typing by rememberSaveable { mutableStateOf(true) }
    var fresh by rememberSaveable { mutableStateOf(true) }
    var turn by rememberSaveable { mutableStateOf(0) }
    val law = laws.getValue(name)
    val answer = remember(name, typed, typing) { if (typing) Solved(listOf()) else solveLaw(name, typed) }

    fun choose(box: String) {
        picked = box
        fresh = true
    }

    fun load(one: Ready) {
        name = one.law
        typed = one.typed
        choose(laws.getValue(name).names[0])
        typing = false
        turn++
    }

    fun type(key: String) {
        if (key == "Next") return choose(law.names[(law.names.indexOf(picked) + 1) % law.names.size])
        val old = if (fresh) "" else typed[picked] ?: ""
        typed = typed + (picked to press(key, TextFieldValue(old, TextRange(old.length))).text.take(12))
        fresh = false
    }

    val formulas = remember { laws.entries.withIndex().associate { (n, one) -> "${n + 1}. ${one.key}:  ${one.value.formula}" to Ready(one.key, one.value.example) } }
    val more = remember { special.entries.associate { (title, one) -> "$title:  " + one.typed.entries.joinToString(", ") { "${it.key}\u00A0=\u00A0${it.value}" } to one } }

    Column {
        Row {
            for ((title, items) in listOf("Formulas" to formulas, "More examples" to more)) {
                Menu(title, items.keys.toList(), { item -> Picture(item) { items.getValue(item).let { solveLaw(it.law, it.typed).drawing } } }) { load(items.getValue(it)) }
            }
        }
        Text("${laws.keys.indexOf(name) + 1}. $name", style = MaterialTheme.typography.titleMedium)
        Text(law.formula, Modifier.padding(vertical = 4.dp))
        for (row in law.boxes) Row {
            for (box in row) {
                val chosen = box == picked
                OutlinedCard(
                    onClick = {
                        if (!typing && chosen) typing = true
                        choose(box)
                    },
                    modifier = Modifier.weight(1f).padding(2.dp),
                    colors = CardDefaults.outlinedCardColors(containerColor = if (chosen) MaterialTheme.colorScheme.primaryContainer else Color.Transparent),
                    border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.primary else Color.LightGray)
                ) {
                    Text("$box = ${typed[box] ?: ""}", Modifier.padding(horizontal = 6.dp, vertical = 9.dp), maxLines = 1)
                }
            }
            repeat(4 - row.size) { Spacer(Modifier.weight(1f)) }
        }
        Row(Modifier.padding(top = 4.dp)) {
            Button(onClick = { typing = false; turn++ }) { Text("Solve") }
            if (!typing) TextButton(onClick = { typing = true; fresh = true }) { Text("Keypad") }
            TextButton(onClick = {
                typed = mapOf()
                choose(law.names[0])
                typing = true
            }) { Text("Clear") }
        }
        if (typing) {
            Keypad(boxKeys, 4) { type(it) }
        } else {
            readRatio(typed[picked] ?: "")?.let { v ->
                Mover(name + picked, v.value, if (picked[0] == 'm' && name != "Section formula") 0.0 else 1.0) { typed = typed + (picked to show(it, 6)) }
            }
            val result = answer.lines.takeWhile { it.parts.isNotEmpty() }
            for (line in result) LineView(line)
            Plot(answer.drawing, turn, answer.grips) { typed = typed + it.mapValues { (_, v) -> show(v, 6) } }
            if (answer.grips.isNotEmpty()) Text("Drag the pink ${if (answer.grips.size > 1) "points" else "point"} with your finger.", color = Color(0xFFD81B60))
            for (line in answer.lines.drop(result.size)) LineView(line)
        }
    }
}
