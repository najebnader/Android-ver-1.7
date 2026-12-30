package com.example.solver

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

@Composable
fun AskPage(
    titles: List<String>,
    rows: List<Int>,
    keys: List<String>,
    menus: Map<String, Map<String, String>>,
    apart: Boolean = false,
    solve: (List<String>) -> Answer
) {
    val texts = titles.map { rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue("")) } }
    var picked by rememberSaveable { mutableStateOf(0) }
    var typing by rememberSaveable { mutableStateOf(true) }
    var turn by rememberSaveable { mutableStateOf(0) }
    val words = texts.map { it.value.text }
    val answer = remember(typing, words) { if (typing) Answer("") else solve(words) }
    val focus = LocalFocusManager.current

    fun solveNow() {
        typing = false
        turn++
        focus.clearFocus()
    }

    fun parts(item: String) = item.substringAfter(":  ").split(", ").let { list -> titles.indices.map { list.getOrElse(it) { "" } } }

    fun fill(list: List<String>) {
        for ((i, text) in texts.withIndex()) {
            text.value = TextFieldValue(list[i], TextRange(list[i].length))
        }
        focus.clearFocus()
    }

    Column {
        Row {
            for ((title, examples) in menus) {
                val items = examples.map { "${it.key}:  ${it.value}" }
                Menu(title, items, { item -> Picture(item) { solve(parts(item)) } }) {
                    fill(parts(it))
                    solveNow()
                }
            }
        }
        var i = 0
        for (count in rows) {
            Row {
                repeat(count) { column ->
                    val at = i++
                    val space = Modifier.weight(1f).padding(start = if (column > 0) 6.dp else 0.dp)
                    Field(titles[at], texts[at].value, space, { picked = at; typing = true }) { texts[at].value = it }
                }
            }
        }
        Row {
            Button(onClick = { solveNow() }) { Text("Solve") }
            TextButton(onClick = { fill(titles.map { "" }); picked = 0; typing = true }) { Text("Clear") }
        }
        if (typing) {
            Keypad(keys, 6) { texts[picked].value = press(it, texts[picked].value) }
        } else {
            key(turn) {
                Numbers(titles, words, apart) { field, text ->
                    texts[field].value = TextFieldValue(text, TextRange(text.length))
                }
            }
            Plot(answer, turn)
            Text(answer.text, Modifier.padding(top = 8.dp))
        }
    }
}
