package com.example.solver

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

typealias Cells = List<List<String>>

class Example(val op: String, val a: Cells, val b: Cells?)

val matrixKeys = listOf("7", "8", "9", "⌫", "4", "5", "6", "−", "1", "2", "3", "÷", "0", ".", "Next")

fun cellsOf(text: String): Cells = text.split(";").map { it.trim().split(" ") }
fun empty(high: Int, wide: Int, old: Cells = listOf()): Cells = List(high) { r -> List(wide) { c -> old.getOrNull(r)?.getOrNull(c) ?: "" } }
fun example(text: String) = text.split(" | ").let { Example(it[0], cellsOf(it[1]), it.getOrNull(2)?.let(::cellsOf)) }

fun Example.shown(): String {
    fun one(m: Cells) = m.joinToString("; ", "[", "]") { it.joinToString(" ") }
    return if ('A' in op) op.replace("A", one(a)).replace("B", one(b ?: listOf())) else one(a)
}

fun unread(name: String, m: Cells): String? {
    for ((r, row) in m.withIndex()) for ((c, text) in row.withIndex()) {
        if (readRatio(text) == null) return "I could not read \"$text\" in matrix $name, row ${r + 1}, column ${c + 1}. Try 3, -2, 0.5 or 1/2"
    }
    return null
}

fun solveCells(op: String, a: Cells, b: Cells): MatrixAnswer {
    val problem = unread("A", a) ?: if (op in withTwo) unread("B", b) else null
    if (problem != null) return say(problem)
    fun read(m: Cells) = Matrix(m.map { row -> row.map { readRatio(it)!! } })
    return solveMatrix(op, read(a), if (op in withTwo) read(b) else read(a))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MatrixPage() {
    var op by rememberSaveable { mutableStateOf("A + B") }
    var a by rememberSaveable { mutableStateOf(empty(2, 2)) }
    var b by rememberSaveable { mutableStateOf(empty(2, 2)) }
    var inB by rememberSaveable { mutableStateOf(false) }
    var row by rememberSaveable { mutableStateOf(0) }
    var column by rememberSaveable { mutableStateOf(0) }
    var typing by rememberSaveable { mutableStateOf(true) }
    var fresh by rememberSaveable { mutableStateOf(true) }
    var turn by rememberSaveable { mutableStateOf(0) }
    val two = op in withTwo
    val now = if (inB) b else a
    val answer = remember(op, a, b, typing) { if (typing) MatrixAnswer(listOf()) else solveCells(op, a, b) }

    fun choose(second: Boolean, r: Int, c: Int) {
        inB = second
        row = r
        column = c
        fresh = true
    }

    fun write(text: String) {
        val next = now.mapIndexed { r, list -> list.mapIndexed { c, old -> if (r == row && c == column) text else old } }
        if (inB) b = next else a = next
    }

    fun resize(second: Boolean, high: Int, wide: Int) {
        val same = op == "A + B" || op == "A − B"
        if (!second || same) a = empty(high, wide, a)
        if (second || same) b = empty(high, wide, b)
        choose(second, 0, 0)
    }

    fun next() {
        val at = row * now[0].size + column + 1
        if (at < now.size * now[0].size) choose(inB, at / now[0].size, at % now[0].size)
        else choose(two && !inB, 0, 0)
    }

    fun type(key: String) {
        if (key == "Next") return next()
        val old = if (fresh) "" else now[row][column]
        write(press(key, TextFieldValue(old, TextRange(old.length))).text.take(12))
        fresh = false
    }

    fun load(one: Example) {
        op = one.op
        a = one.a
        if (one.b != null) b = one.b
        choose(false, 0, 0)
        typing = false
        turn++
    }

    Column {
        Row {
            for ((title, list) in matrixMenus) {
                val items = remember { list.map { (name, text) -> example(text).let { "$name:  ${it.shown()}" to it } }.toMap() }
                Menu(title, items.keys.toList(), { item -> Picture(item) { items.getValue(item).let { solveCells(it.op, it.a, it.b ?: it.a).drawing } } }) { load(items.getValue(it)) }
            }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (name in withTwo + withOne) {
                FilterChip(selected = name == op, onClick = {
                    op = name
                    turn++
                    if (inB && name !in withTwo) choose(false, 0, 0)
                }, label = { Text(name) })
            }
        }
        BoxWithConstraints(Modifier.padding(top = 4.dp)) {
            val wide = a[0].size + if (two) b[0].size else 0
            val cell = minOf(56.dp, (maxWidth - if (two) 44.dp else 14.dp) / wide)
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Cells("A", a, cell, if (inB) null else row to column, { r, c -> resize(false, r, c) }) { r, c ->
                    if (!typing && !inB && r == row && c == column) typing = true
                    choose(false, r, c)
                }
                if (two) Cells("B", b, cell, if (inB) row to column else null, { r, c -> resize(true, r, c) }) { r, c ->
                    if (!typing && inB && r == row && c == column) typing = true
                    choose(true, r, c)
                }
            }
        }
        Row(Modifier.padding(top = 4.dp)) {
            Button(onClick = { typing = false; turn++ }) { Text("Solve") }
            if (!typing) TextButton(onClick = { typing = true; fresh = true }) { Text("Keypad") }
            TextButton(onClick = {
                a = empty(a.size, a[0].size)
                b = empty(b.size, b[0].size)
                choose(false, 0, 0)
                typing = true
            }) { Text("Clear") }
        }
        if (typing) {
            Keypad(matrixKeys, 4) { type(it) }
        } else {
            readRatio(now[row][column])?.let { v ->
                Mover(Triple(inB, row, column), v.value, 1.0) { write(show(it, 6)) }
            }
            val result = answer.lines.takeWhile { it.parts.isNotEmpty() }
            for (line in result) LineView(line)
            Plot(answer.drawing, turn)
            for (line in answer.lines.drop(result.size)) LineView(line)
        }
    }
}

@Composable
fun Cells(name: String, cells: Cells, cell: Dp, picked: Pair<Int, Int>?, onSize: (Int, Int) -> Unit, onPick: (Int, Int) -> Unit) {
    var open by remember { mutableStateOf(false) }
    Column {
        Box {
            TextButton(onClick = { open = true }, contentPadding = PaddingValues(horizontal = 4.dp)) { Text("$name:  ${cells.size} × ${cells[0].size} ▾") }
            DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
                Text("rows × columns", Modifier.padding(horizontal = 12.dp))
                for (r in 1..4) Row {
                    for (c in 1..4) TextButton(onClick = { open = false; onSize(r, c) }, contentPadding = PaddingValues(4.dp)) {
                        Text("$r × $c", style = LocalTextStyle.current.copy(textDirection = TextDirection.Ltr))
                    }
                }
            }
        }
        Column(Modifier.brackets(false).padding(horizontal = 7.dp, vertical = 3.dp)) {
            for ((r, row) in cells.withIndex()) Row {
                for ((c, text) in row.withIndex()) {
                    val chosen = picked == r to c
                    val back = if (chosen) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    Box(
                        Modifier.size(cell, 40.dp).padding(1.dp).background(back)
                            .border(if (chosen) 2.dp else 1.dp, if (chosen) MaterialTheme.colorScheme.primary else Color.LightGray)
                            .clickable { onPick(r, c) }
                            .semantics { contentDescription = "$name row ${r + 1} column ${c + 1}" },
                        Alignment.Center
                    ) {
                        val size = (cell.value * 1.5f / maxOf(text.length, 1)).coerceIn(8f, 16f)
                        Text(text.ifEmpty { "0" }, color = if (text == "") Color.LightGray else Color.Unspecified, fontSize = size.sp, maxLines = 1, softWrap = false)
                    }
                }
            }
        }
    }
}

fun Modifier.brackets(bars: Boolean) = drawBehind {
    val w = 2.dp.toPx()
    val foot = if (bars) 0f else 6.dp.toPx()
    for ((x, way) in listOf(w / 2 to 1, size.width - w / 2 to -1)) {
        drawLine(Color.Black, Offset(x, 0f), Offset(x, size.height), w)
        for (y in listOf(w / 2, size.height - w / 2)) drawLine(Color.Black, Offset(x, y), Offset(x + way * foot, y), w)
    }
}

@Composable
fun MatrixView(m: Matrix, bars: Boolean) {
    Box(Modifier.padding(vertical = 4.dp).horizontalScroll(rememberScrollState())) {
        Row(Modifier.clearAndSetSemantics { contentDescription = m.toString() }.brackets(bars).padding(horizontal = 6.dp, vertical = 3.dp)) {
            for (c in 0 until m.wide) Column(Modifier.padding(horizontal = 5.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                for (r in 0 until m.high) Text(m[r, c].toString(), maxLines = 1, softWrap = false)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LineView(line: Line) {
    if (line.parts.isEmpty()) return Spacer(Modifier.height(10.dp))
    if (line.parts.all { it is String }) return Text(line.toString())
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        for (part in line.parts) Box(Modifier.align(Alignment.CenterVertically)) {
            when (part) {
                is Matrix -> MatrixView(part, false)
                is Bars -> MatrixView(part.matrix, true)
                else -> Text(part.toString())
            }
        }
    }
}
