package com.example.solver

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun GeometryPage() {
    var name by rememberSaveable { mutableStateOf("Cylinder") }
    var typed by rememberSaveable { mutableStateOf(mapOf<Char, String>()) }
    var picked by rememberSaveable { mutableStateOf('r') }
    var typing by rememberSaveable { mutableStateOf(true) }
    var moving by rememberSaveable { mutableStateOf(false) }
    val shape = shapes.getValue(name)
    val answer = remember(name, typed, typing) { if (typing) ShapeAnswer("") else solveShape(name, typed) }

    fun choose(shapeName: String) {
        name = shapeName
        typed = mapOf()
        picked = shapes.getValue(shapeName).names.keys.first()
        typing = true
        moving = false
    }

    fun setSizes(sizes: Map<Char, Double>) {
        val next = sizes.mapValues { show(it.value) }
        if (solveShape(name, next).found.isNotEmpty()) typed = next
    }

    fun startMoving() {
        val known = answer.found.firstOrNull()?.values ?: mapOf()
        setSizes(if (shape.size.keys.all { it in known }) known.filterKeys { it in shape.size } else shape.size)
        typing = false
        moving = true
    }

    Column {
        Row {
            Menu("Flat", flat.keys.toList()) { choose(it) }
            Menu("Solid", solid.keys.toList()) { choose(it) }
        }
        val first = answer.found.firstOrNull()
        if (moving && first != null) {
            Sketch(name, first.values) { change -> setSizes(first.values.filterKeys { it in shape.size } + change) }
        } else {
            if (first == null) Sketch(name, mapOf())
            for (found in answer.found.take(3)) Sketch(name, found.values)
        }

        for (row in shape.names.toList().chunked(3)) {
            Row {
                for ((letter, title) in row) {
                    val chosen = typing && letter == picked
                    OutlinedCard(
                        onClick = { picked = letter; typing = true; moving = false },
                        modifier = Modifier.weight(1f).padding(2.dp),
                        border = BorderStroke(if (chosen) 2.dp else 1.dp, if (chosen) Color.Blue else Color.LightGray)
                    ) {
                        Column(Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(title, fontSize = 11.sp, maxLines = 1)
                            val value = if (moving && first != null) first.values[letter]?.let { show(it, 6) } else typed[letter]
                            Text("$letter = ${value ?: ""}", maxLines = 1)
                        }
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Button(onClick = { typing = false; moving = false }) { Text("Solve") }
            TextButton(onClick = { typed = mapOf(); typing = true; moving = false }) { Text("Clear") }
            Spacer(Modifier.weight(1f))
            Text("Move")
            Switch(checked = moving, onCheckedChange = { if (it) startMoving() else moving = false }, modifier = Modifier.padding(start = 8.dp))
        }
        if (typing) {
            Keypad(numberKeys, 5) { key ->
                val old = typed[picked] ?: ""
                typed = typed + (picked to press(key, TextFieldValue(old, TextRange(old.length))).text)
            }
        } else {
            Text(answer.text)
        }
    }
}
